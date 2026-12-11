package com.example.sunnyrun.gl

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.sunnyrun.game.GameEngine
import com.example.sunnyrun.game.GamePhase
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders the articulated box-built low-poly runner character with procedural
 * run, jump, slide, banking tilt, stumble crash, and orbiting power-up visuals.
 */
class CharacterRigRenderer {
    private val rootMatrix = FloatArray(16)
    private val partMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    // Cheerful sunlit outdoor runner color palette
    private val shirtCol = RgbColor.fromHex(0xE85A34)
    private val stripeCol = RgbColor.fromHex(0xFFF6E6)
    private val shortsCol = RgbColor.fromHex(0x3B6EA5)
    private val skinCol = RgbColor.fromHex(0xF6C6A0)
    private val hairCol = RgbColor.fromHex(0x523622)
    private val capCol = RgbColor.fromHex(0xD6402B)
    private val packCol = RgbColor.fromHex(0xEAA42E)
    private val shoeCol = RgbColor.fromHex(0xF5EFE4)
    private val shieldCol = RgbColor.fromHex(0x4FC3F7)
    private val magnetSparkCol = RgbColor.fromHex(0xFFD53D)

    fun draw(
        engine: GameEngine,
        vpMatrix: FloatArray,
        shader: WorldShader,
        unitBox: GlMesh
    ) {
        // Blink gently during brief post-shield invulnerability window
        if (engine.invulnTimer > 0f && ((engine.worldTime * 18f).toInt() % 2 == 0)) {
            return
        }

        val stride = engine.stridePhase
        val isSliding = engine.isSliding
        val isAirborne = !engine.isGrounded
        val isCrashing = engine.phase == GamePhase.CRASHING || engine.phase == GamePhase.GAME_OVER

        // Compute procedural animation angles
        val strideSin = sin(stride)
        val strideCos = cos(stride)
        val runBob = if (!isAirborne && !isSliding && !isCrashing) abs(strideSin) * 0.11f else 0f

        var bodyPitchDeg = 10f // energetic slight forward lean while running
        var bodyYOffset = runBob
        var leftLegDeg = strideSin * 46f
        var rightLegDeg = -strideSin * 46f
        var leftArmDeg = -strideSin * 42f
        var rightArmDeg = strideSin * 42f

        if (isAirborne && !isCrashing) {
            bodyPitchDeg = if (engine.verticalVelocity > 0f) -6f else 14f
            leftLegDeg = 32f
            rightLegDeg = -28f
            leftArmDeg = -55f
            rightArmDeg = -45f
        } else if (isSliding && !isCrashing) {
            bodyPitchDeg = -64f
            bodyYOffset = -0.58f
            leftLegDeg = 76f
            rightLegDeg = 30f
            leftArmDeg = -35f
            rightArmDeg = 42f
        } else if (isCrashing) {
            val t = min(1f, engine.crashTimer / GameEngine.CRASH_DURATION)
            bodyPitchDeg = -84f * t
            bodyYOffset = -0.62f * t
            leftLegDeg = 28f * t
            rightLegDeg = -18f * t
            leftArmDeg = -65f * t
            rightArmDeg = 70f * t
        }

        // Base character root transform
        Matrix.setIdentityM(rootMatrix, 0)
        Matrix.translateM(rootMatrix, 0, engine.runnerX, engine.runnerY + bodyYOffset, 0f)
        Matrix.rotateM(rootMatrix, 0, engine.leanAngleDeg, 0f, 0f, 1f)
        Matrix.rotateM(rootMatrix, 0, bodyPitchDeg, 1f, 0f, 0f)

        // Slight playful hip sway during run
        val hipYaw = if (!isAirborne && !isSliding && !isCrashing) strideCos * 6f else 0f
        Matrix.rotateM(rootMatrix, 0, hipYaw, 0f, 1f, 0f)

        // Torso (y: 0.78..1.38)
        drawBoxPart(vpMatrix, shader, unitBox, 0f, 1.08f, 0f, 0.56f, 0.62f, 0.34f, shirtCol)
        // Bright chest stripe
        drawBoxPart(vpMatrix, shader, unitBox, 0f, 1.12f, 0f, 0.58f, 0.14f, 0.36f, stripeCol)
        // Explorer backpack on back (+Z faces camera!)
        drawBoxPart(vpMatrix, shader, unitBox, 0f, 1.10f, 0.24f, 0.42f, 0.46f, 0.18f, packCol)

        // Shorts pelvis block
        drawBoxPart(vpMatrix, shader, unitBox, 0f, 0.72f, 0f, 0.54f, 0.24f, 0.34f, shortsCol)

        // Head + hair + baseball cap
        drawBoxPart(vpMatrix, shader, unitBox, 0f, 1.60f, 0f, 0.42f, 0.42f, 0.42f, skinCol)
        drawBoxPart(vpMatrix, shader, unitBox, 0f, 1.62f, 0.16f, 0.44f, 0.26f, 0.14f, hairCol)
        // Cap crown & forward brim (-Z is running direction)
        drawBoxPart(vpMatrix, shader, unitBox, 0f, 1.81f, 0.01f, 0.46f, 0.16f, 0.46f, capCol)
        drawBoxPart(vpMatrix, shader, unitBox, 0f, 1.75f, -0.25f, 0.42f, 0.06f, 0.22f, capCol)

        // Articulated Left & Right Legs (pivoted at hip y = 0.68)
        drawLimb(
            vpMatrix, shader, unitBox,
            pivotX = -0.15f, pivotY = 0.68f, pivotZ = 0f,
            angleXDeg = leftLegDeg,
            upperLen = 0.34f, lowerLen = 0.34f,
            upperWidth = 0.21f, lowerWidth = 0.18f,
            upperCol = shortsCol, lowerCol = skinCol, endCol = shoeCol,
            hasShoe = true
        )
        drawLimb(
            vpMatrix, shader, unitBox,
            pivotX = 0.15f, pivotY = 0.68f, pivotZ = 0f,
            angleXDeg = rightLegDeg,
            upperLen = 0.34f, lowerLen = 0.34f,
            upperWidth = 0.21f, lowerWidth = 0.18f,
            upperCol = shortsCol, lowerCol = skinCol, endCol = shoeCol,
            hasShoe = true
        )

        // Articulated Left & Right Arms (pivoted at shoulder y = 1.32)
        drawLimb(
            vpMatrix, shader, unitBox,
            pivotX = -0.37f, pivotY = 1.32f, pivotZ = 0f,
            angleXDeg = leftArmDeg,
            upperLen = 0.26f, lowerLen = 0.28f,
            upperWidth = 0.16f, lowerWidth = 0.14f,
            upperCol = shirtCol, lowerCol = skinCol, endCol = skinCol,
            hasShoe = false
        )
        drawLimb(
            vpMatrix, shader, unitBox,
            pivotX = 0.37f, pivotY = 1.32f, pivotZ = 0f,
            angleXDeg = rightArmDeg,
            upperLen = 0.26f, lowerLen = 0.28f,
            upperWidth = 0.16f, lowerWidth = 0.14f,
            upperCol = shirtCol, lowerCol = skinCol, endCol = skinCol,
            hasShoe = false
        )

        // Orbiting low-poly sky-blue shield plates when Shield is active
        if (engine.hasShield) {
            for (i in 0 until 3) {
                val angle = engine.worldTime * 3.2f + i * (2.0 * PI / 3.0).toFloat()
                val ox = engine.runnerX + cos(angle) * 0.92f
                val oz = sin(angle) * 0.92f
                val oy = engine.runnerY + 1.05f + sin(engine.worldTime * 4f + i) * 0.10f
                Matrix.setIdentityM(partMatrix, 0)
                Matrix.translateM(partMatrix, 0, ox, oy, oz)
                Matrix.rotateM(partMatrix, 0, -Math.toDegrees(angle.toDouble()).toFloat(), 0f, 1f, 0f)
                Matrix.scaleM(partMatrix, 0, 0.10f, 0.38f, 0.32f)
                drawWithMatrix(vpMatrix, shader, unitBox, partMatrix, shieldCol)
            }
        }

        // Subtle orbiting golden beads when Coin Magnet is active
        if (engine.magnetTimer > 0f) {
            for (i in 0 until 2) {
                val angle = -engine.worldTime * 4.5f + i * PI.toFloat()
                val ox = engine.runnerX + cos(angle) * 0.78f
                val oz = sin(angle) * 0.78f
                val oy = engine.runnerY + 1.45f
                Matrix.setIdentityM(partMatrix, 0)
                Matrix.translateM(partMatrix, 0, ox, oy, oz)
                Matrix.scaleM(partMatrix, 0, 0.16f, 0.16f, 0.16f)
                drawWithMatrix(vpMatrix, shader, unitBox, partMatrix, magnetSparkCol)
            }
        }
    }

