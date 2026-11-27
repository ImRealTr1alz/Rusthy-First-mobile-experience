package com.example.voxel.engine

enum class GameMode {
    CREATIVE,
    SURVIVAL
}

object ItemIds {
    const val AIR = 0
    const val GRASS = 1
    const val DIRT = 2
    const val STONE = 3
    const val COBBLESTONE = 4
    const val OAK_LOG = 5
    const val OAK_PLANKS = 6
    const val LEAVES = 7
    const val SAND = 8
    const val WATER = 9
    const val GLASS = 10
    const val COAL_ORE = 11
    const val IRON_ORE = 12
    const val GOLD_ORE = 13
    const val DIAMOND_ORE = 14
    const val BEDROCK = 15
    const val BRICKS = 16
    const val STONE_BRICKS = 17
    const val CRAFTING_TABLE = 18
    const val GLOW_LANTERN = 19
    const val SNOW_GRASS = 20
    const val SANDSTONE = 21

    // Crafting & Tool Items (non-placeable)
    const val STICK = 100
    const val COAL = 101
    const val IRON_INGOT = 102
    const val DIAMOND = 103
    const val WOOD_PICKAXE = 110
    const val STONE_PICKAXE = 111
    const val IRON_PICKAXE = 112
}

object TileIds {
    const val GRASS_TOP = 0
    const val GRASS_SIDE = 1
    const val DIRT = 2
    const val STONE = 3
    const val COBBLESTONE = 4
    const val OAK_LOG_TOP = 5
    const val OAK_LOG_SIDE = 6
    const val OAK_PLANKS = 7
    const val LEAVES = 8
    const val SAND = 9
    const val WATER = 10
    const val GLASS = 11
    const val COAL_ORE = 12
    const val IRON_ORE = 13
    const val GOLD_ORE = 14
    const val DIAMOND_ORE = 15
    const val BEDROCK = 16
    const val BRICKS = 17
    const val STONE_BRICKS = 18
    const val CRAFTING_TABLE_TOP = 19
    const val CRAFTING_TABLE_SIDE = 20
    const val GLOW_LANTERN = 21
    const val SNOW_TOP = 22
    const val SNOW_SIDE = 23
    const val SANDSTONE = 24
    const val STICK = 25
    const val COAL = 26
    const val IRON_INGOT = 27
    const val DIAMOND = 28
    const val WOOD_PICKAXE = 29
    const val STONE_PICKAXE = 30
    const val IRON_PICKAXE = 31
}

data class ItemDef(
    val id: Int,
    val name: String,
    val isBlock: Boolean,
    val hardness: Float,
    val isSolid: Boolean = isBlock,
    val isTransparent: Boolean = false,
    val isLiquid: Boolean = false,
    val isEmissive: Boolean = false,
    val isStoneLike: Boolean = false,
    val miningMultiplier: Float = 1.0f,
    val topTile: Int,
    val sideTile: Int = topTile,
    val bottomTile: Int = topTile,
    val dropId: Int = id,
    val dropCount: Int = 1
) {
    val iconTile: Int get() = if (sideTile != topTile && isBlock) sideTile else topTile
}

object ItemRegistry {
    private val itemsById = arrayOfNulls<ItemDef>(128)
    val allItems: List<ItemDef>
    val creativeCatalog: List<ItemDef>

