package net.mx1d.bedwars.utils

import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack

// whether the whole stack can be added without dropping anything
fun Inventory.fits(item: ItemStack): Boolean {
    var left = item.amount
    for (slot in storageContents) {
        left -= when {
            slot == null || slot.isEmpty -> item.maxStackSize
            slot.isSimilar(item) -> slot.maxStackSize - slot.amount
            else -> 0
        }
        if (left <= 0) return true
    }
    return false
}
