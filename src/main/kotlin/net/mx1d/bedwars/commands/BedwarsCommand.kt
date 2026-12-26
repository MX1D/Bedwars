package net.mx1d.bedwars.commands

import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.tree.LiteralCommandNode
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import net.mx1d.bedwars.Bedwars
import net.mx1d.bedwars.gui.PlayMenu
import net.mx1d.bedwars.managers.SnapshotManager
import net.mx1d.bedwars.stats.StatType
import net.mx1d.bedwars.stats.Stats
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

class BedwarsCommand(private val plugin: Bedwars) {
    private val messages get() = plugin.messages

    fun build(setup: LiteralCommandNode<CommandSourceStack>): LiteralCommandNode<CommandSourceStack> = Commands.literal("bedwars")
        .requires { it.sender.hasPermission("bedwars.play") }
        .playerRuns(plugin) { PlayMenu(plugin).open(it) }
        .then(join())
        .then(
            Commands.literal("follow").then(
                Commands.argument("player", StringArgumentType.word())
                    .suggesting { plugin.server.onlinePlayers.map { it.name } }
                    .playerRuns(plugin) { player ->
                        val friend = online(this) ?: return@playerRuns
                        plugin.games.follow(player, friend)
                    }
            )
        )
        .then(
            Commands.literal("spectate").then(
                Commands.argument("player", StringArgumentType.word())
                    .suggesting { plugin.server.onlinePlayers.filter { plugin.games.of(it) != null }.map { it.name } }
                    .playerRuns(plugin) { player ->
                        val target = online(this) ?: return@playerRuns
                        val game = plugin.games.of(target) ?: return@playerRuns messages.send(player, "errors.not-running")
                        plugin.games.spectate(player, game)
                    }
            )
        )
        .then(Commands.literal("leave").playerRuns(plugin) { plugin.games.leave(it) })
        .then(Commands.literal("rejoin").playerRuns(plugin) { plugin.games.rejoin(it) })
        .then(
            Commands.literal("stats")
                .playerRuns(plugin) { stats(it, it.name) }
                .then(
                    Commands.argument("player", StringArgumentType.word())
                        .suggesting { plugin.server.onlinePlayers.map { it.name } }
                        .runs { stats(it, text("player")) }
                )
        )
        .then(
            Commands.literal("top")
                .runs { top(it, StatType.WINS) }
                .then(
                    Commands.argument("stat", StringArgumentType.word())
                        .suggesting { StatType.entries.map { it.id } }
                        .runs { sender -> top(sender, StatType.entries.find { it.id == text("stat") } ?: StatType.WINS) }
                )
        )
        .then(admin("start") { player ->
            val game = plugin.games.of(player)
            messages.send(player, if (game?.forceStart() == true) "admin.started" else "errors.not-in-lobby")
        })
        .then(admin("skip") { player ->
            val event = plugin.games.of(player)?.skip()
            if (event == null) return@admin messages.send(player, "errors.not-running")
            messages.send(player, "admin.skipped", "event" to messages.get("events.${event.key}"))
        })
        .then(admin("stop") { player ->
            val game = plugin.games.of(player) ?: return@admin messages.send(player, "errors.not-running")
            plugin.games.close(game)
            messages.send(player, "admin.stopped")
        })
        .then(admin("setlobby") { player ->
            if (plugin.games.isBusy(player)) return@admin messages.send(player, "errors.busy")
            plugin.config.set("lobby.spawn", SnapshotManager.format(player.location))
            plugin.saveConfig()
            messages.send(player, "admin.lobby-set")
        })
        .then(
            Commands.literal("reload").requires { it.sender.hasPermission(ADMIN) }.runs {
                plugin.reload()
                val arenas = plugin.arenas.arenas.size
                messages.send(it, messages.counted("admin.reloaded", arenas), "arenas" to arenas)
            }
        )
        .then(setup)
        .build()

    // both "/bw join duos lanterns" and just one of the two work
    private fun join() = Commands.literal("join")
        .playerRuns(plugin) { plugin.games.join(it, null, null) }
        .then(
            Commands.argument("mode", StringArgumentType.word())
                .suggesting { MODES + plugin.arenas.arenas.keys }
                .playerRuns(plugin) { player ->
                    val name = text("mode").lowercase()
                    val size = MODES.indexOf(name) + 1
                    val arena = plugin.arenas.arenas[name]
                    if (size == 0 && arena == null) return@playerRuns messages.send(player, "errors.no-arena")
                    plugin.games.join(player, size.takeIf { it > 0 }, arena)
                }
                .then(
                    Commands.argument("arena", StringArgumentType.word())
                        .suggesting { plugin.arenas.arenas.keys.toList() }
                        .playerRuns(plugin) { player ->
                            val size = MODES.indexOf(text("mode").lowercase()) + 1
                            val arena = plugin.arenas.arenas[text("arena").lowercase()]
                            if (size == 0 || arena == null) return@playerRuns messages.send(player, "errors.no-arena")
                            plugin.games.join(player, size, arena)
                        }
                )
        )

    private fun admin(name: String, run: (Player) -> Unit) =
        Commands.literal(name).requires { it.sender.hasPermission(ADMIN) }.playerRuns(plugin) { run(it) }

    private fun Context.text(name: String) = StringArgumentType.getString(this, name)

    private fun online(context: Context) = plugin.server.getPlayerExact(context.text("player"))
        ?: null.also { messages.send(context.source.sender, "errors.not-online") }

    private fun stats(sender: CommandSender, name: String) = plugin.stats.find(name) { stats ->
        if (plugin.stats.isOff) return@find messages.send(sender, "stats.unavailable")
        if (stats == null) return@find messages.send(sender, "stats.none", "player" to name)
        messages.lines("stats.player", *values(stats)).forEach { sender.sendMessage(it) }
    }

    private fun top(sender: CommandSender, type: StatType) = plugin.stats.top(type, 10) { list ->
        if (plugin.stats.isOff) return@top messages.send(sender, "stats.unavailable")
        if (list.isNullOrEmpty()) return@top messages.send(sender, "stats.empty")
        sender.sendMessage(messages.get("stats.top-title", "stat" to messages.get("stats.names.${type.id}")))
        list.forEachIndexed { index, stats ->
            sender.sendMessage(messages.get("stats.top-line", "place" to index + 1, "player" to stats.name, "value" to type.value(stats)))
        }
    }

    private fun values(stats: Stats) = arrayOf<Pair<String, Any>>(
        "player" to stats.name, "games" to stats.games, "wins" to stats.wins, "losses" to stats.losses, "kills" to stats.kills,
        "finals" to stats.finalKills, "deaths" to stats.deaths, "beds" to stats.beds, "ratio" to "%.2f".format(stats.ratio)
    )

    companion object {
        const val ADMIN = "bedwars.admin"
        private val MODES = listOf("solo", "duos", "trios", "squads")
    }
}
