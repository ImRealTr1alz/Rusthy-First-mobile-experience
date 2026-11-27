package com.example.voxel.ui

import android.opengl.GLSurfaceView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.South
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CrimsonHealth
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ObsidianHudBorder
import com.example.ui.theme.ObsidianHudGlass
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SlotEmptyBg
import com.example.ui.theme.SlotSelectedBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.voxel.VoxelViewModel
import com.example.voxel.engine.GameMode
import com.example.voxel.engine.Inventory
import com.example.voxel.engine.ItemIds
import com.example.voxel.engine.ItemRegistry
import com.example.voxel.engine.ItemStack

@Composable
fun VoxelGameScreen(viewModel: VoxelViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }

    DisposableEffect(lifecycleOwner, glViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> glViewRef?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. OpenGL ES 3.0 Voxel Viewport
        AndroidView(
            factory = { context ->
                GLSurfaceView(context).apply {
                    setEGLContextClientVersion(3)
                    preserveEGLContextOnPause = true
                    setRenderer(viewModel.renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glViewRef = this
                    viewModel.attachGlSurface(this)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Full-Screen Camera Look Drag Layer (behind HUD widgets)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("camera_look_surface")
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var prevPos = down.position
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) break
                            val delta = change.position - prevPos
                            prevPos = change.position
                            if (delta.x != 0f || delta.y != 0f) {
                                viewModel.addLookDelta(delta.x, delta.y)
                                change.consume()
                            }
                        }
                    }
                }
        )

        // 3. Center Crosshair + Radial Mining Progress Ring
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CrosshairWithProgress(progress = state.telemetry.breakProgress)

            if (state.telemetry.targetBlockId == ItemIds.CRAFTING_TABLE) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianHudGlass,
                    border = BorderStroke(1.dp, AmberAccent),
                    modifier = Modifier
                        .padding(top = 84.dp)
                        .clickable { viewModel.openInventory(true, force3x3 = true) }
                        .testTag("open_crafting_table_chip")
                ) {
                    Text(
                        text = stringResource(R.string.hud_crafting_table_prompt),
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // 4. Safe-Area HUD Overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            // Top-Left: Telemetry & Survival Health Hearts
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (state.showTelemetry) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianHudGlass,
                        border = BorderStroke(1.dp, ObsidianHudBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.hud_fps_format, state.telemetry.fps),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.telemetry.fps >= 45) EmeraldPrimary else AmberAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${state.telemetry.x}, ${state.telemetry.y}, ${state.telemetry.z}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = state.telemetry.biomeName,
                                style = MaterialTheme.typography.labelSmall,
                                color = SkyAccent
                            )
                            Text(
                                text = stringResource(R.string.hud_fov_format, state.telemetry.currentFov),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ObsidianHudGlass,
                        border = BorderStroke(
                            1.dp,
                            if (state.gameMode == GameMode.CREATIVE) AmberAccent else EmeraldPrimary
                        )
                    ) {
                        Text(
                            text = if (state.gameMode == GameMode.CREATIVE) {
                                stringResource(R.string.mode_creative)
                            } else {
                                stringResource(R.string.mode_survival)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.gameMode == GameMode.CREATIVE) AmberAccent else EmeraldPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    if (state.telemetry.isFlying) {
                        StateBadge(stringResource(R.string.hud_flying_badge), SkyAccent)
                    }
                    if (state.telemetry.isCrouching) {
                        StateBadge(stringResource(R.string.hud_crouching_badge), AmberAccent)
                    }
                    if (state.telemetry.isSprinting) {
                        StateBadge(stringResource(R.string.hud_sprint_badge), EmeraldPrimary)
                    }
                }

                if (state.gameMode == GameMode.SURVIVAL) {
                    SurvivalHeartsRow(health = state.telemetry.health)
                }
            }

            // Top-Right: Quick Mode Toggle, Sprint Toggle, Pause/Settings
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HudPillButton(
                    icon = Icons.Rounded.DirectionsRun,
                    label = stringResource(R.string.action_sprint),
                    isActive = state.telemetry.isSprinting,
                    activeColor = EmeraldPrimary,
                    onClick = { viewModel.toggleSprint() },
                    testTag = "sprint_toggle_button"
                )
                HudPillButton(
                    icon = Icons.Rounded.Height,
                    label = if (state.gameMode == GameMode.CREATIVE) {
                        stringResource(R.string.mode_creative)
                    } else {
                        stringResource(R.string.mode_survival)
                    },
                    isActive = state.gameMode == GameMode.CREATIVE,
                    activeColor = AmberAccent,
                    onClick = { viewModel.toggleGameModeQuick() },
                    testTag = "mode_quick_toggle_button"
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianHudGlass,
                    border = BorderStroke(1.dp, ObsidianHudBorder),
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { viewModel.openPause(true) }
                        .testTag("pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_pause_button),
                            tint = TextPrimary
                        )
                    }
                }
            }

            // Bottom-Left: Virtual Joystick
            VirtualJoystick(
                size = 128.dp,
                onMove = { nx, nz -> viewModel.setJoystickInput(nx, nz) },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 6.dp, start = 4.dp)
            )

            // Bottom-Center: Selected Item Label + 9-Slot Hotbar + Bag/Craft Button
            Column(
                modifier = Modifier.align(Alignment.BottomCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val selectedStack = state.slots.getOrElse(state.selectedHotbarIndex) { ItemStack() }
                if (!selectedStack.isEmpty) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ObsidianHudGlass
                    ) {
                        Text(
                            text = ItemRegistry.get(selectedStack.itemId).name,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianHudGlass,
                    border = BorderStroke(1.dp, ObsidianHudBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (idx in 0 until Inventory.HOTBAR_SIZE) {
                            val stack = state.slots.getOrElse(idx) { ItemStack() }
                            val isSelected = idx == state.selectedHotbarIndex
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) EmeraldPrimary.copy(alpha = 0.18f) else SlotEmptyBg)
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) SlotSelectedBorder else ObsidianHudBorder,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { viewModel.selectHotbar(idx) }
                                    .testTag("hotbar_slot_$idx"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!stack.isEmpty) {
                                    PixelItemIcon(stack.itemId, state.tileIcons, size = 26.dp)
                                    if (state.gameMode == GameMode.SURVIVAL && stack.count > 1) {
                                        Text(
                                            text = "${stack.count}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(end = 3.dp, bottom = 1.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Bag / Crafting Button
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(AmberAccent.copy(alpha = 0.2f))
                                .border(1.dp, AmberAccent, RoundedCornerShape(8.dp))
                                .clickable { viewModel.openInventory(true) }
                                .testTag("open_inventory_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GridView,
                                contentDescription = stringResource(R.string.cd_inventory_button),
                                tint = AmberAccent
                            )
                        }
                    }
                }
            }

            // Bottom-Right: Break, Place, Jump, Crouch, Fly Ergonomic Cluster
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 4.dp, end = 4.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Upper row: Fly (Creative) + Crouch
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.gameMode == GameMode.CREATIVE) {
                        HudActionTapButton(
                            icon = Icons.Rounded.Flight,
                            label = stringResource(R.string.action_fly),
                            isActive = state.telemetry.isFlying,
                            activeColor = SkyAccent,
                            size = 50.dp,
                            onClick = { viewModel.toggleFly() },
                            testTag = "fly_button"
                        )
                    }
                    HudActionTapButton(
                        icon = Icons.Rounded.South,
                        label = stringResource(R.string.action_crouch),
                        isActive = state.telemetry.isCrouching,
                        activeColor = AmberAccent,
                        size = 50.dp,
                        onClick = { viewModel.toggleCrouch() },
                        testTag = "crouch_button"
                    )
                }

                // Lower row: Break (hold) + Place (tap) + Jump (hold)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    HoldableCircleButton(
                        icon = Icons.Rounded.Build,
                        label = stringResource(R.string.action_break),
                        accent = CrimsonHealth,
                        size = 58.dp,
                        onHoldChanged = { viewModel.setBreakHeld(it) },
                        testTag = "break_button"
                    )
                    HudActionTapButton(
                        icon = Icons.Rounded.Add,
                        label = stringResource(R.string.action_place),
                        isActive = false,
                        activeColor = EmeraldPrimary,
                        size = 58.dp,
                        onClick = { viewModel.triggerPlace() },
                        testTag = "place_button"
                    )
                    HoldableCircleButton(
                        icon = Icons.Rounded.ArrowUpward,
                        label = stringResource(R.string.action_jump),
                        accent = EmeraldPrimary,
                        size = 62.dp,
                        onHoldChanged = { viewModel.setJumpHeld(it) },
                        testTag = "jump_button"
                    )
                }
            }
        }

        // 5. Inventory & Crafting Overlay
        AnimatedVisibility(
            visible = state.isInventoryOpen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            InventoryCraftingOverlay(
                state = state,
                onClose = { viewModel.openInventory(false) },
                onSlotTap = { viewModel.onInventorySlotTap(it) },
                onGiveCreativeItem = { viewModel.giveCreativeItem(it) },
                onCraftingCellTap = { viewModel.onCraftingGridTap(it) },
                onCraftFromGrid = { viewModel.craftFromGrid() },
                onClearCraftingGrid = { viewModel.clearCraftingGrid() },
                onQuickCraftRecipe = { viewModel.quickCraftRecipe(it) }
            )
        }

        // 6. Pause & Settings Overlay
        AnimatedVisibility(
            visible = state.isPauseOpen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            PauseSettingsOverlay(
                state = state,
                onClose = { viewModel.openPause(false) },
                onSelectGameMode = { viewModel.setGameMode(it) },
                onSelectTexturePack = { viewModel.selectTexturePack(it) },
                onRenderDistanceChange = { viewModel.setRenderDistance(it) },
                onBaseFovChange = { viewModel.setBaseFov(it) },
                onSensitivityChange = { viewModel.setTouchSensitivity(it) },
                onShowTelemetryChange = { viewModel.setShowTelemetry(it) },
                onNewWorld = { viewModel.regenerateNewWorld() }
            )
        }

        // 7. Survival Respawn Overlay
        if (state.telemetry.isDead) {
            DeathOverlay(onRespawn = { viewModel.respawnPlayer() })
        }
    }
}

