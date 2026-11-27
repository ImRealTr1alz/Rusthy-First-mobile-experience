package com.example.voxel.engine

class ChunkMeshData(
    val cx: Int,
    val cz: Int,
    val opaqueVertices: FloatArray,
    val opaqueQuadCount: Int,
    val waterVertices: FloatArray,
    val waterQuadCount: Int
)

private class FloatBuilder(initialCapacity: Int = 8192) {
    var data = FloatArray(initialCapacity)
    var size = 0

    fun ensure(extra: Int) {
        val needed = size + extra
        if (needed > data.size) {
            var newCap = data.size * 2
            while (newCap < needed) newCap *= 2
            data = data.copyOf(newCap)
        }
    }

    fun addQuad(
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float, l0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float, l1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float, l2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float, l3: Float
    ) {
        ensure(24)
        val d = data
        var i = size
        d[i++] = x0; d[i++] = y0; d[i++] = z0; d[i++] = u0; d[i++] = v0; d[i++] = l0
        d[i++] = x1; d[i++] = y1; d[i++] = z1; d[i++] = u1; d[i++] = v1; d[i++] = l1
        d[i++] = x2; d[i++] = y2; d[i++] = z2; d[i++] = u2; d[i++] = v2; d[i++] = l2
        d[i++] = x3; d[i++] = y3; d[i++] = z3; d[i++] = u3; d[i++] = v3; d[i++] = l3
        size = i
    }

    fun toTrimmedArray(): FloatArray = data.copyOf(size)
}

object ChunkMesher {
    private const val TILE_UV = 1.0f / TexturePackGenerator.ATLAS_TILES_PER_ROW
    private const val UV_PAD = 0.0012f

