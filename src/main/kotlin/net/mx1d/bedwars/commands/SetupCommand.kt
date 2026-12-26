package net.mx1d.bedwars.commands

import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.tree.LiteralCommandNode
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import net.mx1d.bedwars.Bedwars

class SetupCommand(private val plugin: Bedwars) {

    fun build(): LiteralCommandNode<CommandSourceStack> = Commands.literal("setup")
        .requires { it.sender.hasPermission(BedwarsCommand.ADMIN) }
        .then(
            Commands.literal("create").then(
                Commands.argument("arena", StringArgumentType.word())
                    .playerRuns(plugin) { plugin.setups.create(it, StringArgumentType.getString(this, "arena").lowercase()) }
            )
        )
        .then(
            Commands.literal("edit").then(
                Commands.argument("arena", StringArgumentType.word())
                    .suggesting { plugin.arenas.ids() }
                    .playerRuns(plugin) { plugin.setups.edit(it, StringArgumentType.getString(this, "arena").lowercase()) }
            )
        )
        .then(
            Commands.literal("import").then(
                Commands.argument("arena", StringArgumentType.word()).then(
                    Commands.argument("folder", StringArgumentType.greedyString())
                        .suggesting { plugin.arenas.importable() }
                        .playerRuns(plugin) {
                            plugin.setups.import(it, StringArgumentType.getString(this, "folder"), StringArgumentType.getString(this, "arena").lowercase())
                        }
                )
            )
        )
        .then(
            Commands.literal("name").then(
                Commands.argument("name", StringArgumentType.greedyString()).playerRuns(plugin) { player ->
                    val session = plugin.setups.of(player) ?: return@playerRuns plugin.messages.send(player, "setup.not-editing")
                    session.draft.name = StringArgumentType.getString(this, "name")
                    plugin.messages.send(player, "setup.renamed", "arena" to session.draft.name)
                }
            )
        )
        .then(Commands.literal("save").playerRuns(plugin) { plugin.setups.finish(it, save = true) })
        .build()
}