    private fun drawLimb(
        vpMatrix: FloatArray,
        shader: WorldShader,
        unitBox: GlMesh,
        pivotX: Float, pivotY: Float, pivotZ: Float,
        angleXDeg: Float,
        upperLen: Float, lowerLen: Float,
        upperWidth: Float, lowerWidth: Float,
        upperCol: RgbColor, lowerCol: RgbColor, endCol: RgbColor,
        hasShoe: Boolean
    ) {
        // Upper segment
        System.arraycopy(rootMatrix, 0, partMatrix, 0, 16)
        Matrix.translateM(partMatrix, 0, pivotX, pivotY, pivotZ)
        Matrix.rotateM(partMatrix, 0, angleXDeg, 1f, 0f, 0f)
        Matrix.translateM(partMatrix, 0, 0f, -upperLen * 0.5f, 0f)
        Matrix.scaleM(partMatrix, 0, upperWidth, upperLen, upperWidth)
        drawWithMatrix(vpMatrix, shader, unitBox, partMatrix, upperCol)

        // Lower segment
        System.arraycopy(rootMatrix, 0, partMatrix, 0, 16)
        Matrix.translateM(partMatrix, 0, pivotX, pivotY, pivotZ)
        Matrix.rotateM(partMatrix, 0, angleXDeg, 1f, 0f, 0f)
        Matrix.translateM(partMatrix, 0, 0f, -(upperLen + lowerLen * 0.5f), 0f)
        Matrix.scaleM(partMatrix, 0, lowerWidth, lowerLen, lowerWidth)
        drawWithMatrix(vpMatrix, shader, unitBox, partMatrix, lowerCol)

        if (hasShoe) {
            System.arraycopy(rootMatrix, 0, partMatrix, 0, 16)
            Matrix.translateM(partMatrix, 0, pivotX, pivotY, pivotZ)
            Matrix.rotateM(partMatrix, 0, angleXDeg, 1f, 0f, 0f)
            Matrix.translateM(partMatrix, 0, 0f, -(upperLen + lowerLen), -0.06f)
            Matrix.scaleM(partMatrix, 0, 0.20f, 0.14f, 0.34f)
            drawWithMatrix(vpMatrix, shader, unitBox, partMatrix, endCol)
        }
    }

    private fun drawBoxPart(
        vpMatrix: FloatArray,
        shader: WorldShader,
        unitBox: GlMesh,
        lx: Float, ly: Float, lz: Float,
        sx: Float, sy: Float, sz: Float,
        color: RgbColor
    ) {
        System.arraycopy(rootMatrix, 0, partMatrix, 0, 16)
        Matrix.translateM(partMatrix, 0, lx, ly, lz)
        Matrix.scaleM(partMatrix, 0, sx, sy, sz)
        drawWithMatrix(vpMatrix, shader, unitBox, partMatrix, color)
    }

    private fun drawWithMatrix(
        vpMatrix: FloatArray,
        shader: WorldShader,
        mesh: GlMesh,
        model: FloatArray,
        tint: RgbColor
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES30.glUniformMatrix4fv(shader.uModelMatrix, 1, false, model, 0)
        GLES30.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES30.glUniform3f(shader.uColorTint, tint.r, tint.g, tint.b)
        mesh.draw()
    }
}
