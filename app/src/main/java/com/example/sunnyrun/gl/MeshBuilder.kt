package com.example.sunnyrun.gl

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Simple RGB color container for procedural flat-shaded meshes.
 */
data class RgbColor(val r: Float, val g: Float, val b: Float) {
    fun scaled(factor: Float): RgbColor = RgbColor(
        (r * factor).coerceIn(0f, 1f),
        (g * factor).coerceIn(0f, 1f),
        (b * factor).coerceIn(0f, 1f)
    )

    companion object {
        fun fromHex(hex: Int): RgbColor = RgbColor(
            ((hex shr 16) and 0xFF) / 255f,
            ((hex shr 8) and 0xFF) / 255f,
            (hex and 0xFF) / 255f
        )
    }
}

/**
 * Uploaded OpenGL ES 3.0 static mesh backed by a VAO + interleaved VBO:
 * [pos.x, pos.y, pos.z, norm.x, norm.y, norm.z, col.r, col.g, col.b]
 */
class GlMesh(private val vaoId: Int, private val vboId: Int, val vertexCount: Int) {
    fun draw() {
        GLES30.glBindVertexArray(vaoId)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount)
    }

    fun release() {
        val vbo = intArrayOf(vboId)
        val vao = intArrayOf(vaoId)
        GLES30.glDeleteBuffers(1, vbo, 0)
        GLES30.glDeleteVertexArrays(1, vao, 0)
    }
}

/**
 * Simple 2D quad mesh used for the full-screen sky gradient and grounded blob shadows.
 */
class GlQuad2D(private val vaoId: Int, private val vboId: Int) {
    fun draw() {
        GLES30.glBindVertexArray(vaoId)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
    }

    fun release() {
        val vbo = intArrayOf(vboId)
        val vao = intArrayOf(vaoId)
        GLES30.glDeleteBuffers(1, vbo, 0)
        GLES30.glDeleteVertexArrays(1, vao, 0)
    }

    companion object {
        fun createUnitQuad(): GlQuad2D {
            val data = floatArrayOf(
                -1f, -1f,
                 1f, -1f,
                 1f,  1f,
                -1f, -1f,
                 1f,  1f,
                -1f,  1f
            )
            val vaoIds = IntArray(1)
            val vboIds = IntArray(1)
            GLES30.glGenVertexArrays(1, vaoIds, 0)
            GLES30.glGenBuffers(1, vboIds, 0)

            val buffer = ByteBuffer.allocateDirect(data.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .put(data)
            buffer.position(0)

            GLES30.glBindVertexArray(vaoIds[0])
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboIds[0])
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, buffer, GLES30.GL_STATIC_DRAW)
            GLES30.glEnableVertexAttribArray(0)
            GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 8, 0)
            GLES30.glBindVertexArray(0)

            return GlQuad2D(vaoIds[0], vboIds[0])
        }
    }
}

/**
 * Procedural geometry builder producing crisp flat-shaded low-poly triangle lists.
 */
class MeshBuilder {
    private var data = FloatArray(1024 * 9)
    private var floatCount = 0

    private fun ensureCapacity(additionalFloats: Int) {
        val needed = floatCount + additionalFloats
        if (needed > data.size) {
            var newSize = data.size * 2
            while (newSize < needed) newSize *= 2
            data = data.copyOf(newSize)
        }
    }

