package net.mx1d.bedwars.shop

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.MiniMessage
import org.bukkit.Material
import org.bukkit.configuration.ConfigurationSection

enum class Upgrade { SHARPNESS, PROTECTION, HASTE, FORGE, HEALING }

enum class Trap { ALARM, SLOWNESS, FATIGUE, COUNTER }

data class UpgradeInfo(val upgrade: Upgrade, val icon: Material, val name: Component, val lore: List<Component>, val prices: List<Int>)

data class TrapInfo(val trap: Trap, val icon: Material, val name: Component, val lore: List<Component>)

class UpgradeConfig(config: ConfigurationSection, private val warn: (String) -> Unit) {
    val upgrades = Upgrade.entries.mapNotNull { upgrade ->
        val section = config.getConfigurationSection("upgrades.${upgrade.name.lowercase()}") ?: return@mapNotNull null
        val prices = section.getIntegerList("prices").filter { it > 0 }.take(limit(upgrade))
        UpgradeInfo(upgrade, icon(section) ?: return@mapNotNull null, name(section), lore(section), prices)
    }

    val traps = Trap.entries.mapNotNull { trap ->
        val section = config.getConfigurationSection("traps.${trap.name.lowercase()}") ?: return@mapNotNull null
        TrapInfo(trap, icon(section) ?: return@mapNotNull null, name(section), lore(section))
    }

    // the next trap costs more for every one that is already waiting
    private val trapPrices = config.getIntegerList("trap-prices").filter { it > 0 }.ifEmpty { listOf(1, 2, 4) }

    fun trapPrice(queued: Int) = Price(trapPrices.getOrElse(queued) { trapPrices.last() }, Resource.DIAMOND)

    private fun limit(upgrade: Upgrade) = when (upgrade) {
        Upgrade.SHARPNESS, Upgrade.HEALING -> 1
        Upgrade.HASTE -> 2
        Upgrade.PROTECTION, Upgrade.FORGE -> 4
    }

    private fun icon(section: ConfigurationSection): Material? {
        val icon = Material.matchMaterial(section.getString("icon").orEmpty())?.takeIf { it.isItem }
        if (icon == null) warn("${section.currentPath}: unknown icon ${section.getString("icon")}")
        return icon
    }

    private fun name(section: ConfigurationSection) = MiniMessage.miniMessage().deserialize(section.getString("name") ?: section.name)

    private fun lore(section: ConfigurationSection) = section.getStringList("lore").map { MiniMessage.miniMessage().deserialize(it) }
}
