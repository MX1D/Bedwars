package net.mx1d.bedwars.shop

import net.mx1d.bedwars.game.GamePlayer
import net.mx1d.bedwars.game.Loadout
import net.mx1d.bedwars.game.TrapQueue
import net.mx1d.bedwars.utils.fits
import org.bukkit.Tag
import org.bukkit.entity.Player

enum class Purchase {
    DONE, TOO_POOR, NO_ROOM, OWNED;

    val id = name.lowercase().replace('_', '-')
}

class Shop(val items: ShopConfig, val upgrades: UpgradeConfig) {

    fun buy(player: Player, gamePlayer: GamePlayer, item: ShopItem): Purchase {
        val level = gamePlayer.level(item)
        val tier = item.next(level) ?: return Purchase.OWNED
        if (item.kind == ItemKind.ARMOR && gamePlayer.levels.keys.any { it.kind == ItemKind.ARMOR && Loadout.strength(it) >= Loadout.strength(item) }) {
            return Purchase.OWNED
        }
        if (!tier.price.isPaidBy(player.inventory)) return Purchase.TOO_POOR

        when (item.kind) {
            ItemKind.ITEM -> {
                val stack = tier.create(gamePlayer.team.color)
                val starter = if (Tag.ITEMS_SWORDS.isTagged(stack.type)) Loadout.starterSword(player) else -1
                if (starter < 0 && !player.inventory.fits(stack)) return Purchase.NO_ROOM
                tier.price.take(player.inventory)
                if (starter >= 0) player.inventory.setItem(starter, stack) else player.inventory.addItem(stack)
            }
            ItemKind.ARMOR -> {
                tier.price.take(player.inventory)
                gamePlayer.levels[item] = 1
            }
            ItemKind.TOOL -> {
                if (!Loadout.hasTool(player, item) && !player.inventory.fits(tier.create(gamePlayer.team.color))) return Purchase.NO_ROOM
                tier.price.take(player.inventory)
                gamePlayer.levels[item] = level + 1
                Loadout.giveTool(player, item, level + 1, gamePlayer)
            }
        }

        Loadout.refresh(player, gamePlayer)
        return Purchase.DONE
    }

    fun buyUpgrade(player: Player, gamePlayer: GamePlayer, info: UpgradeInfo): Purchase {
        val price = info.prices.getOrNull(gamePlayer.team.level(info.upgrade)) ?: return Purchase.OWNED
        if (!Price(price, Resource.DIAMOND).take(player.inventory)) return Purchase.TOO_POOR
        gamePlayer.team.raise(info.upgrade)
        return Purchase.DONE
    }

    fun buyTrap(player: Player, gamePlayer: GamePlayer, info: TrapInfo): Purchase {
        val traps = gamePlayer.team.traps
        if (traps.size >= TrapQueue.MAX) return Purchase.OWNED
        if (!upgrades.trapPrice(traps.size).take(player.inventory)) return Purchase.TOO_POOR
        traps.add(info.trap)
        return Purchase.DONE
    }
}
