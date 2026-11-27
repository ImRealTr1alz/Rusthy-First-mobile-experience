package com.example.voxel.engine

import kotlin.math.abs
import kotlin.math.floor

data class RaycastHit(
    val blockX: Int,
    val blockY: Int,
    val blockZ: Int,
    val placeX: Int,
    val placeY: Int,
    val placeZ: Int,
    val blockId: Int,
    val distance: Float
)

object Raycaster {
    fun cast(
        ox: Float,
        oy: Float,
        oz: Float,
        dx: Float,
        dy: Float,
        dz: Float,
        maxDist: Float,
        getBlock: (Int, Int, Int) -> Int
    ): RaycastHit? {
        var x = floor(ox).toInt()
        var y = floor(oy).toInt()
        var z = floor(oz).toInt()

        val stepX = if (dx >= 0f) 1 else -1
        val stepY = if (dy >= 0f) 1 else -1
        val stepZ = if (dz >= 0f) 1 else -1

        val tDeltaX = if (abs(dx) < 1e-6f) 1e6f else abs(1f / dx)
        val tDeltaY = if (abs(dy) < 1e-6f) 1e6f else abs(1f / dy)
        val tDeltaZ = if (abs(dz) < 1e-6f) 1e6f else abs(1f / dz)

        var tMaxX = if (abs(dx) < 1e-6f) 1e6f else {
            val bound = if (dx > 0f) (x + 1f - ox) else (ox - x)
            bound * tDeltaX
        }
        var tMaxY = if (abs(dy) < 1e-6f) 1e6f else {
            val bound = if (dy > 0f) (y + 1f - oy) else (oy - y)
            bound * tDeltaY
        }
        var tMaxZ = if (abs(dz) < 1e-6f) 1e6f else {
            val bound = if (dz > 0f) (z + 1f - oz) else (oz - z)
            bound * tDeltaZ
        }

        var prevX = x
        var prevY = y
        var prevZ = z
        var dist = 0f

        while (dist <= maxDist) {
            val id = getBlock(x, y, z)
            if (id != ItemIds.AIR && id != ItemIds.WATER) {
                return RaycastHit(
                    blockX = x,
                    blockY = y,
                    blockZ = z,
                    placeX = prevX,
                    placeY = prevY,
                    placeZ = prevZ,
                    blockId = id,
                    distance = dist
                )
            }

            prevX = x
            prevY = y
            prevZ = z

            if (tMaxX < tMaxY && tMaxX < tMaxZ) {
                dist = tMaxX
                x += stepX
                tMaxX += tDeltaX
            } else if (tMaxY < tMaxZ) {
                dist = tMaxY
                y += stepY
                tMaxY += tDeltaY
            } else {
                dist = tMaxZ
                z += stepZ
                tMaxZ += tDeltaZ
            }
        }
        return null
    }
}
