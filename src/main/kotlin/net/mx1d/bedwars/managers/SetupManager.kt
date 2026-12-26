package net.mx1d.bedwars.managers

import net.mx1d.bedwars.Bedwars
import net.mx1d.bedwars.arena.ArenaDraft
import net.mx1d.bedwars.arena.Point
import net.mx1d.bedwars.setup.SetupSession
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.World
import org.bukkit.entity.Player
import java.nio.file.Path
import java.util.UUID
import java.util.logging.Level

class SetupManager(private val plugin: Bedwars) {
    private val sessions = mutableMapOf<UUID, SetupSession>()
    // finished, but the owner is still on the way out. the value is whether to save
    private val closing = mutableMapOf<SetupSession, Boolean>()
    // arenas somebody is editing or about to edit
    private val locked = mutableSetOf<String>()

    fun of(player: Player) = sessions[player.uniqueId]

    fun at(world: World) = sessions.values.find { it.world == world }

    fun create(player: Player, id: String) {
        if (isFree(player, id)) open(player, ArenaDraft(id), null)
    }

    fun import(player: Player, folder: String, id: String) {
        if (!isFree(player, id)) return
        val map = plugin.arenas.importMap(folder) ?: return plugin.messages.send(player, "setup.no-import", "folder" to folder)
        open(player, ArenaDraft(id), map)
    }

    fun edit(player: Player, id: String) {
        val draft = plugin.arenas.draft(id) ?: return plugin.messages.send(player, "errors.no-arena")
        open(player, draft, plugin.arenas.mapOf(id))
    }

    fun finish(player: Player, save: Boolean) {
        val session = sessions[player.uniqueId] ?: return
        // the teleport into the setup world has to be over before the one out of it
        if (plugin.visits.isJoining(player)) return plugin.messages.send(player, "setup.opening", "arena" to session.draft.id)
        sessions -= player.uniqueId
        closing[session] = save
        player.resetPlayerTime()
        plugin.visits.sendHome(player).whenComplete { _, _ -> close(session, player) }
    }

    // somebody who disconnects during setup keeps their work
    fun quit(player: Player) {
        val session = sessions.remove(player.uniqueId) ?: return
        closing[session] = !plugin.visits.isJoining(player)
        plugin.server.scheduler.runTask(plugin, Runnable { close(session, null) })
    }

    // the owners are already back at this point
    fun shutdown() {
        sessions.values.forEach { closing[it] = true }
        sessions.clear()
        closing.keys.toList().forEach { close(it, null) }
    }

    private fun isFree(player: Player, id: String): Boolean {
        val problem = when {
            !ArenaManager.ID.matches(id) -> "setup.bad-name"
            id in plugin.arenas.ids() -> "setup.exists"
            else -> return true
        }
        plugin.messages.send(player, problem, "arena" to id)
        return false
    }

    private fun open(player: Player, draft: ArenaDraft, map: Path?) {
        if (plugin.games.isBusy(player)) return plugin.messages.send(player, "errors.busy")
        if (!locked.add(draft.id)) return plugin.messages.send(player, "setup.locked", "arena" to draft.id)
        plugin.messages.send(player, "setup.opening", "arena" to draft.id)

        plugin.worlds.open("setup_${draft.id}_${UUID.randomUUID().toString().take(8)}", map).whenComplete { world, error ->
            if (error != null) {
                locked -= draft.id
                plugin.logger.log(Level.SEVERE, "The map of ${draft.id} could not be opened", error)
                return@whenComplete plugin.messages.send(player, "errors.world")
            }
            val session = SetupSession(draft, world, plugin.messages)
            if (!player.isConnected || player.isDead || plugin.games.isBusy(player)) {
                closing[session] = false
                return@whenComplete close(session, player)
            }

            sessions[player.uniqueId] = session
            if (map == null) platform(world)
            plugin.visits.join(player, null, entrance(session)) { arrived ->
                if (arrived) session.begin(player) else finish(player, save = false)
            }
        }
    }

    private fun entrance(session: SetupSession): Location {
        val draft = session.draft
        val point = draft.spectator ?: draft.lobby ?: draft.bases.values.firstNotNullOfOrNull { it.spawn }
        if (point != null) return point.location(session.world)
        val top = session.world.getHighestBlockYAt(0, 0).coerceAtLeast(64)
        return Point(0.5, top + 1.0, 0.5).location(session.world)
    }

    private fun platform(world: World) {
        for (x in -2..2) {
            for (z in -2..2) world.getBlockAt(x, 63, z).type = Material.SMOOTH_STONE
        }
    }

    private fun close(session: SetupSession, player: Player?) {
        val save = closing.remove(session) ?: return
        val draft = session.draft
        // somebody who came to have a look would keep the world loaded
        session.world.players.forEach { plugin.visits.moveOut(it) }

        val folder = session.world.worldPath
        val closed = if (save) plugin.worlds.close(session.world) { plugin.arenas.save(draft, it) } else plugin.worlds.close(session.world)
        // also logged when the server is stopping and nobody is left to tell
        closed.exceptionally { error ->
            if (save) {
                plugin.worlds.keep(session.world)
                plugin.logger.log(Level.SEVERE, "The arena ${draft.id} could not be saved, its blocks are still in $folder", error)
            } else {
                plugin.logger.log(Level.SEVERE, "The world of ${draft.id} could not be closed", error)
            }
            null
        }
        if (!plugin.isEnabled) return
        closed.whenCompleteAsync({ _, error ->
            locked -= draft.id
            val missing = draft.problems().size
            val message = when {
                error != null -> "setup.failed"
                !save -> "setup.discarded"
                missing == 0 -> "setup.saved"
                else -> plugin.messages.counted("setup.saved-unfinished", missing)
            }
            if (save) plugin.arenas.load()
            player?.let { plugin.messages.send(it, message, "arena" to draft.name, "count" to missing) }
        }, plugin.server.scheduler.getMainThreadExecutor(plugin))
    }
}
