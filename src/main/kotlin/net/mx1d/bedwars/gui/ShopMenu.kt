package net.mx1d.bedwars.gui

import net.kyori.adventure.text.Component
import net.mx1d.bedwars.Bedwars
import net.mx1d.bedwars.game.Game
import net.mx1d.bedwars.game.GamePlayer
import net.mx1d.bedwars.shop.Purchase
import net.mx1d.bedwars.shop.ShopCategory
import net.mx1d.bedwars.shop.ShopItem
import net.mx1d.bedwars.utils.ItemBuilder
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

class ShopMenu(plugin: Bedwars, private val game: Game, private val self: GamePlayer) : Menu(plugin.messages.get("shop.title"), 6) {
    private val messages = plugin.messages
    private val shop = game.shop

    // null is the quick buy page
    private var category: ShopCategory? = null

    override fun draw(player: Player) {
        button(0, ItemBuilder(Material.NETHER_STAR).name(messages.get("shop.quick-buy")).glow(category == null).build()) { show(player, null) }
        shop.items.categories.take(8).forEachIndexed { index, entry ->
            val icon = ItemBuilder(entry.icon).name(entry.name).hideStats().glow(category == entry)
            button(index + 1, icon.build()) { show(player, entry) }
        }

        val selected = category?.let { shop.items.categories.indexOf(it) + 1 } ?: 0
        for (column in 0 until 9) {
            val pane = if (column == selected) Material.LIME_STAINED_GLASS_PANE else Material.GRAY_STAINED_GLASS_PANE
            button(9 + column, ItemBuilder(pane).name(Component.empty()).build())
        }

        (category?.items ?: shop.items.quickBuy).take(SLOTS.size).forEachIndexed { index, item ->
            if (item != null) button(SLOTS[index], icon(player, item)) { buy(player, item) }
        }
    }

    private fun show(player: Player, category: ShopCategory?) {
        this.category = category
        redraw(player)
    }

    private fun buy(player: Player, item: ShopItem) {
        if (!game.isAlive(player)) return player.closeInventory()
        val result = shop.buy(player, self, item)
        if (result == Purchase.DONE) {
            messages.send(player, "shop.bought", "item" to item.name)
            player.playSound(player.location, Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, 1.8f)
        } else {
            messages.send(player, "shop.${result.id}")
            player.playSound(player.location, Sound.ENTITY_VILLAGER_NO, 0.7f, 1f)
        }
        redraw(player)
    }

    private fun icon(player: Player, item: ShopItem): ItemStack {
        val level = self.level(item)
        val next = item.next(level)
        val tier = next ?: item.tiers.last()
        val status = when {
            next == null -> "shop.lore-owned"
            tier.price.isPaidBy(player.inventory) -> "shop.lore-buy"
            else -> "shop.lore-too-poor"
        }
        val name = if (item.tiers.size == 1) item.name else {
            messages.get("shop.tiered", "item" to item.name, "level" to minOf(level + 1, item.tiers.size))
        }
        return ItemBuilder(tier.material(self.team.color)).amount(tier.amount).hideStats().name(name)
            .lore(item.lore + messages.lines("shop.lore", "price" to messages.price(tier.price)) + messages.get(status))
            .build()
    }

    companion object {
        private val SLOTS = (2..5).flatMap { row -> (1..7).map { row * 9 + it } }
    }
}
