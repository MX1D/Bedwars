package net.mx1d.bedwars.game

import io.papermc.paper.scoreboard.numbers.NumberFormat
import net.kyori.adventure.text.Component
import net.mx1d.bedwars.managers.Messages
import org.bukkit.entity.Player
import org.bukkit.scoreboard.Criteria
import org.bukkit.scoreboard.DisplaySlot
import org.bukkit.scoreboard.Scoreboard
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

// the sidebar and the colored names above heads, one scoreboard per player
class GameBoard(private val game: Game, private val messages: Messages) {
    private class View(val board: Scoreboard, val before: Scoreboard, var lines: List<Component> = emptyList())

    private val views = mutableMapOf<UUID, View>()

    fun show(player: Player) {
        if (player.uniqueId in views) return
        val board = player.server.scoreboardManager.newScoreboard
        board.registerNewObjective(SIDEBAR, Criteria.DUMMY, messages.get("board.title")).apply {
            displaySlot = DisplaySlot.SIDEBAR
            numberFormat(NumberFormat.blank())
        }
        views[player.uniqueId] = View(board, player.scoreboard)
        player.scoreboard = board
        update(player)
    }

    fun hide(player: Player) {
        views.remove(player.uniqueId)?.let { player.scoreboard = it.before }
    }

    fun colorNames() {
        for (view in views.values) {
            for (team in game.match.teams.values) {
                val entry = view.board.getTeam(team.color.id) ?: view.board.registerNewTeam(team.color.id).apply {
                    // friendly fire stays allowed here, without it nobody would feel their own explosions.
                    // hits between team members are cancelled in FightListener
                    color(team.color.text)
                    setCanSeeFriendlyInvisibles(true)
                }
                team.members.keys.mapNotNull { game.players[it]?.name }.filterNot { entry.hasEntry(it) }.forEach { entry.addEntry(it) }
            }
        }
    }

    fun update(player: Player) {
        val view = views[player.uniqueId] ?: return
        val objective = view.board.getObjective(SIDEBAR) ?: return
        val lines = if (game.match.state.isLobby) lobby() else playing(player)

        // only touch lines that changed, anything else is a packet for nothing
        for ((index, line) in lines.withIndex()) {
            if (view.lines.getOrNull(index) == line && view.lines.size == lines.size) continue
            objective.getScore("line$index").apply {
                score = lines.size - index
                customName(line)
            }
        }
        for (index in lines.size until view.lines.size) view.board.resetScores("line$index")
        view.lines = lines
    }

    private fun lobby() = messages.lines(
        "board.lobby",
        "date" to DATE.format(LocalDate.now()),
        "arena" to game.arena.name,
        "mode" to messages.mode(game.teamSize),
        "players" to game.lobby.size,
        "max" to game.maxPlayers,
        "status" to if (game.match.state == GameState.STARTING) {
            messages.get("board.starting", "seconds" to game.countdown)
        } else {
            messages.get("board.waiting")
        }
    )

    private fun playing(player: Player): List<Component> {
        val self = game.players[player.uniqueId]
        val event = game.timeline.next
        val values = arrayOf<Pair<String, Any>>(
            "date" to DATE.format(LocalDate.now()),
            "event" to (event?.let { messages.get("events.${it.key}") } ?: messages.get("board.no-event")),
            "time" to Messages.time(game.timeline.secondsLeft),
            "kills" to (self?.kills ?: 0),
            "finals" to (self?.finalKills ?: 0),
            "beds" to (self?.beds ?: 0)
        )
        return messages.raw("board.playing").flatMap { line ->
            if (line == "<teams>") game.match.teams.values.map { team(it, self) } else listOf(messages.parse(line, values))
        }
    }

    private fun team(team: Team, self: GamePlayer?) = messages.get(
        "board.team",
        "team" to messages.team(team.color),
        "status" to when {
            team.hasBed && (team.standing > 0 || game.match.isPractice) -> messages.get("board.bed")
            team.standing > 0 -> messages.get("board.no-bed", "players" to team.standing)
            else -> messages.get("board.out")
        },
        "you" to if (team == self?.team) messages.get("board.you") else Component.empty()
    )

    companion object {
        private const val SIDEBAR = "bedwars"
        private val DATE = DateTimeFormatter.ofPattern("dd/MM/yy")
    }
}
