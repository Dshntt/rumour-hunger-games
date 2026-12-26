# RUMOUR Hunger Games (Paper 1.21.x)

Hoplite-style battle royale plugin for a dedicated Hunger Games server.

## Build
    gradle build            # jar: build/libs/RumourHungerGames-0.1.0.jar
Needs Java 21 and internet access for the Paper API.

## Setup (dedicated server)
1. Put the jar in plugins/, start once, stop.
2. EITHER generate a ready map: `/hg arena generate map1` (admin, takes a few minutes; makes terrain, cornucopia with 12 chests, 24 spawn pads and registers the arena). OR build a map in a world folder (the TEMPLATE), e.g. `hg_map1`. Keep it in the server folder.
3. In game, standing in that template world:
   - `/hg arena create map1 hg_map1`
   - `/hg arena setcornucopia map1`  (stand in the middle)
   - `/hg arena addspawn map1`       (repeat for every spawn pad, at least 2)
4. No lobby needed: players join straight into the arena world and wait there; matches auto-start at min-players, and everyone is re-queued after each match. (`/hg setlobby` is optional.) Test with `/hg start map1`.
Each match runs in a fresh copy of the template that is deleted afterwards.

## Players
/hg menu, legends, cosmetics, join, leave, list, stats, top, class, upgrade, tag, team invite|accept|leave|list|chat, tc
Lobby hotbar: compass = play, sword = classes, name tag = tags, nether star = menu.

## Admin (hg.admin)
/hg arena create|setcornucopia|addspawn|clearspawns|info|delete, start, stop, setlobby, reload, give <item>

## Config
config.yml: match timings, border stages, events, rewards, loot tiers, ranks (LuckPerms groups), tags, tab text.
stats.yml: kills/wins/games/coins/class/tags per player (can feed the website leaderboard).

## Not included
Battle pass, seasons, cosmetics shop, duels, Vault coins, inventory restore (this is built for a dedicated server).
