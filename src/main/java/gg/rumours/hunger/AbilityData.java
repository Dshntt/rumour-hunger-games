package gg.rumours.hunger;

import java.util.LinkedHashMap;
import java.util.Map;

/** Generated ability table: id -> 3 abilities (keybind, name, cooldown seconds, description). */
final class AbilityData {
    record Ab(String key, String name, int cd, String desc) {}
    static final Map<String, Ab[]> DEF = new LinkedHashMap<>();
    static {
        DEF.put("ember_blade", new Ab[]{new Ab("R-Click", "Flame Slash", 6, "Sweeping fire arc in front of you: 7 damage and sets enemies ablaze."), new Ab("Crouch+R-Click", "Inferno Nova", 28, "A ring of fire explodes outward: 8 damage and heavy knockback."), new Ab("Crouch+F", "Phoenix Dive", 40, "Leap forward trailing fire, then crash down for 10 area damage.")});
        DEF.put("frost_axe", new Ab[]{new Ab("R-Click", "Ice Wave", 7, "A freezing wave travels 16 blocks: 6 damage, slows and freezes."), new Ab("Crouch+R-Click", "Glacier Prison", 30, "Traps the enemy you aim at in an ice cage and roots nearby foes."), new Ab("Crouch+F", "Blizzard", 45, "A 10s snowstorm slows and damages enemies; allies gain speed.")});
        DEF.put("vampire_dagger", new Ab[]{new Ab("R-Click", "Blood Lunge", 8, "Lunge at the enemy you aim at: 7 damage and heal 4 health."), new Ab("Crouch+R-Click", "Crimson Pact", 30, "8s of 50% lifesteal and Speed II."), new Ab("Crouch+F", "Hemorrhage", 40, "Enemies within 10 blocks bleed for 6s and you heal from it.")});
        DEF.put("thunder_staff", new Ab[]{new Ab("R-Click", "Smite", 10, "Lightning strikes where you aim: 9 damage in 3 blocks."), new Ab("Crouch+R-Click", "Chain Lightning", 25, "A bolt jumps between up to 5 enemies for 7 damage each."), new Ab("Crouch+F", "Storm Call", 60, "Calls a 7s thunderstorm on the area you aim at.")});
        DEF.put("shadow_blade", new Ab[]{new Ab("R-Click", "Shadow Step", 8, "Teleport behind the aimed enemy and turn invisible. Next hit +6 damage."), new Ab("Crouch+R-Click", "Umbral Veil", 30, "8s invisible with Speed II. Your next hit deals +8 damage."), new Ab("Crouch+F", "Eclipse", 50, "Blinds and slows every enemy within 12 blocks.")});
        DEF.put("gravity_hammer", new Ab[]{new Ab("R-Click", "Seismic Slam", 12, "Ground slam: 9 damage and launches enemies within 6 blocks."), new Ab("Crouch+R-Click", "Gravity Well", 30, "Drags enemies into one point for 3s, then crushes them."), new Ab("Crouch+F", "Meteor Strike", 50, "Launch into the sky, then crash down: 14 damage in 6 blocks.")});
        DEF.put("phoenix_bow", new Ab[]{new Ab("Draw & Shoot", "Flare Shot", 8, "Every 8s your arrow becomes a meteor that explodes in flames."), new Ab("Crouch+R-Click", "Rain of Fire", 35, "Fire arrows rain down on the area you aim at."), new Ab("Crouch+F", "Phoenix Rise", 40, "Burst upward in flames and glide with Slow Falling and Strength.")});
        DEF.put("hermes_boots", new Ab[]{new Ab("Double Jump", "Sky Step", 6, "A mid-air boost in the direction you look."), new Ab("Crouch in Air", "Stomp", 12, "Slam down for 7 damage and a shockwave."), new Ab("Crouch + Jump", "Gale Leap", 15, "A huge long jump that knocks enemies aside.")});
        DEF.put("guardian_chestplate", new Ab[]{new Ab("Double-Tap Crouch", "Thorn Burst", 12, "Shockwave: 5 damage and pushes enemies away."), new Ab("Auto (low HP)", "Last Stand", 90, "Below 30% health: heal, Resistance III and a knockback pulse."), new Ab("Crouch+F", "Aegis Dome", 45, "6s dome: Resistance IV, shield hearts, enemies pushed out.")});
        DEF.put("venom_dagger", new Ab[]{new Ab("R-Click", "Toxic Stab", 7, "Dash and stab: 5 damage, Poison III and nausea."), new Ab("Crouch+R-Click", "Poison Cloud", 28, "An 8s toxic cloud poisons and slows enemies inside."), new Ab("Crouch+F", "Neurotoxin", 40, "Cripples the aimed enemy: Slowness, Weakness, Poison and glowing.")});
        DEF.put("grapple_hook", new Ab[]{new Ab("Cast Hook", "Grapple", 6, "Cast the hook onto a block to swing towards it."), new Ab("Crouch+R-Click", "Hook Pull", 14, "Yank the aimed enemy towards you for 4 damage."), new Ab("Crouch+F", "Zipline Launch", 20, "Rocket yourself forward and up with no fall damage.")});
        DEF.put("life_staff", new Ab[]{new Ab("R-Click", "Healing Pulse", 12, "Heals you and allies within 8 blocks, plus Regeneration II."), new Ab("Crouch+R-Click", "Sanctuary", 40, "8s healing zone: allies regenerate, enemies are slowed and hurt."), new Ab("Crouch+F", "Divine Grace", 60, "Cleanses allies and grants shield hearts and Resistance.")});
        DEF.put("void_orb", new Ab[]{new Ab("R-Click", "Singularity", 10, "Drags enemies within 10 blocks to you for 4 damage."), new Ab("Crouch+R-Click", "Rift Swap", 25, "Swap places with the aimed enemy and blind them."), new Ab("Crouch+F", "Black Hole", 60, "A 6s black hole sucks enemies in, then explodes for 8 damage.")});
        DEF.put("berserker_axe", new Ab[]{new Ab("R-Click", "Cleave", 6, "360 degree spin: 6 damage, more the lower your health."), new Ab("Crouch+R-Click", "War Cry", 35, "Strength II, Speed II and Resistance; nearby enemies weakened."), new Ab("Crouch+F", "Bloodlust Rage", 50, "Costs 3 hearts: 12s of +50% damage and 30% lifesteal.")});
    }
}
