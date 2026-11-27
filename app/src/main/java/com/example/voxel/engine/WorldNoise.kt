package com.example.voxel.engine

import kotlin.math.floor

class WorldNoise(val seed: Long) {
    private val s0 = (seed and 0xFFFFFFFFL).toInt()
    private val s1 = ((seed ushr 32) and 0xFFFFFFFFL).toInt()

    private fun hash2(x: Int, z: Int): Float {
        var h = x * 374761393 + z * 668265263 + s0 * 1442695041 + s1 * 1664525
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0x7FFFFFFF) / 2147483647.0f
    }

    private fun hash3(x: Int, y: Int, z: Int): Float {
        var h = x * 374761393 + y * 2246822519.toInt() + z * 668265263 + s0
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0x7FFFFFFF) / 2147483647.0f
    }

    private fun fade(t: Float): Float = t * t * t * (t * (t * 6f - 15f) + 10f)

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun noise2D(x: Float, z: Float): Float {
        val xi = floor(x).toInt()
        val zi = floor(z).toInt()
        val xf = fade(x - xi)
        val zf = fade(z - zi)

        val v00 = hash2(xi, zi)
        val v10 = hash2(xi + 1, zi)
        val v01 = hash2(xi, zi + 1)
        val v11 = hash2(xi + 1, zi + 1)

        val x1 = lerp(v00, v10, xf)
        val x2 = lerp(v01, v11, xf)
        return lerp(x1, x2, zf)
    }

    fun fbm2D(x: Float, z: Float, octaves: Int = 4, lacunarity: Float = 2.0f, gain: Float = 0.5f): Float {
        var sum = 0f
        var amp = 1f
        var freq = 1f
        var norm = 0f
        for (i in 0 until octaves) {
            sum += noise2D(x * freq, z * freq) * amp
            norm += amp
            amp *= gain
            freq *= lacunarity
        }
        return sum / norm
    }

    fun noise3D(x: Float, y: Float, z: Float): Float {
        val xi = floor(x).toInt()
        val yi = floor(y).toInt()
        val zi = floor(z).toInt()
        val xf = fade(x - xi)
        val yf = fade(y - yi)
        val zf = fade(z - zi)

        val c000 = hash3(xi, yi, zi)
        val c100 = hash3(xi + 1, yi, zi)
        val c010 = hash3(xi, yi + 1, zi)
        val c110 = hash3(xi + 1, yi + 1, zi)
        val c001 = hash3(xi, yi, zi + 1)
        val c101 = hash3(xi + 1, yi, zi + 1)
        val c011 = hash3(xi, yi + 1, zi + 1)
        val c111 = hash3(xi + 1, yi + 1, zi + 1)

        val x00 = lerp(c000, c100, xf)
        val x10 = lerp(c010, c110, xf)
        val x01 = lerp(c001, c101, xf)
        val x11 = lerp(c011, c111, xf)

        val y0 = lerp(x00, x10, yf)
        val y1 = lerp(x01, x11, yf)
        return lerp(y0, y1, zf)
    }

    fun intHash2(x: Int, z: Int, salt: Int): Int {
        var h = x * 73856093 xor z * 19349663 xor (s0 + salt)
        h = (h xor (h ushr 16)) * 0x45d9f3b
        return h xor (h ushr 16)
    }

    fun intHash3(x: Int, y: Int, z: Int, salt: Int): Int {
        var h = x * 73856093 xor y * 83492791 xor z * 19349663 xor (s0 + salt)
        h = (h xor (h ushr 16)) * 0x45d9f3b
        return h xor (h ushr 16)
    }
}