    private fun pushVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float
    ) {
        ensureCapacity(9)
        data[floatCount++] = x
        data[floatCount++] = y
        data[floatCount++] = z
        data[floatCount++] = nx
        data[floatCount++] = ny
        data[floatCount++] = nz
        data[floatCount++] = r
        data[floatCount++] = g
        data[floatCount++] = b
    }

    /**
     * Adds a single counter-clockwise triangle and automatically derives its flat face normal.
     */
    fun addTriangle(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        color: RgbColor
    ) {
        val ux = x1 - x0
        val uy = y1 - y0
        val uz = z1 - z0
        val vx = x2 - x0
        val vy = y2 - y0
        val vz = z2 - z0
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len > 1e-6f) {
            nx /= len
            ny /= len
            nz /= len
        } else {
            nx = 0f; ny = 1f; nz = 0f
        }
        pushVertex(x0, y0, z0, nx, ny, nz, color.r, color.g, color.b)
        pushVertex(x1, y1, z1, nx, ny, nz, color.r, color.g, color.b)
        pushVertex(x2, y2, z2, nx, ny, nz, color.r, color.g, color.b)
    }

    /**
     * Adds a counter-clockwise quad split into two flat-shaded triangles.
     */
    fun addQuad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        color: RgbColor
    ) {
        addTriangle(x0, y0, z0, x1, y1, z1, x2, y2, z2, color)
        addTriangle(x0, y0, z0, x2, y2, z2, x3, y3, z3, color)
    }

    /**
     * Adds an axis-aligned box centered at (cx, cy, cz) with dimensions (sx, sy, sz).
     */
    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        color: RgbColor,
        subtleFaceVariation: Boolean = true
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz

        val topCol = if (subtleFaceVariation) color.scaled(1.04f) else color
        val sideCol = color
        val botCol = if (subtleFaceVariation) color.scaled(0.88f) else color

        // +Z front
        addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, sideCol)
        // -Z back
        addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, sideCol)
        // +X right
        addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, sideCol)
        // -X left
        addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, sideCol)
        // +Y top
        addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, topCol)
        // -Y bottom
        addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, botCol)
    }

    /**
     * Adds a vertical frustum / cone / cylinder along Y from baseY to baseY + height.
     */
    fun addFrustum(
        cx: Float, baseY: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float,
        height: Float, sides: Int,
        color: RgbColor,
        capBottom: Boolean = false,
        capTop: Boolean = true
    ) {
        val topY = baseY + height
        val step = (2.0 * PI / sides).toFloat()

        for (i in 0 until sides) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)

            // Slightly alternate facet tone for crisp low-poly look
            val shade = if (i % 2 == 0) 1.0f else 0.94f
            val facetColor = color.scaled(shade)

            val bx0 = cx + c0 * radiusBottom; val bz0 = cz + s0 * radiusBottom
            val bx1 = cx + c1 * radiusBottom; val bz1 = cz + s1 * radiusBottom

            if (radiusTop <= 0.001f) {
                // Cone tip
                addTriangle(bx0, baseY, bz0, cx, topY, cz, bx1, baseY, bz1, facetColor)
            } else {
                val tx0 = cx + c0 * radiusTop; val tz0 = cz + s0 * radiusTop
                val tx1 = cx + c1 * radiusTop; val tz1 = cz + s1 * radiusTop
                addQuad(bx0, baseY, bz0, tx0, topY, tz0, tx1, topY, tz1, bx1, baseY, bz1, facetColor)
                if (capTop) {
                    addTriangle(cx, topY, cz, tx1, topY, tz1, tx0, topY, tz0, color.scaled(1.05f))
                }
            }

            if (capBottom) {
                addTriangle(cx, baseY, cz, bx0, baseY, bz0, bx1, baseY, bz1, color.scaled(0.86f))
            }
        }
    }

    /**
     * Adds a horizontal cylinder aligned along the Z axis (useful for spinning coins and logs).
     */
    fun addCylinderZ(
        cx: Float, cy: Float, cz: Float,
        radius: Float, thickness: Float, sides: Int,
        rimColor: RgbColor, faceColor: RgbColor
    ) {
        val zFront = cz + thickness * 0.5f
        val zBack = cz - thickness * 0.5f
        val step = (2.0 * PI / sides).toFloat()

        for (i in 0 until sides) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val x0 = cx + cos(a0) * radius; val y0 = cy + sin(a0) * radius
            val x1 = cx + cos(a1) * radius; val y1 = cy + sin(a1) * radius

            // Rim quad
            addQuad(x0, y0, zFront, x1, y1, zFront, x1, y1, zBack, x0, y0, zBack, rimColor)
            // Front cap (+Z)
            addTriangle(cx, cy, zFront, x0, y0, zFront, x1, y1, zFront, faceColor)
            // Back cap (-Z)
            addTriangle(cx, cy, zBack, x1, y1, zBack, x0, y0, zBack, faceColor.scaled(0.95f))
        }
    }

    /**
     * Adds a faceted low-poly rock / foliage icosahedron-style boulder with deterministic jitter.
     */
    fun addFacetedBoulder(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        color: RgbColor,
        seed: Int = 17
    ) {
        // Build a 2-ring + poles low-poly sphere (8 segments x 3 latitudes) with deterministic crag offsets
        val segs = 8
        val rings = 3
        val verts = Array(rings + 2) { Array(segs) { FloatArray(3) } }

        fun jitter(idx: Int): Float {
            val h = ((idx * 1103515245 + seed * 12345) ushr 16) and 0x7FFF
            return 0.84f + (h / 32767f) * 0.30f
        }

        // Top & bottom poles
        val topY = cy + ry * jitter(1)
        val botY = cy - ry * 0.72f

        for (r in 1..rings) {
            val phi = (PI * r / (rings + 1)).toFloat()
            val yNorm = cos(phi)
            val ringRadius = sin(phi)
            for (s in 0 until segs) {
                val theta = (2.0 * PI * s / segs).toFloat()
                val j = jitter(r * 31 + s * 7)
                verts[r][s][0] = cx + cos(theta) * ringRadius * rx * j
                verts[r][s][1] = cy + yNorm * ry * (0.90f + (j - 0.84f) * 0.45f)
                verts[r][s][2] = cz + sin(theta) * ringRadius * rz * j
            }
        }

        // Top cap
        for (s in 0 until segs) {
            val next = (s + 1) % segs
            val col = color.scaled(if (s % 2 == 0) 1.06f else 0.98f)
            val p0 = verts[1][s]
            val p1 = verts[1][next]
            addTriangle(cx, topY, cz, p1[0], p1[1], p1[2], p0[0], p0[1], p0[2], col)
        }

        // Middle bands
        for (r in 1 until rings) {
            for (s in 0 until segs) {
                val next = (s + 1) % segs
                val col = color.scaled(if ((r + s) % 2 == 0) 0.99f else 0.91f)
                val a = verts[r][s]
                val b = verts[r][next]
                val c = verts[r + 1][next]
                val d = verts[r + 1][s]
                addQuad(
                    a[0], a[1], a[2],
                    b[0], b[1], b[2],
                    c[0], c[1], c[2],
                    d[0], d[1], d[2],
                    col
                )
            }
        }

        // Bottom cap
        for (s in 0 until segs) {
            val next = (s + 1) % segs
            val col = color.scaled(0.84f)
            val p0 = verts[rings][s]
            val p1 = verts[rings][next]
            addTriangle(cx, botY, cz, p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], col)
        }
    }

    /**
     * Uploads built vertices into an OpenGL ES 3.0 VAO + VBO.
     */
    fun upload(): GlMesh {
        val vertexCount = floatCount / 9
        val vaoIds = IntArray(1)
        val vboIds = IntArray(1)
        GLES30.glGenVertexArrays(1, vaoIds, 0)
        GLES30.glGenBuffers(1, vboIds, 0)

        val buffer = ByteBuffer.allocateDirect(floatCount * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(data, 0, floatCount)
        buffer.position(0)

        GLES30.glBindVertexArray(vaoIds[0])
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboIds[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, floatCount * 4, buffer, GLES30.GL_STATIC_DRAW)

        val stride = 9 * 4
        // Location 0: Position (vec3)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        // Location 1: Normal (vec3)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        // Location 2: Color (vec3)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, stride, 6 * 4)

        GLES30.glBindVertexArray(0)
        return GlMesh(vaoIds[0], vboIds[0], vertexCount)
    }
}
