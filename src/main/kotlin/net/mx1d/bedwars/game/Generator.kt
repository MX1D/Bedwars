package net.mx1d.bedwars.game

import net.mx1d.bedwars.shop.Resource
import org.bukkit.Location
import org.bukkit.entity.Item
import org.bukkit.inventory.ItemStack
import org.bukkit.util.Vector
import kotlin.math.roundToInt

class Generator(private val location: Location, private val resource: Resource, seconds: Double, private val limit: Int) {
    private val timer = SpawnTimer(ticks(seconds))

    val secondsLeft get() = timer.secondsLeft

    fun speed(seconds: Double) {
        timer.interval = ticks(seconds)
    }

    fun tick() {
        if (!timer.tick() || lying() >= limit) return
        location.world.dropItem(location, ItemStack(resource.material)) {
            it.velocity = Vector()
            it.isUnlimitedLifetime = true
            it.setCanMobPickup(false)
        }
    }

    private fun lying() = location.world.getNearbyEntitiesByType(Item::class.java, location, 2.5)
        .sumOf { if (it.itemStack.type == resource.material) it.itemStack.amount else 0 }

    private fun ticks(seconds: Double) = (seconds * 20).roundToInt()
}
