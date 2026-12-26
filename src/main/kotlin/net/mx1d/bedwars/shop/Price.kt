package net.mx1d.bedwars.shop

import org.bukkit.Material
import org.bukkit.inventory.Inventory

enum class Resource(val material: Material) {
    IRON(Material.IRON_INGOT),
    GOLD(Material.GOLD_INGOT),
    DIAMOND(Material.DIAMOND),
    EMERALD(Material.EMERALD);

    val id = name.lowercase()
}

data class Price(val amount: Int, val resource: Resource) {

    fun isPaidBy(inventory: Inventory) = count(inventory, resource) >= amount

    fun take(inventory: Inventory): Boolean {
        if (!isPaidBy(inventory)) return false
        var left = amount
        for (slot in 0 until inventory.size) {
            if (left == 0) break
            val item = inventory.getItem(slot) ?: continue
            if (item.type != resource.material) continue
            val taken = minOf(left, item.amount)
            left -= taken
            inventory.setItem(slot, item.clone().takeIf { it.amount > taken }?.apply { amount -= taken })
        }
        return true
    }

    companion object {
        // written as "4 iron" in the config
        fun parse(text: String): Price? {
            val (amount, resource) = text.trim().split(Regex("\\s+")).takeIf { it.size == 2 } ?: return null
            return Price(
                amount.toIntOrNull()?.takeIf { it > 0 } ?: return null,
                Resource.entries.find { it.id == resource.lowercase() } ?: return null
            )
        }

        fun count(inventory: Inventory, resource: Resource) =
            inventory.contents.sumOf { if (it?.type == resource.material) it.amount else 0 }
    }
}
