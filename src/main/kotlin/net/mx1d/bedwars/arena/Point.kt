package net.mx1d.bedwars.arena

import org.bukkit.Location
import org.bukkit.World
import org.bukkit.block.BlockFace
import java.util.Locale

// saved in arena.yml as "x y z yaw pitch"
data class Point(val x: Double, val y: Double, val z: Double, val yaw: Float = 0f, val pitch: Float = 0f) {

    fun location(world: World) = Location(world, x, y, z, yaw, pitch)

    fun distanceSquared(x: Double, y: Double, z: Double): Double {
        val dx = this.x - x
        val dy = this.y - y
        val dz = this.z - z
        return dx * dx + dy * dy + dz * dz
    }

    override fun toString() = "%.2f %.2f %.2f %.1f %.1f".format(Locale.ROOT, x, y, z, yaw, pitch)

    companion object {
        fun parse(text: String): Point? {
            val parts = text.trim().split(Regex("\\s+")).map { it.toDoubleOrNull() ?: return null }
            if (parts.size != 3 && parts.size != 5) return null
            return Point(parts[0], parts[1], parts[2], parts.getOrElse(3) { 0.0 }.toFloat(), parts.getOrElse(4) { 0.0 }.toFloat())
        }

        fun of(location: Location) = Point(location.x, location.y, location.z, location.yaw, location.pitch)
    }
}

// the foot block of a bed and the direction its head points to
data class BedPoint(val x: Int, val y: Int, val z: Int, val facing: BlockFace) {

    val center get() = Point(x + 0.5 + facing.modX * 0.5, y.toDouble(), z + 0.5 + facing.modZ * 0.5)

    fun covers(x: Int, y: Int, z: Int) =
        y == this.y && ((x == this.x && z == this.z) || (x == this.x + facing.modX && z == this.z + facing.modZ))

    override fun toString() = "$x $y $z ${facing.name.lowercase()}"

    companion object {
        private val sides = listOf(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST)

        fun parse(text: String): BedPoint? {
            val parts = text.trim().split(Regex("\\s+"))
            if (parts.size != 4) return null
            val facing = sides.find { it.name.equals(parts[3], ignoreCase = true) } ?: return null
            return BedPoint(
                parts[0].toIntOrNull() ?: return null,
                parts[1].toIntOrNull() ?: return null,
                parts[2].toIntOrNull() ?: return null,
                facing
            )
        }
    }
}
