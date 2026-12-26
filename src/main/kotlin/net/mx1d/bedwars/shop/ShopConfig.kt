package net.mx1d.bedwars.shop

import io.papermc.paper.registry.RegistryAccess
import io.papermc.paper.registry.RegistryKey
import net.kyori.adventure.text.minimessage.MiniMessage
import net.mx1d.bedwars.arena.TeamColor
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.Registry
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.enchantments.Enchantment
import org.bukkit.potion.PotionEffect

class ShopConfig(config: ConfigurationSection, private val warn: (String) -> Unit) {
    val categories = config.getConfigurationSection("categories")?.let { section ->
        section.getKeys(false).mapNotNull { id -> section.getConfigurationSection(id)?.let { category(id, it) } }
    }.orEmpty()

    private val items = categories.flatMap { it.items }.associateBy { it.id }

    val quickBuy = config.getStringList("quick-buy").map { id ->
        if (id.isEmpty() || id == "-") null else items[id] ?: null.also { warn("quick-buy: there is no item called $id") }
    }

    private fun category(id: String, section: ConfigurationSection): ShopCategory? {
        val icon = Material.matchMaterial(section.getString("icon").orEmpty())?.takeIf { it.isItem }
        if (icon == null) {
            warn("$id: unknown icon ${section.getString("icon")}")
            return null
        }
        val entries = section.getConfigurationSection("items")
        return ShopCategory(
            MiniMessage.miniMessage().deserialize(section.getString("name") ?: id),
            icon,
            entries?.getKeys(false)?.mapNotNull { key -> entries.getConfigurationSection(key)?.let { item(key, it) } }.orEmpty()
        )
    }

    private fun item(id: String, section: ConfigurationSection): ShopItem? {
        val kind = ItemKind.entries.find { it.name.equals(section.getString("kind", "item"), ignoreCase = true) }
        if (kind == null) {
            warn("$id: unknown kind ${section.getString("kind")}")
            return null
        }

        val name = MiniMessage.miniMessage().deserialize(section.getString("name") ?: id)
        val tiers = section.getMapList("tiers").map { values ->
            section.createSection("tier", values)
        }.ifEmpty { listOf(section) }.map { tier(id, it) ?: return null }.map { it.copy(name = name) }

        if (kind == ItemKind.ARMOR && tiers.any { !it.material.endsWith("_BOOTS") }) {
            warn("$id: armor has to be set by its boots, for example IRON_BOOTS")
            return null
        }

        return ShopItem(id, name, section.getStringList("lore").map { MiniMessage.miniMessage().deserialize(it) }, kind, tiers)
    }

    private fun tier(id: String, section: ConfigurationSection): Tier? {
        val material = material(section.getString("material"), id) ?: return null
        val price = Price.parse(section.getString("price").orEmpty())
        if (price == null) {
            warn("$id: bad price \"${section.getString("price")}\", it should look like \"4 iron\"")
            return null
        }

        val special = section.getString("special")?.let { name ->
            Special.entries.find { it.name.equals(name.replace('-', '_'), ignoreCase = true) } ?: run {
                warn("$id: unknown special $name")
                return null
            }
        }

        val enchantments = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT)
        val enchants = mutableMapOf<Enchantment, Int>()
        section.getConfigurationSection("enchants")?.let { list ->
            for (key in list.getKeys(false)) {
                val enchantment = enchantments.get(NamespacedKey.minecraft(key.lowercase()))
                if (enchantment == null) warn("$id: unknown enchantment $key") else enchants[enchantment] = list.getInt(key)
            }
        }

        val effect = section.getConfigurationSection("effect")?.let { effect ->
            val type = Registry.MOB_EFFECT.get(NamespacedKey.minecraft(effect.getString("type").orEmpty().lowercase()))
            if (type == null) {
                warn("$id: unknown effect ${effect.getString("type")}")
                return null
            }
            PotionEffect(type, effect.getInt("seconds", 30) * 20, effect.getInt("level", 1) - 1)
        }

        return Tier(material, section.getInt("amount", 1).coerceIn(1, 64), price, enchants, effect, special)
    }

    private fun material(name: String?, id: String): String? {
        val material = name?.uppercase().orEmpty()
        val example = if (material.startsWith(Tier.TEAM)) "${TeamColor.RED.dye}_${material.removePrefix(Tier.TEAM)}" else material
        if (Material.getMaterial(example)?.isItem == true) return material
        warn("$id: unknown material $name")
        return null
    }
}
