package com.example.voxel.engine

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.floor

class VoxelWorld(initialSeed: Long = System.currentTimeMillis()) {
    @Volatile
    var generator = WorldGenerator(initialSeed)
        private set

    val chunks = ConcurrentHashMap<Long, Chunk>()
    private val inFlightGen = ConcurrentHashMap.newKeySet<Long>()
    private val inFlightMesh = ConcurrentHashMap.newKeySet<Long>()

    val readyMeshes = ConcurrentLinkedQueue<ChunkMeshData>()
    val priorityMeshes = ConcurrentLinkedQueue<ChunkMeshData>()
    val unloadedChunkKeys = ConcurrentLinkedQueue<Long>()

    private val workerPool = Executors.newFixedThreadPool(2) { r ->
        Thread(r, "VoxelWorldWorker").apply { isDaemon = true }
    }
    private val shutdownFlag = AtomicBoolean(false)

    @Volatile
    var seed: Long = initialSeed
        private set

    fun getChunk(cx: Int, cz: Int): Chunk? = chunks[Chunk.key(cx, cz)]

    fun getBlock(wx: Int, wy: Int, wz: Int): Int {
        if (wy < 0 || wy >= Chunk.HEIGHT) return ItemIds.AIR
        val cx = floor(wx / 16.0).toInt()
        val cz = floor(wz / 16.0).toInt()
        val chunk = chunks[Chunk.key(cx, cz)] ?: return ItemIds.AIR
        val lx = wx - cx * 16
        val lz = wz - cz * 16
        return chunk.getBlock(lx, wy, lz)
    }

    fun setBlockAndRemesh(wx: Int, wy: Int, wz: Int, blockId: Int): Boolean {
        if (wy <= 0 || wy >= Chunk.HEIGHT) return false
        val cx = floor(wx / 16.0).toInt()
        val cz = floor(wz / 16.0).toInt()
        val chunk = chunks[Chunk.key(cx, cz)] ?: return false
        val lx = wx - cx * 16
        val lz = wz - cz * 16

        chunk.setBlock(lx, wy, lz, blockId, markModified = true)
        if (blockId == ItemIds.AIR) {
            chunk.recomputeMaxSolidY()
        }

        // Immediate priority remesh for self and touched neighbor borders
        enqueueRemesh(cx, cz, priority = true)
        if (lx == 0) enqueueRemesh(cx - 1, cz, priority = true)
        if (lx == 15) enqueueRemesh(cx + 1, cz, priority = true)
        if (lz == 0) enqueueRemesh(cx, cz - 1, priority = true)
        if (lz == 15) enqueueRemesh(cx, cz + 1, priority = true)
        return true
    }

    fun getSpawnPosition(): Triple<Float, Float, Float> {
        val sx = 8
        val sz = 8
        val cx = 0
        val cz = 0
        val key = Chunk.key(cx, cz)
        val chunk = chunks.computeIfAbsent(key) {
            Chunk(cx, cz).also { generator.generateChunk(it) }
        }
        if (!chunk.isGenerated) {
            generator.generateChunk(chunk)
        }
        var spawnY = Chunk.SEA_LEVEL + 4
        for (y in (Chunk.HEIGHT - 2) downTo 1) {
            val b = chunk.getBlock(sx, y, sz)
            if (b != ItemIds.AIR && b != ItemIds.WATER) {
                spawnY = y + 1
                break
            }
        }
        return Triple(sx + 0.5f, spawnY.toFloat(), sz + 0.5f)
    }

    fun updateStreaming(playerX: Float, playerZ: Float, renderDistance: Int) {
        if (shutdownFlag.get()) return
        val pcx = floor(playerX / 16.0).toInt()
        val pcz = floor(playerZ / 16.0).toInt()

        // 1. Unload distant unmodified chunks
        val unloadDist = renderDistance + 3
        val iter = chunks.entries.iterator()
        while (iter.hasNext()) {
            val entry = iter.next()
            val c = entry.value
            val dx = abs(c.cx - pcx)
            val dz = abs(c.cz - pcz)
            if (dx > unloadDist || dz > unloadDist) {
                if (!c.isModified) {
                    iter.remove()
                }
                unloadedChunkKeys.add(entry.key)
            }
        }

        // 2. Schedule missing chunks in expanding rings (capped per tick to avoid queue flood)
        var scheduled = 0
        for (r in 0..renderDistance) {
            for (dz in -r..r) {
                for (dx in -r..r) {
                    if (abs(dx) != r && abs(dz) != r) continue
                    val cx = pcx + dx
                    val cz = pcz + dz
                    val key = Chunk.key(cx, cz)
                    val existing = chunks[key]
                    if (existing == null) {
                        if (inFlightGen.size < 8 && inFlightGen.add(key)) {
                            scheduled++
                            workerPool.execute {
                                try {
                                    if (!shutdownFlag.get()) {
                                        val c = Chunk(cx, cz)
                                        generator.generateChunk(c)
                                        chunks[key] = c
                                        // Mark neighbors dirty so border faces cull cleanly
                                        markDirtyIfExists(cx - 1, cz)
                                        markDirtyIfExists(cx + 1, cz)
                                        markDirtyIfExists(cx, cz - 1)
                                        markDirtyIfExists(cx, cz + 1)
                                        enqueueRemesh(cx, cz, priority = false)
                                    }
                                } finally {
                                    inFlightGen.remove(key)
                                }
                            }
                        }
                    } else if (existing.isGenerated && existing.isDirty) {
                        enqueueRemesh(cx, cz, priority = false)
                    }
                    if (scheduled >= 6) return
                }
            }
        }
    }

    private fun markDirtyIfExists(cx: Int, cz: Int) {
        chunks[Chunk.key(cx, cz)]?.isDirty = true
    }

    private fun enqueueRemesh(cx: Int, cz: Int, priority: Boolean) {
        if (shutdownFlag.get()) return
        val key = Chunk.key(cx, cz)
        val chunk = chunks[key] ?: return
        if (!chunk.isGenerated) return

        if (priority) {
            chunk.isDirty = false
            val mesh = buildChunkMesh(chunk)
            priorityMeshes.add(mesh)
            return
        }

        if (inFlightMesh.size >= 8 || !inFlightMesh.add(key)) return
        chunk.isDirty = false
        workerPool.execute {
            try {
                if (!shutdownFlag.get()) {
                    val mesh = buildChunkMesh(chunk)
                    readyMeshes.add(mesh)
                }
            } finally {
                inFlightMesh.remove(key)
            }
        }
    }

    private fun buildChunkMesh(chunk: Chunk): ChunkMeshData {
        val north = chunks[Chunk.key(chunk.cx, chunk.cz - 1)]
        val south = chunks[Chunk.key(chunk.cx, chunk.cz + 1)]
        val west = chunks[Chunk.key(chunk.cx - 1, chunk.cz)]
        val east = chunks[Chunk.key(chunk.cx + 1, chunk.cz)]
        return ChunkMesher.buildMesh(chunk, north, south, west, east)
    }

    fun resetWorld(newSeed: Long) {
        seed = newSeed
        generator = WorldGenerator(newSeed)
        chunks.clear()
        readyMeshes.clear()
        priorityMeshes.clear()
        inFlightGen.clear()
        inFlightMesh.clear()
    }

    fun shutdown() {
        shutdownFlag.set(true)
        workerPool.shutdownNow()
    }
}
