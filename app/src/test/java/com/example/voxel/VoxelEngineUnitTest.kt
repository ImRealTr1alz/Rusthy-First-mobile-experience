package com.example.voxel

import com.example.voxel.engine.Chunk
import com.example.voxel.engine.ChunkMesher
import com.example.voxel.engine.CraftingRegistry
import com.example.voxel.engine.Inventory
import com.example.voxel.engine.ItemIds
import com.example.voxel.engine.Raycaster
import com.example.voxel.engine.WorldGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoxelEngineUnitTest {
    @Test
    fun worldGeneratorCreatesBedrockAndCulledMesh() {
        val gen = WorldGenerator(42L)
        val chunk = Chunk(0, 0)
        gen.generateChunk(chunk)

        assertTrue(chunk.isGenerated)
        assertEquals(ItemIds.BEDROCK, chunk.getBlock(0, 0, 0))

        val mesh = ChunkMesher.buildMesh(chunk, null, null, null, null)
        assertTrue(mesh.opaqueQuadCount > 0)
        // Hidden face culling keeps quads well below naive 6 * volume
        assertTrue(mesh.opaqueQuadCount < 16 * 16 * 32)
    }

    @Test
    fun craftingMatches2x2And3x3Recipes() {
        val grid2x2 = intArrayOf(
            ItemIds.OAK_PLANKS, ItemIds.OAK_PLANKS,
            ItemIds.OAK_PLANKS, ItemIds.OAK_PLANKS
        )
        val table = CraftingRegistry.matchGrid(grid2x2, 2)
        assertNotNull(table)
        assertEquals(ItemIds.CRAFTING_TABLE, table!!.outputItemId)

        val grid3x3 = intArrayOf(
            ItemIds.COBBLESTONE, ItemIds.COBBLESTONE, ItemIds.COBBLESTONE,
            ItemIds.AIR, ItemIds.STICK, ItemIds.AIR,
            ItemIds.AIR, ItemIds.STICK, ItemIds.AIR
        )
        val pickaxe = CraftingRegistry.matchGrid(grid3x3, 3)
        assertNotNull(pickaxe)
        assertEquals(ItemIds.STONE_PICKAXE, pickaxe!!.outputItemId)
    }

    @Test
    fun inventoryMergesAndConsumesStacks() {
        val inv = Inventory()
        inv.resetForSurvivalStarter()
        inv.addItem(ItemIds.OAK_PLANKS, 10)
        assertEquals(26, inv.countItem(ItemIds.OAK_PLANKS))
        assertTrue(inv.removeItem(ItemIds.OAK_PLANKS, 6))
        assertEquals(20, inv.countItem(ItemIds.OAK_PLANKS))
    }

    @Test
    fun raycasterHitsTargetAndGivesAdjacentPlaceCell() {
        val hit = Raycaster.cast(
            ox = 0.5f, oy = 5.5f, oz = 0.5f,
            dx = 0f, dy = 0f, dz = -1f,
            maxDist = 5f
        ) { bx, by, bz ->
            if (bx == 0 && by == 5 && bz == -3) ItemIds.STONE else ItemIds.AIR
        }
        assertNotNull(hit)
        assertEquals(-3, hit!!.blockZ)
        assertEquals(-2, hit.placeZ)
    }
}
