# RumourHungerGames - project brief for Claude Code

Hoplite-style Hunger Games plugin for the RUMOUR SMP community. Paper 1.21.11, Java 21, Gradle Kotlin DSL,
package `gg.rumours.hunger`, depends only on `io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT`.
Runs on a NEW dedicated Hunger Games server: cracked (offline-mode) Paper, Bedrock players join through Geyser,
ranks come from LuckPerms groups (owner, coowner, dev, admin, am3thyst_, rlch, vip, default).
Java address rumours.foflare.com, Discord https://discord.gg/qg9BGnj9dr. Owner writes casual English/Hinglish and wants things simple and fast.

## First job: test it and fix bugs
The plugin compiles (GitHub Actions is green) but has NEVER been run on a real server. Do this first:
1. `gradle build` (jar in `build/libs/RumourHungerGames-0.1.0.jar`). If the Paper repo is unreachable, use a network that allows repo.papermc.paper.
2. Put the jar in a Paper 1.21.11 test server `plugins/`, delete the old `plugins/RumourHungerGames/config.yml` so new defaults load, start the server.
3. Read `logs/latest.log`, fix every exception/warning from this plugin.
4. In game: `/hg arena generate main` (pregens a map, takes a while), `/hg start`, play through all phases.
5. Walk the checklist at the bottom, fix what breaks, rebuild, repeat.

## Game flow
WAITING -> STARTING (cage countdown) -> GRACE (no PvP, default 720s) -> FIGHT -> DEATHMATCH -> ENDED -> re-queue.
- Direct world join: no separate lobby. `HungerPlugin.lobby()` uses `/hg setlobby` if set, else the first ready arena template world's cornucopia. Players auto-join a waiting match on login and after each match (`auto-join-match`).
- Each match clones the arena template world into `hg_<arena>_<n>` (`WorldUtil`) and deletes it afterwards.
- `/hg start` starts immediately with any player count (even 1): `Game.forceStart()` -> 5s countdown with glass cages (`Effects.cage`).
- Border shrinks in config stages, deathmatch at 1800s. Supply drops, feast, chest refills, random events.
- Chests fill with loot on first open (tiers normal / center / drop in config `loot-tiers`).
- Natural regeneration is off. Teams (default size 2, `auto-fill-teams`). Dead players become spectators, drop a death crate (chest with beam), get killcam.

## Source map (src/main/java/gg/rumours/hunger)
- `HungerPlugin` wiring, getters, `lobby()`, `autoJoin`, `autoJoinAll`. `HgCommand` all `/hg` subcommands + tab complete.
- `Game` state machine (per arena), scoreboard, eliminate/end/cleanup. `GameManager`, `GameListener` (pvp rules, deaths, chest fill, block rules).
- `Arena`/`ArenaManager` (arenas.yml), `WorldUtil`, `MapGenerator` + `HgChunkGenerator` (generated map `hgmap_<name>`, flat centre, cornucopia with 12 chests, 24 spawn pads, ores, trees, ruins).
- `LootManager`, `Kits` (miner, warrior, archer, looter, trapper), `StatsManager` (stats.yml: kills, wins, games, deaths, coins, xp, level, elo, class, tags, cosmetics, quests).
- `TeamManager` (party invite/accept/leave/chat), `TagManager` (LuckPerms `group.<name>` permission check, prefixes, tab, nametag teams), `ChatListener`.
- `MenuManager` inventory GUIs (main, arenas, classes, tags, cosmetics, leaderboards with tabs, recipes + recipe detail grid, quests, profile, vote, spectate, guide) and lobby hotbar items.
- `Effects` border particle wall, titles, boss bars, cage, killcam, kill/win/trail cosmetics, crate beams. `RandomEvents` meteors, blackout, refill, low gravity, mob wave, speed rush.
- `Extras` tracker compass (slot 9, prefers bounty target), class skills (nether star slot 8), chest glow particles.
- `LegendaryItems` 14 legendaries (data-driven, PDC key `legend`, ShapedRecipes, craft only inside a match) + passive effects. `Abilities` + generated `AbilityData` = 3 abilities per legendary, cooldown boss bars.
- `Progress` XP/levels, 5 daily quests, ranked rating (Bronze..Champion), damage tracking, end-of-match recap. `Bounties` streaks + bounty. `Mutations` (glowing, double_jump, low_gravity, speedy, big_hearts, vampirism). `LuckyBlocks` (yellow glazed terracotta). `MapVote`, `Spectator`, `Discord` webhook, `WebApi` (JSON leaderboard, off by default).

