package com.example.voxel.engine

import android.opengl.GLES30

object GlShaders {
    const val VOXEL_VERTEX = """#version 300 es
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec2 aUv;
        layout(location = 2) in float aLight;

        uniform mat4 uMVP;
        uniform vec3 uCamPos;

        out vec2 vUv;
        out float vLight;
        out float vDist;

        void main() {
            gl_Position = uMVP * vec4(aPos, 1.0);
            vUv = aUv;
            vLight = aLight;
            vec3 d = aPos - uCamPos;
            vDist = length(d);
        }
    """

    const val VOXEL_FRAGMENT = """#version 300 es
        precision mediump float;

        in vec2 vUv;
        in float vLight;
        in float vDist;

        uniform sampler2D uAtlas;
        uniform vec3 uFogColor;
        uniform float uFogStart;
        uniform float uFogEnd;

        out vec4 fragColor;

        void main() {
            vec4 tex = texture(uAtlas, vUv);
            if (tex.a < 0.08) {
                discard;
            }
            vec3 lit = tex.rgb * vLight;
            float fogFactor = clamp((vDist - uFogStart) / max(1.0, uFogEnd - uFogStart), 0.0, 1.0);
            vec3 finalColor = mix(lit, uFogColor, fogFactor);
            fragColor = vec4(finalColor, tex.a);
        }
    """

    const val LINE_VERTEX = """#version 300 es
        layout(location = 0) in vec3 aPos;
        uniform mat4 uMVP;
        void main() {
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    const val LINE_FRAGMENT = """#version 300 es
        precision mediump float;
        uniform vec4 uColor;
        out vec4 fragColor;
        void main() {
            fragColor = uColor;
        }
    """

    fun linkProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        return shader
    }
}
