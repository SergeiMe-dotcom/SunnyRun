package com.example.sunnyrun.gl

import android.opengl.GLES30
import android.util.Log

/**
 * Compiles and manages OpenGL ES 3.0 shader programs for Sunny Run:
 * - SkyShader: Full-screen natural daylight sky gradient with warm sun disc.
 * - WorldShader: Flat-shaded low-poly diffuse + hemisphere ambient lighting with distance fog.
 * - ShadowShader: Grounded soft elliptical blob shadows for runner, obstacles, and collectibles.
 */
object ShaderCompiler {
    private const val TAG = "SunnyShader"

    fun buildProgram(vertexSource: String, fragmentSource: String): Int {
        val vertexShader = compileShader(GLES30.GL_VERTEX_SHADER, vertexSource)
        val fragmentShader = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSource)
        val program = GLES30.glCreateProgram()
        if (program == 0) {
            throw RuntimeException("Failed to create OpenGL ES program")
        }
        GLES30.glAttachShader(program, vertexShader)
        GLES30.glAttachShader(program, fragmentShader)
        GLES30.glLinkProgram(program)

        val linkStatus = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(program)
            GLES30.glDeleteProgram(program)
            GLES30.glDeleteShader(vertexShader)
            GLES30.glDeleteShader(fragmentShader)
            Log.e(TAG, "Program link failed: $log")
            throw RuntimeException("OpenGL ES program link error: $log")
        }

        GLES30.glDeleteShader(vertexShader)
        GLES30.glDeleteShader(fragmentShader)
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        if (shader == 0) {
            throw RuntimeException("Failed to create shader of type $type")
        }
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)

        val compileStatus = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compileStatus, 0)
        if (compileStatus[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(shader)
            GLES30.glDeleteShader(shader)
            Log.e(TAG, "Shader compile failed: $log")
            throw RuntimeException("OpenGL ES shader compile error: $log")
        }
        return shader
    }
}

class SkyShader {
    val programId: Int
    val uAspectRatio: Int
    val uSunScreenPos: Int

    init {
        programId = ShaderCompiler.buildProgram(VERTEX_SRC, FRAGMENT_SRC)
        uAspectRatio = GLES30.glGetUniformLocation(programId, "uAspectRatio")
        uSunScreenPos = GLES30.glGetUniformLocation(programId, "uSunScreenPos")
    }

    fun release() {
        GLES30.glDeleteProgram(programId)
    }

    companion object {
        private const val VERTEX_SRC = """#version 300 es
            layout(location = 0) in vec2 aNdcPos;
            out vec2 vUv;
            void main() {
                vUv = aNdcPos * 0.5 + 0.5;
                gl_Position = vec4(aNdcPos, 0.9999, 1.0);
            }
        """

        private const val FRAGMENT_SRC = """#version 300 es
            precision mediump float;
            in vec2 vUv;
            uniform float uAspectRatio;
            uniform vec2 uSunScreenPos;
            out vec4 fragColor;

            void main() {
                // Bright natural daytime sky gradient from warm horizon mist to clear cerulean zenith
                float h = clamp((vUv.y - 0.36) / 0.64, 0.0, 1.0);
                vec3 horizonColor = vec3(0.83, 0.93, 0.99);
                vec3 midSkyColor  = vec3(0.42, 0.76, 0.95);
                vec3 zenithColor  = vec3(0.18, 0.56, 0.85);

                vec3 sky = mix(horizonColor, midSkyColor, smoothstep(0.0, 0.48, h));
                sky = mix(sky, zenithColor, smoothstep(0.40, 1.0, h));

                // Soft sunlit atmosphere warmth near the horizon
                float horizonGlow = exp(-abs(vUv.y - 0.42) * 9.0) * 0.16;
                sky += vec3(0.95, 0.90, 0.72) * horizonGlow;

                // Crisp natural golden sun disc with gentle daylight atmospheric halo
                vec2 delta = vUv - uSunScreenPos;
                delta.x *= uAspectRatio;
                float dist = length(delta);

                float sunHalo = exp(-dist * 7.5) * 0.32;
                float sunOuter = smoothstep(0.095, 0.068, dist);
                float sunCore = smoothstep(0.068, 0.052, dist);

                sky = mix(sky, vec3(1.0, 0.93, 0.64), sunHalo);
                sky = mix(sky, vec3(1.0, 0.89, 0.45), sunOuter * 0.85);
                sky = mix(sky, vec3(1.0, 0.97, 0.80), sunCore);

                fragColor = vec4(sky, 1.0);
            }
        """
    }
}

