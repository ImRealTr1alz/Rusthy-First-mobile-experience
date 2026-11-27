package com.example.voxel.engine

data class CraftingRecipe(
    val id: String,
    val title: String,
    val width: Int,
    val height: Int,
    val pattern: IntArray, // row-major length = width * height, 0 = empty
    val outputItemId: Int,
    val outputCount: Int,
    val requiresTable3x3: Boolean = (width > 2 || height > 2)
) {
    val ingredientsSummary: List<Pair<Int, Int>> by lazy {
        val counts = LinkedHashMap<Int, Int>()
        for (id in pattern) {
            if (id != ItemIds.AIR) {
                counts[id] = (counts[id] ?: 0) + 1
            }
        }
        counts.entries.map { it.key to it.value }
    }
}

object CraftingRegistry {
    val recipes: List<CraftingRecipe> = listOf(
        CraftingRecipe(
            id = "oak_planks",
            title = "Meşe Tahtası",
            width = 1,
            height = 1,
            pattern = intArrayOf(ItemIds.OAK_LOG),
            outputItemId = ItemIds.OAK_PLANKS,
            outputCount = 4
        ),
        CraftingRecipe(
            id = "sticks",
            title = "Çubuk",
            width = 1,
            height = 2,
            pattern = intArrayOf(
                ItemIds.OAK_PLANKS,
                ItemIds.OAK_PLANKS
            ),
            outputItemId = ItemIds.STICK,
            outputCount = 4
        ),
        CraftingRecipe(
            id = "crafting_table",
            title = "Üretim Masası",
            width = 2,
            height = 2,
            pattern = intArrayOf(
                ItemIds.OAK_PLANKS, ItemIds.OAK_PLANKS,
                ItemIds.OAK_PLANKS, ItemIds.OAK_PLANKS
            ),
            outputItemId = ItemIds.CRAFTING_TABLE,
            outputCount = 1
        ),
        CraftingRecipe(
            id = "glow_lantern",
            title = "Işık Feneri",
            width = 1,
            height = 2,
            pattern = intArrayOf(
                ItemIds.COAL,
                ItemIds.STICK
            ),
            outputItemId = ItemIds.GLOW_LANTERN,
            outputCount = 4
        ),
        CraftingRecipe(
            id = "stone_bricks",
            title = "Taş Tuğla",
            width = 2,
            height = 2,
            pattern = intArrayOf(
                ItemIds.COBBLESTONE, ItemIds.COBBLESTONE,
                ItemIds.COBBLESTONE, ItemIds.COBBLESTONE
            ),
            outputItemId = ItemIds.STONE_BRICKS,
            outputCount = 4
        ),
        CraftingRecipe(
            id = "sandstone",
            title = "Kum Taşı",
            width = 2,
            height = 2,
            pattern = intArrayOf(
                ItemIds.SAND, ItemIds.SAND,
                ItemIds.SAND, ItemIds.SAND
            ),
            outputItemId = ItemIds.SANDSTONE,
            outputCount = 4
        ),
        CraftingRecipe(
            id = "bricks",
            title = "Tuğla",
            width = 2,
            height = 2,
            pattern = intArrayOf(
                ItemIds.DIRT, ItemIds.COBBLESTONE,
                ItemIds.COBBLESTONE, ItemIds.DIRT
            ),
            outputItemId = ItemIds.BRICKS,
            outputCount = 4
        ),
        CraftingRecipe(
            id = "smelt_iron",
            title = "Demir Külçesi",
            width = 2,
            height = 1,
            pattern = intArrayOf(ItemIds.IRON_ORE, ItemIds.COAL),
            outputItemId = ItemIds.IRON_INGOT,
            outputCount = 2
        ),
        CraftingRecipe(
            id = "glass",
            title = "Cam",
            width = 2,
            height = 1,
            pattern = intArrayOf(ItemIds.SAND, ItemIds.COAL),
            outputItemId = ItemIds.GLASS,
            outputCount = 4
        ),
        CraftingRecipe(
            id = "wood_pickaxe",
            title = "Tahta Kazma",
            width = 3,
            height = 3,
            pattern = intArrayOf(
                ItemIds.OAK_PLANKS, ItemIds.OAK_PLANKS, ItemIds.OAK_PLANKS,
                ItemIds.AIR, ItemIds.STICK, ItemIds.AIR,
                ItemIds.AIR, ItemIds.STICK, ItemIds.AIR
            ),
            outputItemId = ItemIds.WOOD_PICKAXE,
            outputCount = 1
        ),
        CraftingRecipe(
            id = "stone_pickaxe",
            title = "Taş Kazma",
            width = 3,
            height = 3,
            pattern = intArrayOf(
                ItemIds.COBBLESTONE, ItemIds.COBBLESTONE, ItemIds.COBBLESTONE,
                ItemIds.AIR, ItemIds.STICK, ItemIds.AIR,
                ItemIds.AIR, ItemIds.STICK, ItemIds.AIR
            ),
            outputItemId = ItemIds.STONE_PICKAXE,
            outputCount = 1
        ),
        CraftingRecipe(
            id = "iron_pickaxe",
            title = "Demir Kazma",
            width = 3,
            height = 3,
            pattern = intArrayOf(
                ItemIds.IRON_INGOT, ItemIds.IRON_INGOT, ItemIds.IRON_INGOT,
                ItemIds.AIR, ItemIds.STICK, ItemIds.AIR,
                ItemIds.AIR, ItemIds.STICK, ItemIds.AIR
            ),
            outputItemId = ItemIds.IRON_PICKAXE,
            outputCount = 1
        )
    )

    fun matchGrid(grid: IntArray, gridSize: Int): CraftingRecipe? {
        var minX = gridSize
        var minY = gridSize
        var maxX = -1
        var maxY = -1

        for (y in 0 until gridSize) {
            for (x in 0 until gridSize) {
                if (grid[y * gridSize + x] != ItemIds.AIR) {
                    if (x < minX) minX = x
                    if (y < minY) minY = y
                    if (x > maxX) maxX = x
                    if (y > maxY) maxY = y
                }
            }
        }

        if (maxX < minX || maxY < minY) return null
        val subW = maxX - minX + 1
        val subH = maxY - minY + 1

        for (recipe in recipes) {
            if (recipe.width != subW || recipe.height != subH) continue
            if (recipe.requiresTable3x3 && gridSize < 3) continue
            var matches = true
            for (ry in 0 until subH) {
                for (rx in 0 until subW) {
                    val gridId = grid[(minY + ry) * gridSize + (minX + rx)]
                    val patId = recipe.pattern[ry * subW + rx]
                    if (gridId != patId) {
                        matches = false
                        break
                    }
                }
                if (!matches) break
            }
            if (matches) return recipe
        }
        return null
    }
}
