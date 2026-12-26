package net.mx1d.bedwars.game

import net.kyori.adventure.text.Component
import net.mx1d.bedwars.Bedwars
import net.mx1d.bedwars.arena.Arena
import net.mx1d.bedwars.arena.BuildArea
import net.mx1d.bedwars.arena.TeamColor
import net.mx1d.bedwars.shop.Resource
import net.mx1d.bedwars.shop.Trap
import net.mx1d.bedwars.shop.Upgrade
import net.mx1d.bedwars.stats.Stats
import net.mx1d.bedwars.utils.ItemBuilder
import net.mx1d.bedwars.utils.Keys
import org.bukkit.Chunk
import org.bukkit.FireworkEffect
import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.entity.Firework
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import java.util.UUID
import kotlin.math.floor

class Game(private val plugin: Bedwars, val arena: Arena, val teamSize: Int, val world: World) {
    // a reload only changes games that start after it
    val settings = plugin.settings
    private val messages = plugin.messages

    val match = Match(arena.bases.keys)
    val area = BuildArea(arena, settings.margin, settings.height, settings.depth, settings.protectRadius)
    val timeline = Timeline(settings.timeline)
    val shop = plugin.shop
    val placed = PlacedBlocks()
    val fights = Fights(this, settings, messages)
    val scene = Scene(this, settings, messages)
    private val board = GameBoard(this, messages)
    private val bridges = mutableListOf<Bridge>()

    val lobby = linkedSetOf<UUID>()
    val picks = mutableMapOf<UUID, TeamColor>()
    val players = linkedMapOf<UUID, GamePlayer>()

    val maxPlayers = arena.bases.size * teamSize
    val minPlayers = minOf(arena.minPlayers, maxPlayers)

    var ticks = 0
        private set
    var countdown = settings.countdown
        private set
    private var isForced = false
    private var idle = 0
    private var endsAt = 0

    val isFull get() = lobby.size >= maxPlayers

    fun online(team: Team) = world.players.filter { it.uniqueId in team.members }

    fun nameOf(player: GamePlayer): Component = Component.text(player.name, player.team.color.text)

    fun isAlive(player: Player) = match.life(player.uniqueId) == Life.ALIVE

    fun isProtected(player: Player) = (players[player.uniqueId]?.protectedUntil ?: 0) > ticks

    fun enterLobby(player: Player) {
        lobby += player.uniqueId
        show(player)
        player.gameMode = GameMode.ADVENTURE
        player.inventory.setItem(0, ItemBuilder(Material.WHITE_WOOL).name(messages.get("lobby.team-item")).tag(Keys.lobby, "team").build())
        player.inventory.setItem(8, ItemBuilder(Material.RED_DYE).name(messages.get("lobby.leave-item")).tag(Keys.lobby, "leave").build())
        messages.send(world, "lobby.joined", "player" to player.name, "players" to lobby.size, "max" to maxPlayers)
        if (isFull && countdown > settings.fullCountdown) countdown = settings.fullCountdown
    }

    fun pick(player: Player, color: TeamColor): Boolean {
        if (picks.count { it.value == color && it.key != player.uniqueId } >= teamSize) return false
        picks[player.uniqueId] = color
        return true
    }

    fun spectate(player: Player) {
        player.gameMode = GameMode.SPECTATOR
        show(player)
        board.colorNames()
        messages.send(player, "spectate.started")
    }

    fun rejoin(player: Player): Boolean {
        val gamePlayer = players[player.uniqueId] ?: return false
        if (!match.reconnect(player.uniqueId)) return false
        show(player)
        board.colorNames()
        player.gameMode = GameMode.SPECTATOR
        gamePlayer.respawnAt = ticks + settings.respawnSeconds * 20
        messages.send(world, "game.rejoined", "player" to nameOf(gamePlayer))
        return true
    }

    private fun show(player: Player) {
        board.show(player)
        // only for this player, world time can be shared between worlds
        player.setPlayerTime(arena.time, false)
    }

