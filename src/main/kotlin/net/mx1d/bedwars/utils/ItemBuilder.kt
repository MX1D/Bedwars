package net.mx1d.bedwars.utils

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Color
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.enchantments.Enchantment
import org.bukkit.inventory.ItemFlag
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.ItemMeta
import org.bukkit.inventory.meta.LeatherArmorMeta
import org.bukkit.inventory.meta.PotionMeta
import org.bukkit.persistence.PersistentDataType
import org.bukkit.potion.PotionEffect

class ItemBuilder(material: Material) {
    private val itemStack = ItemStack(material)

    fun name(name: Component) = meta { displayName(name.plain()) }

    fun lore(lore: List<Component>) = meta { lore(lore.map { it.plain() }) }

    fun amount(amount: Int) = apply { itemStack.amount = amount }

    fun enchant(enchantment: Enchantment, level: Int) = meta { addEnchant(enchantment, level, true) }

    fun tag(key: NamespacedKey, value: String) = meta { persistentDataContainer.set(key, PersistentDataType.STRING, value) }

    fun glow(glow: Boolean) = meta { setEnchantmentGlintOverride(if (glow) true else null) }

    fun unbreakable() = meta {
        isUnbreakable = true
        addItemFlags(ItemFlag.HIDE_UNBREAKABLE)
    }

    fun hideStats() = meta { addItemFlags(*ItemFlag.entries.toTypedArray()) }

    fun dye(color: Color) = apply { itemStack.editMeta(LeatherArmorMeta::class.java) { it.setColor(color) } }

    fun potion(effect: PotionEffect) = apply {
        itemStack.editMeta(PotionMeta::class.java) {
            it.addCustomEffect(effect, true)
            it.color = effect.type.color
        }
    }

    fun build() = itemStack

    private fun meta(edit: ItemMeta.() -> Unit) = apply { itemStack.editMeta { it.edit() } }

    // the client shows custom names in italics unless told otherwise
    private fun Component.plain() = decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE)
}
