package net.mx1d.bedwars.managers

import io.papermc.paper.math.Position
import net.mx1d.bedwars.Bedwars
import net.mx1d.bedwars.arena.TempWorlds
import net.mx1d.bedwars.utils.Keys
import org.bukkit.Difficulty
import org.bukkit.GameRules
import org.bukkit.NamespacedKey
import org.bukkit.World
import org.bukkit.WorldCreator
import org.bukkit.generator.ChunkGenerator
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class WorldManager(private val plugin: Bedwars) {
    private val files = Executors.newFixedThreadPool(2) { Thread(it, "Bedwars-Files").apply { isDaemon = true } }
    private val main = plugin.server.scheduler.getMainThreadExecutor(plugin)
    private val temp = TempWorlds(plugin.server.levelDirectory.resolve("dimensions").resolve(Keys.NAMESPACE))

    fun removeLeftovers() {
        files.execute {
            for (id in temp.leftovers()) delete(id)
        }
    }

    // copying happens off the main thread, only the load itself has to be on it.
    // the result always arrives on the main thread, also when it failed
    fun open(id: String, map: Path?): CompletableFuture<World> {
        return CompletableFuture.runAsync({ temp.create(id, map) }, files)
            .handleAsync({ _, error -> if (error != null) throw error else load(id) }, main)
    }

    // unloads the world and deletes it. save gets its folder before that, when there is something to keep
    fun close(world: World, save: ((Path) -> Unit)? = null): CompletableFuture<Void> {
        if (!plugin.server.unloadWorld(world, save != null)) {
            return CompletableFuture.failedFuture(IllegalStateException("${world.name} could not be unloaded"))
        }
        val id = world.key.key
        val folder = world.worldPath
        return CompletableFuture.runAsync({
            save?.invoke(folder)
            delete(id)
        }, files)
    }

    fun keep(world: World) = temp.keep(world.key.key)

    fun shutdown() {
        files.shutdown()
        if (!files.awaitTermination(20, TimeUnit.SECONDS)) {
            plugin.logger.warning("Some game worlds are still being deleted, the rest is cleaned up on the next start")
        }
    }

    private fun delete(id: String) {
        try {
            temp.delete(id)
        } catch (e: Exception) {
            plugin.logger.warning("Could not delete the temporary world $id: ${e.message}")
        }
    }

    private fun load(id: String): World {
        val creator = WorldCreator.ofKey(NamespacedKey(plugin, id))
            .generator(EmptyGenerator)
            .generateStructures(false)
            // without a fixed spawn the server searches the empty world for one
            .forcedSpawnPosition(Position.block(0, 64, 0), 0f, 0f)
        val world = creator.createWorld()
        if (world == null) {
            files.execute { delete(id) }
            throw IllegalStateException("the server did not load $id")
        }

        return world.apply {
            isAutoSave = false
            difficulty = Difficulty.NORMAL
            listOf(
                GameRules.ADVANCE_TIME, GameRules.ADVANCE_WEATHER, GameRules.SPAWN_MOBS, GameRules.LOCATOR_BAR,
                GameRules.SHOW_ADVANCEMENT_MESSAGES, GameRules.SHOW_DEATH_MESSAGES, GameRules.WATER_SOURCE_CONVERSION
            ).forEach { setGameRule(it, false) }
            setGameRule(GameRules.IMMEDIATE_RESPAWN, true)
            setGameRule(GameRules.RANDOM_TICK_SPEED, 0)
            setGameRule(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, 0)
        }
    }

    // generates nothing at all, chunks outside the copied map stay empty
    private object EmptyGenerator : ChunkGenerator()
}
