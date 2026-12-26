package net.mx1d.bedwars.commands

import com.mojang.brigadier.Command
import com.mojang.brigadier.builder.ArgumentBuilder
import com.mojang.brigadier.builder.RequiredArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import io.papermc.paper.command.brigadier.CommandSourceStack
import net.mx1d.bedwars.Bedwars
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

typealias Context = CommandContext<CommandSourceStack>

fun <T : ArgumentBuilder<CommandSourceStack, T>> T.runs(run: Context.(CommandSender) -> Unit): T = executes {
    it.run(it.source.sender)
    Command.SINGLE_SUCCESS
}

fun <T : ArgumentBuilder<CommandSourceStack, T>> T.playerRuns(plugin: Bedwars, run: Context.(Player) -> Unit): T = runs { sender ->
    if (sender is Player) run(sender) else plugin.messages.send(sender, "errors.only-players")
}

fun <T> RequiredArgumentBuilder<CommandSourceStack, T>.suggesting(values: () -> List<String>): RequiredArgumentBuilder<CommandSourceStack, T> =
    suggests { _, builder ->
        values().filter { it.startsWith(builder.remaining, ignoreCase = true) }.forEach { builder.suggest(it) }
        builder.buildFuture()
    }
