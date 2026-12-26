package net.mx1d.bedwars.game

import net.mx1d.bedwars.arena.TeamColor
import java.util.UUID

enum class Death { RESPAWN, FINAL }

data class Result(val winner: Team?)

// the rules of a game without any world or player objects
class Match(colors: Collection<TeamColor>) {
    val teams = colors.associateWith { Team(it) }

    var state = GameState.WAITING
        private set

    // started with a single team, there is nobody to win against so only leaving ends it
    var isPractice = false
        private set

    fun moveTo(next: GameState): Boolean {
        if (!state.canBecome(next)) return false
        state = next
        return true
    }

    fun start(assignment: Map<UUID, TeamColor>): Boolean {
        if (assignment.isEmpty() || !moveTo(GameState.PLAYING)) return false
        assignment.forEach { (id, color) -> teams.getValue(color).members[id] = Life.ALIVE }
        isPractice = teams.values.count { it.members.isNotEmpty() } == 1
        if (!isPractice) teams.values.filter { it.members.isEmpty() }.forEach { it.hasBed = false }
        return true
    }

    fun teamOf(id: UUID) = teams.values.find { id in it.members }

    fun life(id: UUID) = teamOf(id)?.members?.get(id)

    fun breakBed(color: TeamColor): Boolean {
        val team = teams[color] ?: return false
        if (state != GameState.PLAYING || !team.hasBed) return false
        team.hasBed = false
        // somebody who is gone cannot come back without a bed. a player who is already respawning still can
        team.members.replaceAll { _, life -> if (life == Life.OFFLINE) Life.OUT else life }
        return true
    }

    fun die(id: UUID): Death? {
        val team = teamOf(id) ?: return null
        if (state != GameState.PLAYING || team.members[id] != Life.ALIVE) return null
        team.members[id] = if (team.hasBed) Life.RESPAWNING else Life.OUT
        return if (team.hasBed) Death.RESPAWN else Death.FINAL
    }

    fun respawn(id: UUID): Boolean = change(id, Life.RESPAWNING, Life.ALIVE)

    fun disconnect(id: UUID) {
        val team = teamOf(id) ?: return
        if (team.members[id] == Life.OUT) return
        team.members[id] = if (team.hasBed) Life.OFFLINE else Life.OUT
    }

    fun reconnect(id: UUID): Boolean = change(id, Life.OFFLINE, Life.RESPAWNING)

    fun eliminate(id: UUID) {
        val team = teamOf(id) ?: return
        team.members[id] = Life.OUT
        if (team.standing == 0) team.hasBed = false
    }

    fun result(): Result? {
        if (state != GameState.PLAYING) return null
        val left = teams.values.filter { it.standing > 0 }
        return when {
            left.isEmpty() -> Result(null)
            left.size == 1 && !isPractice -> Result(left.first())
            else -> null
        }
    }

    private fun change(id: UUID, from: Life, to: Life): Boolean {
        val team = teamOf(id) ?: return false
        if (team.members[id] != from) return false
        team.members[id] = to
        return true
    }
}
