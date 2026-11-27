package com.example.voxel

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import com.example.voxel.engine.Chunk
import com.example.voxel.engine.CraftingRecipe
import com.example.voxel.engine.CraftingRegistry
import com.example.voxel.engine.GameMode
import com.example.voxel.engine.HudTelemetry
import com.example.voxel.engine.Inventory
import com.example.voxel.engine.ItemIds
import com.example.voxel.engine.ItemRegistry
import com.example.voxel.engine.ItemStack
import com.example.voxel.engine.PlayerController
import com.example.voxel.engine.TexturePackGenerator
import com.example.voxel.engine.TexturePackType
import com.example.voxel.engine.VoxelRenderer
import com.example.voxel.engine.VoxelWorld
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.lang.ref.WeakReference
import android.opengl.GLSurfaceView

data class VoxelUiState(
    val telemetry: HudTelemetry = HudTelemetry(
        fps = 60, x = 8, y = 36, z = 8,
        biomeName = "Çayır", currentFov = 74, health = 20,
        isDead = false, isFlying = false, isCrouching = false,
        isSprinting = false, breakProgress = 0f, targetBlockId = ItemIds.AIR
    ),
    val gameMode: GameMode = GameMode.SURVIVAL,
    val texturePack: TexturePackType = TexturePackType.CLASSIC,
    val tileIcons: Map<Int, ImageBitmap> = emptyMap(),
    val slots: List<ItemStack> = emptyList(),
    val selectedHotbarIndex: Int = 0,
    val renderDistance: Int = 4,
    val baseFov: Float = 74f,
    val touchSensitivity: Float = 0.22f,
    val showTelemetry: Boolean = true,
    val isPauseOpen: Boolean = false,
    val isInventoryOpen: Boolean = false,
    val isCrafting3x3: Boolean = false,
    val craftingGrid: List<Int> = List(9) { ItemIds.AIR },
    val matchedRecipe: CraftingRecipe? = null,
    val selectedSlotForMove: Int? = null,
    val worldSeed: Long = 133742L
)

class VoxelViewModel : ViewModel() {
    val world = VoxelWorld(133742L)
    val inventory = Inventory()
    val player = PlayerController(world, inventory)

    private var glSurfaceRef: WeakReference<GLSurfaceView>? = null
    private var currentPack = TexturePackGenerator.buildPack(TexturePackType.CLASSIC)

    val renderer = VoxelRenderer(world, player) { telemetry ->
        val invSnapshot = inventory.snapshot()
        _uiState.update { state ->
            state.copy(
                telemetry = telemetry,
                slots = invSnapshot,
                selectedHotbarIndex = inventory.selectedHotbarIndex
            )
        }
    }

    private val _uiState = MutableStateFlow(
        VoxelUiState(
            tileIcons = currentPack.tileBitmaps,
            slots = inventory.snapshot(),
            selectedHotbarIndex = inventory.selectedHotbarIndex
        )
    )
    val uiState: StateFlow<VoxelUiState> = _uiState.asStateFlow()

    init {
        player.spawnAtWorldStart()
        world.updateStreaming(player.x, player.z, renderDistance = 4)
        renderer.requestTextureAtlasUpload(currentPack.atlasBitmap)
    }

    fun attachGlSurface(view: GLSurfaceView) {
        glSurfaceRef = WeakReference(view)
    }

    fun selectHotbar(index: Int) {
        inventory.selectHotbar(index)
        _uiState.update {
            it.copy(
                selectedHotbarIndex = index,
                slots = inventory.snapshot()
            )
        }
    }

    fun setJoystickInput(nx: Float, nz: Float) {
        player.moveX = nx
        player.moveZ = nz
    }

    fun addLookDelta(dx: Float, dy: Float) {
        val sens = _uiState.value.touchSensitivity
        player.addLookDelta(dx * sens, -dy * sens)
    }

    fun setJumpHeld(held: Boolean) {
        player.jumpHeld = held
    }

    fun setBreakHeld(held: Boolean) {
        player.breakHeld = held
    }

    fun triggerPlace() {
        player.placePending = true
    }

    fun toggleCrouch() {
        player.toggleCrouch()
    }

    fun toggleFly() {
        player.toggleFly()
    }

    fun toggleSprint() {
        player.toggleSprint()
    }

