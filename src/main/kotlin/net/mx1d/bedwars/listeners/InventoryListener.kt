package net.mx1d.bedwars.listeners

import net.mx1d.bedwars.Bedwars
import net.mx1d.bedwars.gui.Menu
import net.mx1d.bedwars.utils.Keys
import net.mx1d.bedwars.utils.tag
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.CraftItemEvent
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.event.inventory.InventoryType
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryView
import org.bukkit.inventory.ItemStack

class InventoryListener(private val plugin: Bedwars) : Listener {

    @EventHandler(priority = EventPriority.HIGH)
    fun onMenuClick(event: InventoryClickEvent) {
        val menu = menu(event.view.topInventory) ?: return
        event.isCancelled = true
        // the second half of a double click already came in as a normal click
        if (event.clickedInventory != event.view.topInventory || event.click == ClickType.DOUBLE_CLICK) return
        val slot = event.slot
        val click = event.click
        val player = event.whoClicked as? Player ?: return
        // inventories must not be opened or closed while a click is still being handled
        plugin.server.scheduler.runTask(plugin, Runnable {
            if (menu(player.openInventory.topInventory) == menu) menu.click(slot, click)
        })
    }

    @EventHandler(priority = EventPriority.HIGH)
    fun onMenuDrag(event: InventoryDragEvent) {
        if (menu(event.view.topInventory) != null) event.isCancelled = true
    }

    // storage of other plugins and the real ender chest would be a way to take game items home
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onOpen(event: InventoryOpenEvent) {
        val player = event.player as? Player ?: return
        val game = plugin.games.of(player) ?: return
        val inventory = event.inventory
        if (menu(inventory) != null || inventory == game.players[player.uniqueId]?.enderChest) return
        if (inventory.type == InventoryType.ENDER_CHEST || inventory.location?.world != game.world) event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        if (!plugin.games.canUseItems(player)) {
            event.isCancelled = true
            return
        }
        if (plugin.games.of(player) == null) return
        if (event.slotType == InventoryType.SlotType.ARMOR) {
            event.isCancelled = true
            return
        }

        val hotbar = if (event.click == ClickType.NUMBER_KEY) player.inventory.getItem(event.hotbarButton) else null
        val offhand = if (event.click == ClickType.SWAP_OFFHAND) player.inventory.itemInOffHand else null
        val isBound = listOf(event.currentItem, event.cursor, hotbar, offhand).any { isBound(it) }
        // inside the own inventory everything can be moved around, just not out of it
        if (isBound && (isStorage(event.view) || event.clickedInventory != player.inventory)) event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onDrag(event: InventoryDragEvent) {
        val player = event.whoClicked as? Player ?: return
        if (!plugin.games.canUseItems(player)) event.isCancelled = true
        if (plugin.games.of(player) == null || !isBound(event.oldCursor)) return
        if (event.rawSlots.any { it < event.view.topInventory.size }) event.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onCraft(event: CraftItemEvent) {
        val player = event.whoClicked as? Player ?: return
        if (plugin.games.of(player) != null) event.isCancelled = true
    }

    private fun menu(inventory: Inventory) = inventory.getHolder(false) as? Menu

    private fun isBound(item: ItemStack?) = item?.tag(Keys.bound) != null

    // the four crafting slots are what a player sees above their own inventory
    private fun isStorage(view: InventoryView) = view.topInventory.type != InventoryType.CRAFTING
}
