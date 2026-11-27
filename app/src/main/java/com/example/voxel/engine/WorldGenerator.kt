package com.example.voxel.engine

import kotlin.math.abs

enum class Biome(val displayName: String) {
    PLAINS("Çayır"),
    FOREST("Orman"),
    DESERT("Çöl"),
    HIGHLANDS("Dağlık")
}

class WorldGenerator(val seed: Long) {
    private val noise = WorldNoise(seed)

    fun getBiome(wx: Int, wz: Int): Biome {
        val temp = noise.fbm2D(wx * 0.0045f + 120f, wz * 0.0045f - 85f, octaves = 2)
        val moisture = noise.fbm2D(wx * 0.0045f - 40f, wz * 0.0045f + 210f, octaves = 2)
        return when {
            temp > 0.62f && moisture < 0.48f -> Biome.DESERT
            temp < 0.38f -> Biome.HIGHLANDS
            moisture > 0.52f -> Biome.FOREST
            else -> Biome.PLAINS
        }
    }

    fun getSurfaceHeight(wx: Int, wz: Int): Int {
        val continental = noise.fbm2D(wx * 0.006f, wz * 0.006f, octaves = 3)
        val detail = noise.fbm2D(wx * 0.022f + 50f, wz * 0.022f + 50f, octaves = 3)
        val ridge = abs(noise.noise2D(wx * 0.015f - 30f, wz * 0.015f + 17f) - 0.5f) * 2f

        val biome = getBiome(wx, wz)
        val h = when (biome) {
            Biome.PLAINS -> 29f + continental * 12f + detail * 5f
            Biome.FOREST -> 31f + continental * 15f + detail * 8f
            Biome.DESERT -> 28f + continental * 10f + detail * 6f
            Biome.HIGHLANDS -> 34f + continental * 22f + ridge * 18f + detail * 8f
        }
        return h.toInt().coerceIn(8, Chunk.HEIGHT - 14)
    }

    fun generateChunk(chunk: Chunk) {
        val baseX = chunk.cx * Chunk.SIZE
        val baseZ = chunk.cz * Chunk.SIZE

        val heights = IntArray(256)
        val biomes = Array(256) { Biome.PLAINS }

        for (lz in 0 until Chunk.SIZE) {
            val wz = baseZ + lz
            for (lx in 0 until Chunk.SIZE) {
                val wx = baseX + lx
                val idx = lx + (lz shl 4)
                val biome = getBiome(wx, wz)
                val surf = getSurfaceHeight(wx, wz)
                biomes[idx] = biome
                heights[idx] = surf

                // Bedrock
                chunk.setBlock(lx, 0, lz, ItemIds.BEDROCK)

                val topY = maxOf(surf, Chunk.SEA_LEVEL)
                for (y in 1..topY) {
                    if (y > surf) {
                        // Water basin
                        chunk.setBlock(lx, y, lz, ItemIds.WATER)
                        continue
                    }

                    // 3D Cave carving (keeps surface crust intact near water)
                    val canCarve = y in 4..(surf - 4) && !(surf <= Chunk.SEA_LEVEL + 2 && y > surf - 6)
                    if (canCarve) {
                        val caveVal = noise.noise3D(wx * 0.065f, y * 0.085f, wz * 0.065f)
                        if (caveVal > 0.72f) {
                            continue
                        }
                    }

                    val block = when {
                        y == surf -> when {
                            surf <= Chunk.SEA_LEVEL + 1 -> ItemIds.SAND
                            biome == Biome.DESERT -> ItemIds.SAND
                            y >= 54 || (biome == Biome.HIGHLANDS && y >= 47) -> ItemIds.SNOW_GRASS
                            else -> ItemIds.GRASS
                        }
                        y >= surf - 3 -> when {
                            biome == Biome.DESERT || surf <= Chunk.SEA_LEVEL + 1 -> ItemIds.SANDSTONE
                            else -> ItemIds.DIRT
                        }
                        else -> generateStoneOrOre(wx, y, wz)
                    }
                    chunk.setBlock(lx, y, lz, block)
                }
            }
        }

        // Deterministic Trees inside safe local bounds (2..13) so trees never clip at chunk borders
        for (lz in 2 until Chunk.SIZE - 2) {
            val wz = baseZ + lz
            for (lx in 2 until Chunk.SIZE - 2) {
                val wx = baseX + lx
                val idx = lx + (lz shl 4)
                val surf = heights[idx]
                val biome = biomes[idx]

                if (surf <= Chunk.SEA_LEVEL + 1 || surf >= 52) continue
                if (biome == Biome.DESERT) continue

                val chanceMod = when (biome) {
                    Biome.FOREST -> 28
                    Biome.PLAINS -> 95
                    Biome.HIGHLANDS -> 110
                    Biome.DESERT -> 999
                }

                val h = abs(noise.intHash2(wx, wz, 901))
                if (h % chanceMod == 0) {
                    // Ensure no tree immediately adjacent
                    val trunkHeight = 4 + (abs(noise.intHash2(wx, wz, 402)) % 3)
                    placeOakTree(chunk, lx, surf + 1, lz, trunkHeight)
                }
            }
        }

        chunk.recomputeMaxSolidY()
        chunk.isGenerated = true
        chunk.isDirty = true
    }

    private fun generateStoneOrOre(wx: Int, y: Int, wz: Int): Int {
        val h = abs(noise.intHash3(wx, y, wz, 77)) % 100
        return when {
            y < 14 && h < 2 -> ItemIds.DIAMOND_ORE
            y < 24 && h < 3 -> ItemIds.GOLD_ORE
            y < 36 && h < 5 -> ItemIds.IRON_ORE
            y < 48 && h < 7 -> ItemIds.COAL_ORE
            else -> ItemIds.STONE
        }
    }

    private fun placeOakTree(chunk: Chunk, lx: Int, baseY: Int, lz: Int, trunkHeight: Int) {
        if (baseY + trunkHeight + 3 >= Chunk.HEIGHT) return

        // Leaves canopy
        val crownStart = baseY + trunkHeight - 2
        val crownEnd = baseY + trunkHeight + 1
        for (y in crownStart..crownEnd) {
            val radius = if (y == crownEnd) 1 else 2
            for (dz in -radius..radius) {
                for (dx in -radius..radius) {
                    if (abs(dx) == radius && abs(dz) == radius && y != crownStart) continue
                    val px = lx + dx
                    val pz = lz + dz
                    if (px in 0 until Chunk.SIZE && pz in 0 until Chunk.SIZE) {
                        if (chunk.getBlock(px, y, pz) == ItemIds.AIR) {
                            chunk.setBlock(px, y, pz, ItemIds.LEAVES)
                        }
                    }
                }
            }
        }

        // Trunk
        for (dy in 0 until trunkHeight) {
            chunk.setBlock(lx, baseY + dy, lz, ItemIds.OAK_LOG)
        }
    }
}
