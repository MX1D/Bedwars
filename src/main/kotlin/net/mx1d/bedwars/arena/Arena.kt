package net.mx1d.bedwars.arena

import java.nio.file.Path

data class TeamBase(
    val color: TeamColor,
    val spawn: Point,
    val bed: BedPoint,
    val forge: Point,
    val shop: Point,
    val upgrades: Point
)

class Arena(
    val id: String,
    val name: String,
    val teamSizes: List<Int>,
    val minPlayers: Int,
    val time: Long,
    val lobby: Point,
    val spectator: Point,
    val bases: Map<TeamColor, TeamBase>,
    val diamonds: List<Point>,
    val emeralds: List<Point>,
    val map: Path
) {
    // everything players care about, used to work out how far the arena reaches
    val landmarks = bases.values.flatMap { listOf(it.spawn, it.bed.center, it.forge, it.shop, it.upgrades) } + diamonds + emeralds
}
