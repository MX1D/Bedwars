package net.mx1d.bedwars.managers

import org.bukkit.GameMode
import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockbukkit.mockbukkit.MockBukkit
import org.mockbukkit.mockbukkit.entity.PlayerMock

class SnapshotManagerTest {
    private lateinit var player: PlayerMock
    private lateinit var snapshots: SnapshotManager

    @BeforeEach
    fun start() {
        val server = MockBukkit.mock()
        server.addSimpleWorld("world")
        snapshots = SnapshotManager(MockBukkit.createMockPlugin())
        player = server.addPlayer()
        player.inventory.setItem(3, ItemStack(Material.DIAMOND, 5))
        player.inventory.setHelmet(ItemStack(Material.IRON_HELMET))
        player.gameMode = GameMode.ADVENTURE
        player.level = 12
    }

    @AfterEach
    fun stop() = MockBukkit.unmock()

    @Test
    fun `everything comes back exactly once`() {
        snapshots.take(player)
        assertTrue(player.inventory.isEmpty)
        assertTrue(snapshots.has(player))

        player.inventory.setItem(3, ItemStack(Material.EMERALD, 64))
        snapshots.restore(player)
        assertEquals(ItemStack(Material.DIAMOND, 5), player.inventory.getItem(3))
        assertEquals(Material.IRON_HELMET, player.inventory.helmet?.type)
        assertEquals(GameMode.ADVENTURE, player.gameMode)
        assertEquals(12, player.level)
        assertFalse(player.inventory.contains(Material.EMERALD))
        assertFalse(snapshots.has(player))

        player.inventory.clear()
        snapshots.restore(player)
        assertTrue(player.inventory.isEmpty, "a second restore must not copy the items")
    }

    @Test
    fun `a second snapshot does not replace the real items with game items`() {
        snapshots.take(player)
        player.inventory.setItem(0, ItemStack(Material.WOODEN_SWORD))
        snapshots.take(player)
        snapshots.restore(player)
        assertEquals(ItemStack(Material.DIAMOND, 5), player.inventory.getItem(3))
        assertFalse(player.inventory.contains(Material.WOODEN_SWORD))
    }

    @Test
    fun `clearing the player keeps the snapshot`() {
        snapshots.take(player)
        snapshots.clear(player)
        assertTrue(snapshots.has(player))
        snapshots.restore(player)
        assertTrue(player.inventory.contains(Material.DIAMOND, 5))
    }
}
