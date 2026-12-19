# Gem PvP (Fabric 26.3)

Build: JDK 25, Gradle 9.6 + Loom 1.17 (`gradle wrapper --gradle-version 9.6.0`, then `./gradlew build`). Jar: build/libs/.
Run `python3 gen.py` (in /gen) only if you change recipes/textures - it regenerates recipe JSON, GemRecipes.java, textures, models, lang.

## Commands
/ability 1|2, /ultimate   (gem in OFFHAND; Scythe/Poison Bow work from the MAIN HAND)
/trust add|remove <player>
/recipes

## How things work
- Crafting a gem at a crafting table (look at it) starts a 10 min ritual instead of giving the gem. One of each gem/ultimate only.
- Mythics: 2 altars (quartz pillars) are generated once within 1500 blocks of 0,0 in the overworld (see logs for coords); crouch + right-click the pillar with the ingredients.
- Persistent data: config/gemmod.json

## Assumptions I made (change in code if wrong)
- Ultimate recipe: 8 diamond blocks around a wool block. The wool colour is different per gem (black=Blackhole, orange=Solar, light blue=Cryo, cyan=Aquamarine, white=Whirlwind, red=Blood, purple=Nova, yellow=Relic) so the recipes do not clash.
- Passives only work while the gem is in the offhand. Ultimate needs the ultimate item in your inventory + the gem in offhand.
- Durations you didn't give: Dual Wield 10s, Water Bubble max 20s, SuperNova max 30s, BloodMoon blast radius 6, Solarflare range ~45.
- "Help!" only turns air/replaceable blocks into water (solid ground is untouched). Domain Expansion's wall is particles + a boundary that pushes trapped enemies back (not real end gateway blocks).
- A mythic can only be forged once per server (like gems).
