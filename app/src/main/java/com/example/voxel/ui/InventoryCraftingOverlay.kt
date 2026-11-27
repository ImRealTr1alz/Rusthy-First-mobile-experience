package com.example.voxel.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianHudBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.SlotEmptyBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.voxel.VoxelUiState
import com.example.voxel.engine.CraftingRecipe
import com.example.voxel.engine.CraftingRegistry
import com.example.voxel.engine.GameMode
import com.example.voxel.engine.Inventory
import com.example.voxel.engine.ItemIds
import com.example.voxel.engine.ItemRegistry
import com.example.voxel.engine.ItemStack

@Composable
fun PixelItemIcon(
    itemId: Int,
    tileIcons: Map<Int, ImageBitmap>,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    if (itemId == ItemIds.AIR) return
    val def = ItemRegistry.get(itemId)
    val bmp = tileIcons[def.iconTile]
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = def.name,
            filterQuality = FilterQuality.None,
            contentScale = ContentScale.FillBounds,
            modifier = modifier.size(size)
        )
    }
}

@Composable
fun InventoryCraftingOverlay(
    state: VoxelUiState,
    onClose: () -> Unit,
    onSlotTap: (Int) -> Unit,
    onGiveCreativeItem: (Int) -> Unit,
    onCraftingCellTap: (Int) -> Unit,
    onCraftFromGrid: () -> Unit,
    onClearCraftingGrid: () -> Unit,
    onQuickCraftRecipe: (CraftingRecipe) -> Unit
) {
    BackHandler { onClose() }

    var showCreativeCatalog by remember(state.gameMode) {
        mutableStateOf(state.gameMode == GameMode.CREATIVE)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("inventory_modal"),
            shape = RoundedCornerShape(16.dp),
            color = ObsidianSurface,
            border = BorderStroke(1.dp, ObsidianHudBorder),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (showCreativeCatalog) {
                                stringResource(R.string.inv_title_creative)
                            } else {
                                stringResource(R.string.inv_title_backpack)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        if (state.gameMode == GameMode.CREATIVE) {
                            FilterChip(
                                selected = !showCreativeCatalog,
                                onClick = { showCreativeCatalog = false },
                                label = { Text(stringResource(R.string.inv_tab_backpack)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldPrimary.copy(alpha = 0.22f),
                                    selectedLabelColor = EmeraldPrimary
                                ),
                                modifier = Modifier.testTag("tab_backpack")
                            )
                            FilterChip(
                                selected = showCreativeCatalog,
                                onClick = { showCreativeCatalog = true },
                                label = { Text(stringResource(R.string.inv_tab_creative)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AmberAccent.copy(alpha = 0.22f),
                                    selectedLabelColor = AmberAccent
                                ),
                                modifier = Modifier.testTag("tab_creative_catalog")
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.inv_hint_tap),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("close_inventory_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.inv_close),
                                tint = TextPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Split Landscape Body
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // LEFT PANE: 36-Slot Inventory OR Creative Block Catalog
                    Surface(
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight(),
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, ObsidianHudBorder)
                    ) {
                        if (showCreativeCatalog) {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 56.dp),
                                contentPadding = PaddingValues(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(ItemRegistry.creativeCatalog, key = { it.id }) { item ->
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(ObsidianSurfaceElevated)
                                            .border(1.dp, ObsidianHudBorder, RoundedCornerShape(8.dp))
                                            .clickable { onGiveCreativeItem(item.id) }
                                            .testTag("creative_item_${item.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            PixelItemIcon(item.id, state.tileIcons, size = 28.dp)
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                // Backpack rows (9..35)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    for (row in 0 until 3) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            for (col in 0 until 9) {
                                                val idx = Inventory.HOTBAR_SIZE + row * 9 + col
                                                val stack = state.slots.getOrElse(idx) { ItemStack() }
                                                InventoryGridSlot(
                                                    stack = stack,
                                                    tileIcons = state.tileIcons,
                                                    isSelected = state.selectedSlotForMove == idx,
                                                    isHotbar = false,
                                                    onClick = { onSlotTap(idx) },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("inv_slot_$idx")
                                                )
                                            }
                                        }
                                    }
                                }

                                // Hotbar row (0..8)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    for (col in 0 until 9) {
                                        val stack = state.slots.getOrElse(col) { ItemStack() }
                                        InventoryGridSlot(
                                            stack = stack,
                                            tileIcons = state.tileIcons,
                                            isSelected = state.selectedSlotForMove == col,
                                            isHotbar = true,
                                            onClick = { onSlotTap(col) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("inv_hotbar_slot_$col")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // RIGHT PANE: Interactive Crafting Grid + Quick Recipe Book
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, ObsidianHudBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Crafting Grid
                            val gridSize = if (state.isCrafting3x3) 3 else 2
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (state.isCrafting3x3) {
                                        stringResource(R.string.craft_title_3x3)
                                    } else {
                                        stringResource(R.string.craft_title_2x2)
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (state.isCrafting3x3) AmberAccent else EmeraldPrimary
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        for (ry in 0 until gridSize) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                for (rx in 0 until gridSize) {
                                                    val cellIdx = ry * gridSize + rx
                                                    val cellItem = state.craftingGrid.getOrElse(cellIdx) { ItemIds.AIR }
                                                    Box(
                                                        modifier = Modifier
                                                            .size(44.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(SlotEmptyBg)
                                                            .border(1.dp, ObsidianHudBorder, RoundedCornerShape(8.dp))
                                                            .clickable { onCraftingCellTap(cellIdx) }
                                                            .testTag("craft_cell_$cellIdx"),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        PixelItemIcon(cellItem, state.tileIcons, size = 26.dp)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Icon(
                                        imageVector = Icons.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = TextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )

                                    val matched = state.matchedRecipe
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (matched != null) EmeraldPrimary.copy(alpha = 0.2f)
                                                else SlotEmptyBg
                                            )
                                            .border(
                                                width = 1.5.dp,
                                                color = if (matched != null) EmeraldPrimary else ObsidianHudBorder,
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable(enabled = matched != null) { onCraftFromGrid() }
                                            .testTag("craft_output_slot"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (matched != null) {
                                            PixelItemIcon(matched.outputItemId, state.tileIcons, size = 30.dp)
                                            if (matched.outputCount > 1) {
                                                Text(
                                                    text = "${matched.outputCount}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(3.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedButton(
                                        onClick = onClearCraftingGrid,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .testTag("craft_clear_button"),
                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteSweep,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.craft_clear_grid),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                    Button(
                                        onClick = onCraftFromGrid,
                                        enabled = state.matchedRecipe != null,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = EmeraldPrimary,
                                            contentColor = ObsidianBg
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .testTag("craft_execute_button"),
                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.craft_do_craft),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // Quick Recipe Book
                            Column(
                                modifier = Modifier
                                    .weight(1.05f)
                                    .fillMaxHeight()
                            ) {
                                Text(
                                    text = stringResource(R.string.craft_recipes_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Spacer(Modifier.height(6.dp))
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(CraftingRegistry.recipes, key = { it.id }) { recipe ->
                                        val hasTable = !recipe.requiresTable3x3 || state.isCrafting3x3
                                        val hasMaterials = recipe.ingredientsSummary.all { (id, count) ->
                                            state.slots.filter { it.itemId == id }.sumOf { it.count } >= count
                                        }
                                        val canCraft = hasTable && hasMaterials

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (canCraft) EmeraldPrimary.copy(alpha = 0.14f)
                                                    else ObsidianSurfaceElevated
                                                )
                                                .border(
                                                    1.dp,
                                                    if (canCraft) EmeraldPrimary else ObsidianHudBorder,
                                                    RoundedCornerShape(8.dp)
                                                )
                                                .clickable(enabled = canCraft) {
                                                    onQuickCraftRecipe(recipe)
                                                }
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                                .testTag("recipe_${recipe.id}"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            PixelItemIcon(recipe.outputItemId, state.tileIcons, size = 24.dp)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${recipe.title} x${recipe.outputCount}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (canCraft) TextPrimary else TextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val reqText = if (!hasTable) {
                                                    stringResource(R.string.craft_need_table)
                                                } else {
                                                    recipe.ingredientsSummary.joinToString(" + ") { (id, c) ->
                                                        "${ItemRegistry.get(id).name} x$c"
                                                    }
                                                }
                                                Text(
                                                    text = reqText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (!hasTable) AmberAccent else TextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InventoryGridSlot(
    stack: ItemStack,
    tileIcons: Map<Int, ImageBitmap>,
    isSelected: Boolean,
    isHotbar: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isHotbar) ObsidianSurfaceElevated else SlotEmptyBg)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) EmeraldPrimary else ObsidianHudBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (!stack.isEmpty) {
            PixelItemIcon(stack.itemId, tileIcons, size = 26.dp)
            if (stack.count > 1) {
                Text(
                    text = "${stack.count}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 4.dp, bottom = 2.dp)
                )
            }
        }
    }
}
