package net.mx1d.bedwars.game

import net.mx1d.bedwars.shop.ItemKind
import net.mx1d.bedwars.shop.ShopItem
import net.mx1d.bedwars.shop.Upgrade
import net.mx1d.bedwars.utils.ItemBuilder
import net.mx1d.bedwars.utils.Keys
import net.mx1d.bedwars.utils.tag
import org.bukkit.Color
import org.bukkit.Material
import org.bukkit.Tag
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType

// what a player always carries, built from what they and their team bought
object Loadout {
    private const val TOOL = "tool:"
    private const val SWORD = "sword"

    fun equip(player: Player, gamePlayer: GamePlayer) {
        player.inventory.clear()
        player.inventory.addItem(bound(ItemBuilder(Material.WOODEN_SWORD).unbreakable(), SWORD))
        gamePlayer.levels.filterKeys { it.kind == ItemKind.TOOL }.forEach { (item, level) ->
            player.inventory.addItem(tool(item, level, gamePlayer))
        }
        refresh(player, gamePlayer)
    }

    // armor, team enchantments and haste, called again whenever one of them changes
    fun refresh(player: Player, gamePlayer: GamePlayer) {
        val team = gamePlayer.team
        val color = team.color.dye.color
        val bought = gamePlayer.levels.keys.filter { it.kind == ItemKind.ARMOR }.maxByOrNull { strength(it) }
        val boots = bought?.tiers?.last()?.material ?: Material.LEATHER_BOOTS.name

        player.inventory.apply {
            setHelmet(armor(Material.LEATHER_HELMET, team, color))
            setChestplate(armor(Material.LEATHER_CHESTPLATE, team, color))
            setLeggings(armor(Material.valueOf(boots.replace("_BOOTS", "_LEGGINGS")), team, color))
            setBoots(armor(Material.valueOf(boots), team, color))
        }

        if (team.level(Upgrade.SHARPNESS) > 0) {
            for (item in player.inventory.contents.filterNotNull()) {
                if (Tag.ITEMS_SWORDS.isTagged(item.type)) item.addUnsafeEnchantment(Enchantment.SHARPNESS, team.level(Upgrade.SHARPNESS))
            }
        }

        val haste = team.level(Upgrade.HASTE)
        if (haste > 0) player.addPotionEffect(PotionEffect(PotionEffectType.HASTE, PotionEffect.INFINITE_DURATION, haste - 1, false, false, true))
    }

    fun giveTool(player: Player, item: ShopItem, level: Int, gamePlayer: GamePlayer) {
        val slot = player.inventory.contents.indexOfFirst { it?.tag(Keys.bound) == TOOL + item.id }
        val tool = tool(item, level, gamePlayer)
        if (slot >= 0) player.inventory.setItem(slot, tool) else player.inventory.addItem(tool)
    }

    // a bought sword takes the place of the wooden one
    fun starterSword(player: Player) = player.inventory.contents.indexOfFirst { it?.tag(Keys.bound) == SWORD }

    fun hasTool(player: Player, item: ShopItem) = player.inventory.contents.any { it?.tag(Keys.bound) == TOOL + item.id }

    fun loseLevels(gamePlayer: GamePlayer) {
        gamePlayer.levels.replaceAll { item, level -> if (item.kind == ItemKind.TOOL) maxOf(1, level - 1) else level }
    }

    fun strength(item: ShopItem) = when (item.tiers.last().material.substringBefore('_')) {
        "CHAINMAIL" -> 1
        "COPPER" -> 2
        "GOLDEN" -> 3
        "IRON" -> 4
        "DIAMOND" -> 5
        "NETHERITE" -> 6
        else -> 0
    }

    private fun tool(item: ShopItem, level: Int, gamePlayer: GamePlayer): ItemStack {
        return item.tiers[level - 1].create(gamePlayer.team.color).apply {
            editPersistentDataContainer { it.set(Keys.bound, PersistentDataType.STRING, TOOL + item.id) }
        }
    }

    private fun armor(material: Material, team: Team, color: Color): ItemStack {
        val protection = team.level(Upgrade.PROTECTION)
        return bound(ItemBuilder(material).unbreakable().dye(color).apply {
            if (protection > 0) enchant(Enchantment.PROTECTION, protection)
        }, "armor")
    }

    private fun bound(builder: ItemBuilder, value: String) = builder.tag(Keys.bound, value).build()
}
