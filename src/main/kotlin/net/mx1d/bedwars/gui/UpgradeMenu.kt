package net.mx1d.bedwars.gui

import net.kyori.adventure.text.Component
import net.mx1d.bedwars.Bedwars
import net.mx1d.bedwars.game.Game
import net.mx1d.bedwars.game.GamePlayer
import net.mx1d.bedwars.game.TrapQueue
import net.mx1d.bedwars.shop.Price
import net.mx1d.bedwars.shop.Purchase
import net.mx1d.bedwars.shop.Resource
import net.mx1d.bedwars.shop.TrapInfo
import net.mx1d.bedwars.shop.UpgradeInfo
import net.mx1d.bedwars.utils.ItemBuilder
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

class UpgradeMenu(plugin: Bedwars, private val game: Game, private val self: GamePlayer) : Menu(plugin.messages.get("upgrades.title"), 5) {
    private val messages = plugin.messages
    private val config = game.shop.upgrades
    private val team = self.team

    override fun draw(player: Player) {
        config.upgrades.forEachIndexed { index, info ->
            button(11 + index, icon(info)) { buy(player, info.name) { game.shop.buyUpgrade(player, self, info) } }
        }
        config.traps.forEachIndexed { index, info ->
            button(20 + index, icon(info)) { buy(player, info.name) { game.shop.buyTrap(player, self, info) } }
        }
        for (index in 0 until TrapQueue.MAX) {
            val info = team.traps.list.getOrNull(index)?.let { trap -> config.traps.find { it.trap == trap } }
            val item = ItemBuilder(info?.icon ?: Material.LIGHT_GRAY_STAINED_GLASS).hideStats()
                .name(messages.get("upgrades.slot", "slot" to index + 1, "trap" to (info?.name ?: messages.get("upgrades.empty"))))
            button(39 + index, item.build())
        }
    }

    private fun buy(player: Player, name: Component, purchase: () -> Purchase) {
        if (!game.isAlive(player)) return player.closeInventory()
        val result = purchase()
        if (result == Purchase.DONE) {
            game.refresh(team)
            for (member in game.online(team)) {
                messages.send(member, "upgrades.bought", "player" to player.name, "upgrade" to name)
                member.playSound(member.location, Sound.BLOCK_ANVIL_USE, 0.5f, 1.6f)
            }
        } else {
            messages.send(player, if (result == Purchase.OWNED) "upgrades.maxed" else "shop.${result.id}")
            player.playSound(player.location, Sound.ENTITY_VILLAGER_NO, 0.7f, 1f)
        }
        redraw(player)
    }

    private fun icon(info: UpgradeInfo): ItemStack {
        val level = team.level(info.upgrade)
        val levels = info.prices.mapIndexed { index, price ->
            val key = if (index < level) "upgrades.level-done" else "upgrades.level"
            messages.get(key, "level" to index + 1, "price" to messages.price(Price(price, Resource.DIAMOND)))
        }
        return ItemBuilder(info.icon).name(info.name).lore(info.lore + levels).hideStats().glow(level > 0).build()
    }

    private fun icon(info: TrapInfo) = ItemBuilder(info.icon).name(info.name).hideStats()
        .lore(info.lore + messages.lines("shop.lore", "price" to messages.price(config.trapPrice(team.traps.size))))
        .build()
}