    fun setGameMode(mode: GameMode) {
        player.setMode(mode)
        if (mode == GameMode.CREATIVE && inventory.snapshot().all { it.isEmpty }) {
            inventory.resetForCreativeStarter()
        }
        _uiState.update {
            it.copy(
                gameMode = mode,
                slots = inventory.snapshot()
            )
        }
    }

    fun toggleGameModeQuick() {
        val next = if (_uiState.value.gameMode == GameMode.SURVIVAL) {
            GameMode.CREATIVE
        } else {
            GameMode.SURVIVAL
        }
        setGameMode(next)
    }

    fun selectTexturePack(type: TexturePackType) {
        if (_uiState.value.texturePack == type) return
        currentPack = TexturePackGenerator.buildPack(type)
        renderer.requestTextureAtlasUpload(currentPack.atlasBitmap)
        _uiState.update {
            it.copy(
                texturePack = type,
                tileIcons = currentPack.tileBitmaps
            )
        }
    }

    fun setRenderDistance(chunks: Int) {
        val clamped = chunks.coerceIn(2, 8)
        renderer.renderDistance = clamped
        _uiState.update { it.copy(renderDistance = clamped) }
    }

    fun setBaseFov(fov: Float) {
        val clamped = fov.coerceIn(60f, 95f)
        player.baseFov = clamped
        _uiState.update { it.copy(baseFov = clamped) }
    }

    fun setTouchSensitivity(sens: Float) {
        _uiState.update { it.copy(touchSensitivity = sens.coerceIn(0.10f, 0.45f)) }
    }

    fun setShowTelemetry(show: Boolean) {
        _uiState.update { it.copy(showTelemetry = show) }
    }

    fun openPause(open: Boolean) {
        renderer.isPaused = open || _uiState.value.isInventoryOpen
        if (open) {
            player.moveX = 0f
            player.moveZ = 0f
            player.breakHeld = false
            player.jumpHeld = false
        }
        _uiState.update { it.copy(isPauseOpen = open) }
    }

    fun openInventory(open: Boolean, force3x3: Boolean = false) {
        val nearTable = force3x3 || (_uiState.value.telemetry.targetBlockId == ItemIds.CRAFTING_TABLE)
        if (!open) {
            returnCraftingGridToInventory()
        }
        renderer.isPaused = open || _uiState.value.isPauseOpen
        if (open) {
            player.moveX = 0f
            player.moveZ = 0f
            player.breakHeld = false
            player.jumpHeld = false
        }
        _uiState.update {
            it.copy(
                isInventoryOpen = open,
                isCrafting3x3 = if (open) nearTable else false,
                selectedSlotForMove = null,
                slots = inventory.snapshot()
            )
        }
    }

    fun onInventorySlotTap(slotIndex: Int) {
        val selected = _uiState.value.selectedSlotForMove
        if (selected == null) {
            if (!inventory.getSlot(slotIndex).isEmpty) {
                _uiState.update { it.copy(selectedSlotForMove = slotIndex) }
            }
        } else if (selected == slotIndex) {
            _uiState.update { it.copy(selectedSlotForMove = null) }
        } else {
            inventory.swapOrMergeSlots(selected, slotIndex)
            _uiState.update {
                it.copy(
                    selectedSlotForMove = null,
                    slots = inventory.snapshot()
                )
            }
        }
    }

    fun giveCreativeItem(itemId: Int) {
        if (_uiState.value.gameMode != GameMode.CREATIVE) return
        val count = if (ItemRegistry.get(itemId).miningMultiplier > 1.0f) 1 else 64
        val activeSlot = inventory.selectedHotbarIndex
        inventory.setSlot(activeSlot, ItemStack(itemId, count))
        _uiState.update { it.copy(slots = inventory.snapshot()) }
    }

