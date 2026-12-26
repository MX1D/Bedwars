package net.mx1d.bedwars.gui

import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.inventory.ClickType
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.bukkit.inventory.ItemStack

// menus are found by their holder, so the title can be anything
abstract class Menu(title: Component, rows: Int) : InventoryHolder {
    private val inventory = Bukkit.createInventory(this, rows * 9, title)
    private val actions = mutableMapOf<Int, (ClickType) -> Unit>()

    protected abstract fun draw(player: Player)

    fun open(player: Player) {
        redraw(player)
        player.openInventory(inventory)
    }

    fun click(slot: Int, type: ClickType) {
        actions[slot]?.invoke(type)
    }

    protected fun redraw(player: Player) {
        inventory.clear()
        actions.clear()
        draw(player)
    }

    protected fun button(slot: Int, item: ItemStack, action: (ClickType) -> Unit = {}) {
        inventory.setItem(slot, item)
        actions[slot] = action
    }

    override fun getInventory(): Inventory = inventory
}
