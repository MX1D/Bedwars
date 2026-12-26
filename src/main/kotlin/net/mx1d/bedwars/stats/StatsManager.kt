package net.mx1d.bedwars.stats

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import net.mx1d.bedwars.Bedwars
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

// owns the pool and keeps every query away from the main thread
class StatsManager(private val plugin: Bedwars) {
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "Bedwars-Stats") }
    private val main = plugin.server.scheduler.getMainThreadExecutor(plugin)
    private var source: HikariDataSource? = null

    private val database: CompletableFuture<StatsDatabase> = CompletableFuture.supplyAsync({ connect() }, executor)

    val isOff get() = database.isCompletedExceptionally

    init {
        database.exceptionally { error ->
            plugin.logger.severe("Stats are off, the database could not be opened. Check it in config.yml and restart: ${reason(error)}")
            null
        }
    }

    fun save(results: List<Stats>) {
        database.thenAcceptAsync({ it.add(results) }, executor).exceptionally { error ->
            plugin.logger.warning("The stats of a game were not saved: ${reason(error)}")
            null
        }
    }

    // the callback runs on the main thread, with null when the database is not there
    fun find(name: String, then: (Stats?) -> Unit) = query({ it.find(name) }, then)

    fun top(type: StatType, limit: Int, then: (List<Stats>?) -> Unit) = query({ it.top(type, limit) }, then)

    fun shutdown() {
        executor.shutdown()
        if (!executor.awaitTermination(10, TimeUnit.SECONDS)) plugin.logger.warning("The database did not finish in time")
        source?.close()
    }

    private fun <T> query(read: (StatsDatabase) -> T?, then: (T?) -> Unit) {
        // already in the console since the start
        if (isOff) return then(null)
        database.thenApplyAsync(read, executor).exceptionally { error ->
            plugin.logger.warning("Stats could not be read: ${reason(error)}")
            null
        }.thenAcceptAsync(then, main)
    }

    // the first cause is the one that helps, like a refused connection or a wrong password
    private fun reason(error: Throwable) = generateSequence(error) { it.cause }.last().let { it.message ?: it.toString() }

    private fun connect(): StatsDatabase {
        val config = plugin.config
        val mysql = config.getString("database.type").equals("mysql", ignoreCase = true)
        val pool = HikariConfig().apply {
            poolName = "Bedwars"
            if (mysql) {
                driverClassName = "com.mysql.cj.jdbc.Driver"
                jdbcUrl = "jdbc:mysql://${config.getString("database.host")}:${config.getInt("database.port", 3306)}/${config.getString("database.name")}"
                username = config.getString("database.username")
                password = config.getString("database.password")
                maximumPoolSize = 4
            } else {
                driverClassName = "org.sqlite.JDBC"
                jdbcUrl = "jdbc:sqlite:${plugin.dataPath.resolve("stats.db")}"
                // sqlite only takes one writer at a time
                maximumPoolSize = 1
            }
        }
        return HikariDataSource(pool).also { source = it }.let { StatsDatabase(it, mysql) }.also { it.createTable() }
    }
}