## Legendary abilities
Keybinds: R-Click, Crouch+R-Click, Crouch+F (`PlayerSwapHandItemsEvent` while sneaking). Exceptions: Phoenix Bow slot 1 is draw+shoot (`bowShot`), Grapple Hook slot 1 is cast (`onFish`), Hermes Boots = double jump / crouch in air / crouch+jump, Guardian Plate = double-tap crouch / auto below 30% HP / crouch+F.
The table lives in `AbilityData.java`, generated from a pipe file (`id|key|name|cooldown|description`). Edit that table, or regenerate it, to change abilities. Cooldowns show as 3 boss bars (`Abilities.updateBars`).
Recipes are in `LegendaryItems.define()` and use rare loot (Netherite Scrap, Echo Shard, Ghast Tear, Magma Cream, Phantom Membrane, Emerald, Amethyst Shard, Blue Ice) added to the `loot-tiers` in `config.yml`. If an ingredient is not in any chest tier the item cannot be crafted.

## Commands (`/hg`)
Players: join, leave, list, stats, class, upgrade, menu, recipes, guide, legends, cosmetics, top [kills|wins|games|coins|elo|level], tag, team invite|accept|leave|list|chat, tc, quests, profile, vote, spectate, again.
Admin (`hg.admin`): start [arena], stop, setlobby, reload, give <legendary id>, event <name>, mutation <name|none>, arena generate|create|setcornucopia|addspawn|clearspawns|info|delete.
Permissions: `hg.play` (default true), `hg.admin` (op).

## Resource pack (real 3D models)
`pack/RumourPack.zip` (+ `pack/source`, generator scripts in `pack/tools`). Each legendary is a voxel element model with its own painted 128x128 atlas, hand display copied from vanilla handheld, bow has pulling states. Pack format 75 (`min_format [75,0]`), models selected with `ItemMeta#setItemModel("rumours:<id>")`.
The server forces the pack on join from `resource-pack.url` + `sha1` in config. The URL points at the raw GitHub file; after rebuilding the zip update the sha1 (`sha1sum pack/RumourPack.zip`). Bedrock/Geyser players see vanilla items.

## CI
`.github/workflows/build.yml` builds on every push, publishes the jar to the release tag `latest`, and prints compile errors as a `::error title=Compile errors::` annotation. Jar URL: https://github.com/Dshntt/rumour-hunger-games/releases/download/latest/RumourHungerGames-0.1.0.jar

## Known risks, check these first
- Element-model hand orientation in the pack (assumed vanilla handheld display + -45 deg z rotation), bow display, block-style display for boots/chestplate/orb. Verify visually, fix model JSON.
- Pack download from GitHub raw URL and sha1 matching.
- `PlayerJumpEvent` (`com.destroystokyo.paper.event.player`), `Attribute.MAX_HEALTH`, `Particle.*` and `Sound.*` names are 1.21.11; watch for runtime issues.
- Rank detection uses `group.<name>` permission nodes from LuckPerms.
- Generated map pregen (about 2800 chunks) can be slow; consider async/chunk ticket handling.
- Ability balance (damage/cooldowns), mutation `double_jump` vs Hermes Boots overlap, ability use during GRACE (damage is blocked, effects still play).
- Cracked server: offline UUIDs, AuthMe recommended. Do not help copy other servers' private maps/plugins.

## Test checklist
- [ ] Server starts, no exceptions; `/hg arena generate main` finishes; `/hg arena info main` shows ready.
- [ ] Join on login lands you in the match queue; `/hg start` cage countdown, then match begins.
- [ ] Chests fill with loot, glow beams visible, loot tiers sensible; lucky blocks drop things.
- [ ] Craft each legendary (`/hg give <id>` to check abilities, recipes menu `/hg recipes`).
- [ ] All 42 abilities fire, cooldown boss bars update, no console errors, nothing damages teammates.
- [ ] Border shrink, deathmatch, win -> recap -> re-queue; world folder is deleted afterwards.
- [ ] Menus: main, top tabs, recipes grid, quests, profile, vote, spectate.
- [ ] Tab list, nametags, chat prefix/level, tags and cosmetics purchase.
- [ ] `/hg event <name>` and `/hg mutation <name>` all work.
- [ ] Resource pack downloads and models look right in hand and on the ground.
- [ ] Discord webhook (`discord.webhook-url`) and web API (`web.enabled`, port 8765) if wanted.

## Style
Keep changes small and compile after each one. Prefer config-driven values. Keep chat messages short and simple, the owner reads fast. When you finish a round of fixes, push to `main` so CI publishes the jar.
