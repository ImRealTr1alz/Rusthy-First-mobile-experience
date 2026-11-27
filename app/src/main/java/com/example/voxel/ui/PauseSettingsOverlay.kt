package com.example.voxel.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CrimsonHealth
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianHudBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.voxel.VoxelUiState
import com.example.voxel.engine.GameMode
import com.example.voxel.engine.ItemIds
import com.example.voxel.engine.TexturePackGenerator
import com.example.voxel.engine.TexturePackType
import kotlin.math.roundToInt

@Composable
fun PauseSettingsOverlay(
    state: VoxelUiState,
    onClose: () -> Unit,
    onSelectGameMode: (GameMode) -> Unit,
    onSelectTexturePack: (TexturePackType) -> Unit,
    onRenderDistanceChange: (Int) -> Unit,
    onBaseFovChange: (Float) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onShowTelemetryChange: (Boolean) -> Unit,
    onNewWorld: () -> Unit
) {
    BackHandler { onClose() }

    // Pre-generate tiny 16x16 preview icons for all 4 packs once
    val packPreviews = remember {
        TexturePackType.entries.associateWith { packType ->
            TexturePackGenerator.buildPack(packType).tileBitmaps
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("pause_settings_modal"),
            shape = RoundedCornerShape(16.dp),
            color = ObsidianSurface,
            border = BorderStroke(1.dp, ObsidianHudBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.menu_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onClose,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier.testTag("resume_game_button")
                        ) {
                            Text(
                                text = stringResource(R.string.menu_resume),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("close_pause_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = TextPrimary)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // LEFT: Mode, Sliders & World Controls
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, ObsidianHudBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Game Mode selector
                            Text(
                                text = stringResource(R.string.menu_game_mode),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = state.gameMode == GameMode.SURVIVAL,
                                    onClick = { onSelectGameMode(GameMode.SURVIVAL) },
                                    label = { Text(stringResource(R.string.mode_survival)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldPrimary.copy(alpha = 0.25f),
                                        selectedLabelColor = EmeraldPrimary
                                    ),
                                    modifier = Modifier.testTag("mode_survival_chip")
                                )
                                FilterChip(
                                    selected = state.gameMode == GameMode.CREATIVE,
                                    onClick = { onSelectGameMode(GameMode.CREATIVE) },
                                    label = { Text(stringResource(R.string.mode_creative)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AmberAccent.copy(alpha = 0.25f),
                                        selectedLabelColor = AmberAccent
                                    ),
                                    modifier = Modifier.testTag("mode_creative_chip")
                                )
                            }

                            // Render Distance slider (Culling & Performance)
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(R.string.menu_render_distance),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "${state.renderDistance} chunk",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldPrimary
                                    )
                                }
                                Slider(
                                    value = state.renderDistance.toFloat(),
                                    onValueChange = { onRenderDistanceChange(it.roundToInt()) },
                                    valueRange = 2f..8f,
                                    steps = 5,
                                    colors = SliderDefaults.colors(
                                        thumbColor = EmeraldPrimary,
                                        activeTrackColor = EmeraldPrimary
                                    ),
                                    modifier = Modifier.testTag("render_distance_slider")
                                )
                            }

                            // Base FOV slider
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(R.string.menu_fov),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "${state.baseFov.roundToInt()}°",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldPrimary
                                    )
                                }
                                Slider(
                                    value = state.baseFov,
                                    onValueChange = { onBaseFovChange(it) },
                                    valueRange = 60f..95f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = EmeraldPrimary,
                                        activeTrackColor = EmeraldPrimary
                                    ),
                                    modifier = Modifier.testTag("base_fov_slider")
                                )
                            }

                            // Touch Sensitivity slider
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(R.string.menu_sensitivity),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "${(state.touchSensitivity * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldPrimary
                                    )
                                }
                                Slider(
                                    value = state.touchSensitivity,
                                    onValueChange = { onSensitivityChange(it) },
                                    valueRange = 0.10f..0.45f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = EmeraldPrimary,
                                        activeTrackColor = EmeraldPrimary
                                    ),
                                    modifier = Modifier.testTag("sensitivity_slider")
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.menu_show_fps),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                                Switch(
                                    checked = state.showTelemetry,
                                    onCheckedChange = onShowTelemetryChange,
                                    colors = SwitchDefaults.colors(checkedTrackColor = EmeraldPrimary),
                                    modifier = Modifier.testTag("telemetry_switch")
                                )
                            }

                            OutlinedButton(
                                onClick = onNewWorld,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("new_world_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("${stringResource(R.string.menu_new_world)} (#${state.worldSeed})")
                            }
                        }
                    }

                    // RIGHT: 16x16 Texture Pack Selector
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, ObsidianHudBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.menu_texture_pack),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            TexturePackType.entries.forEach { pack ->
                                val selected = state.texturePack == pack
                                val icons = packPreviews[pack].orEmpty()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (selected) EmeraldPrimary.copy(alpha = 0.16f)
                                            else ObsidianSurfaceElevated
                                        )
                                        .border(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) EmeraldPrimary else ObsidianHudBorder,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { onSelectTexturePack(pack) }
                                        .padding(10.dp)
                                        .testTag("texture_pack_${pack.name.lowercase()}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pack.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (selected) EmeraldPrimary else TextPrimary
                                        )
                                        Text(
                                            text = pack.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        PixelItemIcon(ItemIds.GRASS, icons, size = 24.dp)
                                        PixelItemIcon(ItemIds.OAK_PLANKS, icons, size = 24.dp)
                                        PixelItemIcon(ItemIds.DIAMOND_ORE, icons, size = 24.dp)
                                        PixelItemIcon(ItemIds.BRICKS, icons, size = 24.dp)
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
fun DeathOverlay(
    onRespawn: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA3B0A0A)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ObsidianSurface,
            border = BorderStroke(1.dp, CrimsonHealth)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.menu_died_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = CrimsonHealth
                )
                Text(
                    text = stringResource(R.string.menu_died_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Button(
                    onClick = onRespawn,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = ObsidianBg
                    ),
                    modifier = Modifier.testTag("respawn_button")
                ) {
                    Text(
                        text = stringResource(R.string.menu_respawn),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
