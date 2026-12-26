package net.mx1d.bedwars.game

import net.mx1d.bedwars.shop.ShopItem
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryType
import org.bukkit.inventory.Inventory
import java.util.UUID

class GamePlayer(val id: UUID, val name: String, val team: Team) {
    var kills = 0
    var finalKills = 0
    var deaths = 0
    var beds = 0

    // levels of armor and tools by shop item, zero means not bought
    val levels = mutableMapOf<ShopItem, Int>()

    // only for this game, the real ender chest of a player is never opened
    val enderChest: Inventory by lazy { Bukkit.createInventory(null, InventoryType.ENDER_CHEST) }

    // game ticks
    var respawnAt = 0
    var protectedUntil = 0
    var rejoinUntil = 0

    val player: Player? get() = Bukkit.getPlayer(id)

    fun level(item: ShopItem) = levels[item] ?: 0
}
