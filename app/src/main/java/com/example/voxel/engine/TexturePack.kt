package com.example.voxel.engine

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.abs

enum class TexturePackType(
    val title: String,
    val description: String
) {
    CLASSIC("Klasik 16x16", "Doğal piksel dokular"),
    PASTEL("Pastel 16x16", "Yumuşak sıcak tonlar"),
    RETRO_8BIT("Retro 8-Bit 16x16", "Yüksek kontrast piksel"),
    MINIMAL("Minimal 16x16", "Düz & temiz bloklar")
}

object TexturePackGenerator {
    const val TILE_SIZE = 16
    const val ATLAS_TILES_PER_ROW = 16
    const val ATLAS_SIZE = TILE_SIZE * ATLAS_TILES_PER_ROW // 256x256

    data class GeneratedPack(
        val type: TexturePackType,
        val atlasBitmap: Bitmap,
        val tileBitmaps: Map<Int, ImageBitmap>
    )

    fun buildPack(type: TexturePackType): GeneratedPack {
        val atlas = Bitmap.createBitmap(ATLAS_SIZE, ATLAS_SIZE, Bitmap.Config.ARGB_8888)
        val tileMap = HashMap<Int, ImageBitmap>(36)

        for (tileId in 0..31) {
            val pixels = generateTilePixels(tileId, type)
            val tx = (tileId % ATLAS_TILES_PER_ROW) * TILE_SIZE
            val ty = (tileId / ATLAS_TILES_PER_ROW) * TILE_SIZE
            atlas.setPixels(pixels, 0, TILE_SIZE, tx, ty, TILE_SIZE, TILE_SIZE)

            val tileBmp = Bitmap.createBitmap(TILE_SIZE, TILE_SIZE, Bitmap.Config.ARGB_8888)
            tileBmp.setPixels(pixels, 0, TILE_SIZE, 0, 0, TILE_SIZE, TILE_SIZE)
            tileMap[tileId] = tileBmp.asImageBitmap()
        }

        return GeneratedPack(type, atlas, tileMap)
    }

    private fun hash(x: Int, y: Int, seed: Int): Int {
        var h = x * 374761393 + y * 668265263 + seed * 1442695041
        h = (h xor (h ushr 13)) * 1274126177
        return abs(h xor (h ushr 16))
    }

    private fun shade(argb: Int, delta: Int): Int {
        val a = Color.alpha(argb)
        val r = (Color.red(argb) + delta).coerceIn(0, 255)
        val g = (Color.green(argb) + delta).coerceIn(0, 255)
        val b = (Color.blue(argb) + delta).coerceIn(0, 255)
        return Color.argb(a, r, g, b)
    }

    private fun mix(c1: Int, c2: Int, t: Float): Int {
        val r = (Color.red(c1) * (1f - t) + Color.red(c2) * t).toInt().coerceIn(0, 255)
        val g = (Color.green(c1) * (1f - t) + Color.green(c2) * t).toInt().coerceIn(0, 255)
        val b = (Color.blue(c1) * (1f - t) + Color.blue(c2) * t).toInt().coerceIn(0, 255)
        return Color.argb(255, r, g, b)
    }

