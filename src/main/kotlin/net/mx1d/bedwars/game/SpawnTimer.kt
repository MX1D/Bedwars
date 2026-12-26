package net.mx1d.bedwars.game

class SpawnTimer(interval: Int) {
    private var left = interval

    // when a generator gets faster, the item that is already on its way must not take longer than the new interval
    var interval = interval
        set(value) {
            field = value
            left = minOf(left, value)
        }

    val secondsLeft get() = (left + 19) / 20

    fun tick(): Boolean {
        if (interval <= 0) return false
        if (--left > 0) return false
        left = interval
        return true
    }
}
