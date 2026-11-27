package com.example.voxel.engine

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

class PlayerController(
    val world: VoxelWorld,
    val inventory: Inventory
) {
    companion object {
        const val HALF_WIDTH = 0.30f
        const val STAND_HEIGHT = 1.80f
        const val CROUCH_HEIGHT = 1.44f
        const val EYE_STAND = 1.62f
        const val EYE_CROUCH = 1.24f
        const val MAX_REACH = 5.5f
        const val MAX_HEALTH = 20
    }

    @Volatile var x = 8.5f
    @Volatile var y = 45f
    @Volatile var z = 8.5f

    var vx = 0f
    var vy = 0f
    var vz = 0f

    @Volatile var yaw = 0f
    @Volatile var pitch = -12f

    @Volatile var gameMode = GameMode.SURVIVAL
    @Volatile var isFlying = false
    @Volatile var isCrouching = false
    @Volatile var isSprinting = false
    @Volatile var isGrounded = false
    @Volatile var isInWater = false

    @Volatile var baseFov = 74f
    @Volatile var currentFov = 74f
    @Volatile var currentEyeHeight = EYE_STAND

    @Volatile var health = MAX_HEALTH
    @Volatile var isDead = false

    // Touch inputs
    @Volatile var moveX = 0f // -1..1 (strafe)
    @Volatile var moveZ = 0f // -1..1 (forward)
    @Volatile var jumpHeld = false
    @Volatile var breakHeld = false
    @Volatile var placePending = false

    // Raycast & Mining state
    @Volatile var targetHit: RaycastHit? = null
    @Volatile var breakProgress: Float = 0f

    private var breakCooldown = 0f
    private var lastBreakX = Int.MIN_VALUE
    private var lastBreakY = Int.MIN_VALUE
    private var lastBreakZ = Int.MIN_VALUE
    private var fallStartY = Float.NaN

    fun spawnAtWorldStart() {
        val (sx, sy, sz) = world.getSpawnPosition()
        x = sx
        y = sy + 0.05f
        z = sz
        vx = 0f
        vy = 0f
        vz = 0f
        health = MAX_HEALTH
        isDead = false
        fallStartY = Float.NaN
        breakProgress = 0f
    }

    fun respawn() {
        spawnAtWorldStart()
        isFlying = false
        isCrouching = false
    }

    fun addLookDelta(deltaYaw: Float, deltaPitch: Float) {
        yaw = (yaw + deltaYaw) % 360f
        if (yaw < 0f) yaw += 360f
        pitch = (pitch + deltaPitch).coerceIn(-89f, 89f)
    }

    fun setMode(mode: GameMode) {
        if (gameMode == mode) return
        gameMode = mode
        if (mode == GameMode.SURVIVAL) {
            isFlying = false
            health = MAX_HEALTH
            isDead = false
            fallStartY = y
        } else {
            isDead = false
            health = MAX_HEALTH
        }
    }

    fun toggleFly() {
        if (gameMode == GameMode.CREATIVE) {
            isFlying = !isFlying
            vy = 0f
        }
    }

    fun toggleCrouch() {
        isCrouching = !isCrouching
    }

    fun toggleSprint() {
        isSprinting = !isSprinting
    }

    fun update(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        if (isDead) {
            breakProgress = 0f
            return
        }

        // Smooth eye height for crouching
        val targetEye = if (isCrouching && !isFlying) EYE_CROUCH else EYE_STAND
        currentEyeHeight += (targetEye - currentEyeHeight) * minOf(1f, dt * 14f)

        // Smooth FOV shift for sprint / fly / crouch
        val moving = (moveX * moveX + moveZ * moveZ) > 0.04f
        val fovOffset = when {
            isFlying && moving -> 10f
            isSprinting && moving && !isCrouching -> 9f
            isCrouching && !isFlying -> -6f
            else -> 0f
        }
        val targetFov = (baseFov + fovOffset).coerceIn(50f, 110f)
        currentFov += (targetFov - currentFov) * minOf(1f, dt * 10f)

        // Check water
        val feetBlock = world.getBlock(floor(x).toInt(), floor(y + 0.3f).toInt(), floor(z).toInt())
        isInWater = (feetBlock == ItemIds.WATER)

        // Horizontal movement vector
        val yawRad = Math.toRadians(yaw.toDouble())
        val fwdX = sin(yawRad).toFloat()
        val fwdZ = -cos(yawRad).toFloat()
        val rightX = cos(yawRad).toFloat()
        val rightZ = sin(yawRad).toFloat()

        var wishX = fwdX * moveZ + rightX * moveX
        var wishZ = fwdZ * moveZ + rightZ * moveX
        val wishLen = sqrt(wishX * wishX + wishZ * wishZ)
        if (wishLen > 1f) {
            wishX /= wishLen
            wishZ /= wishLen
        }

        val baseSpeed = when {
            isFlying -> if (isSprinting) 13.5f else 9.2f
            isCrouching -> 2.35f
            isInWater -> 3.0f
            isSprinting -> 6.8f
            else -> 4.6f
        }

        vx = wishX * baseSpeed
        vz = wishZ * baseSpeed

        if (isFlying) {
            var flyVy = 0f
            if (jumpHeld) flyVy += 6.8f
            if (isCrouching) flyVy -= 6.8f
            vy = flyVy
            fallStartY = Float.NaN
        } else {
            if (isInWater) {
                vy -= 8.0f * dt
                vy = vy.coerceAtLeast(-3.5f)
                if (jumpHeld) {
                    vy = 4.2f
                }
                fallStartY = Float.NaN
            } else {
                vy -= 24.5f * dt
                vy = vy.coerceAtLeast(-38f)
                if (jumpHeld && isGrounded) {
                    vy = 8.4f
                    isGrounded = false
                }
            }
        }

        // Apply movement with AABB collision + crouch edge guard
        val bodyHeight = if (isCrouching && !isFlying) CROUCH_HEIGHT else STAND_HEIGHT
        moveWithCollision(vx * dt, vy * dt, vz * dt, bodyHeight)

        // Fall damage & void check (Survival)
        if (gameMode == GameMode.SURVIVAL) {
            if (!isGrounded && !isFlying && !isInWater) {
                if (fallStartY.isNaN() || y > fallStartY) {
                    fallStartY = y
                }
            } else if (isGrounded && !fallStartY.isNaN()) {
                val fallDist = fallStartY - y
                if (fallDist > 3.8f) {
                    val dmg = (fallDist - 3.0f).toInt().coerceAtLeast(1)
                    applyDamage(dmg)
                }
                fallStartY = Float.NaN
            }

            if (y < -4f) {
                applyDamage(4)
                if (!isDead) {
                    y = 64f
                    vy = 0f
                }
            }
        }

        // Raycast from eye
        val pitchRad = Math.toRadians(pitch.toDouble())
        val lookX = (cos(pitchRad) * sin(yawRad)).toFloat()
        val lookY = sin(pitchRad).toFloat()
        val lookZ = (-cos(pitchRad) * cos(yawRad)).toFloat()

        val hit = Raycaster.cast(
            ox = x,
            oy = y + currentEyeHeight,
            oz = z,
            dx = lookX,
            dy = lookY,
            dz = lookZ,
            maxDist = MAX_REACH,
            getBlock = { bx, by, bz -> world.getBlock(bx, by, bz) }
        )
        targetHit = hit

        // Handle block breaking
        if (breakCooldown > 0f) breakCooldown -= dt
        handleBreaking(hit, dt)

        // Handle block placing
        if (placePending) {
            placePending = false
            handlePlacing(hit, bodyHeight)
        }
    }

    private fun handleBreaking(hit: RaycastHit?, dt: Float) {
        if (!breakHeld || hit == null || hit.blockY <= 0) {
            breakProgress = 0f
            lastBreakX = Int.MIN_VALUE
            return
        }

        val def = ItemRegistry.get(hit.blockId)
        if (gameMode == GameMode.SURVIVAL && def.hardness < 0f) {
            breakProgress = 0f
            return
        }

        if (gameMode == GameMode.CREATIVE) {
            breakProgress = 0f
            if (breakCooldown <= 0f) {
                world.setBlockAndRemesh(hit.blockX, hit.blockY, hit.blockZ, ItemIds.AIR)
                breakCooldown = 0.18f
            }
            return
        }

        // Survival mining progress
        if (hit.blockX != lastBreakX || hit.blockY != lastBreakY || hit.blockZ != lastBreakZ) {
            lastBreakX = hit.blockX
            lastBreakY = hit.blockY
            lastBreakZ = hit.blockZ
            breakProgress = 0f
        }

        val held = inventory.getSelectedStack()
        val heldDef = ItemRegistry.get(held.itemId)
        val speedMult = if (def.isStoneLike && heldDef.miningMultiplier > 1.0f) heldDef.miningMultiplier else 1.0f
        val hardness = def.hardness.coerceAtLeast(0.15f)
        breakProgress += (dt * speedMult) / hardness

        if (breakProgress >= 1f) {
            breakProgress = 0f
            world.setBlockAndRemesh(hit.blockX, hit.blockY, hit.blockZ, ItemIds.AIR)
            if (def.dropId != ItemIds.AIR && def.dropCount > 0) {
                inventory.addItem(def.dropId, def.dropCount)
            }
        }
    }

    private fun handlePlacing(hit: RaycastHit?, bodyHeight: Float) {
        if (hit == null) return
        val selected = inventory.getSelectedStack()
        if (selected.isEmpty) return
        val def = ItemRegistry.get(selected.itemId)
        if (!def.isBlock) return

        val px = hit.placeX
        val py = hit.placeY
        val pz = hit.placeZ
        if (py <= 0 || py >= Chunk.HEIGHT - 1) return

        // Do not place inside player AABB if solid
        if (def.isSolid && overlapsPlayerAABB(px, py, pz, bodyHeight)) return

        val existing = world.getBlock(px, py, pz)
        if (existing != ItemIds.AIR && existing != ItemIds.WATER) return

        if (gameMode == GameMode.SURVIVAL) {
            if (!inventory.consumeSelected(1)) return
        }
        world.setBlockAndRemesh(px, py, pz, selected.itemId)
    }

    private fun overlapsPlayerAABB(bx: Int, by: Int, bz: Int, bodyHeight: Float): Boolean {
        val pMinX = x - HALF_WIDTH
        val pMaxX = x + HALF_WIDTH
        val pMinY = y
        val pMaxY = y + bodyHeight
        val pMinZ = z - HALF_WIDTH
        val pMaxZ = z + HALF_WIDTH

        return pMaxX > bx && pMinX < bx + 1f &&
            pMaxY > by && pMinY < by + 1f &&
            pMaxZ > bz && pMinZ < bz + 1f
    }

    private fun moveWithCollision(dx: Float, dy: Float, dz: Float, bodyHeight: Float) {
        var stepX = dx
        var stepZ = dz

        // Crouch edge protection when grounded
        if (isCrouching && isGrounded && !isFlying) {
            if (stepX != 0f && !hasGroundUnder(x + stepX, y, z)) {
                stepX = 0f
            }
            if (stepZ != 0f && !hasGroundUnder(x, y, z + stepZ)) {
                stepZ = 0f
            }
        }

        // X axis
        x += stepX
        if (collidesWorld(x, y, z, bodyHeight)) {
            x -= stepX
            vx = 0f
        }

        // Z axis
        z += stepZ
        if (collidesWorld(x, y, z, bodyHeight)) {
            z -= stepZ
            vz = 0f
        }

        // Y axis
        y += dy
        if (collidesWorld(x, y, z, bodyHeight)) {
            if (dy < 0f) {
                y = floor(y).toInt() + 1.0001f
                // Re-snap precisely above colliding block top
                val blockTop = floor(y - 0.01f).toInt() + 1
                if (!collidesWorld(x, blockTop.toFloat(), z, bodyHeight)) {
                    y = blockTop.toFloat()
                } else {
                    y -= dy
                }
                isGrounded = true
            } else {
                y -= dy
            }
            vy = 0f
        } else {
            isGrounded = false
        }
    }

    private fun hasGroundUnder(px: Float, py: Float, pz: Float): Boolean {
        val checkY = floor(py - 0.08f).toInt()
        val minX = floor(px - HALF_WIDTH).toInt()
        val maxX = floor(px + HALF_WIDTH).toInt()
        val minZ = floor(pz - HALF_WIDTH).toInt()
        val maxZ = floor(pz + HALF_WIDTH).toInt()

        for (bx in minX..maxX) {
            for (bz in minZ..maxZ) {
                if (ItemRegistry.isSolid(world.getBlock(bx, checkY, bz))) {
                    return true
                }
            }
        }
        return false
    }

    private fun collidesWorld(px: Float, py: Float, pz: Float, bodyHeight: Float): Boolean {
        val eps = 0.001f
        val minX = floor(px - HALF_WIDTH + eps).toInt()
        val maxX = floor(px + HALF_WIDTH - eps).toInt()
        val minY = floor(py + eps).toInt()
        val maxY = floor(py + bodyHeight - eps).toInt()
        val minZ = floor(pz - HALF_WIDTH + eps).toInt()
        val maxZ = floor(pz + HALF_WIDTH - eps).toInt()

        for (by in minY..maxY) {
            for (bz in minZ..maxZ) {
                for (bx in minX..maxX) {
                    if (ItemRegistry.isSolid(world.getBlock(bx, by, bz))) {
                        return true
                    }
                }
            }
        }
        return false
    }

    private fun applyDamage(amount: Int) {
        if (amount <= 0 || gameMode != GameMode.SURVIVAL) return
        health = (health - amount).coerceAtLeast(0)
        if (health == 0) {
            isDead = true
        }
    }
}
