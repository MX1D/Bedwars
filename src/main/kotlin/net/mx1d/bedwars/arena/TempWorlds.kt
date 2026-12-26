package net.mx1d.bedwars.arena

import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name

// the only class that deletes folders. it takes ids instead of paths and checks that the folder is one it made
class TempWorlds(private val root: Path) {

    fun create(id: String, map: Path?): Path {
        val folder = resolve(id)
        if (folder.exists(LinkOption.NOFOLLOW_LINKS)) throw IOException("$folder already exists")
        Files.createDirectories(folder)
        Files.createFile(folder.resolve(MARKER))
        try {
            map?.let { copyMap(it, folder) }
        } catch (e: IOException) {
            delete(id)
            throw e
        }
        return folder
    }

    fun delete(id: String): Boolean {
        val folder = resolve(id)
        if (Files.isSymbolicLink(root) || !folder.isDirectory(LinkOption.NOFOLLOW_LINKS)) return false
        if (!folder.resolve(MARKER).exists(LinkOption.NOFOLLOW_LINKS)) return false
        if (folder.toRealPath().parent != root.toRealPath()) return false

        // walkFileTree does not follow links, so a link inside only loses the link
        Files.walkFileTree(folder, object : SimpleFileVisitor<Path>() {
            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                // the marker goes last, otherwise a half finished delete could never be picked up again
                if (file != folder.resolve(MARKER)) Files.delete(file)
                return FileVisitResult.CONTINUE
            }

            override fun postVisitDirectory(dir: Path, e: IOException?): FileVisitResult {
                e?.let { throw it }
                if (dir == folder) Files.delete(folder.resolve(MARKER))
                Files.delete(dir)
                return FileVisitResult.CONTINUE
            }
        })
        return true
    }

    // without the marker the folder is never deleted
    fun keep(id: String) = resolve(id).resolve(MARKER).deleteIfExists()

    // worlds left behind by a crash
    fun leftovers(): List<String> {
        if (!root.isDirectory()) return emptyList()
        return root.listDirectoryEntries().map { it.name }.filter { ID.matches(it) && root.resolve(it).resolve(MARKER).exists() }
    }

    private fun resolve(id: String): Path {
        require(ID.matches(id)) { "not a temporary world: $id" }
        return root.resolve(id)
    }

    companion object {
        private const val MARKER = "bedwars-temp"
        private val ID = Regex("(game|setup)_[a-z0-9_-]+")
        private val REGION = Regex("r\\.-?\\d+\\.-?\\d+\\.mca")

        // maps are only blocks and entities, the rest of a world folder is not needed
        fun copyMap(from: Path, to: Path) {
            for (kind in listOf("region", "entities")) {
                val source = from.resolve(kind)
                if (!source.isDirectory()) continue
                val target = Files.createDirectories(to.resolve(kind))
                for (file in source.listDirectoryEntries().filter { REGION.matches(it.name) }) {
                    // write next to the old file first so a full disk cannot leave half a region behind
                    val part = target.resolve("${file.name}.part")
                    Files.copy(file, part, StandardCopyOption.REPLACE_EXISTING)
                    Files.move(part, target.resolve(file.name), StandardCopyOption.REPLACE_EXISTING)
                }
            }
        }
    }
}