    fun onCraftingGridTap(cellIndex: Int) {
        val state = _uiState.value
        val gridSize = if (state.isCrafting3x3) 3 else 2
        val maxCells = gridSize * gridSize
        if (cellIndex !in 0 until maxCells) return

        val grid = state.craftingGrid.toMutableList()
        val currentCellItem = grid[cellIndex]

        val selectedInvSlot = state.selectedSlotForMove
        if (selectedInvSlot != null) {
            val invStack = inventory.getSlot(selectedInvSlot)
            if (!invStack.isEmpty && currentCellItem == ItemIds.AIR) {
                inventory.setSlot(selectedInvSlot, ItemStack(invStack.itemId, invStack.count - 1))
                grid[cellIndex] = invStack.itemId
                val stillHas = !inventory.getSlot(selectedInvSlot).isEmpty
                updateCraftingState(grid, gridSize, if (stillHas) selectedInvSlot else null)
                return
            }
        }

        // Otherwise tap occupied crafting cell to return item to inventory
        if (currentCellItem != ItemIds.AIR) {
            inventory.addItem(currentCellItem, 1)
            grid[cellIndex] = ItemIds.AIR
            updateCraftingState(grid, gridSize, state.selectedSlotForMove)
        } else {
            // Or take 1 from active hotbar slot if nothing selected
            val hotbarIdx = inventory.selectedHotbarIndex
            val hotbarStack = inventory.getSlot(hotbarIdx)
            if (!hotbarStack.isEmpty) {
                inventory.setSlot(hotbarIdx, ItemStack(hotbarStack.itemId, hotbarStack.count - 1))
                grid[cellIndex] = hotbarStack.itemId
                updateCraftingState(grid, gridSize, state.selectedSlotForMove)
            }
        }
    }

    fun clearCraftingGrid() {
        returnCraftingGridToInventory()
        _uiState.update {
            it.copy(
                craftingGrid = List(9) { ItemIds.AIR },
                matchedRecipe = null,
                slots = inventory.snapshot()
            )
        }
    }

    fun craftFromGrid() {
        val state = _uiState.value
        val recipe = state.matchedRecipe ?: return
        val gridSize = if (state.isCrafting3x3) 3 else 2
        val nextGrid = state.craftingGrid.toMutableList()
        for (i in 0 until gridSize * gridSize) {
            nextGrid[i] = ItemIds.AIR
        }
        inventory.addItem(recipe.outputItemId, recipe.outputCount)
        updateCraftingState(nextGrid, gridSize, null)
    }

    fun quickCraftRecipe(recipe: CraftingRecipe) {
        val state = _uiState.value
        if (recipe.requiresTable3x3 && !state.isCrafting3x3) return

        // Verify all ingredients exist in inventory
        for ((itemId, needed) in recipe.ingredientsSummary) {
            if (inventory.countItem(itemId) < needed) return
        }
        for ((itemId, needed) in recipe.ingredientsSummary) {
            inventory.removeItem(itemId, needed)
        }
        inventory.addItem(recipe.outputItemId, recipe.outputCount)
        _uiState.update { it.copy(slots = inventory.snapshot()) }
    }

    private fun updateCraftingState(grid: List<Int>, gridSize: Int, nextSelected: Int?) {
        val compact = IntArray(gridSize * gridSize) { idx -> grid[idx] }
        val match = CraftingRegistry.matchGrid(compact, gridSize)
        _uiState.update {
            it.copy(
                craftingGrid = grid,
                matchedRecipe = match,
                selectedSlotForMove = nextSelected,
                slots = inventory.snapshot()
            )
        }
    }

    private fun returnCraftingGridToInventory() {
        val grid = _uiState.value.craftingGrid
        var returned = false
        for (itemId in grid) {
            if (itemId != ItemIds.AIR) {
                inventory.addItem(itemId, 1)
                returned = true
            }
        }
        if (returned) {
            _uiState.update {
                it.copy(
                    craftingGrid = List(9) { ItemIds.AIR },
                    matchedRecipe = null,
                    slots = inventory.snapshot()
                )
            }
        }
    }

    fun respawnPlayer() {
        player.respawn()
        _uiState.update {
            it.copy(
                telemetry = it.telemetry.copy(isDead = false, health = PlayerController.MAX_HEALTH)
            )
        }
    }

    fun regenerateNewWorld() {
        val newSeed = System.currentTimeMillis() and 0xFFFFFFL
        glSurfaceRef?.get()?.queueEvent {
            renderer.clearGpuChunks()
        }
        world.resetWorld(newSeed)
        if (_uiState.value.gameMode == GameMode.SURVIVAL) {
            inventory.resetForSurvivalStarter()
        } else {
            inventory.resetForCreativeStarter()
        }
        player.spawnAtWorldStart()
        world.updateStreaming(player.x, player.z, _uiState.value.renderDistance)
        renderer.isPaused = false
        _uiState.update {
            it.copy(
                worldSeed = newSeed,
                isPauseOpen = false,
                isInventoryOpen = false,
                slots = inventory.snapshot()
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        world.shutdown()
    }
}
