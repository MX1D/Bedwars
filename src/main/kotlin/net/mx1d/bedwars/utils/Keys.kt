package net.mx1d.bedwars.utils

import org.bukkit.NamespacedKey
import org.bukkit.World
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType

object Keys {
    const val NAMESPACE = "bedwars"

    // items that belong to the player and cannot be dropped or put away
    val bound = key("bound")
    val special = key("special")
    val tool = key("tool")
    val lobby = key("lobby")
    val snapshot = key("snapshot")
    val home = key("home")

    private fun key(name: String) = NamespacedKey(NAMESPACE, name)
}

// every world with our namespace is made for one game or one setup and deleted after it
val World.isTemporary get() = key.namespace == Keys.NAMESPACE

fun ItemStack.tag(key: NamespacedKey): String? = persistentDataContainer.get(key, PersistentDataType.STRING)