    // the player is about to be somewhere else, for good unless canReturn
    fun remove(player: Player, canReturn: Boolean) {
        removePearls(player)
        board.hide(player)
        player.resetPlayerTime()
        picks -= player.uniqueId
        if (lobby.remove(player.uniqueId) && match.state.isLobby) {
            messages.send(world, "lobby.left", "player" to player.name, "players" to lobby.size, "max" to maxPlayers)
        }

        val gamePlayer = players[player.uniqueId] ?: return
        if (match.state != GameState.PLAYING || match.life(player.uniqueId) == Life.OUT) return
        fights.quit(player)
        if (canReturn) match.disconnect(player.uniqueId) else match.eliminate(player.uniqueId)
        val isGone = match.life(player.uniqueId) == Life.OUT
        gamePlayer.rejoinUntil = ticks + settings.rejoinSeconds * 20
        messages.send(world, if (isGone) "game.gone" else "game.disconnected", "player" to nameOf(gamePlayer))
        if (isGone) announceTeam(gamePlayer.team)
    }

    fun tick() {
        ticks++
        catchFalling()
        when (match.state) {
            GameState.WAITING, GameState.STARTING -> if (ticks % 20 == 0) tickLobby()
            GameState.PLAYING -> tickPlaying()
            GameState.ENDING -> tickEnding()
            GameState.CLOSED -> return
        }
        if (ticks % 20 == 0) world.players.forEach { board.update(it) }
    }

    fun forceStart(): Boolean {
        if (!match.state.isLobby || lobby.isEmpty()) return false
        isForced = true
        countdown = minOf(countdown, 5)
        return true
    }

    private fun catchFalling() {
        for (player in world.players) {
            if (player.location.y >= area.voidY) continue
            when {
                match.state.isLobby -> player.teleport(arena.lobby.location(world))
                match.state == GameState.PLAYING && isAlive(player) -> fights.die(player, true)
                else -> player.teleport(arena.spectator.location(world))
            }
        }
    }

    fun skip() = if (match.state == GameState.PLAYING) timeline.skip() else null

    private fun tickLobby() {
        idle = if (world.players.isEmpty()) idle + 1 else 0
        if (idle >= IDLE_SECONDS) return plugin.games.close(this)

        val isReady = lobby.size >= minPlayers || (isForced && lobby.isNotEmpty())
        if (match.state == GameState.WAITING) {
            if (!isReady) return
            match.moveTo(GameState.STARTING)
        } else if (!isReady) {
            match.moveTo(GameState.WAITING)
            countdown = settings.countdown
            isForced = false
            messages.send(world, "lobby.cancelled")
            return
        }

        if (countdown <= 0) return start()
        if (countdown <= 5 || countdown % 10 == 0) {
            messages.send(world, messages.counted("lobby.countdown", countdown), "seconds" to countdown)
            world.players.forEach { it.playSound(it.location, Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1f) }
        }
        countdown--
    }

    private fun start() {
        val present = lobby.mapNotNull { plugin.server.getPlayer(it) }
        val teams = TeamBalancer.assign(present.map { it.uniqueId }, picks, arena.bases.keys.toList(), teamSize)
        if (!match.start(teams)) return
        lobby.clear()
        for (player in present) {
            val team = match.teamOf(player.uniqueId) ?: continue
            players[player.uniqueId] = GamePlayer(player.uniqueId, player.name, team)
        }

        world.worldBorder.apply {
            setCenter(area.centerX, area.centerZ)
            size = area.width + 20
            damageAmount = 1.0
            damageBuffer = 0.0
        }
        scene.build()
        board.colorNames()
        players.values.forEach { gamePlayer ->
            val player = gamePlayer.player ?: return@forEach
            spawn(player, gamePlayer)
            messages.title(player, "start", "team" to messages.team(gamePlayer.team.color))
            messages.lines("game.intro").forEach { player.sendMessage(it) }
        }
        if (match.isPractice) messages.send(world, "game.practice")
    }

    private fun tickPlaying() {
        scene.tick()
        bridges.removeIf { !it.tick() }

        for (gamePlayer in players.values) {
            when (match.life(gamePlayer.id)) {
                Life.RESPAWNING -> tickRespawn(gamePlayer)
                Life.OFFLINE -> if (ticks >= gamePlayer.rejoinUntil) {
                    match.eliminate(gamePlayer.id)
                    messages.send(world, "game.gone", "player" to nameOf(gamePlayer))
                    announceTeam(gamePlayer.team)
                }
                else -> {}
            }
        }

        if (ticks % 20 == 0) {
            timeline.advance().forEach { happen(it) }
            scene.second()
            match.teams.values.forEach { tickBase(it) }
        }
        match.result()?.let { end(it) }
    }

