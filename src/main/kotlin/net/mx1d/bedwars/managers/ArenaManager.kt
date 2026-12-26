package net.mx1d.bedwars.managers

import net.mx1d.bedwars.Bedwars
import net.mx1d.bedwars.arena.Arena
import net.mx1d.bedwars.arena.ArenaDraft
import net.mx1d.bedwars.arena.TempWorlds
import org.bukkit.configuration.file.YamlConfiguration
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name

// every arena is a folder with an arena.yml and its map
class ArenaManager(private val plugin: Bedwars) {
    private val folder = plugin.dataPath.resolve("arenas")
    private val imports = plugin.dataPath.resolve("import")

    var arenas = emptyMap<String, Arena>()
        private set

    fun load() {
        if (!folder.isDirectory()) unpackExample()
        Files.createDirectories(imports)
        arenas = ids().mapNotNull { id ->
            val draft = draft(id) ?: return@mapNotNull null
            if (!draft.enabled) return@mapNotNull null
            val arena = draft.build(mapOf(id))
            if (arena == null) plugin.logger.warning("Arena $id is not finished, still missing: ${draft.problems().joinToString()}")
            arena
        }.associateBy { it.id }
        plugin.logger.info("Arenas loaded: ${arenas.size}")
    }

    fun ids() = folder.listDirectoryEntries().filter { it.isDirectory() && ID.matches(it.name) }.map { it.name }.sorted()

    fun mapOf(id: String): Path = folder.resolve(id).resolve("map")

    fun draft(id: String): ArenaDraft? {
        val file = folder.resolve(id).resolve("arena.yml")
        if (!file.isRegularFile()) return null
        return try {
            ArenaDraft.fromYaml(id, YamlConfiguration().apply { load(file.toFile()) }) { plugin.logger.warning("Arena $id: $it") }
        } catch (e: Exception) {
            plugin.logger.warning("Arena $id: arena.yml cannot be read: ${e.message}")
            null
        }
    }

    // the blocks go first, so new positions never end up on an old map
    fun save(draft: ArenaDraft, world: Path) {
        TempWorlds.copyMap(world, mapOf(draft.id))
        val target = Files.createDirectories(folder.resolve(draft.id)).resolve("arena.yml")
        draft.toYaml().save(target.toFile())
    }

    fun importable() = imports.listDirectoryEntries().filter { regions(it) != null }.map { it.name }

    // takes a world folder in the old or the new layout and returns the part with the overworld in it
    fun importMap(name: String): Path? {
        val source = imports.listDirectoryEntries().find { it.name == name } ?: return null
        return regions(source)
    }

    private fun regions(world: Path) =
        listOf(world, world.resolve("dimensions/minecraft/overworld")).find { it.resolve("region").isDirectory() }

    private fun unpackExample() {
        for (file in EXAMPLE_FILES) plugin.saveResource("arenas/$EXAMPLE/$file", false)
    }

    companion object {
        val ID = Regex("[a-z0-9_-]{1,24}")
        private const val EXAMPLE = "lanterns"
        private val EXAMPLE_FILES = listOf("arena.yml", "map/region/r.0.0.mca")
    }
}
