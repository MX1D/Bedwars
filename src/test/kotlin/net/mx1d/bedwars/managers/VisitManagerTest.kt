package net.mx1d.bedwars.managers

import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.event.player.PlayerTeleportEvent
import org.bukkit.inventory.ItemStack
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockbukkit.mockbukkit.MockBukkit
import org.mockbukkit.mockbukkit.ServerMock
import org.mockbukkit.mockbukkit.entity.PlayerMock
import java.util.UUID
import java.util.concurrent.CompletableFuture

class VisitManagerTest {
    // teleports wait until the test lets them through
    private class Traveler(server: ServerMock) : PlayerMock(server, "Traveler", UUID.randomUUID()) {
        val trips = mutableListOf<CompletableFuture<Boolean>>()

        override fun teleportAsync(loc: Location, cause: PlayerTeleportEvent.TeleportCause) = CompletableFuture<Boolean>().also { trips += it }
    }

    private lateinit var server: ServerMock
    private lateinit var player: Traveler
    private lateinit var snapshots: SnapshotManager
    private lateinit var visits: VisitManager

    private val diamonds = ItemStack(Material.DIAMOND, 5)

    @BeforeEach
    fun start() {
        server = MockBukkit.mock()
        server.addSimpleWorld("world")
        val plugin = MockBukkit.createMockPlugin()
        snapshots = SnapshotManager(plugin)
        visits = VisitManager(plugin, snapshots)
        player = Traveler(server)
        server.addPlayer(player)
        player.inventory.setItem(3, diamonds)
        snapshots.take(player)
        player.inventory.setItem(0, ItemStack(Material.EMERALD, 64))
    }

    @AfterEach
    fun stop() = MockBukkit.unmock()

    private fun hasEverything() = player.inventory.contents.filterNotNull().filterNot { it.isEmpty } == listOf(diamonds)

    @Test
    fun `somebody who quits on the way in never arrives`() {
        snapshots.restore(player)
        var arrived = false
        visits.join(player, null, player.location) { arrived = true }
        assertTrue(visits.isJoining(player))
        assertTrue(player.inventory.isEmpty)

        visits.quit(player)
        player.trips.single().complete(true)
        assertFalse(arrived)
        assertFalse(visits.isJoining(player))
        assertTrue(hasEverything())
    }

    @Test
    fun `the own items only come back after the arrival`() {
        visits.sendHome(player)
        assertTrue(player.inventory.isEmpty)
        assertEquals(GameMode.SPECTATOR, player.gameMode)
        assertTrue(visits.isBusy(player), "no other game can start now")

        player.trips.single().complete(true)
        assertTrue(hasEverything())
        assertEquals(GameMode.SURVIVAL, player.gameMode)
        assertFalse(visits.isBusy(player))
        assertFalse(snapshots.hasHome(player))
    }

    @Test
    fun `quitting on the way home gives everything back once`() {
        visits.sendHome(player)
        visits.quit(player)
        assertTrue(hasEverything())
        assertTrue(snapshots.hasHome(player), "the position is still wrong")

        // back on the server, the teleport from before the quit finishes late
        visits.sendHome(player)
        assertTrue(hasEverything())
        assertTrue(visits.isBusy(player))
        player.trips[0].complete(true)
        assertTrue(visits.isBusy(player), "that was not this trip")
        player.trips[1].complete(true)
        assertFalse(visits.isBusy(player))
        assertTrue(hasEverything())
    }

    @Test
    fun `a late teleport cannot end the next visit`() {
        visits.sendHome(player)
        visits.quit(player)
        snapshots.take(player)
        player.inventory.setItem(0, ItemStack(Material.EMERALD, 64))
        player.trips.single().complete(true)
        assertTrue(snapshots.has(player), "the new snapshot belongs to the next game")
        assertFalse(player.inventory.contains(Material.DIAMOND))
    }

    @Test
    fun `outside of a game a refused teleport is no reason to keep the items`() {
        visits.sendHome(player)
        player.trips.single().complete(false)
        assertTrue(hasEverything())
        assertFalse(visits.isBusy(player))
    }

    @Test
    fun `without a home nothing happens`() {
        visits.quit(player)
        snapshots.forgetHome(player)
        assertTrue(visits.sendHome(player).isDone)
        assertTrue(player.trips.isEmpty())
        assertFalse(visits.isBusy(player))
        assertTrue(hasEverything())
    }

    @Test
    fun `a snapshot without a home still leads to the main world`() {
        snapshots.forgetHome(player)
        assertEquals(server.respawnWorld, snapshots.home(player).world)
        visits.sendHome(player)
        player.trips.single().complete(true)
        assertTrue(hasEverything())
    }

    @Test
    fun `a stop on the way home gives everything back`() {
        visits.sendHome(player)
        visits.endAll()
        assertTrue(hasEverything())
        player.trips.single().complete(true)
        assertTrue(hasEverything())
    }
}
