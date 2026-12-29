# Bliss Roles (Fabric 1.21.11)

## Build the mod
1. Install JDK 21 (adoptium.net).
2. Unzip this folder and open a terminal inside it.
3. Windows: `gradlew.bat build`  |  Mac/Linux: `./gradlew build`
4. The first build downloads a lot. Your mod is `build/libs/blissroles-1.0.0.jar`.

## Install (server only, players need nothing)
1. Set up a Fabric 1.21.11 server from fabricmc.net/use/server.
2. Put Fabric API (for 1.21.11) and `blissroles-1.0.0.jar` in the server's `mods` folder.
3. Start the server.

## Commands
Console only (no slash needed). The player must be online.
- `role set <player> manifestation`
- `role set <player> prophet`
- `role remove <player>`

Manifestation
- `/manifestation msg <player> <text>`
- `/manifestation select <player>` / `unselect <player>`
- `/manifestation form` (switch No ID / entity)
- `/manifestation give <player> <amount>` (cursed wires)

Prophet
- `/prophet announcement <text>`
- `/prophet form`
- `/prophet give <player> <amount>` (gold wires)

## Gems
Hold a wire fragment and right-click with 9 of that kind in your inventory.

## Good to know
- Both roles are always spectators and hidden from the tab list; normal chat is blocked for them.
- OP lets them use every vanilla command too (including /op and /stop).
- The server list and `/list` can still show them. Set `hide-online-players=true` in server.properties for the server list.

## Gem powers (hold in either hand; right-click for the ability, 60s cooldown)
- Gold: 20 hearts total, Ichor (5% chance to knock a utility item off a player you hit), Gilded Wrath (pull, then blast with a random debuff).
- Eclipsed (custom design): 20 hearts total, Strength I, Night Vision, Eclipse (blindness, wither and slowness nearby; Speed III for you).
