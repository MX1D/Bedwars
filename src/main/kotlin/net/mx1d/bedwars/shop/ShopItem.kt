package net.mx1d.bedwars.shop

import net.kyori.adventure.text.Component
import net.mx1d.bedwars.arena.TeamColor
import net.mx1d.bedwars.utils.ItemBuilder
import net.mx1d.bedwars.utils.Keys
import org.bukkit.Material
import org.bukkit.enchantments.Enchantment
import org.bukkit.inventory.ItemStack
import org.bukkit.potion.PotionEffect

enum class Special { FIREBALL, TNT, BRIDGE_EGG }

enum class ItemKind {
    ITEM,
    // worn until the game ends
    ARMOR,
    // comes back after a death, one level lower
    TOOL
}

data class Tier(
    val material: String,
    val amount: Int,
    val price: Price,
    val enchants: Map<Enchantment, Int> = emptyMap(),
    val effect: PotionEffect? = null,
    val special: Special? = null,
    val name: Component? = null
) {
    // TEAM_WOOL turns into RED_WOOL and so on
    fun material(color: TeamColor): Material =
        if (material.startsWith(TEAM)) color.material(material.removePrefix(TEAM)) else Material.valueOf(material)

    fun create(color: TeamColor): ItemStack {
        val type = material(color)
        return ItemBuilder(type).amount(amount).apply {
            if (type.maxDurability > 0) unbreakable()
            enchants.forEach { (enchantment, level) -> enchant(enchantment, level) }
            effect?.let { potion(it) }
            special?.let { tag(Keys.special, it.name) }
            if (effect != null || special != null) name?.let { name(it) }
        }.build()
    }

    companion object {
        const val TEAM = "TEAM_"
    }
}

data class ShopItem(val id: String, val name: Component, val lore: List<Component>, val kind: ItemKind, val tiers: List<Tier>) {

    // the tier somebody with this level buys next, null when there is nothing left
    fun next(level: Int) = if (kind == ItemKind.ITEM) tiers.first() else tiers.getOrNull(level)
}

data class ShopCategory(val name: Component, val icon: Material, val items: List<ShopItem>)
