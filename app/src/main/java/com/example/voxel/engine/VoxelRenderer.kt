package com.example.voxel.engine

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

data class HudTelemetry(
    val fps: Int,
    val x: Int,
    val y: Int,
    val z: Int,
    val biomeName: String,
    val currentFov: Int,
    val health: Int,
    val isDead: Boolean,
    val isFlying: Boolean,
    val isCrouching: Boolean,
    val isSprinting: Boolean,
    val breakProgress: Float,
    val targetBlockId: Int
)

class VoxelRenderer(
    private val world: VoxelWorld,
    private val player: PlayerController,
    private val onTelemetry: (HudTelemetry) -> Unit
) : GLSurfaceView.Renderer {

    private class GpuChunk(val cx: Int, val cz: Int) {
        var opaqueVbo = 0
        var opaqueQuads = 0
        var waterVbo = 0
        var waterQuads = 0

        fun release() {
            val ids = IntArray(2)
            var count = 0
            if (opaqueVbo != 0) ids[count++] = opaqueVbo
            if (waterVbo != 0) ids[count++] = waterVbo
            if (count > 0) GLES30.glDeleteBuffers(count, ids, 0)
            opaqueVbo = 0
            waterVbo = 0
            opaqueQuads = 0
            waterQuads = 0
        }
    }

    companion object {
        private const val FLOATS_PER_VERTEX = 6
        private const val BYTES_PER_VERTEX = FLOATS_PER_VERTEX * 4
        private const val MAX_QUADS_PER_BATCH = 16384
    }

    @Volatile var renderDistance: Int = 4
    @Volatile var isPaused: Boolean = false
    @Volatile private var pendingAtlasBitmap: Bitmap? = null

    private var voxelProgram = 0
    private var lineProgram = 0
    private var atlasTexId = 0
    private var sharedIbo = 0
    private var lineVbo = 0

    // Uniform locations
    private var uMvpLoc = 0
    private var uCamPosLoc = 0
    private var uAtlasLoc = 0
    private var uFogColorLoc = 0
    private var uFogStartLoc = 0
    private var uFogEndLoc = 0
    private var uLineMvpLoc = 0
    private var uLineColorLoc = 0

    private val gpuChunks = HashMap<Long, GpuChunk>(128)
    private val visibleList = ArrayList<GpuChunk>(128)

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private var aspectRatio = 16f / 9f
    private var lastAppliedFov = -1f

    private var stagingFloats = ByteBuffer.allocateDirect(65536 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()

    private val lineBoxVerts = FloatArray(24 * 3)
    private val lineBoxBuffer: FloatBuffer = ByteBuffer.allocateDirect(24 * 3 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()

    private var lastFrameNs = System.nanoTime()
    private var fpsFrames = 0
    private var fpsTimerNs = 0L
    private var currentFps = 60
    private var hudTimerNs = 0L
    private var streamTick = 0

    fun requestTextureAtlasUpload(bitmap: Bitmap) {
        pendingAtlasBitmap = bitmap
    }

    fun clearGpuChunks() {
        // Called via queueEvent on GL thread
        for (c in gpuChunks.values) {
            c.release()
        }
        gpuChunks.clear()
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.51f, 0.75f, 0.94f, 1.0f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glFrontFace(GLES30.GL_CCW)

        voxelProgram = GlShaders.linkProgram(GlShaders.VOXEL_VERTEX, GlShaders.VOXEL_FRAGMENT)
        uMvpLoc = GLES30.glGetUniformLocation(voxelProgram, "uMVP")
        uCamPosLoc = GLES30.glGetUniformLocation(voxelProgram, "uCamPos")
        uAtlasLoc = GLES30.glGetUniformLocation(voxelProgram, "uAtlas")
        uFogColorLoc = GLES30.glGetUniformLocation(voxelProgram, "uFogColor")
        uFogStartLoc = GLES30.glGetUniformLocation(voxelProgram, "uFogStart")
        uFogEndLoc = GLES30.glGetUniformLocation(voxelProgram, "uFogEnd")

        lineProgram = GlShaders.linkProgram(GlShaders.LINE_VERTEX, GlShaders.LINE_FRAGMENT)
        uLineMvpLoc = GLES30.glGetUniformLocation(lineProgram, "uMVP")
        uLineColorLoc = GLES30.glGetUniformLocation(lineProgram, "uColor")

        // Create shared static Quad IBO (0,1,2, 2,3,0)
        val indices = ShortArray(MAX_QUADS_PER_BATCH * 6)
        var ii = 0
        for (q in 0 until MAX_QUADS_PER_BATCH) {
            val v = q * 4
            indices[ii++] = v.toShort()
            indices[ii++] = (v + 1).toShort()
            indices[ii++] = (v + 2).toShort()
            indices[ii++] = (v + 2).toShort()
            indices[ii++] = (v + 3).toShort()
            indices[ii++] = v.toShort()
        }
        val iboBuf = ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder()).asShortBuffer()
        iboBuf.put(indices).position(0)

        val bufs = IntArray(2)
        GLES30.glGenBuffers(2, bufs, 0)
        sharedIbo = bufs[0]
        lineVbo = bufs[1]

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, sharedIbo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.size * 2, iboBuf, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, lineVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, lineBoxVerts.size * 4, null, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)

        // Create Atlas Texture
        val tex = IntArray(1)
        GLES30.glGenTextures(1, tex, 0)
        atlasTexId = tex[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTexId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        // Ensure an initial atlas is bound even if set before surface creation
        pendingAtlasBitmap?.let { bmp ->
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
            pendingAtlasBitmap = null
        }

        // Reset GPU chunks if GL context recreated
        gpuChunks.clear()
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        aspectRatio = if (height > 0) width.toFloat() / height.toFloat() else 1.77f
        lastAppliedFov = -1f
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val dt = ((nowNs - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastFrameNs = nowNs

        // FPS measurement
        fpsFrames++
        fpsTimerNs += (dt * 1_000_000_000f).toLong()
        if (fpsTimerNs >= 500_000_000L) {
            currentFps = ((fpsFrames * 1_000_000_000.0) / fpsTimerNs).toInt().coerceAtLeast(1)
            fpsFrames = 0
            fpsTimerNs = 0L
        }

        // Upload pending texture pack bitmap if switched
        pendingAtlasBitmap?.let { bmp ->
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTexId)
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
            pendingAtlasBitmap = null
        }

        // Step physics & world streaming
        if (!isPaused) {
            player.update(dt)
        }
        streamTick++
        if (streamTick % 4 == 0) {
            world.updateStreaming(player.x, player.z, renderDistance)
        }

        // Evict unloaded GPU chunks
        while (true) {
            val unloadedKey = world.unloadedChunkKeys.poll() ?: break
            gpuChunks.remove(unloadedKey)?.release()
        }

        // Upload ALL priority meshes (player block break/place) immediately
        while (true) {
            val mesh = world.priorityMeshes.poll() ?: break
            uploadMeshToGpu(mesh)
        }

        // Upload up to 2 background meshes per frame to prevent frame spikes on low-end GPUs
        var uploads = 0
        while (uploads < 2) {
            val mesh = world.readyMeshes.poll() ?: break
            uploadMeshToGpu(mesh)
            uploads++
        }

        // Update Projection if FOV changed
        val fov = player.currentFov
        if (kotlin.math.abs(fov - lastAppliedFov) > 0.02f) {
            val farPlane = (renderDistance + 2) * 16f + 24f
            Matrix.perspectiveM(projMatrix, 0, fov, aspectRatio, 0.1f, farPlane)
            lastAppliedFov = fov
        }

        // Update View matrix
        val eyeX = player.x
        val eyeY = player.y + player.currentEyeHeight
        val eyeZ = player.z
        val yawRad = Math.toRadians(player.yaw.toDouble())
        val pitchRad = Math.toRadians(player.pitch.toDouble())
        val lookX = (cos(pitchRad) * sin(yawRad)).toFloat()
        val lookY = sin(pitchRad).toFloat()
        val lookZ = (-cos(pitchRad) * cos(yawRad)).toFloat()

        Matrix.setLookAtM(
            viewMatrix, 0,
            eyeX, eyeY, eyeZ,
            eyeX + lookX, eyeY + lookY, eyeZ + lookZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Underwater tint vs Sky color
        val inWater = player.isInWater
        val skyR = if (inWater) 0.12f else 0.51f
        val skyG = if (inWater) 0.34f else 0.75f
        val skyB = if (inWater) 0.58f else 0.94f
        GLES30.glClearColor(skyR, skyG, skyB, 1.0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // 2D Frustum + Distance Culling
        visibleList.clear()
        val maxDist = (renderDistance + 0.9f) * 16f
        val maxDistSq = maxDist * maxDist
        val fwd2X = sin(yawRad).toFloat()
        val fwd2Z = -cos(yawRad).toFloat()
        val halfFovRad = Math.toRadians((fov * 0.5f * aspectRatio.coerceAtLeast(1.2f) + 18f).toDouble())
        val cosThreshold = cos(halfFovRad).toFloat()

        for (gpuChunk in gpuChunks.values) {
            val centerX = gpuChunk.cx * 16f + 8f
            val centerZ = gpuChunk.cz * 16f + 8f
            val dx = centerX - eyeX
            val dz = centerZ - eyeZ
            val distSq = dx * dx + dz * dz
            if (distSq > maxDistSq) continue

            // Always render nearby chunks (radius 22 blocks) to avoid edge clipping when turning quickly
            if (distSq > 484f) {
                val dist = sqrt(distSq)
                val dot = (dx * fwd2X + dz * fwd2Z) / dist
                if (dot < cosThreshold) continue
            }
            visibleList.add(gpuChunk)
        }

        // Fog parameters
        val fogEnd = (renderDistance * 16f).coerceAtLeast(24f)
        val fogStart = if (inWater) 4f else fogEnd * 0.62f

        GLES30.glUseProgram(voxelProgram)
        GLES30.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniform3f(uCamPosLoc, eyeX, eyeY, eyeZ)
        GLES30.glUniform3f(uFogColorLoc, skyR, skyG, skyB)
        GLES30.glUniform1f(uFogStartLoc, fogStart)
        GLES30.glUniform1f(uFogEndLoc, if (inWater) 22f else fogEnd)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTexId)
        GLES30.glUniform1i(uAtlasLoc, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, sharedIbo)

        // Pass 1: Opaque Blocks
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        for (i in 0 until visibleList.size) {
            val c = visibleList[i]
            if (c.opaqueVbo != 0 && c.opaqueQuads > 0) {
                drawBatchedQuads(c.opaqueVbo, c.opaqueQuads)
            }
        }

        // Target Block Wireframe Outline
        player.targetHit?.let { hit ->
            drawTargetOutline(hit.blockX, hit.blockY, hit.blockZ)
        }

        // Pass 2: Translucent Water
        GLES30.glUseProgram(voxelProgram)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, sharedIbo)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(false)
        for (i in 0 until visibleList.size) {
            val c = visibleList[i]
            if (c.waterVbo != 0 && c.waterQuads > 0) {
                drawBatchedQuads(c.waterVbo, c.waterQuads)
            }
        }
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDisable(GLES30.GL_BLEND)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)

        // Emit HUD telemetry at ~15Hz
        hudTimerNs += (dt * 1_000_000_000f).toLong()
        if (hudTimerNs >= 66_000_000L) {
            hudTimerNs = 0L
            val wx = floor(player.x).toInt()
            val wy = floor(player.y).toInt()
            val wz = floor(player.z).toInt()
            val biome = world.generator.getBiome(wx, wz)
            onTelemetry(
                HudTelemetry(
                    fps = currentFps,
                    x = wx,
                    y = wy,
                    z = wz,
                    biomeName = biome.displayName,
                    currentFov = player.currentFov.toInt(),
                    health = player.health,
                    isDead = player.isDead,
                    isFlying = player.isFlying,
                    isCrouching = player.isCrouching,
                    isSprinting = player.isSprinting,
                    breakProgress = player.breakProgress,
                    targetBlockId = player.targetHit?.blockId ?: ItemIds.AIR
                )
            )
        }
    }

    private fun drawBatchedQuads(vbo: Int, totalQuads: Int) {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glEnableVertexAttribArray(2)

        var remaining = totalQuads
        var quadOffset = 0
        while (remaining > 0) {
            val batch = minOf(remaining, MAX_QUADS_PER_BATCH)
            val byteOffset = quadOffset * 4 * BYTES_PER_VERTEX
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, BYTES_PER_VERTEX, byteOffset)
            GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, BYTES_PER_VERTEX, byteOffset + 12)
            GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, BYTES_PER_VERTEX, byteOffset + 20)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, batch * 6, GLES30.GL_UNSIGNED_SHORT, 0)
            remaining -= batch
            quadOffset += batch
        }
    }

    private fun drawTargetOutline(bx: Int, by: Int, bz: Int) {
        val pad = 0.005f
        val x0 = bx - pad
        val y0 = by - pad
        val z0 = bz - pad
        val x1 = bx + 1f + pad
        val y1 = by + 1f + pad
        val z1 = bz + 1f + pad

        val v = lineBoxVerts
        var i = 0
        fun seg(ax: Float, ay: Float, az: Float, cx: Float, cy: Float, cz: Float) {
            v[i++] = ax; v[i++] = ay; v[i++] = az
            v[i++] = cx; v[i++] = cy; v[i++] = cz
        }
        // Bottom square
        seg(x0, y0, z0, x1, y0, z0); seg(x1, y0, z0, x1, y0, z1)
        seg(x1, y0, z1, x0, y0, z1); seg(x0, y0, z1, x0, y0, z0)
        // Top square
        seg(x0, y1, z0, x1, y1, z0); seg(x1, y1, z0, x1, y1, z1)
        seg(x1, y1, z1, x0, y1, z1); seg(x0, y1, z1, x0, y1, z0)
        // Verticals
        seg(x0, y0, z0, x0, y1, z0); seg(x1, y0, z0, x1, y1, z0)
        seg(x1, y0, z1, x1, y1, z1); seg(x0, y0, z1, x0, y1, z1)

        lineBoxBuffer.clear()
        lineBoxBuffer.put(v).position(0)

        GLES30.glUseProgram(lineProgram)
        GLES30.glUniformMatrix4fv(uLineMvpLoc, 1, false, mvpMatrix, 0)
        GLES30.glUniform4f(uLineColorLoc, 1f, 1f, 1f, 0.85f)
        GLES30.glLineWidth(2.5f)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, lineVbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, v.size * 4, lineBoxBuffer)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glDisableVertexAttribArray(2)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, 0)
        GLES30.glDrawArrays(GLES30.GL_LINES, 0, 24)
    }

    private fun uploadMeshToGpu(mesh: ChunkMeshData) {
        val key = Chunk.key(mesh.cx, mesh.cz)
        val gpu = gpuChunks.getOrPut(key) { GpuChunk(mesh.cx, mesh.cz) }

        if (mesh.opaqueQuadCount > 0) {
            if (gpu.opaqueVbo == 0) {
                val arr = IntArray(1)
                GLES30.glGenBuffers(1, arr, 0)
                gpu.opaqueVbo = arr[0]
            }
            uploadFloatArray(gpu.opaqueVbo, mesh.opaqueVertices)
            gpu.opaqueQuads = mesh.opaqueQuadCount
        } else {
            gpu.opaqueQuads = 0
        }

        if (mesh.waterQuadCount > 0) {
            if (gpu.waterVbo == 0) {
                val arr = IntArray(1)
                GLES30.glGenBuffers(1, arr, 0)
                gpu.waterVbo = arr[0]
            }
            uploadFloatArray(gpu.waterVbo, mesh.waterVertices)
            gpu.waterQuads = mesh.waterQuadCount
        } else {
            gpu.waterQuads = 0
        }
    }

    private fun uploadFloatArray(vbo: Int, data: FloatArray) {
        if (data.size > stagingFloats.capacity()) {
            var newCap = stagingFloats.capacity() * 2
            while (newCap < data.size) newCap *= 2
            stagingFloats = ByteBuffer.allocateDirect(newCap * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer()
        }
        stagingFloats.clear()
        stagingFloats.put(data, 0, data.size)
        stagingFloats.position(0)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, stagingFloats, GLES30.GL_DYNAMIC_DRAW)
    }
}
