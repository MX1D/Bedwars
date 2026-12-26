package net.mx1d.bedwars.arena

import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.DyeColor
import org.bukkit.Material

enum class TeamColor(val text: NamedTextColor, val dye: DyeColor) {
    RED(NamedTextColor.RED, DyeColor.RED),
    BLUE(NamedTextColor.BLUE, DyeColor.BLUE),
    GREEN(NamedTextColor.GREEN, DyeColor.LIME),
    YELLOW(NamedTextColor.YELLOW, DyeColor.YELLOW),
    AQUA(NamedTextColor.AQUA, DyeColor.CYAN),
    WHITE(NamedTextColor.WHITE, DyeColor.WHITE),
    PINK(NamedTextColor.LIGHT_PURPLE, DyeColor.PINK),
    GRAY(NamedTextColor.DARK_GRAY, DyeColor.GRAY);

    val id = name.lowercase()

    fun material(suffix: String): Material = Material.valueOf("${dye.name}_$suffix")

    companion object {
        fun of(id: String) = entries.find { it.id == id.lowercase() }
    }
}