    init {
        val list = listOf(
            ItemDef(
                id = ItemIds.AIR,
                name = "Hava",
                isBlock = false,
                hardness = 0f,
                isSolid = false,
                isTransparent = true,
                topTile = 0
            ),
            ItemDef(
                id = ItemIds.GRASS,
                name = "Çimen Bloğu",
                isBlock = true,
                hardness = 0.55f,
                topTile = TileIds.GRASS_TOP,
                sideTile = TileIds.GRASS_SIDE,
                bottomTile = TileIds.DIRT,
                dropId = ItemIds.DIRT
            ),
            ItemDef(
                id = ItemIds.DIRT,
                name = "Toprak",
                isBlock = true,
                hardness = 0.45f,
                topTile = TileIds.DIRT
            ),
            ItemDef(
                id = ItemIds.STONE,
                name = "Taş",
                isBlock = true,
                hardness = 1.6f,
                isStoneLike = true,
                topTile = TileIds.STONE,
                dropId = ItemIds.COBBLESTONE
            ),
            ItemDef(
                id = ItemIds.COBBLESTONE,
                name = "Kırık Taş",
                isBlock = true,
                hardness = 1.8f,
                isStoneLike = true,
                topTile = TileIds.COBBLESTONE
            ),
            ItemDef(
                id = ItemIds.OAK_LOG,
                name = "Meşe Kütüğü",
                isBlock = true,
                hardness = 1.1f,
                topTile = TileIds.OAK_LOG_TOP,
                sideTile = TileIds.OAK_LOG_SIDE,
                bottomTile = TileIds.OAK_LOG_TOP
            ),
            ItemDef(
                id = ItemIds.OAK_PLANKS,
                name = "Meşe Tahtası",
                isBlock = true,
                hardness = 0.9f,
                topTile = TileIds.OAK_PLANKS
            ),
            ItemDef(
                id = ItemIds.LEAVES,
                name = "Yaprak",
                isBlock = true,
                hardness = 0.25f,
                isTransparent = true,
                topTile = TileIds.LEAVES,
                dropId = ItemIds.STICK
            ),
            ItemDef(
                id = ItemIds.SAND,
                name = "Kum",
                isBlock = true,
                hardness = 0.45f,
                topTile = TileIds.SAND
            ),
            ItemDef(
                id = ItemIds.WATER,
                name = "Su",
                isBlock = true,
                hardness = 100f,
                isSolid = false,
                isTransparent = true,
                isLiquid = true,
                topTile = TileIds.WATER,
                dropId = ItemIds.AIR,
                dropCount = 0
            ),
            ItemDef(
                id = ItemIds.GLASS,
                name = "Cam",
                isBlock = true,
                hardness = 0.35f,
                isTransparent = true,
                topTile = TileIds.GLASS
            ),
            ItemDef(
                id = ItemIds.COAL_ORE,
                name = "Kömür Cevheri",
                isBlock = true,
                hardness = 2.0f,
                isStoneLike = true,
                topTile = TileIds.COAL_ORE,
                dropId = ItemIds.COAL
            ),
            ItemDef(
                id = ItemIds.IRON_ORE,
                name = "Demir Cevheri",
                isBlock = true,
                hardness = 2.4f,
                isStoneLike = true,
                topTile = TileIds.IRON_ORE
            ),
            ItemDef(
                id = ItemIds.GOLD_ORE,
                name = "Altın Cevheri",
                isBlock = true,
                hardness = 2.5f,
                isStoneLike = true,
                topTile = TileIds.GOLD_ORE
            ),
            ItemDef(
                id = ItemIds.DIAMOND_ORE,
                name = "Elmas Cevheri",
                isBlock = true,
                hardness = 3.0f,
                isStoneLike = true,
                topTile = TileIds.DIAMOND_ORE,
                dropId = ItemIds.DIAMOND
            ),
            ItemDef(
                id = ItemIds.BEDROCK,
                name = "Katman Kayası",
                isBlock = true,
                hardness = -1f, // Unbreakable in Survival
                isStoneLike = true,
                topTile = TileIds.BEDROCK,
                dropId = ItemIds.AIR,
                dropCount = 0
            ),
            ItemDef(
                id = ItemIds.BRICKS,
                name = "Tuğla",
                isBlock = true,
                hardness = 1.8f,
                isStoneLike = true,
                topTile = TileIds.BRICKS
            ),
            ItemDef(
                id = ItemIds.STONE_BRICKS,
                name = "Taş Tuğla",
                isBlock = true,
                hardness = 1.8f,
                isStoneLike = true,
                topTile = TileIds.STONE_BRICKS
            ),
            ItemDef(
                id = ItemIds.CRAFTING_TABLE,
                name = "Üretim Masası",
                isBlock = true,
                hardness = 1.0f,
                topTile = TileIds.CRAFTING_TABLE_TOP,
                sideTile = TileIds.CRAFTING_TABLE_SIDE,
                bottomTile = TileIds.OAK_PLANKS
            ),
            ItemDef(
                id = ItemIds.GLOW_LANTERN,
                name = "Işık Feneri",
                isBlock = true,
                hardness = 0.5f,
                isEmissive = true,
                topTile = TileIds.GLOW_LANTERN
            ),
            ItemDef(
                id = ItemIds.SNOW_GRASS,
                name = "Karlı Çimen",
                isBlock = true,
                hardness = 0.5f,
                topTile = TileIds.SNOW_TOP,
                sideTile = TileIds.SNOW_SIDE,
                bottomTile = TileIds.DIRT,
                dropId = ItemIds.DIRT
            ),
            ItemDef(
                id = ItemIds.SANDSTONE,
                name = "Kum Taşı",
                isBlock = true,
                hardness = 1.2f,
                isStoneLike = true,
                topTile = TileIds.SANDSTONE
            ),
            // Items & Tools
            ItemDef(
                id = ItemIds.STICK,
                name = "Çubuk",
                isBlock = false,
                hardness = 0f,
                topTile = TileIds.STICK
            ),
            ItemDef(
                id = ItemIds.COAL,
                name = "Kömür",
                isBlock = false,
                hardness = 0f,
                topTile = TileIds.COAL
            ),
            ItemDef(
                id = ItemIds.IRON_INGOT,
                name = "Demir Külçesi",
                isBlock = false,
                hardness = 0f,
                topTile = TileIds.IRON_INGOT
            ),
            ItemDef(
                id = ItemIds.DIAMOND,
                name = "Elmas",
                isBlock = false,
                hardness = 0f,
                topTile = TileIds.DIAMOND
            ),
            ItemDef(
                id = ItemIds.WOOD_PICKAXE,
                name = "Tahta Kazma",
                isBlock = false,
                hardness = 0f,
                miningMultiplier = 2.4f,
                topTile = TileIds.WOOD_PICKAXE
            ),
            ItemDef(
                id = ItemIds.STONE_PICKAXE,
                name = "Taş Kazma",
                isBlock = false,
                hardness = 0f,
                miningMultiplier = 3.8f,
                topTile = TileIds.STONE_PICKAXE
            ),
            ItemDef(
                id = ItemIds.IRON_PICKAXE,
                name = "Demir Kazma",
                isBlock = false,
                hardness = 0f,
                miningMultiplier = 5.5f,
                topTile = TileIds.IRON_PICKAXE
            )
        )

        list.forEach { itemsById[it.id] = it }
        allItems = list.filter { it.id != ItemIds.AIR }
        creativeCatalog = allItems.filter { it.id != ItemIds.WATER && it.id != ItemIds.BEDROCK || it.id == ItemIds.BEDROCK }
    }

    private val fallback = itemsById[ItemIds.AIR]!!

    fun get(id: Int): ItemDef {
        if (id < 0 || id >= itemsById.size) return fallback
        return itemsById[id] ?: fallback
    }

    fun isSolid(id: Int): Boolean = get(id).isSolid
    fun isTransparent(id: Int): Boolean = get(id).isTransparent
    fun isLiquid(id: Int): Boolean = get(id).isLiquid
}
