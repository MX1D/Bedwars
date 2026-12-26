package net.mx1d.bedwars.stats

import java.util.UUID

data class Stats(
    val id: UUID,
    val name: String,
    val games: Int = 0,
    val wins: Int = 0,
    val kills: Int = 0,
    val finalKills: Int = 0,
    val deaths: Int = 0,
    val beds: Int = 0
) {
    val losses get() = games - wins
    val ratio get() = if (deaths == 0) kills.toDouble() else kills.toDouble() / deaths
}

enum class StatType(val column: String, val value: (Stats) -> Int) {
    WINS("wins", { it.wins }),
    KILLS("kills", { it.kills }),
    FINALS("final_kills", { it.finalKills }),
    BEDS("beds", { it.beds }),
    GAMES("games", { it.games });

    val id = name.lowercase()
}
