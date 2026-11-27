package com.example.voxel.engine

data class ItemStack(
    val itemId: Int = ItemIds.AIR,
    val count: Int = 0
) {
    val isEmpty: Boolean get() = itemId == ItemIds.AIR || count <= 0
}

class Inventory {
    companion object {
        const val HOTBAR_SIZE = 9
        const val TOTAL_SLOTS = 36
        const val MAX_STACK = 64
    }

    private val slots = Array(TOTAL_SLOTS) { ItemStack() }

    @Volatile
    var selectedHotbarIndex: Int = 0
        private set

    init {
        resetForSurvivalStarter()
    }

    @Synchronized
    fun resetForSurvivalStarter() {
        for (i in 0 until TOTAL_SLOTS) slots[i] = ItemStack()
        slots[0] = ItemStack(ItemIds.WOOD_PICKAXE, 1)
        slots[1] = ItemStack(ItemIds.OAK_PLANKS, 16)
        slots[2] = ItemStack(ItemIds.COBBLESTONE, 12)
        slots[3] = ItemStack(ItemIds.GLOW_LANTERN, 4)
        slots[4] = ItemStack(ItemIds.CRAFTING_TABLE, 1)
        slots[5] = ItemStack(ItemIds.DIRT, 16)
        selectedHotbarIndex = 0
    }

    @Synchronized
    fun resetForCreativeStarter() {
        for (i in 0 until TOTAL_SLOTS) slots[i] = ItemStack()
        val defaults = intArrayOf(
            ItemIds.GRASS,
            ItemIds.DIRT,
            ItemIds.STONE,
            ItemIds.OAK_LOG,
            ItemIds.OAK_PLANKS,
            ItemIds.GLASS,
            ItemIds.BRICKS,
            ItemIds.GLOW_LANTERN,
            ItemIds.CRAFTING_TABLE
        )
        defaults.forEachIndexed { idx, id ->
            slots[idx] = ItemStack(id, 64)
        }
        selectedHotbarIndex = 0
    }

    @Synchronized
    fun selectHotbar(index: Int) {
        if (index in 0 until HOTBAR_SIZE) {
            selectedHotbarIndex = index
        }
    }

    @Synchronized
    fun getSelectedStack(): ItemStack = slots[selectedHotbarIndex]

    @Synchronized
    fun getSlot(index: Int): ItemStack =
        if (index in 0 until TOTAL_SLOTS) slots[index] else ItemStack()

    @Synchronized
    fun setSlot(index: Int, stack: ItemStack) {
        if (index in 0 until TOTAL_SLOTS) {
            slots[index] = if (stack.count <= 0 || stack.itemId == ItemIds.AIR) ItemStack() else stack
        }
    }

    @Synchronized
    fun addItem(itemId: Int, amount: Int): Int {
        if (itemId == ItemIds.AIR || amount <= 0) return 0
        var remaining = amount
        val maxStack = if (ItemRegistry.get(itemId).miningMultiplier > 1.0f) 1 else MAX_STACK

        // 1. Merge into existing stacks
        if (maxStack > 1) {
            for (i in 0 until TOTAL_SLOTS) {
                val s = slots[i]
                if (s.itemId == itemId && s.count < maxStack) {
                    val add = minOf(remaining, maxStack - s.count)
                    slots[i] = ItemStack(itemId, s.count + add)
                    remaining -= add
                    if (remaining <= 0) return 0
                }
            }
        }

        // 2. Fill empty slots (prefer hotbar first)
        for (i in 0 until TOTAL_SLOTS) {
            if (slots[i].isEmpty) {
                val add = minOf(remaining, maxStack)
                slots[i] = ItemStack(itemId, add)
                remaining -= add
                if (remaining <= 0) return 0
            }
        }
        return remaining
    }

    @Synchronized
    fun consumeSelected(amount: Int = 1): Boolean {
        val s = slots[selectedHotbarIndex]
        if (s.isEmpty || s.count < amount) return false
        val nextCount = s.count - amount
        slots[selectedHotbarIndex] = if (nextCount <= 0) ItemStack() else ItemStack(s.itemId, nextCount)
        return true
    }

    @Synchronized
    fun countItem(itemId: Int): Int {
        var total = 0
        for (s in slots) {
            if (s.itemId == itemId) total += s.count
        }
        return total
    }

    @Synchronized
    fun removeItem(itemId: Int, amount: Int): Boolean {
        if (countItem(itemId) < amount) return false
        var remaining = amount
        for (i in 0 until TOTAL_SLOTS) {
            val s = slots[i]
            if (s.itemId == itemId) {
                val take = minOf(remaining, s.count)
                val left = s.count - take
                slots[i] = if (left <= 0) ItemStack() else ItemStack(itemId, left)
                remaining -= take
                if (remaining <= 0) return true
            }
        }
        return true
    }

    @Synchronized
    fun swapOrMergeSlots(fromIndex: Int, toIndex: Int) {
        if (fromIndex !in 0 until TOTAL_SLOTS || toIndex !in 0 until TOTAL_SLOTS || fromIndex == toIndex) return
        val a = slots[fromIndex]
        val b = slots[toIndex]
        if (a.isEmpty) return

        val maxStack = if (ItemRegistry.get(a.itemId).miningMultiplier > 1.0f) 1 else MAX_STACK
        if (a.itemId == b.itemId && maxStack > 1 && b.count < maxStack) {
            val move = minOf(a.count, maxStack - b.count)
            slots[toIndex] = ItemStack(b.itemId, b.count + move)
            val left = a.count - move
            slots[fromIndex] = if (left <= 0) ItemStack() else ItemStack(a.itemId, left)
        } else {
            slots[fromIndex] = b
            slots[toIndex] = a
        }
    }

    @Synchronized
    fun snapshot(): List<ItemStack> = slots.toList()
}
