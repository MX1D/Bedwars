package net.mx1d.bedwars.stats

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.sql.SQLException
import java.util.UUID

class StatsDatabaseTest {
    @TempDir
    lateinit var folder: Path

    private lateinit var source: HikariDataSource
    private lateinit var database: StatsDatabase

    private val anna = Stats(UUID.randomUUID(), "Anna", games = 1, wins = 1, kills = 5, finalKills = 2, deaths = 1, beds = 1)
    private val ben = Stats(UUID.randomUUID(), "Ben", games = 1, kills = 7, deaths = 4)

    @BeforeEach
    fun open() {
        source = HikariDataSource(HikariConfig().apply {
            jdbcUrl = "jdbc:sqlite:${folder.resolve("stats.db")}"
            maximumPoolSize = 1
        })
        database = StatsDatabase(source, false).apply { createTable() }
    }

    @AfterEach
    fun close() = source.close()

    @Test
    fun `adds up over several games and keeps the newest name`() {
        database.add(listOf(anna, ben))
        database.add(listOf(anna.copy(name = "Annie", wins = 0)))
        assertEquals(Stats(anna.id, "Annie", 2, 1, 10, 4, 2, 2), database.find("annie"))
        assertNull(database.find("Anna"))
        assertEquals(1, database.find("annie")?.losses)
    }

    @Test
    fun `sorts the top list`() {
        database.add(listOf(anna, ben))
        assertEquals(listOf("Ben", "Anna"), database.top(StatType.KILLS, 10).map { it.name })
        assertEquals(listOf("Anna"), database.top(StatType.WINS, 1).map { it.name })
    }

    @Test
    fun `a game that fails half way leaves nothing behind`() {
        source.connection.use { it.createStatement().use { s -> s.executeUpdate("CREATE TRIGGER fail BEFORE INSERT ON bedwars_stats WHEN NEW.name = 'Ben' BEGIN SELECT RAISE(ABORT, 'no'); END") } }
        assertThrows(SQLException::class.java) { database.add(listOf(anna, ben)) }
        assertNull(database.find("Anna"))
    }

    @Test
    fun `tables survive a second start`() {
        database.add(listOf(anna))
        database.createTable()
        assertEquals(1, database.find("Anna")?.games)
    }
}
