package net.mx1d.bedwars

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents
import net.mx1d.bedwars.commands.BedwarsCommand
import net.mx1d.bedwars.commands.SetupCommand
import net.mx1d.bedwars.listeners.BlockListener
import net.mx1d.bedwars.listeners.ChatListener
import net.mx1d.bedwars.listeners.FightListener
import net.mx1d.bedwars.listeners.InventoryListener
import net.mx1d.bedwars.listeners.ItemListener
import net.mx1d.bedwars.listeners.PlayerListener
import net.mx1d.bedwars.listeners.WorldListener
import net.mx1d.bedwars.managers.ArenaManager
import net.mx1d.bedwars.managers.GameManager
import net.mx1d.bedwars.managers.Messages
import net.mx1d.bedwars.managers.Settings
import net.mx1d.bedwars.managers.SetupManager
import net.mx1d.bedwars.managers.SnapshotManager
import net.mx1d.bedwars.managers.VisitManager
import net.mx1d.bedwars.managers.WorldManager
import net.mx1d.bedwars.shop.Shop
import net.mx1d.bedwars.shop.ShopConfig
import net.mx1d.bedwars.shop.UpgradeConfig
import net.mx1d.bedwars.stats.StatsManager
import org.bukkit.configuration.InvalidConfigurationException
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.plugin.java.JavaPlugin

class Bedwars : JavaPlugin() {
    lateinit var settings: Settings
        private set
    lateinit var messages: Messages
        private set
    lateinit var shop: Shop
        private set
    lateinit var arenas: ArenaManager
        private set
    lateinit var worlds: WorldManager
        private set
    lateinit var snapshots: SnapshotManager
        private set
    lateinit var visits: VisitManager
        private set
    lateinit var games: GameManager
        private set
    lateinit var setups: SetupManager
        private set
    lateinit var stats: StatsManager
        private set

    override fun onEnable() {
        saveDefaultConfig()
        arenas = ArenaManager(this)
        loadFiles()

        worlds = WorldManager(this).apply { removeLeftovers() }
        snapshots = SnapshotManager(this)
        visits = VisitManager(this, snapshots)
        games = GameManager(this)
        setups = SetupManager(this)
        stats = StatsManager(this)

        listOf(
            PlayerListener(this), ChatListener(this), FightListener(this), BlockListener(this),
            ItemListener(this), InventoryListener(this), WorldListener(this)
        ).forEach { server.pluginManager.registerEvents(it, this) }

        lifecycleManager.registerEventHandler(LifecycleEvents.COMMANDS) { event ->
            val setup = SetupCommand(this)
            event.registrar().register(BedwarsCommand(this).build(setup.build()), "Play and manage bedwars", listOf("bw"))
        }
        server.scheduler.runTaskTimer(this, games::tick, 1, 1)
    }

    override fun onDisable() {
        games.shutdown()
        setups.shutdown()
        worlds.shutdown()
        stats.shutdown()
    }

    fun reload() {
        reloadConfig()
        loadFiles()
    }

    private fun loadFiles() {
        settings = Settings(config) { logger.warning("config.yml: $it") }
        messages = Messages(yaml("messages.yml"))
        shop = Shop(
            ShopConfig(yaml("shop.yml")) { logger.warning("shop.yml: $it") },
            UpgradeConfig(yaml("upgrades.yml")) { logger.warning("upgrades.yml: $it") }
        )
        arenas.load()
    }

    // falls back to the file inside the jar, for single missing keys as well as for a file that cannot be read
    private fun yaml(name: String): YamlConfiguration {
        val file = dataPath.resolve(name).toFile()
        if (!file.exists()) saveResource(name, false)
        val bundled = getTextResource(name)?.use { YamlConfiguration.loadConfiguration(it) } ?: YamlConfiguration()
        return try {
            YamlConfiguration().apply {
                load(file)
                setDefaults(bundled)
            }
        } catch (e: InvalidConfigurationException) {
            logger.warning("$name cannot be read, using the default one: ${e.message}")
            bundled
        }
    }
}
