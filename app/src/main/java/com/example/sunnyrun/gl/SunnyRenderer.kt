package com.example.sunnyrun.gl

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.sunnyrun.game.ChunkType
import com.example.sunnyrun.game.GameEngine
import com.example.sunnyrun.game.ObstacleType
import com.example.sunnyrun.game.PowerUpType
import com.example.sunnyrun.game.PropKind
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.sin

/**
 * OpenGL ES 3.0 Renderer for Sunny Run.
 * Renders the gradient sunlit sky with sun disc, flat-shaded low-poly countryside chunks,
 * scenic props, obstacles, spinning coins, power-ups, articulated runner, particles, and blob shadows.
 */
class SunnyRenderer(
    val engine: GameEngine
) : GLSurfaceView.Renderer {

    private var skyShader: SkyShader? = null
    private var worldShader: WorldShader? = null
    private var shadowShader: ShadowShader? = null
    private var meshes: ProceduralMeshLibrary? = null
    private val characterRig = CharacterRigRenderer()

    private val projectionMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var aspectRatio: Float = 0.56f
    private var lastFrameNanos: Long = 0L

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.83f, 0.93f, 0.99f, 1.0f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        skyShader = SkyShader()
        worldShader = WorldShader()
        shadowShader = ShadowShader()
        meshes = ProceduralMeshLibrary()
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        aspectRatio = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projectionMatrix, 0, 56f, aspectRatio, 0.4f, 160f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (lastFrameNanos == 0L) 0.016f else (now - lastFrameNanos) / 1_000_000_000f
        lastFrameNanos = now

        engine.update(dt)

        val sky = skyShader ?: return
        val world = worldShader ?: return
        val shadow = shadowShader ?: return
        val lib = meshes ?: return

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // 1) Sky Gradient + Sun Disc pass
        drawSkyPass(sky, lib)

        // Update camera matrices with subtle trauma shake on collision
        val eyeX = engine.camX + engine.shakeOffsetX
        val eyeY = engine.camY + engine.shakeOffsetY
        val eyeZ = engine.camZ
        val lookX = engine.runnerX * 0.32f + engine.shakeOffsetX * 0.4f
        val lookY = 1.65f + engine.runnerY * 0.16f + engine.shakeOffsetY * 0.3f
        val lookZ = -11.5f

        Matrix.setLookAtM(
            viewMatrix, 0,
            eyeX, eyeY, eyeZ,
            lookX, lookY, lookZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projectionMatrix, 0, viewMatrix, 0)

        // 2) 3D Low-Poly World pass
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDisable(GLES30.GL_BLEND)

        GLES30.glUseProgram(world.programId)
        GLES30.glUniform3f(world.uSunDir, 0.42f, 0.84f, 0.34f)
        GLES30.glUniform3f(world.uCameraPos, eyeX, eyeY, eyeZ)
        GLES30.glUniform3f(world.uFogColor, 0.83f, 0.93f, 0.99f)
        GLES30.glUniform1f(world.uFogStart, 52f)
        GLES30.glUniform1f(world.uFogEnd, 124f)

        drawClouds(world, lib)
        drawTrackSegmentsAndProps(world, lib)
        drawObstacles(world, lib)
        drawCoinsAndPowerUps(world, lib)
        characterRig.draw(engine, vpMatrix, world, lib.unitBox)
        drawParticles(world, lib)

        // 3) Soft Grounded Blob Shadows pass
        drawShadowsPass(shadow, lib)

        GLES30.glBindVertexArray(0)
    }

    private fun drawSkyPass(sky: SkyShader, lib: ProceduralMeshLibrary) {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        GLES30.glUseProgram(sky.programId)
        GLES30.glUniform1f(sky.uAspectRatio, aspectRatio)
        GLES30.glUniform2f(sky.uSunScreenPos, 0.74f, 0.83f)
        lib.unitQuad2D.draw()

        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
    }

    private fun drawClouds(world: WorldShader, lib: ProceduralMeshLibrary) {
        for (c in engine.clouds) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, c.x, c.y, c.z)
            Matrix.scaleM(modelMatrix, 0, c.scale, c.scale * 0.85f, c.scale)
            drawMesh(world, lib.cloud, WHITE_TINT)
        }
    }

    private fun drawTrackSegmentsAndProps(world: WorldShader, lib: ProceduralMeshLibrary) {
        val playerDist = engine.runDistance
        for (seg in engine.segments) {
            val segZ = -(seg.centerDist - playerDist)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, 0f, segZ)
            val mesh = if (seg.type == ChunkType.RIVER_BRIDGE) lib.riverBridgeChunk else lib.meadowChunk
            drawMesh(world, mesh, WHITE_TINT)

            for (prop in seg.props) {
                val propMesh = when (prop.kind) {
                    PropKind.PINE_TREE -> lib.pineTree
                    PropKind.OAK_TREE -> lib.oakTree
                    PropKind.HILL -> lib.hillMound
                    PropKind.ROCK -> lib.scenicRock
                    PropKind.BUSH -> lib.bushCluster
                }
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, prop.x, prop.y, segZ + prop.localZ)
                Matrix.rotateM(modelMatrix, 0, prop.yawDeg, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, prop.scale, prop.scale, prop.scale)
                drawMesh(world, propMesh, prop.tint)
            }
        }
    }

    private fun drawObstacles(world: WorldShader, lib: ProceduralMeshLibrary) {
        val playerDist = engine.runDistance
        for (obs in engine.obstacles) {
            if (!obs.active) continue
            val wz = -(obs.trackDist - playerDist)
            if (wz > 12f || wz < -125f) continue

            val wx = obs.lane * GameEngine.LANE_WIDTH
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, wx, 0f, wz)
            val mesh = when (obs.type) {
                ObstacleType.LOW_FENCE -> lib.obstacleFence
                ObstacleType.TALL_BOULDER -> lib.obstacleBoulder
                ObstacleType.HAY_STACK -> lib.obstacleHayStack
                ObstacleType.OVERHEAD_GATE -> lib.obstacleOverheadGate
            }
            drawMesh(world, mesh, WHITE_TINT)
        }
    }

    private fun drawCoinsAndPowerUps(world: WorldShader, lib: ProceduralMeshLibrary) {
        val playerDist = engine.runDistance
        val spinDeg = (engine.worldTime * 195f) % 360f

        for (coin in engine.coins) {
            if (coin.collected) continue
            val wz = -(coin.trackDist - playerDist)
            if (wz > 10f || wz < -118f) continue

            val bob = sin(engine.worldTime * 4.5f + coin.trackDist * 0.4f) * 0.12f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, coin.x, coin.y + bob, wz)
            Matrix.rotateM(modelMatrix, 0, spinDeg + coin.trackDist * 14f, 0f, 1f, 0f)
            drawMesh(world, lib.coin, WHITE_TINT)
        }

        val puSpin = (engine.worldTime * 135f) % 360f
        for (pu in engine.powerUps) {
            if (pu.collected) continue
            val wz = -(pu.trackDist - playerDist)
            if (wz > 10f || wz < -118f) continue

            val bob = sin(engine.worldTime * 3.8f + pu.trackDist) * 0.18f
            val wx = pu.lane * GameEngine.LANE_WIDTH
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, wx, 1.25f + bob, wz)
            Matrix.rotateM(modelMatrix, 0, puSpin, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, 1.15f, 1.15f, 1.15f)
            val mesh = when (pu.type) {
                PowerUpType.MAGNET -> lib.powerUpMagnet
                PowerUpType.SHIELD -> lib.powerUpShield
                PowerUpType.MULTIPLIER_2X -> lib.powerUpMultiplier
            }
            drawMesh(world, mesh, WHITE_TINT)
        }
    }

    private fun drawParticles(world: WorldShader, lib: ProceduralMeshLibrary) {
        for (p in engine.particles) {
            val remaining = (1f - p.life / p.maxLife).coerceIn(0f, 1f)
            val s = p.size * remaining
            if (s <= 0.01f) continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
            Matrix.rotateM(modelMatrix, 0, p.life * 260f, 1f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, s, s, s)
            drawMesh(world, lib.unitBox, p.color)
        }
    }

    private fun drawShadowsPass(shadow: ShadowShader, lib: ProceduralMeshLibrary) {
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        GLES30.glUseProgram(shadow.programId)

        // Runner blob shadow shrinks and softens naturally as runner jumps higher
        val heightFactor = (1f - engine.runnerY * 0.24f).coerceIn(0.32f, 1.0f)
        val runnerScaleX = (if (engine.isSliding) 0.72f else 0.62f) * heightFactor
        val runnerScaleZ = (if (engine.isSliding) 1.05f else 0.68f) * heightFactor
        drawBlobShadow(shadow, lib, engine.runnerX, 0f, runnerScaleX, runnerScaleZ, 0.36f * heightFactor)

        val playerDist = engine.runDistance

        // Obstacle blob shadows
        for (obs in engine.obstacles) {
            if (!obs.active) continue
            val wz = -(obs.trackDist - playerDist)
            if (wz > 8f || wz < -75f) continue
            val wx = obs.lane * GameEngine.LANE_WIDTH
            when (obs.type) {
                ObstacleType.LOW_FENCE -> drawBlobShadow(shadow, lib, wx, wz, 1.25f, 0.45f, 0.26f)
                ObstacleType.OVERHEAD_GATE -> drawBlobShadow(shadow, lib, wx, wz, 1.35f, 0.55f, 0.22f)
                ObstacleType.TALL_BOULDER -> drawBlobShadow(shadow, lib, wx, wz, 1.30f, 1.22f, 0.34f)
                ObstacleType.HAY_STACK -> drawBlobShadow(shadow, lib, wx, wz, 1.28f, 1.05f, 0.32f)
            }
        }

        // Coin & power-up subtle shadows
        for (coin in engine.coins) {
            if (coin.collected) continue
            val wz = -(coin.trackDist - playerDist)
            if (wz > 6f || wz < -55f) continue
            val s = (0.44f - coin.y * 0.08f).coerceIn(0.20f, 0.42f)
            drawBlobShadow(shadow, lib, coin.x, wz, s, s, 0.20f)
        }

        for (pu in engine.powerUps) {
            if (pu.collected) continue
            val wz = -(pu.trackDist - playerDist)
            if (wz > 6f || wz < -60f) continue
            drawBlobShadow(shadow, lib, pu.lane * GameEngine.LANE_WIDTH, wz, 0.58f, 0.58f, 0.24f)
        }

        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
    }

    private fun drawBlobShadow(
        shadow: ShadowShader,
        lib: ProceduralMeshLibrary,
        x: Float,
        z: Float,
        scaleX: Float,
        scaleZ: Float,
        alpha: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, 0.025f, z)
        Matrix.scaleM(modelMatrix, 0, scaleX, 1f, scaleZ)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(shadow.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES30.glUniform1f(shadow.uAlpha, alpha)
        lib.unitQuad2D.draw()
    }

    private fun drawMesh(world: WorldShader, mesh: GlMesh, tint: RgbColor) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(world.uModelMatrix, 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(world.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES30.glUniform3f(world.uColorTint, tint.r, tint.g, tint.b)
        mesh.draw()
    }

    fun release() {
        skyShader?.release()
        worldShader?.release()
        shadowShader?.release()
        meshes?.release()
        skyShader = null
        worldShader = null
        shadowShader = null
        meshes = null
    }

    companion object {
        private val WHITE_TINT = RgbColor(1f, 1f, 1f)
    }
}
