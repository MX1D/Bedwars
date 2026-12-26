package net.mx1d.bedwars.stats

import java.sql.ResultSet
import java.util.UUID
import javax.sql.DataSource

class StatsDatabase(private val source: DataSource, private val mysql: Boolean) {

    fun createTable() {
        source.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate(
                    """
                    CREATE TABLE IF NOT EXISTS bedwars_stats (
                        uuid CHAR(36) NOT NULL PRIMARY KEY,
                        name VARCHAR(16) NOT NULL,
                        games INT NOT NULL, wins INT NOT NULL, kills INT NOT NULL,
                        final_kills INT NOT NULL, deaths INT NOT NULL, beds INT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }
    }

    // adds the numbers of one game to what is already there. a whole game is saved or nothing of it
    fun add(results: List<Stats>) {
        source.connection.use { connection ->
            connection.autoCommit = false
            try {
                connection.prepareStatement(if (mysql) MYSQL_ADD else SQLITE_ADD).use { statement ->
                    for (stats in results) {
                        statement.setString(1, stats.id.toString())
                        statement.setString(2, stats.name)
                        listOf(stats.games, stats.wins, stats.kills, stats.finalKills, stats.deaths, stats.beds)
                            .forEachIndexed { index, value -> statement.setInt(index + 3, value) }
                        statement.addBatch()
                    }
                    statement.executeBatch()
                }
                connection.commit()
            } catch (e: Exception) {
                connection.rollback()
                throw e
            } finally {
                connection.autoCommit = true
            }
        }
    }

    fun find(name: String): Stats? = source.connection.use { connection ->
        connection.prepareStatement("SELECT * FROM bedwars_stats WHERE LOWER(name) = ? ORDER BY games DESC LIMIT 1").use { statement ->
            statement.setString(1, name.lowercase())
            statement.executeQuery().use { if (it.next()) read(it) else null }
        }
    }

    fun top(type: StatType, limit: Int): List<Stats> = source.connection.use { connection ->
        connection.prepareStatement("SELECT * FROM bedwars_stats ORDER BY ${type.column} DESC, name LIMIT ?").use { statement ->
            statement.setInt(1, limit)
            statement.executeQuery().use { result -> buildList { while (result.next()) add(read(result)) } }
        }
    }

    private fun read(result: ResultSet) = Stats(
        UUID.fromString(result.getString("uuid")),
        result.getString("name"),
        result.getInt("games"),
        result.getInt("wins"),
        result.getInt("kills"),
        result.getInt("final_kills"),
        result.getInt("deaths"),
        result.getInt("beds")
    )

    companion object {
        private const val INSERT =
            "INSERT INTO bedwars_stats (uuid, name, games, wins, kills, final_kills, deaths, beds) VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
        private val NUMBERS = listOf("games", "wins", "kills", "final_kills", "deaths", "beds")

        private val SQLITE_ADD = "$INSERT ON CONFLICT(uuid) DO UPDATE SET name = excluded.name, " +
            NUMBERS.joinToString { "$it = $it + excluded.$it" }

        // VALUES() instead of a row alias because MariaDB does not know the alias
        private val MYSQL_ADD = "$INSERT ON DUPLICATE KEY UPDATE name = VALUES(name), " +
            NUMBERS.joinToString { "$it = $it + VALUES($it)" }
    }
}
