package net.mx1d.bedwars.game

enum class TimedEvent {
    DIAMOND_2, EMERALD_2, DIAMOND_3, EMERALD_3, BEDS_GONE, SUDDEN_DEATH, END;

    val key = name.lowercase().replace('_', '-')
}

class Timeline(times: Map<TimedEvent, Int>) {
    private val upcoming = ArrayDeque(times.toList().sortedBy { it.second })

    var second = 0
        private set

    val next get() = upcoming.firstOrNull()?.first
    val secondsLeft get() = upcoming.firstOrNull()?.let { it.second - second } ?: 0

    fun advance(): List<TimedEvent> {
        second++
        return buildList {
            while (upcoming.isNotEmpty() && upcoming.first().second <= second) add(upcoming.removeFirst().first)
        }
    }

    // jumps right before the next event so it happens on the next tick
    fun skip(): TimedEvent? {
        val (event, at) = upcoming.firstOrNull() ?: return null
        second = maxOf(second, at - 1)
        return event
    }
}
