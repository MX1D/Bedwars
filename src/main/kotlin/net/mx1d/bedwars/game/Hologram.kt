package net.mx1d.bedwars.game

import net.kyori.adventure.text.Component
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.entity.Display
import org.bukkit.entity.ItemDisplay
import org.bukkit.entity.TextDisplay
import org.bukkit.inventory.ItemStack
import org.bukkit.util.Transformation
import org.joml.Quaternionf
import org.joml.Vector3f
import kotlin.math.PI

// floating text with a block that slowly turns below it
class Hologram(location: Location, block: Material) {
    private val text = location.world.spawn(location.clone().add(0.0, 3.6, 0.0), TextDisplay::class.java) {
        it.billboard = Display.Billboard.VERTICAL
        it.isPersistent = false
    }
    private val item = location.world.spawn(location.clone().add(0.0, 2.9, 0.0), ItemDisplay::class.java) {
        it.setItemStack(ItemStack(block))
        it.isPersistent = false
        it.interpolationDuration = 20
    }
    private var angle = 0f

    fun text(lines: Component) = text.text(lines)

    // called once a second, the client fills in the frames between
    fun turn() {
        angle += (PI / 2).toFloat()
        item.interpolationDelay = 0
        item.transformation = Transformation(Vector3f(), Quaternionf().rotationY(angle), Vector3f(0.8f), Quaternionf())
    }
}
