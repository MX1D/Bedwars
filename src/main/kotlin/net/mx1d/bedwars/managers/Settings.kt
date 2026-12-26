package net.mx1d.bedwars.managers

import net.mx1d.bedwars.game.TimedEvent
import org.bukkit.configuration.ConfigurationSection

// seconds between two items, zero for none
data class ForgeLevel(val iron: Double, val gold: Double, val emerald: Double)

class Settings(config: ConfigurationSection, warn: (String) -> Unit) {
    val maxGames = config.getInt("max-games", 8).coerceAtLeast(1)

    val countdown = config.getInt("lobby.countdown", 30).coerceAtLeast(1)
    val fullCountdown = config.getInt("lobby.countdown-when-full", 10).coerceAtLeast(1)

    val respawnSeconds = config.getInt("game.respawn-seconds", 5).coerceAtLeast(1)
    val respawnProtection = config.getInt("game.respawn-protection-seconds", 3)
    val rejoinSeconds = config.getInt("game.rejoin-seconds", 120)
    val killCreditSeconds = config.getInt("game.kill-credit-seconds", 12)
    val endSeconds = config.getInt("game.end-seconds", 12).coerceAtLeast(1)
    val baseRadius = config.getDouble("game.base-radius", 14.0)
    val trapCooldown = config.getInt("game.trap-cooldown-seconds", 20)

    val margin = config.getInt("building.margin", 20).coerceAtLeast(0)
    val height = config.getInt("building.height", 35).coerceAtLeast(1)
    val depth = config.getInt("building.void-depth", 25).coerceAtLeast(5)
    val protectRadius = config.getDouble("building.protect-radius", 2.5)

    val forgeLevels = config.getMapList("generators.forge").map { level ->
        ForgeLevel(number(level["iron"]), number(level["gold"]), number(level["emerald"]))
    }.ifEmpty {
        warn("generators.forge is empty, using the default speed")
        listOf(ForgeLevel(1.2, 7.0, 0.0))
    }
    val diamondSeconds = intervals(config, "generators.diamond", listOf(30, 24, 14), warn)
    val emeraldSeconds = intervals(config, "generators.emerald", listOf(56, 42, 28), warn)
    val ironLimit = config.getInt("generators.limits.iron", 48)
    val goldLimit = config.getInt("generators.limits.gold", 12)
    val diamondLimit = config.getInt("generators.limits.diamond", 4)
    val emeraldLimit = config.getInt("generators.limits.emerald", 2)

    val timeline = TimedEvent.entries.associateWith { event -> config.getInt("timeline.${event.key}", 0) }
        .filter { (event, second) ->
            if (second <= 0) warn("timeline.${event.key} is missing, it will not happen")
            second > 0
        }
    val borderSize = config.getDouble("sudden-death.border-size", 20.0).coerceAtLeast(5.0)
    val borderSeconds = config.getInt("sudden-death.shrink-seconds", 240).coerceAtLeast(1)

    val fireballPower = config.getDouble("specials.fireball-power", 2.0).toFloat()
    val fireballCooldown = config.getInt("specials.fireball-cooldown-ticks", 12)
    val tntFuse = config.getInt("specials.tnt-fuse-ticks", 50)
    val bridgeLength = config.getInt("specials.bridge-length", 24)
    val ownExplosionDamage = config.getDouble("specials.own-explosion-damage", 0.25)

    private fun number(value: Any?) = (value as? Number)?.toDouble() ?: 0.0

    private fun intervals(config: ConfigurationSection, path: String, default: List<Int>, warn: (String) -> Unit): List<Int> {
        val values = config.getIntegerList(path).filter { it > 0 }
        if (values.size == default.size) return values
        warn("$path needs ${default.size} numbers, using $default")
        return default
    }
}
