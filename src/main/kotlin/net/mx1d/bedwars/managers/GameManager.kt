package net.mx1d.bedwars.managers

import net.mx1d.bedwars.Bedwars
import net.mx1d.bedwars.arena.Arena
import net.mx1d.bedwars.game.Game
import net.mx1d.bedwars.game.GameState
import net.mx1d.bedwars.game.Life
import net.mx1d.bedwars.utils.isTemporary
import org.bukkit.Location
import org.bukkit.World
import org.bukkit.entity.Player
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.logging.Level

class GameManager(private val plugin: Bedwars) {
    // a game whose world is still loading, with everybody who already asked to join it
    class Opening(val arena: Arena, val teamSize: Int, val queue: LinkedHashSet<UUID> = linkedSetOf()) {
        val isFull get() = queue.size >= arena.bases.size * teamSize
    }

    val games = mutableListOf<Game>()
    val openings = mutableListOf<Opening>()

    fun of(player: Player) = plugin.visits.gameOf(player)

    fun at(world: World) = games.find { it.world == world }

    fun isBusy(player: Player) =
        plugin.visits.isBusy(player) || openings.any { player.uniqueId in it.queue } || plugin.setups.of(player) != null

    // inside a game world items are only for those who are still playing there
    fun canUseItems(player: Player): Boolean {
        if (plugin.setups.of(player) != null) return !plugin.visits.isJoining(player)
        val game = of(player)
        if (game != null) return game.world == player.world && game.isAlive(player)
        return !plugin.visits.isBusy(player) && !player.world.isTemporary
    }

    fun join(player: Player, teamSize: Int?, arena: Arena?) {
        if (isBusy(player)) return plugin.messages.send(player, "errors.busy")

        val game = games.filter { it.match.state.isLobby && placesLeft(it) > 0 && matches(it.arena, it.teamSize, teamSize, arena) }
            .maxByOrNull { it.lobby.size }
        if (game != null) return enter(player, game)

        val opening = openings.find { !it.isFull && matches(it.arena, it.teamSize, teamSize, arena) } ?: open(teamSize, arena)
            ?: return plugin.messages.send(player, if (games.size + openings.size >= plugin.settings.maxGames) "errors.all-full" else "errors.no-arena")
        opening.queue += player.uniqueId
        plugin.messages.send(player, "lobby.preparing", "arena" to opening.arena.name)
    }

    // joins the lobby a friend is in and picks their team when there is room
    fun follow(player: Player, friend: Player) {
        if (isBusy(player)) return plugin.messages.send(player, "errors.busy")
        val opening = openings.find { friend.uniqueId in it.queue }
        if (opening != null && !opening.isFull) {
            opening.queue += player.uniqueId
            return plugin.messages.send(player, "lobby.preparing", "arena" to opening.arena.name)
        }
        val game = of(friend) ?: plugin.visits.joining(friend)
        if (game == null || !game.match.state.isLobby || placesLeft(game) <= 0) {
            return plugin.messages.send(player, "errors.cannot-follow", "player" to friend.name)
        }
        enter(player, game) { game.picks[friend.uniqueId]?.let { game.pick(player, it) } }
    }

    fun spectate(player: Player, game: Game) {
        if (isBusy(player)) return plugin.messages.send(player, "errors.busy")
        if (game.match.state != GameState.PLAYING) return plugin.messages.send(player, "errors.not-running")
        send(player, game, game.arena.spectator.location(game.world)) { game.spectate(player) }
    }

    fun rejoinable(player: Player) = games.find { it.match.state == GameState.PLAYING && it.match.life(player.uniqueId) == Life.OFFLINE }

    fun rejoin(player: Player) {
        if (isBusy(player)) return plugin.messages.send(player, "errors.busy")
        val game = rejoinable(player) ?: return plugin.messages.send(player, "errors.nothing-to-rejoin")
        send(player, game, game.arena.spectator.location(game.world)) {
            if (!game.rejoin(player)) game.spectate(player)
        }
    }

    fun leave(player: Player) {
        openings.forEach { it.queue -= player.uniqueId }
        if (plugin.setups.of(player) != null) return plugin.messages.send(player, "setup.how-to-leave")
        val game = of(player) ?: return plugin.messages.send(player, "errors.not-in-game")
        game.remove(player, canReturn = false)
        plugin.visits.sendHome(player)
    }

    fun quit(player: Player) {
        openings.forEach { it.queue -= player.uniqueId }
        of(player)?.remove(player, canReturn = true)
        plugin.visits.quit(player)
    }

    fun tick() {
        for (game in games.toList()) {
            try {
                game.tick()
            } catch (e: Exception) {
                // one broken game must not take the others down with it
                plugin.logger.log(Level.SEVERE, "The game on ${game.arena.id} crashed and is closed", e)
                plugin.messages.send(game.world, "errors.crashed")
                close(game)
            }
        }
    }

