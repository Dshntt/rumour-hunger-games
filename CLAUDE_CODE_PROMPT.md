# Task for Claude Code

This is a Paper 1.21.11 plugin (Java 21, Gradle Kotlin DSL) that has NEVER been compiled. It was written without access to the Paper API.

1. Run `gradle build`. Fix every compile error. Likely trouble spots: Sound constants (e.g. ENTITY_GENERIC_EXPLODE), Particle constants, `GameRule.NATURAL_REGENERATION`, `Enchantment.*`, `PotionEffectType.SLOWNESS`, `Criteria.DUMMY`, `setEnchantmentGlintOverride`, `ChatRenderer.viewerUnaware`.
2. Keep behaviour and file layout. Do not add dependencies other than paper-api.
3. Start a Paper 1.21.11 test server with the jar and test: arena create/setcornucopia/addspawn, join with 2 accounts, countdown titles, grace, PvP, border wall particles + boss bar, kill effects, supply drop, win fireworks, world cleanup afterwards.
4. Test /hg menu (all sub-menus), tags buy/equip, team invite/accept, tab prefixes with LuckPerms groups, chat format, legendary item crafting and effects.
5. Report what failed and what you fixed. Do not deploy or push anything.
