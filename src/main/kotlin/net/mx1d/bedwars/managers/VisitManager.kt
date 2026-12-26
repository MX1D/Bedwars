package net.mx1d.bedwars.managers

import net.mx1d.bedwars.game.Game
import net.mx1d.bedwars.utils.isTemporary
import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.logging.Level

// takes players into games and setups and back out. everybody has at most one visit from the moment their own items are put away
// until they have them back, and nothing new can start in between
class VisitManager(private val plugin: Plugin, private val snapshots: SnapshotManager) {
    private enum class Stage { JOINING, PLAYING, LEAVING }

    // teleports finish later, so each of them checks that its visit is still the one in the map
    private class Visit(val game: Game?, var stage: Stage)

    private val visits = mutableMapOf<UUID, Visit>()

    fun isBusy(player: Player) = player.uniqueId in visits || snapshots.has(player)

    // only once the player has arrived and as long as they have not left
    fun gameOf(player: Player) = visits[player.uniqueId]?.takeIf { it.stage == Stage.PLAYING }?.game

    fun isJoining(player: Player) = visits[player.uniqueId]?.stage == Stage.JOINING

    fun joining(player: Player) = visits[player.uniqueId]?.takeIf { it.stage == Stage.JOINING }?.game

    fun joiningCount(game: Game) = visits.values.count { it.game === game && it.stage == Stage.JOINING }

    // the game is null for a setup
    fun join(player: Player, game: Game?, target: Location, arrived: (Boolean) -> Unit) {
        val visit = Visit(game, Stage.JOINING)
        visits[player.uniqueId] = visit
        snapshots.take(player)
        player.teleportAsync(target).handle { success, _ -> success == true }.thenAccept { success ->
            if (visits[player.uniqueId] !== visit) return@thenAccept
            visit.stage = Stage.PLAYING
            arrived(success)
        }
    }

    // disconnecting players cannot be moved anymore, they are sent home when they come back
    fun quit(player: Player) {
        visits -= player.uniqueId
        if (snapshots.has(player)) restore(player)
    }

    // the game items are gone right away, the own ones only come back once the player is out of the game world.
    // until then they stay in the snapshot, so a quit or a stop in between loses nothing
    fun sendHome(player: Player): CompletableFuture<Void> {
        if (!snapshots.has(player) && !snapshots.hasHome(player)) {
            visits -= player.uniqueId
            return CompletableFuture.completedFuture(null)
        }

        val visit = Visit(null, Stage.LEAVING)
        visits[player.uniqueId] = visit
        if (snapshots.has(player)) {
            snapshots.clear(player)
            player.gameMode = GameMode.SPECTATOR
        }
        return player.teleportAsync(snapshots.home(player)).handle { success, _ -> success == true }.thenAccept { success ->
            if (visits[player.uniqueId] !== visit) return@thenAccept
            if (success) return@thenAccept finish(player)
            if (moveOut(player)) return@thenAccept
            // another plugin does not let them go, so ask again until it does
            plugin.server.scheduler.runTaskLater(plugin, Runnable { if (visits[player.uniqueId] === visit) sendHome(player) }, 20)
        }
    }

    // the way without waiting: to the main world, or nowhere at all for somebody who is not in a game world
    fun moveOut(player: Player): Boolean {
        if (player.world.isTemporary && !player.teleport(plugin.server.respawnWorld.spawnLocation)) return false
        finish(player)
        return true
    }

    // for the shutdown, also catches those who are on their way in or out
    fun endAll() {
        visits.clear()
        for (player in plugin.server.onlinePlayers.filter { snapshots.has(it) }) {
            val home = snapshots.home(player)
            finish(player)
            player.teleport(home)
        }
    }

    private fun finish(player: Player) {
        visits -= player.uniqueId
        if (snapshots.has(player)) restore(player)
        snapshots.forgetHome(player)
    }

    private fun restore(player: Player) {
        try {
            snapshots.restore(player)
        } catch (e: Exception) {
            // the snapshot stays in the player data, so it can still be recovered
            plugin.logger.log(Level.SEVERE, "The inventory of ${player.name} could not be restored", e)
        }
    }
}
