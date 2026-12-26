package net.mx1d.bedwars.game

import net.mx1d.bedwars.shop.Trap

class TrapQueue {
    private val queue = ArrayDeque<Trap>()
    private var readyAt = 0

    val size get() = queue.size
    val list get() = queue.toList()

    fun add(trap: Trap): Boolean {
        if (queue.size >= MAX) return false
        queue += trap
        return true
    }

    // one trap per intrusion, otherwise a single rush would burn all of them at once
    fun trigger(second: Int, cooldown: Int): Trap? {
        if (second < readyAt) return null
        val trap = queue.removeFirstOrNull() ?: return null
        readyAt = second + cooldown
        return trap
    }

    companion object {
        const val MAX = 3
    }
}
