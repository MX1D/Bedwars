package net.mx1d.bedwars.game

import net.mx1d.bedwars.arena.TeamColor
import net.mx1d.bedwars.shop.Upgrade
import java.util.UUID

enum class Life { ALIVE, RESPAWNING, OFFLINE, OUT }

class Team(val color: TeamColor) {
    val members = linkedMapOf<UUID, Life>()
    val traps = TrapQueue()
    var hasBed = true

    private val upgrades = mutableMapOf<Upgrade, Int>()

    val standing get() = members.values.count { it != Life.OUT }

    fun level(upgrade: Upgrade) = upgrades[upgrade] ?: 0

    fun raise(upgrade: Upgrade) {
        upgrades[upgrade] = level(upgrade) + 1
    }
}
