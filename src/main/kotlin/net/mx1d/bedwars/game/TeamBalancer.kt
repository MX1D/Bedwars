package net.mx1d.bedwars.game

import net.mx1d.bedwars.arena.TeamColor
import java.util.UUID

object TeamBalancer {

    // picks are kept as long as no team ends up with more than half of the players, so friends stay together
    // and there is always somebody to play against
    fun assign(players: List<UUID>, picks: Map<UUID, TeamColor>, colors: List<TeamColor>, teamSize: Int): Map<UUID, TeamColor> {
        val limit = minOf(teamSize, maxOf(1, players.size / 2))
        val teams = colors.associateWith { mutableListOf<UUID>() }
        val rest = mutableListOf<UUID>()

        for (id in players) {
            val team = picks[id]?.let { teams[it] }
            if (team != null && team.size < limit) team += id else rest += id
        }

        val needed = maxOf(2, (players.size + teamSize - 1) / teamSize).coerceAtMost(colors.size)
        val used = teams.values.filter { it.isNotEmpty() }.toMutableList()
        val free = teams.values.filter { it.isEmpty() }.toMutableList()
        while (used.size < needed && free.isNotEmpty()) used += free.removeFirst()

        for (id in rest) {
            var team = used.minBy { it.size }
            if (team.size >= teamSize && free.isNotEmpty()) {
                team = free.removeFirst()
                used += team
            }
            team += id
        }

        return teams.flatMap { (color, ids) -> ids.map { it to color } }.toMap()
    }
}