    private fun tickEnding() {
        if (ticks % 20 == 0) {
            for (player in world.players.filter { isAlive(it) }) celebrate(player, players.getValue(player.uniqueId).team)
        }
        if (ticks >= endsAt) plugin.games.close(this)
    }

    // called after a death was counted
    fun afterDeath(player: Player, victim: GamePlayer, death: Death) {
        removePearls(player)
        plugin.snapshots.clear(player)
        player.gameMode = GameMode.SPECTATOR
        player.teleport(arena.spectator.location(world))
        if (death == Death.RESPAWN) {
            victim.respawnAt = ticks + settings.respawnSeconds * 20
        } else {
            messages.title(player, "eliminated")
            messages.send(player, "spectate.out")
            announceTeam(victim.team)
        }
    }

    // a pearl that lands later would pull the player back to it, even out of another world
    private fun removePearls(player: Player) = player.enderPearls.filter { it.world == world }.forEach { it.remove() }

    private fun tickRespawn(gamePlayer: GamePlayer) {
        val player = gamePlayer.player ?: return
        val left = gamePlayer.respawnAt - ticks
        if (left > 0) {
            if (left % 20 == 0) messages.title(player, "respawning", "seconds" to left / 20, seconds = 1)
            return
        }
        match.respawn(gamePlayer.id)
        spawn(player, gamePlayer)
        gamePlayer.protectedUntil = ticks + settings.respawnProtection * 20
        messages.title(player, "respawned", seconds = 1)
    }

    private fun spawn(player: Player, gamePlayer: GamePlayer) {
        plugin.snapshots.clear(player)
        player.teleport(arena.bases.getValue(gamePlayer.team.color).spawn.location(world))
        player.gameMode = GameMode.SURVIVAL
        Loadout.equip(player, gamePlayer)
    }

    fun bedAt(block: Block) = arena.bases.values.find { it.bed.covers(block.x, block.y, block.z) }?.color

    fun breakBed(color: TeamColor, breaker: GamePlayer?) {
        if (!match.breakBed(color)) return
        val team = match.teams.getValue(color)
        breaker?.let { it.beds++ }
        scene.removeBed(arena.bases.getValue(color).bed)

        if (breaker != null) {
            messages.send(world, "game.bed-broken", "team" to messages.team(color), "player" to nameOf(breaker))
        }
        online(team).forEach {
            messages.title(it, "bed-lost")
            it.playSound(it.location, Sound.ENTITY_WITHER_DEATH, 0.7f, 1f)
        }
        world.players.filter { it.uniqueId !in team.members }.forEach { it.playSound(it.location, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 1.2f) }
        announceTeam(team)
    }

    // the base a place belongs to, null when it is in the open
    fun baseAt(location: Location) = arena.bases.values.find {
        it.spawn.distanceSquared(location.x, location.y, location.z) < settings.baseRadius * settings.baseRadius
    }?.let { match.teams[it.color] }

    fun canBuild(block: Block) = area.contains(block.x, block.y, block.z) && !area.isGuarded(block.x, block.y, block.z)

    fun throwBridge(egg: Projectile, team: Team) {
        bridges += Bridge(this, egg, team, settings.bridgeLength)
    }

    fun refresh(team: Team) {
        scene.updateForge(team)
        for (id in team.members.filterValues { it == Life.ALIVE }.keys) {
            Loadout.refresh(plugin.server.getPlayer(id) ?: continue, players[id] ?: continue)
        }
    }

    private fun tickBase(team: Team) {
        if (team.standing == 0) return
        val inside = world.players.filter { isAlive(it) && baseAt(it.location) == team }
        val (own, intruders) = inside.partition { it.uniqueId in team.members }

        if (team.level(Upgrade.HEALING) > 0) own.forEach { it.addPotionEffect(PotionEffect(PotionEffectType.REGENERATION, 60, 0, true, false, true)) }

        val intruder = intruders.firstOrNull() ?: return
        val trap = team.traps.trigger(timeline.second, settings.trapCooldown) ?: return
        spring(trap, team, intruder, own)
    }