    private fun palette(type: TexturePackType): Palette = when (type) {
        TexturePackType.CLASSIC -> Palette(
            grass = 0xFF56A844.toInt(),
            grassDark = 0xFF3E8330.toInt(),
            dirt = 0xFF7B5438.toInt(),
            stone = 0xFF7F868F.toInt(),
            cobble = 0xFF6B727A.toInt(),
            bark = 0xFF5C4028.toInt(),
            woodCore = 0xFFC59B6D.toInt(),
            planks = 0xFFBA8752.toInt(),
            leaves = 0xFF3B8A32.toInt(),
            sand = 0xFFE5D29A.toInt(),
            water = 0xBB2E77D0.toInt(),
            glassBorder = 0xFFE0F4FF.toInt(),
            glassCenter = 0x33A8E1FF,
            snow = 0xFFF3F8FF.toInt(),
            brick = 0xFFA44B3F.toInt(),
            mortar = 0xFFC2BDB5.toInt(),
            glow = 0xFFFFD166.toInt(),
            borderStrength = 0
        )
        TexturePackType.PASTEL -> Palette(
            grass = 0xFF8CD790.toInt(),
            grassDark = 0xFF72BC77.toInt(),
            dirt = 0xFFA67B60.toInt(),
            stone = 0xFFA4A9B8.toInt(),
            cobble = 0xFF8E95A6.toInt(),
            bark = 0xFF856251.toInt(),
            woodCore = 0xFFF0D4B4.toInt(),
            planks = 0xFFE2B991.toInt(),
            leaves = 0xFF70C186.toInt(),
            sand = 0xFFF7E7B8.toInt(),
            water = 0xBB64B5F6.toInt(),
            glassBorder = 0xFFFFFFFF.toInt(),
            glassCenter = 0x33D6F5FF,
            snow = 0xFFFAF9FF.toInt(),
            brick = 0xFFD67E7E.toInt(),
            mortar = 0xFFEAE2DC.toInt(),
            glow = 0xFFFFE58F.toInt(),
            borderStrength = 0
        )
        TexturePackType.RETRO_8BIT -> Palette(
            grass = 0xFF32D74B.toInt(),
            grassDark = 0xFF1F9D34.toInt(),
            dirt = 0xFF8D4E2A.toInt(),
            stone = 0xFF8F9AA5.toInt(),
            cobble = 0xFF5C6672.toInt(),
            bark = 0xFF4F2E1A.toInt(),
            woodCore = 0xFFE5B57A.toInt(),
            planks = 0xFFD98B3E.toInt(),
            leaves = 0xFF1F9D34.toInt(),
            sand = 0xFFF5D061.toInt(),
            water = 0xC81A66FF.toInt(),
            glassBorder = 0xFF7DF9FF.toInt(),
            glassCenter = 0x337DF9FF,
            snow = 0xFFFFFFFF.toInt(),
            brick = 0xFFD9383A.toInt(),
            mortar = 0xFFE5E5E5.toInt(),
            glow = 0xFFFFEA00.toInt(),
            borderStrength = 16
        )
        TexturePackType.MINIMAL -> Palette(
            grass = 0xFF66B358.toInt(),
            grassDark = 0xFF59A04C.toInt(),
            dirt = 0xFF8C6549.toInt(),
            stone = 0xFF9198A0.toInt(),
            cobble = 0xFF7D848D.toInt(),
            bark = 0xFF694B34.toInt(),
            woodCore = 0xFFD1B086.toInt(),
            planks = 0xFFC79B68.toInt(),
            leaves = 0xFF4E9A47.toInt(),
            sand = 0xFFEAD9A8.toInt(),
            water = 0xB83B82F6.toInt(),
            glassBorder = 0xFFE2E8F0.toInt(),
            glassCenter = 0x26BAE6FD,
            snow = 0xFFF8FAFC.toInt(),
            brick = 0xFFB85A4F.toInt(),
            mortar = 0xFFD6D3CD.toInt(),
            glow = 0xFFFBBF24.toInt(),
            borderStrength = 6
        )
    }

    private data class Palette(
        val grass: Int,
        val grassDark: Int,
        val dirt: Int,
        val stone: Int,
        val cobble: Int,
        val bark: Int,
        val woodCore: Int,
        val planks: Int,
        val leaves: Int,
        val sand: Int,
        val water: Int,
        val glassBorder: Int,
        val glassCenter: Int,
        val snow: Int,
        val brick: Int,
        val mortar: Int,
        val glow: Int,
        val borderStrength: Int
    )

