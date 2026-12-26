package net.mx1d.bedwars.managers

import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
import net.kyori.adventure.title.Title
import net.mx1d.bedwars.arena.TeamColor
import net.mx1d.bedwars.shop.Price
import org.bukkit.configuration.ConfigurationSection
import java.time.Duration

class Messages(private val config: ConfigurationSection) {
    private val prefix = MiniMessage.miniMessage().deserialize(config.getString("prefix").orEmpty())

    fun get(key: String, vararg values: Pair<String, Any>): Component = parse(config.getString(key) ?: key, values)

    fun lines(key: String, vararg values: Pair<String, Any>) = config.getStringList(key).map { parse(it, values) }

    fun raw(key: String): List<String> = config.getStringList(key)

    // an empty message is a message the server owner turned off
    fun send(audience: Audience, key: String, vararg values: Pair<String, Any>) {
        if (config.getString(key)?.isEmpty() != true) audience.sendMessage(get(key, *values))
    }

    fun title(audience: Audience, key: String, vararg values: Pair<String, Any>, seconds: Int = 2) {
        val times = Title.Times.times(Duration.ofMillis(150), Duration.ofSeconds(seconds.toLong()), Duration.ofMillis(400))
        audience.showTitle(Title.title(get("titles.$key.title", *values), get("titles.$key.subtitle", *values), times))
    }

    fun team(color: TeamColor) = get("teams.${color.id}").colorIfAbsent(color.text)

    // iron and gold have no plural
    fun price(price: Price): Component {
        val key = "resources.${price.resource.id}"
        return get(if (price.amount > 1 && config.contains("${key}s")) "${key}s" else key, "amount" to price.amount)
    }

    // the key of the line for a single one, unless the message is turned off
    fun counted(key: String, count: Int) = if (count == 1 && config.contains("$key-one") && config.getString(key) != "") "$key-one" else key

    fun mode(teamSize: Int) = get("modes.$teamSize")

    fun parse(text: String, values: Array<out Pair<String, Any>>): Component {
        val resolvers = values.map { (name, value) ->
            if (value is Component) Placeholder.component(name, value) else Placeholder.unparsed(name, value.toString())
        }
        return MiniMessage.miniMessage().deserialize(text, TagResolver.resolver(resolvers), Placeholder.component("prefix", prefix))
    }

    companion object {
        fun time(seconds: Int) = "%d:%02d".format(seconds / 60, seconds % 60)
    }
}