@Composable
private fun CrosshairWithProgress(progress: Float) {
    Canvas(modifier = Modifier.size(44.dp)) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val arm = 8.dp.toPx()
        val stroke = 2.dp.toPx()

        drawLine(Color.White.copy(alpha = 0.88f), c - Offset(arm, 0f), c + Offset(arm, 0f), strokeWidth = stroke)
        drawLine(Color.White.copy(alpha = 0.88f), c - Offset(0f, arm), c + Offset(0f, arm), strokeWidth = stroke)

        if (progress > 0.01f) {
            val r = 17.dp.toPx()
            drawArc(
                color = EmeraldPrimary,
                startAngle = -90f,
                sweepAngle = progress.coerceIn(0f, 1f) * 360f,
                useCenter = false,
                topLeft = Offset(c.x - r, c.y - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun SurvivalHeartsRow(health: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in 0 until 10) {
            val filled = health >= (i + 1) * 2
            Icon(
                imageVector = if (filled) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = stringResource(R.string.cd_heart_icon),
                tint = if (filled) CrimsonHealth else Color.White.copy(alpha = 0.4f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun StateBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.22f),
        border = BorderStroke(1.dp, color)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun HudPillButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isActive) activeColor.copy(alpha = 0.24f) else ObsidianHudGlass,
        border = BorderStroke(1.dp, if (isActive) activeColor else ObsidianHudBorder),
        modifier = Modifier
            .height(48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) activeColor else TextPrimary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) activeColor else TextPrimary
            )
        }
    }
}

@Composable
private fun HudActionTapButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    activeColor: Color,
    size: Dp,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = CircleShape,
        color = if (isActive) activeColor.copy(alpha = 0.28f) else ObsidianHudGlass,
        border = BorderStroke(1.5.dp, if (isActive) activeColor else ObsidianHudBorder),
        modifier = Modifier
            .size(size)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) activeColor else TextPrimary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isActive) activeColor else TextSecondary
            )
        }
    }
}

@Composable
private fun HoldableCircleButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    size: Dp,
    onHoldChanged: (Boolean) -> Unit,
    testTag: String
) {
    var pressed by remember { mutableStateOf(false) }

    Surface(
        shape = CircleShape,
        color = if (pressed) accent.copy(alpha = 0.34f) else ObsidianHudGlass,
        border = BorderStroke(1.5.dp, if (pressed) accent else ObsidianHudBorder),
        modifier = Modifier
            .size(size)
            .testTag(testTag)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onHoldChanged(true)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            pressed = false
                            onHoldChanged(false)
                            break
                        }
                        change.consume()
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (pressed) accent else TextPrimary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (pressed) accent else TextSecondary
            )
        }
    }
}