    fun close(game: Game) {
        if (!game.match.moveTo(GameState.CLOSED)) return
        val leaving = game.world.players.map { player ->
            game.remove(player, canReturn = false)
            plugin.visits.sendHome(player)
        }
        CompletableFuture.allOf(*leaving.toTypedArray()).whenComplete { _, _ -> unload(game, 5) }
    }

    fun shutdown() {
        openings.clear()
        games.forEach { it.match.moveTo(GameState.CLOSED) }
        for (game in games) game.world.players.forEach { game.remove(it, canReturn = false) }
        plugin.visits.endAll()
        for (game in games) {
            game.world.players.forEach { it.teleport(plugin.server.respawnWorld.spawnLocation) }
            plugin.worlds.close(game.world)
        }
        games.clear()
    }

    private fun placesLeft(game: Game) = game.maxPlayers - game.lobby.size - plugin.visits.joiningCount(game)

    private fun matches(arena: Arena, size: Int, wantedSize: Int?, wantedArena: Arena?) =
        (wantedSize == null || size == wantedSize) && (wantedArena == null || arena.id == wantedArena.id)

    private fun open(teamSize: Int?, arena: Arena?): Opening? {
        if (games.size + openings.size >= plugin.settings.maxGames) return null
        val choices = (arena?.let { listOf(it) } ?: plugin.arenas.arenas.values)
            .flatMap { choice -> choice.teamSizes.map { choice to it } }
            .filter { teamSize == null || it.second == teamSize }
        // maps that are not running yet come first so players see something different
        val (choice, size) = choices.shuffled().minByOrNull { (arena, _) -> games.count { it.arena.id == arena.id } } ?: return null

        val opening = Opening(choice, size)
        openings += opening
        val id = "game_${choice.id}_${UUID.randomUUID().toString().take(8)}"
        plugin.worlds.open(id, choice.map).whenComplete { world, error ->
            if (!plugin.isEnabled) return@whenComplete
            if (error != null) return@whenComplete fail(opening, error)
            val game = Game(plugin, choice, size, world)
            val chunks = game.chunks().map { (x, z) -> world.getChunkAtAsync(x, z).thenAccept { game.keepLoaded(it) } }
            CompletableFuture.allOf(*chunks.toTypedArray()).whenComplete { _, chunkError ->
                val problem = chunkError ?: if (game.hasGround()) null else IllegalStateException("the map is missing or broken")
                if (problem != null) {
                    plugin.worlds.close(world)
                    fail(opening, problem)
                } else {
                    openings -= opening
                    games += game
                    opening.queue.mapNotNull { plugin.server.getPlayer(it) }.forEach { enter(it, game) }
                    // everybody who asked for it is gone again
                    if (opening.queue.isEmpty()) close(game)
                }
            }
        }
        return opening
    }

    private fun fail(opening: Opening, error: Throwable) {
        openings -= opening
        plugin.logger.log(Level.SEVERE, "The map of ${opening.arena.id} could not be loaded", error)
        opening.queue.mapNotNull { plugin.server.getPlayer(it) }.forEach { plugin.messages.send(it, "errors.world") }
    }

    private fun enter(player: Player, game: Game, then: () -> Unit = {}) {
        send(player, game, game.arena.lobby.location(game.world)) {
            if (game.match.state.isLobby) {
                game.enterLobby(player)
                then()
            } else {
                game.spectate(player)
            }
        }
    }

    private fun send(player: Player, game: Game, target: Location, then: () -> Unit) {
        if (player.isDead) return plugin.messages.send(player, "errors.dead")
        plugin.visits.join(player, game, target) { arrived ->
            if (arrived && game.match.state != GameState.CLOSED) return@join then()
            plugin.visits.sendHome(player)
            plugin.messages.send(player, "errors.world")
        }
    }

    private fun unload(game: Game, attempts: Int) {
        // whoever could not be teleported would keep the world loaded
        game.world.players.forEach { plugin.visits.moveOut(it) }
        if (game.world.players.isEmpty() && plugin.visits.joiningCount(game) == 0) {
            plugin.worlds.close(game.world).whenComplete { _, error ->
                if (error == null) return@whenComplete
                plugin.logger.warning("${game.world.name} is still there: ${error.message}")
            }
            games -= game
        } else if (attempts > 0) {
            plugin.server.scheduler.runTaskLater(plugin, Runnable { unload(game, attempts - 1) }, 20)
        } else {
            plugin.logger.warning("${game.world.name} still has players in it and stays loaded")
            games -= game
        }
    }
}