    private fun generateTilePixels(tileId: Int, type: TexturePackType): IntArray {
        val out = IntArray(TILE_SIZE * TILE_SIZE)
        val p = palette(type)
        val noiseAmp = if (type == TexturePackType.MINIMAL) 4 else 14

        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val n = (hash(x, y, tileId * 7 + type.ordinal) % (noiseAmp * 2 + 1)) - noiseAmp
                val isBorder = (x == 0 || y == 0 || x == 15 || y == 15)
                var c = when (tileId) {
                    TileIds.GRASS_TOP -> {
                        val b = if ((hash(x, y, 11) % 4) == 0) p.grassDark else p.grass
                        shade(b, n)
                    }
                    TileIds.GRASS_SIDE -> {
                        val edge = 3 + (hash(x, 0, 17) % 3)
                        if (y < edge) shade(if (y == edge - 1) p.grassDark else p.grass, n / 2)
                        else shade(p.dirt, n)
                    }
                    TileIds.DIRT -> {
                        val speck = if (hash(x, y, 23) % 11 == 0) -18 else 0
                        shade(p.dirt, n + speck)
                    }
                    TileIds.STONE -> {
                        val streak = (hash(x / 2, y, 31) % 16) - 8
                        shade(p.stone, (n / 2) + streak)
                    }
                    TileIds.COBBLESTONE -> {
                        val seam = (y % 5 == 0) || ((x + (y / 5) * 3) % 6 == 0)
                        if (seam) shade(p.cobble, -26) else shade(p.cobble, n + 6)
                    }
                    TileIds.OAK_LOG_TOP -> {
                        val dx = abs(x - 7.5f)
                        val dy = abs(y - 7.5f)
                        val dist = maxOf(dx, dy)
                        when {
                            dist > 6.2f -> shade(p.bark, n / 2)
                            dist.toInt() % 2 == 0 -> shade(p.woodCore, -14)
                            else -> shade(p.woodCore, 6)
                        }
                    }
                    TileIds.OAK_LOG_SIDE -> {
                        val ridge = if (x % 3 == 0) -14 else 6
                        shade(p.bark, ridge + n / 2)
                    }
                    TileIds.OAK_PLANKS -> {
                        val seam = (y % 4 == 0) || (x == 0 && (y / 4) % 2 == 0) || (x == 8 && (y / 4) % 2 == 1)
                        val grain = if ((x + y * 2) % 5 == 0) -6 else 4
                        if (seam) shade(p.planks, -28) else shade(p.planks, grain + n / 3)
                    }
                    TileIds.LEAVES -> {
                        if (hash(x, y, 47) % 6 == 0) 0x00000000 // Crisp cutout holes
                        else shade(p.leaves, if ((x + y) % 3 == 0) 12 + n / 2 else -10 + n / 2)
                    }
                    TileIds.SAND -> {
                        val ripple = if ((x + y) % 4 == 0) 7 else -5
                        shade(p.sand, ripple + n / 2)
                    }
                    TileIds.WATER -> {
                        val wave = if ((x + y * 2) % 6 == 0) 20 else 0
                        shade(p.water, wave)
                    }
                    TileIds.GLASS -> {
                        val glint = (x + y == 4 || x + y == 5) && x in 2..4
                        when {
                            isBorder -> p.glassBorder
                            glint -> 0xCCFFFFFF.toInt()
                            else -> p.glassCenter
                        }
                    }
                    TileIds.COAL_ORE -> orePixel(x, y, p.stone, 0xFF22262E.toInt(), n, 51)
                    TileIds.IRON_ORE -> orePixel(x, y, p.stone, 0xFFD9B296.toInt(), n, 53)
                    TileIds.GOLD_ORE -> orePixel(x, y, p.stone, 0xFFFACC15.toInt(), n, 59)
                    TileIds.DIAMOND_ORE -> orePixel(x, y, p.stone, 0xFF38BDF8.toInt(), n, 61)
                    TileIds.BEDROCK -> {
                        val v = hash(x, y, 67) % 45
                        Color.argb(255, 28 + v, 30 + v, 36 + v)
                    }
                    TileIds.BRICKS -> {
                        val mortarLine = (y % 4 == 0) || ((x + (y / 4) * 4) % 8 == 0)
                        if (mortarLine) p.mortar else shade(p.brick, n / 2)
                    }
                    TileIds.STONE_BRICKS -> {
                        val line = (y % 8 == 0) || ((x + (y / 8) * 8) % 16 == 0)
                        if (line) shade(p.stone, -30) else shade(p.stone, n / 2 + 8)
                    }
                    TileIds.CRAFTING_TABLE_TOP -> {
                        if (isBorder) shade(p.bark, -8)
                        else if ((x in listOf(5, 10)) || (y in listOf(5, 10))) shade(p.bark, -18)
                        else shade(p.planks, n / 3 + 6)
                    }
                    TileIds.CRAFTING_TABLE_SIDE -> {
                        if (y < 3 || isBorder) shade(p.planks, -10)
                        else if (x in 4..6 && y in 5..12) 0xFF94A3B8.toInt() // Tool silhouette
                        else if (x in 9..11 && y in 6..11) 0xFF64748B.toInt()
                        else shade(p.planks, n / 3)
                    }
                    TileIds.GLOW_LANTERN -> {
                        val dx = abs(x - 7.5f)
                        val dy = abs(y - 7.5f)
                        val d = maxOf(dx, dy)
                        when {
                            isBorder -> shade(p.bark, -12)
                            d < 4.0f -> 0xFFFFF8DC.toInt()
                            d < 6.0f -> p.glow
                            else -> shade(p.glow, -35)
                        }
                    }
                    TileIds.SNOW_TOP -> shade(p.snow, n / 3)
                    TileIds.SNOW_SIDE -> {
                        val edge = 4 + (hash(x, 0, 73) % 2)
                        if (y < edge) shade(p.snow, n / 4) else shade(p.dirt, n)
                    }
                    TileIds.SANDSTONE -> {
                        val band = if (y % 4 == 0) -14 else 4
                        shade(p.sand, band + n / 3)
                    }
                    // Item sprites (transparent background 16x16)
                    TileIds.STICK -> drawStick(x, y, p.planks)
                    TileIds.COAL -> drawGemOrOre(x, y, 0xFF262A33.toInt(), 0xFF475569.toInt())
                    TileIds.IRON_INGOT -> drawIngot(x, y, 0xFFE2E8F0.toInt(), 0xFF94A3B8.toInt())
                    TileIds.DIAMOND -> drawGemOrOre(x, y, 0xFF38BDF8.toInt(), 0xFFBAE6FD.toInt())
                    TileIds.WOOD_PICKAXE -> drawPickaxe(x, y, p.planks, p.bark)
                    TileIds.STONE_PICKAXE -> drawPickaxe(x, y, p.stone, p.bark)
                    TileIds.IRON_PICKAXE -> drawPickaxe(x, y, 0xFFE2E8F0.toInt(), p.bark)
                    else -> Color.MAGENTA
                }

                if (tileId <= TileIds.SANDSTONE && tileId != TileIds.WATER && tileId != TileIds.GLASS && tileId != TileIds.LEAVES) {
                    if (isBorder && p.borderStrength > 0) {
                        c = shade(c, -p.borderStrength)
                    }
                }
                out[y * TILE_SIZE + x] = c
            }
        }
        return out
    }

    private fun orePixel(x: Int, y: Int, base: Int, oreColor: Int, n: Int, seed: Int): Int {
        val isOre = (x in 2..13 && y in 2..13) && (hash(x / 2, y / 2, seed) % 5 == 0) && (hash(x, y, seed + 1) % 2 == 0)
        return if (isOre) shade(oreColor, n / 3) else shade(base, n)
    }

    private fun drawStick(x: Int, y: Int, wood: Int): Int {
        if (x in 3..12 && abs((15 - x) - y) <= 1 && (x + y >= 14 && x + y <= 17 || x == y)) {
            // Diagonal stick from bottom-left to top-right
        }
        return if (x in 3..12 && abs(x - (15 - y)) == 0 || (x in 4..11 && x - (15 - y) == 1)) {
            if (x - (15 - y) == 0) wood else shade(wood, -28)
        } else 0x00000000
    }

    private fun drawGemOrOre(x: Int, y: Int, main: Int, hi: Int): Int {
        val dx = abs(x - 7.5f)
        val dy = abs(y - 7.5f)
        return when {
            dx + dy <= 4.5f && x < 7 && y < 7 -> hi
            dx + dy <= 5.5f -> main
            dx + dy <= 6.5f -> shade(main, -40)
            else -> 0x00000000
        }
    }

    private fun drawIngot(x: Int, y: Int, light: Int, dark: Int): Int {
        return if (y in 5..10 && x in 3..12) {
            when {
                y == 5 || y == 10 || x == 3 || x == 12 -> dark
                y <= 7 -> light
                else -> mix(light, dark, 0.45f)
            }
        } else 0x00000000
    }

    private fun drawPickaxe(x: Int, y: Int, headColor: Int, handleColor: Int): Int {
        val onHead = (y == 3 && x in 5..11) || (y == 4 && x in 4..12) || (x == 12 && y in 4..10) || (x == 11 && y in 3..8)
        val onHandle = (x in 3..10 && abs(x - (15 - y)) == 0)
        return when {
            onHead -> if (x == 12 || y == 3) shade(headColor, 18) else headColor
            onHandle -> handleColor
            else -> 0x00000000
        }
    }
}
