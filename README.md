# Bedwars

A Paper plugin for Bedwars. It runs as many games as you want on one server, comes with a finished map and has a setup for your own.

![The Lanterns map from above](docs/map.png)

## Features

- Solo, duos, trios and squads, with 2 to 8 teams per map.
- Every game gets its own copy of the map, so several can run at the same time, also on the same map.
- An item shop with a Quick Buy page and seven categories, team upgrades and traps.
- Iron and gold at the base, diamonds and emeralds on the islands between them. They get faster during the game.
- TNT, fireballs to jump with, bridge eggs, ender pearls and a water bucket.
- After 25 minutes all beds are gone, and after 30 the border closes in.
- Whoever loses the connection can come back within two minutes while their bed stands.
- Stats and a top ten, in SQLite or MySQL.
- Arenas are set up in the game with the tools in your hotbar, and a checklist says what is missing.
- Players get everything back after a game: items, health, food, levels and effects.

![The item shop](docs/shop.png)

## Requirements

- Paper 26.3 (built against build 278)
- Java 25

## Install

Put `Bedwars-1.0.0.jar` in the `plugins` folder and restart the server. The map Lanterns is in it, so you can play right away with `/bw`.

## Commands

`/bedwars` or `/bw`.

| Command | |
| --- | --- |
| `/bw` | Opens the menu with the modes and maps |
| `/bw join [mode] [arena]` | Joins a lobby, `/bw join duos lanterns` for example |
| `/bw follow <player>` | Joins the lobby and team of a friend |
| `/bw spectate <player>` | Watches a running game |
| `/bw leave`, `/bw rejoin` | Leaves a game, or gets back into one after a lost connection |
| `/bw stats [player]`, `/bw top [stat]` | Stats of a player and the top ten |
| `/bw start` | Starts the game of your lobby, also with one player |
| `/bw skip` | Jumps to the next event, like faster diamonds |
| `/bw stop` | Ends the game you are in |
| `/bw setlobby` | Sends everyone here after a game |
| `/bw setup ...` | Creates, imports, edits and saves arenas |
| `/bw reload` | Reads the config files again |

Everything from `/bw start` on needs `bedwars.admin`, which operators have. The rest needs `bedwars.play`, which everyone has.

## Your own map

1. Put the world folder in `plugins/Bedwars/import/`. You can skip this and build it in the game too.
2. Run `/bw setup import <arena> <folder>`, or `/bw setup create <arena>` for an empty world.
3. Pick a team with the wool, stand where something should be and right click with its tool. The bed is the only one you click directly.
4. Open the star in the last slot. It sets the lobby, the modes and the time of day, lists what is missing and saves.

![Setting up an arena](docs/setup.png)

`/bw setup edit <arena>` opens it again later. Running games keep the old version.

## Config

All in `plugins/Bedwars`, texts are in MiniMessage format.

| File | |
| --- | --- |
| `config.yml` | Times, generators, building, database and how many games can run at once (8) |
| `shop.yml` | Items, prices, categories and the Quick Buy page |
| `upgrades.yml` | Prices and texts of the upgrades and traps |
| `messages.yml` | Every text, menus and the sidebar too |

A change of the database needs a restart, for the rest `/bw reload` is enough.

## Good to know

- Apart from the beds, only blocks placed by players can be broken, the map stays as it is.
- With one player it starts as a practice game. All beds are there, all shops are open and nothing counts for the stats.
- With more than one player per team the chat only goes to the team. Start a message with `!` to reach everyone in the game.

## Building

Needs Java 25, which Gradle downloads if it is missing.

```
./gradlew build   # jar in build/libs, runs the tests
```

## License

MIT