    fun buildMesh(
        chunk: Chunk,
        north: Chunk?, // cz - 1
        south: Chunk?, // cz + 1
        west: Chunk?,  // cx - 1
        east: Chunk?   // cx + 1
    ): ChunkMeshData {
        val opaque = FloatBuilder(12288)
        val water = FloatBuilder(2048)

        val baseX = (chunk.cx * Chunk.SIZE).toFloat()
        val baseZ = (chunk.cz * Chunk.SIZE).toFloat()
        val maxY = chunk.maxSolidY.coerceAtMost(Chunk.HEIGHT - 1)

        fun blockAt(lx: Int, y: Int, lz: Int): Int {
            if (y < 0 || y >= Chunk.HEIGHT) return ItemIds.AIR
            return when {
                lx < 0 -> west?.getBlock(lx + Chunk.SIZE, y, lz) ?: ItemIds.STONE
                lx >= Chunk.SIZE -> east?.getBlock(lx - Chunk.SIZE, y, lz) ?: ItemIds.STONE
                lz < 0 -> north?.getBlock(lx, y, lz + Chunk.SIZE) ?: ItemIds.STONE
                lz >= Chunk.SIZE -> south?.getBlock(lx, y, lz - Chunk.SIZE) ?: ItemIds.STONE
                else -> chunk.getBlock(lx, y, lz)
            }
        }

        fun isOpaqueAt(lx: Int, y: Int, lz: Int): Boolean {
            val id = blockAt(lx, y, lz)
            if (id == ItemIds.AIR) return false
            return !ItemRegistry.isTransparent(id)
        }

        fun shouldRenderFace(selfId: Int, neighborId: Int): Boolean {
            if (neighborId == ItemIds.AIR) return true
            val selfWater = (selfId == ItemIds.WATER)
            val neighborTransparent = ItemRegistry.isTransparent(neighborId)
            if (selfWater) {
                return neighborId == ItemIds.AIR
            }
            return neighborTransparent
        }

        fun aoFactor(side1: Boolean, side2: Boolean, corner: Boolean): Float {
            val occ = if (side1 && side2) 3 else (if (side1) 1 else 0) + (if (side2) 1 else 0) + (if (corner) 1 else 0)
            return when (occ) {
                0 -> 1.0f
                1 -> 0.87f
                2 -> 0.74f
                else -> 0.60f
            }
        }

        for (y in 0..maxY) {
            val fy = y.toFloat()
            for (lz in 0 until Chunk.SIZE) {
                val fz = baseZ + lz
                for (lx in 0 until Chunk.SIZE) {
                    val id = chunk.getBlock(lx, y, lz)
                    if (id == ItemIds.AIR) continue

                    val def = ItemRegistry.get(id)
                    val fx = baseX + lx
                    val isWater = (id == ItemIds.WATER)
                    val target = if (isWater) water else opaque
                    val emitBoost = if (def.isEmissive) 1.18f else 1.0f

                    // TOP (+Y)
                    val nTop = blockAt(lx, y + 1, lz)
                    if (shouldRenderFace(id, nTop)) {
                        val topY = if (isWater) fy + 0.86f else fy + 1.0f
                        val tile = def.topTile
                        val u0 = (tile % 16) * TILE_UV + UV_PAD
                        val v0 = (tile / 16) * TILE_UV + UV_PAD
                        val u1 = u0 + TILE_UV - UV_PAD * 2f
                        val v1 = v0 + TILE_UV - UV_PAD * 2f
                        val baseLight = 1.0f * emitBoost
                        val l0 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx - 1, y + 1, lz),
                            isOpaqueAt(lx, y + 1, lz - 1),
                            isOpaqueAt(lx - 1, y + 1, lz - 1)
                        )
                        val l1 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx - 1, y + 1, lz),
                            isOpaqueAt(lx, y + 1, lz + 1),
                            isOpaqueAt(lx - 1, y + 1, lz + 1)
                        )
                        val l2 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx + 1, y + 1, lz),
                            isOpaqueAt(lx, y + 1, lz + 1),
                            isOpaqueAt(lx + 1, y + 1, lz + 1)
                        )
                        val l3 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx + 1, y + 1, lz),
                            isOpaqueAt(lx, y + 1, lz - 1),
                            isOpaqueAt(lx + 1, y + 1, lz - 1)
                        )
                        target.addQuad(
                            fx, topY, fz, u0, v0, l0,
                            fx, topY, fz + 1f, u0, v1, l1,
                            fx + 1f, topY, fz + 1f, u1, v1, l2,
                            fx + 1f, topY, fz, u1, v0, l3
                        )
                    }

                    // BOTTOM (-Y)
                    if (y > 0) {
                        val nBot = blockAt(lx, y - 1, lz)
                        if (shouldRenderFace(id, nBot)) {
                            val tile = def.bottomTile
                            val u0 = (tile % 16) * TILE_UV + UV_PAD
                            val v0 = (tile / 16) * TILE_UV + UV_PAD
                            val u1 = u0 + TILE_UV - UV_PAD * 2f
                            val v1 = v0 + TILE_UV - UV_PAD * 2f
                            val l = 0.58f * emitBoost
                            target.addQuad(
                                fx, fy, fz + 1f, u0, v0, l,
                                fx, fy, fz, u0, v1, l,
                                fx + 1f, fy, fz, u1, v1, l,
                                fx + 1f, fy, fz + 1f, u1, v0, l
                            )
                        }
                    }

                    // Side tile UV
                    val sTile = def.sideTile
                    val su0 = (sTile % 16) * TILE_UV + UV_PAD
                    val sv0 = (sTile / 16) * TILE_UV + UV_PAD
                    val su1 = su0 + TILE_UV - UV_PAD * 2f
                    val sv1 = sv0 + TILE_UV - UV_PAD * 2f
                    val topSideY = if (isWater) fy + 0.86f else fy + 1.0f

                    // SOUTH (+Z)
                    val nSouth = blockAt(lx, y, lz + 1)
                    if (shouldRenderFace(id, nSouth)) {
                        val baseLight = 0.86f * emitBoost
                        val l0 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx - 1, y, lz + 1), isOpaqueAt(lx, y + 1, lz + 1), isOpaqueAt(lx - 1, y + 1, lz + 1)
                        )
                        val l1 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx - 1, y, lz + 1), isOpaqueAt(lx, y - 1, lz + 1), isOpaqueAt(lx - 1, y - 1, lz + 1)
                        )
                        val l2 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx + 1, y, lz + 1), isOpaqueAt(lx, y - 1, lz + 1), isOpaqueAt(lx + 1, y - 1, lz + 1)
                        )
                        val l3 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx + 1, y, lz + 1), isOpaqueAt(lx, y + 1, lz + 1), isOpaqueAt(lx + 1, y + 1, lz + 1)
                        )
                        target.addQuad(
                            fx, topSideY, fz + 1f, su0, sv0, l0,
                            fx, fy, fz + 1f, su0, sv1, l1,
                            fx + 1f, fy, fz + 1f, su1, sv1, l2,
                            fx + 1f, topSideY, fz + 1f, su1, sv0, l3
                        )
                    }

                    // NORTH (-Z)
                    val nNorth = blockAt(lx, y, lz - 1)
                    if (shouldRenderFace(id, nNorth)) {
                        val baseLight = 0.86f * emitBoost
                        val l0 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx + 1, y, lz - 1), isOpaqueAt(lx, y + 1, lz - 1), isOpaqueAt(lx + 1, y + 1, lz - 1)
                        )
                        val l1 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx + 1, y, lz - 1), isOpaqueAt(lx, y - 1, lz - 1), isOpaqueAt(lx + 1, y - 1, lz - 1)
                        )
                        val l2 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx - 1, y, lz - 1), isOpaqueAt(lx, y - 1, lz - 1), isOpaqueAt(lx - 1, y - 1, lz - 1)
                        )
                        val l3 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx - 1, y, lz - 1), isOpaqueAt(lx, y + 1, lz - 1), isOpaqueAt(lx - 1, y + 1, lz - 1)
                        )
                        target.addQuad(
                            fx + 1f, topSideY, fz, su0, sv0, l0,
                            fx + 1f, fy, fz, su0, sv1, l1,
                            fx, fy, fz, su1, sv1, l2,
                            fx, topSideY, fz, su1, sv0, l3
                        )
                    }

                    // EAST (+X)
                    val nEast = blockAt(lx + 1, y, lz)
                    if (shouldRenderFace(id, nEast)) {
                        val baseLight = 0.74f * emitBoost
                        val l0 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx + 1, y, lz + 1), isOpaqueAt(lx + 1, y + 1, lz), isOpaqueAt(lx + 1, y + 1, lz + 1)
                        )
                        val l1 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx + 1, y, lz + 1), isOpaqueAt(lx + 1, y - 1, lz), isOpaqueAt(lx + 1, y - 1, lz + 1)
                        )
                        val l2 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx + 1, y, lz - 1), isOpaqueAt(lx + 1, y - 1, lz), isOpaqueAt(lx + 1, y - 1, lz - 1)
                        )
                        val l3 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx + 1, y, lz - 1), isOpaqueAt(lx + 1, y + 1, lz), isOpaqueAt(lx + 1, y + 1, lz - 1)
                        )
                        target.addQuad(
                            fx + 1f, topSideY, fz + 1f, su0, sv0, l0,
                            fx + 1f, fy, fz + 1f, su0, sv1, l1,
                            fx + 1f, fy, fz, su1, sv1, l2,
                            fx + 1f, topSideY, fz, su1, sv0, l3
                        )
                    }

                    // WEST (-X)
                    val nWest = blockAt(lx - 1, y, lz)
                    if (shouldRenderFace(id, nWest)) {
                        val baseLight = 0.74f * emitBoost
                        val l0 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx - 1, y, lz - 1), isOpaqueAt(lx - 1, y + 1, lz), isOpaqueAt(lx - 1, y + 1, lz - 1)
                        )
                        val l1 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx - 1, y, lz - 1), isOpaqueAt(lx - 1, y - 1, lz), isOpaqueAt(lx - 1, y - 1, lz - 1)
                        )
                        val l2 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx - 1, y, lz + 1), isOpaqueAt(lx - 1, y - 1, lz), isOpaqueAt(lx - 1, y - 1, lz + 1)
                        )
                        val l3 = if (isWater || def.isEmissive) baseLight else baseLight * aoFactor(
                            isOpaqueAt(lx - 1, y, lz + 1), isOpaqueAt(lx - 1, y + 1, lz), isOpaqueAt(lx - 1, y + 1, lz + 1)
                        )
                        target.addQuad(
                            fx, topSideY, fz, su0, sv0, l0,
                            fx, fy, fz, su0, sv1, l1,
                            fx, fy, fz + 1f, su1, sv1, l2,
                            fx, topSideY, fz + 1f, su1, sv0, l3
                        )
                    }
                }
            }
        }

        return ChunkMeshData(
            cx = chunk.cx,
            cz = chunk.cz,
            opaqueVertices = opaque.toTrimmedArray(),
            opaqueQuadCount = opaque.size / 24,
            waterVertices = water.toTrimmedArray(),
            waterQuadCount = water.size / 24
        )
    }
}