    private fun spring(trap: Trap, team: Team, intruder: Player, own: List<Player>) {
        when (trap) {
            Trap.ALARM -> {
                intruder.removePotionEffect(PotionEffectType.INVISIBILITY)
                intruder.addPotionEffect(PotionEffect(PotionEffectType.GLOWING, 200, 0))
            }
            Trap.SLOWNESS -> {
                intruder.addPotionEffect(PotionEffect(PotionEffectType.SLOWNESS, 160, 1))
                intruder.addPotionEffect(PotionEffect(PotionEffectType.BLINDNESS, 100, 0))
            }
            Trap.FATIGUE -> intruder.addPotionEffect(PotionEffect(PotionEffectType.MINING_FATIGUE, 200, 0))
            Trap.COUNTER -> own.forEach {
                it.addPotionEffect(PotionEffect(PotionEffectType.SPEED, 200, 1))
                it.addPotionEffect(PotionEffect(PotionEffectType.JUMP_BOOST, 200, 1))
            }
        }
        messages.send(intruder, "traps.stepped-in")
        val name = shop.upgrades.traps.find { it.trap == trap }?.name ?: Component.text(trap.name)
        for (member in online(team)) {
            messages.title(member, "trap", "trap" to name)
            member.playSound(member.location, Sound.BLOCK_BELL_USE, 1f, 1f)
        }
    }

    private fun happen(event: TimedEvent) {
        when (event) {
            TimedEvent.DIAMOND_2 -> scene.raise(Resource.DIAMOND, 2)
            TimedEvent.DIAMOND_3 -> scene.raise(Resource.DIAMOND, 3)
            TimedEvent.EMERALD_2 -> scene.raise(Resource.EMERALD, 2)
            TimedEvent.EMERALD_3 -> scene.raise(Resource.EMERALD, 3)
            TimedEvent.BEDS_GONE -> match.teams.values.filter { it.hasBed }.forEach { breakBed(it.color, null) }
            TimedEvent.SUDDEN_DEATH -> world.worldBorder.changeSize(settings.borderSize, settings.borderSeconds * 20L)
            TimedEvent.END -> return end(Result(null))
        }
        messages.send(world, "game.event.${event.key}")
        if (event == TimedEvent.SUDDEN_DEATH) messages.title(world, "sudden-death")
    }

    private fun announceTeam(team: Team) {
        if (team.members.isEmpty() || team.standing > 0) return
        scene.removeBed(arena.bases.getValue(team.color).bed)
        messages.send(world, "game.team-out", "team" to messages.team(team.color))
    }

    private fun end(result: Result) {
        if (!match.moveTo(GameState.ENDING)) return
        endsAt = ticks + settings.endSeconds * 20
        val winners = result.winner?.members?.keys.orEmpty()

        for (player in world.players) {
            messages.title(player, if (player.uniqueId in winners) "won" else "over", seconds = 4)
        }
        if (result.winner == null) {
            messages.send(world, "game.no-winner")
        } else {
            messages.send(world, "game.winner", "team" to messages.team(result.winner.color))
        }
        players.values.filter { it.kills > 0 }.sortedByDescending { it.kills }.take(3).forEachIndexed { index, player ->
            messages.send(world, messages.counted("game.best", player.kills), "place" to index + 1, "player" to nameOf(player), "kills" to player.kills)
        }
        messages.send(world, "game.again")

        if (match.isPractice) return
        plugin.stats.save(players.values.map {
            Stats(it.id, it.name, 1, if (it.id in winners) 1 else 0, it.kills, it.finalKills, it.deaths, it.beds)
        })
    }

    private fun celebrate(player: Player, team: Team) {
        world.spawn(player.location.add(0.0, 1.0, 0.0), Firework::class.java) {
            it.fireworkMeta = it.fireworkMeta.apply {
                addEffect(FireworkEffect.builder().withColor(team.color.dye.fireworkColor).withFlicker().build())
                power = 1
            }
        }
    }

    // the chunks that have to stay loaded, generators do nothing without theirs
    fun chunks(): List<Pair<Int, Int>> = (arena.landmarks + arena.lobby + arena.spectator)
        .map { Pair(floor(it.x).toInt() shr 4, floor(it.z).toInt() shr 4) }.distinct()

    // the server replaces chunks it cannot read with empty ones
    fun hasGround() = arena.bases.values.none { world.getHighestBlockAt(it.spawn.location(world)).isEmpty }

    fun keepLoaded(chunk: Chunk) = chunk.addPluginChunkTicket(plugin)

    companion object {
        // an empty lobby is given up after this
        private const val IDLE_SECONDS = 30
    }
}
