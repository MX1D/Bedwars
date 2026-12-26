package net.mx1d.bedwars.arena

import org.bukkit.configuration.file.YamlConfiguration
import java.nio.file.Path

data class Problem(val key: String, val team: TeamColor? = null) {
    override fun toString() = if (team == null) key else "$key (${team.id})"
}

class BaseDraft {
    var spawn: Point? = null
    var bed: BedPoint? = null
    var forge: Point? = null
    var shop: Point? = null
    var upgrades: Point? = null

    val isEmpty get() = spawn == null && bed == null && forge == null && shop == null && upgrades == null
}

// an arena that may still be missing things, this is what setup edits and what arena.yml holds
class ArenaDraft(val id: String) {
    var name = id
    var enabled = true
    var teamSizes = listOf(1)
    var minPlayers = 2
    var time = 6000L
    var lobby: Point? = null
    var spectator: Point? = null
    val bases = sortedMapOf<TeamColor, BaseDraft>()
    val diamonds = mutableListOf<Point>()
    val emeralds = mutableListOf<Point>()

    fun base(color: TeamColor): BaseDraft = bases.getOrPut(color) { BaseDraft() }

    fun problems() = buildList {
        val used = bases.filterValues { !it.isEmpty }
        if (used.size < 2) add(Problem("teams"))
        if (lobby == null) add(Problem("lobby"))
        if (spectator == null) add(Problem("spectator"))
        if (teamSizes.isEmpty()) add(Problem("sizes"))
        for ((color, base) in used) {
            if (base.spawn == null) add(Problem("spawn", color))
            if (base.bed == null) add(Problem("bed", color))
            if (base.forge == null) add(Problem("forge", color))
            if (base.shop == null) add(Problem("shop", color))
            if (base.upgrades == null) add(Problem("upgrades", color))
        }
    }

    fun build(map: Path): Arena? {
        if (problems().isNotEmpty()) return null
        return Arena(
            id = id,
            name = name,
            teamSizes = teamSizes,
            minPlayers = minPlayers,
            time = time,
            lobby = lobby ?: return null,
            spectator = spectator ?: return null,
            bases = bases.filterValues { !it.isEmpty }.mapValues { (color, base) ->
                TeamBase(
                    color,
                    base.spawn ?: return null,
                    base.bed ?: return null,
                    base.forge ?: return null,
                    base.shop ?: return null,
                    base.upgrades ?: return null
                )
            },
            diamonds = diamonds.toList(),
            emeralds = emeralds.toList(),
            map = map
        )
    }

    fun toYaml() = YamlConfiguration().apply {
        // a configuration has a name of its own
        set("name", this@ArenaDraft.name)
        set("enabled", enabled)
        set("team-sizes", teamSizes)
        set("min-players", minPlayers)
        set("time", time)
        set("lobby", lobby?.toString())
        set("spectator", spectator?.toString())
        for ((color, base) in bases) {
            if (base.isEmpty) continue
            set("teams.${color.id}.spawn", base.spawn?.toString())
            set("teams.${color.id}.bed", base.bed?.toString())
            set("teams.${color.id}.forge", base.forge?.toString())
            set("teams.${color.id}.shop", base.shop?.toString())
            set("teams.${color.id}.upgrades", base.upgrades?.toString())
        }
        set("diamonds", diamonds.map { it.toString() })
        set("emeralds", emeralds.map { it.toString() })
    }

    companion object {
        const val MAX_TEAM_SIZE = 4

        fun fromYaml(id: String, yaml: YamlConfiguration, warn: (String) -> Unit) = ArenaDraft(id).apply {
            fun point(path: String): Point? {
                val text = yaml.getString(path) ?: return null
                return Point.parse(text) ?: null.also { warn("$path is not a position: $text") }
            }

            fun points(path: String) = yaml.getStringList(path).mapNotNull { text ->
                Point.parse(text) ?: null.also { warn("$path has a bad position: $text") }
            }

            name = yaml.getString("name") ?: id
            enabled = yaml.getBoolean("enabled", true)
            teamSizes = yaml.getIntegerList("team-sizes").filter { it in 1..MAX_TEAM_SIZE }.distinct().sorted()
            minPlayers = yaml.getInt("min-players", 2).coerceAtLeast(2)
            time = yaml.getLong("time", 6000)
            lobby = point("lobby")
            spectator = point("spectator")
            yaml.getConfigurationSection("teams")?.getKeys(false)?.forEach { key ->
                val color = TeamColor.of(key)
                if (color == null) {
                    warn("unknown team color: $key")
                    return@forEach
                }
                base(color).apply {
                    spawn = point("teams.$key.spawn")
                    forge = point("teams.$key.forge")
                    shop = point("teams.$key.shop")
                    upgrades = point("teams.$key.upgrades")
                    bed = yaml.getString("teams.$key.bed")?.let { text ->
                        BedPoint.parse(text) ?: null.also { warn("teams.$key.bed is not a bed: $text") }
                    }
                }
            }
            diamonds += points("diamonds")
            emeralds += points("emeralds")
        }
    }
}