class WorldShader {
    val programId: Int
    val uMvpMatrix: Int
    val uModelMatrix: Int
    val uColorTint: Int
    val uSunDir: Int
    val uCameraPos: Int
    val uFogColor: Int
    val uFogStart: Int
    val uFogEnd: Int

    init {
        programId = ShaderCompiler.buildProgram(VERTEX_SRC, FRAGMENT_SRC)
        uMvpMatrix = GLES30.glGetUniformLocation(programId, "uMvpMatrix")
        uModelMatrix = GLES30.glGetUniformLocation(programId, "uModelMatrix")
        uColorTint = GLES30.glGetUniformLocation(programId, "uColorTint")
        uSunDir = GLES30.glGetUniformLocation(programId, "uSunDir")
        uCameraPos = GLES30.glGetUniformLocation(programId, "uCameraPos")
        uFogColor = GLES30.glGetUniformLocation(programId, "uFogColor")
        uFogStart = GLES30.glGetUniformLocation(programId, "uFogStart")
        uFogEnd = GLES30.glGetUniformLocation(programId, "uFogEnd")
    }

    fun release() {
        GLES30.glDeleteProgram(programId)
    }

    companion object {
        private const val VERTEX_SRC = """#version 300 es
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            layout(location = 2) in vec3 aColor;

            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;

            out vec3 vWorldPos;
            out vec3 vWorldNormal;
            out vec3 vColor;

            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPos, 1.0);
                vWorldPos = worldPos.xyz;
                vWorldNormal = mat3(uModelMatrix) * aNormal;
                vColor = aColor;
                gl_Position = uMvpMatrix * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SRC = """#version 300 es
            precision mediump float;

            in vec3 vWorldPos;
            in vec3 vWorldNormal;
            in vec3 vColor;

            uniform vec3 uColorTint;
            uniform vec3 uSunDir;
            uniform vec3 uCameraPos;
            uniform vec3 uFogColor;
            uniform float uFogStart;
            uniform float uFogEnd;

            out vec4 fragColor;

            void main() {
                vec3 normal = normalize(vWorldNormal);
                float ndotl = max(dot(normal, normalize(uSunDir)), 0.0);

                // Warm pastoral hemisphere fill so shadowed faces stay vibrant and natural
                vec3 skyBounce = vec3(0.66, 0.78, 0.90);
                vec3 groundBounce = vec3(0.48, 0.52, 0.36);
                vec3 hemi = mix(groundBounce, skyBounce, normal.y * 0.5 + 0.5);

                vec3 sunLight = vec3(1.00, 0.96, 0.84) * ndotl * 0.66;
                vec3 baseColor = vColor * uColorTint;
                vec3 litColor = baseColor * (hemi * 0.66 + sunLight);

                // Gentle horizon distance fog into sky color
                float dist = length(vWorldPos - uCameraPos);
                float fogFactor = clamp((dist - uFogStart) / max(uFogEnd - uFogStart, 0.001), 0.0, 1.0);
                fogFactor = fogFactor * fogFactor * (3.0 - 2.0 * fogFactor);

                vec3 finalColor = mix(litColor, uFogColor, fogFactor);
                fragColor = vec4(finalColor, 1.0);
            }
        """
    }
}

class ShadowShader {
    val programId: Int
    val uMvpMatrix: Int
    val uAlpha: Int

    init {
        programId = ShaderCompiler.buildProgram(VERTEX_SRC, FRAGMENT_SRC)
        uMvpMatrix = GLES30.glGetUniformLocation(programId, "uMvpMatrix")
        uAlpha = GLES30.glGetUniformLocation(programId, "uAlpha")
    }

    fun release() {
        GLES30.glDeleteProgram(programId)
    }

    companion object {
        private const val VERTEX_SRC = """#version 300 es
            layout(location = 0) in vec2 aQuadPos;
            uniform mat4 uMvpMatrix;
            out vec2 vLocal;

            void main() {
                vLocal = aQuadPos;
                gl_Position = uMvpMatrix * vec4(aQuadPos.x, 0.0, aQuadPos.y, 1.0);
            }
        """

        private const val FRAGMENT_SRC = """#version 300 es
            precision mediump float;
            in vec2 vLocal;
            uniform float uAlpha;
            out vec4 fragColor;

            void main() {
                float r = length(vLocal);
                if (r > 1.0) discard;
                float soft = smoothstep(1.0, 0.18, r);
                fragColor = vec4(0.11, 0.16, 0.10, soft * uAlpha);
            }
        """
    }
}
