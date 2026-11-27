package com.example.voxel.engine

class Chunk(
    val cx: Int,
    val cz: Int
) {
    companion object {
        const val SIZE = 16
        const val HEIGHT = 96
        const val SEA_LEVEL = 30
        const val VOLUME = SIZE * HEIGHT * SIZE

        fun key(cx: Int, cz: Int): Long =
            (cx.toLong() shl 32) or (cz.toLong() and 0xFFFFFFFFL)
    }

    val blocks = ByteArray(VOLUME)

    @Volatile
    var maxSolidY: Int = 1

    @Volatile
    var isGenerated: Boolean = false

    @Volatile
    var isDirty: Boolean = true

    @Volatile
    var isModified: Boolean = false

    inline fun index(lx: Int, y: Int, lz: Int): Int =
        lx + (lz shl 4) + (y shl 8)

    fun getBlock(lx: Int, y: Int, lz: Int): Int {
        if (lx !in 0 until SIZE || lz !in 0 until SIZE || y !in 0 until HEIGHT) {
            return ItemIds.AIR
        }
        return blocks[index(lx, y, lz)].toInt() and 0xFF
    }

    fun setBlock(lx: Int, y: Int, lz: Int, id: Int, markModified: Boolean = false) {
        if (lx !in 0 until SIZE || lz !in 0 until SIZE || y !in 0 until HEIGHT) return
        blocks[index(lx, y, lz)] = id.toByte()
        if (id != ItemIds.AIR && y > maxSolidY) {
            maxSolidY = y
        }
        if (markModified) {
            isModified = true
        }
        isDirty = true
    }

    fun recomputeMaxSolidY() {
        var top = 1
        for (y in (HEIGHT - 1) downTo 1) {
            val base = y shl 8
            var found = false
            for (i in 0 until 256) {
                if (blocks[base + i].toInt() != 0) {
                    found = true
                    break
                }
            }
            if (found) {
                top = y
                break
            }
        }
        maxSolidY = top
    }
}
