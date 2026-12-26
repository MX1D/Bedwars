package net.mx1d.bedwars.game

import java.util.UUID

class CombatLog(private val memory: Int) {
    private data class Hit(val attacker: UUID, val tick: Int)

    private val hits = mutableMapOf<UUID, Hit>()

    fun hit(victim: UUID, attacker: UUID, tick: Int) {
        if (victim != attacker) hits[victim] = Hit(attacker, tick)
    }

    // forgets the hit so one fight cannot pay out twice
    fun takeKiller(victim: UUID, tick: Int): UUID? {
        val hit = hits.remove(victim) ?: return null
        return hit.attacker.takeIf { tick - hit.tick <= memory }
    }
}
