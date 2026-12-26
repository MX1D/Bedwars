package net.mx1d.bedwars.listeners

import net.mx1d.bedwars.Bedwars
import net.mx1d.bedwars.game.GameState
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.world.WorldUnloadEvent

class WorldListener(private val plugin: Bedwars) : Listener {

    // keeps other plugins from unloading a world somebody is still using
    @EventHandler
    fun onUnload(event: WorldUnloadEvent) {
        val game = plugin.games.at(event.world)
        if ((game != null && game.match.state != GameState.CLOSED) || plugin.setups.at(event.world) != null) event.isCancelled = true
    }
}
