# Step 6: Ghouls and Sleepwalkers Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give players who live inland something to fear: ghouls that dig up through natural earth and gnaw at what they cannot pass, villagers who leave their beds at night and walk towards the sleeper, and, now and then, the player waking somewhere other than their bed.

**Architecture:** As in steps 1 to 5: decisions live in pure Java under `core`, and thin adapters in `world`, `entity`, `item`, `mixin`, `command` and `client` apply them to the game. A pack of ghouls is a visit that the director holds in memory, as the kraken's encounters are. What is below the ground is only a line in that visit, with sounds and dust; a ghoul is an entity only while it is above. So nothing ever moves through a block, and no block is ever changed. A sleepwalking villager stays the same villager, with a saved mark on it, and is never swapped for another creature.

**Tech Stack:** Minecraft 26.4.1 (Java 25), Fabric Loader 0.20.1, Fabric API 0.170.1+26.4.1, GeckoLib 5.6, JUnit 5, Fabric game tests. Python 3 with numpy and Pillow for generated models, textures, pictures and placeholder sounds.

**Spec:** `docs/superpowers/specs/2027-01-01-eldritch-horror-mod-design.md` (ghouls and sleepwalkers in 5.15; stages and groups in 5.1 and 5.10; sanity in 5.2; banes in 5.4; journal in 5.12; the Long Dark in 5.14; standing rules in 3.1; build order in 6; mockup `mockups/sleepwalkers.jpg`). Earlier decisions: `docs/step-1-decisions.md` to `docs/step-5-decisions.md`. API names found so far: `docs/dev/api-notes-26.4.1.md`.

## Global Constraints

- Mod id `eldritchhorror`; base package `io.github.thecrayonlord.eldritchhorror`.
- **Levi's standing wish, binding for every task: "i dont like the ghouls destroying the builds of players".** Ghouls and sleepwalkers never break, place or change a block, whoever put it there. They do not open doors, gates or trapdoors, do not press plates, trip wires or trample farmland or eggs, and do not pass through anything that is not natural ground.
- `core` imports nothing from `net.minecraft`, `net.fabricmc` or `com.geckolib`.
- Every gameplay number is a setting with validation in `sanitized()` (lower and upper limits; a bad value falls back to its default; a broken relationship between settings resets that group) and a test. No gameplay number is a literal in an adapter. Steering and smoothing constants, and limits on how much a search may cost, may be named constants.
- New fields in saved data use optional codec fields, so worlds saved by steps 1 to 5 load. A settings file written by an earlier step gains the new settings at their defaults and keeps its existing values. New groups go at the end of `HorrorConfig`, and a new setting at the end of its group, so the old keys keep their order.
- Server-authoritative. Nothing ever tells a player their sanity, their stage, their night count or their grudge, except the operator-only `/eldritch status`. A modified client gains nothing.
- The common source set references no client-only class. The mod must start on a dedicated server.
- No creature of this mod breaks, places or changes a block, opens a door, or picks up items. The one exception is the game's own villager, which goes on opening and shutting doors as it does without this mod.
- A world query never loads or generates land; unloaded land counts as unsuitable.
- On Peaceful, no creature of this mod comes, and nobody walks in their sleep.
- Dying only loses items. Night count, sanity, grudge and the journal's contents survive death. **Sleepwalking takes nothing from anybody.**
- Nothing from any other mod is copied: no code, model, texture or sound. Vanilla textures and sound files are not copied into this mod either. A recording is added only if its source page was opened and says CC0, and `CREDITS.md` names the page and the author.
- Models stay as GeckoLib/Blockbench JSON written by a script in `tools/`, so they can be regenerated and adjusted by hand. Each creature's pictures go in `docs/art/<creature>/` for Levi's approval; what is in the game before that approval is a proposal and says so in the notes.
- No model name or identifier of any AI system in code, comments, commit subjects or docs.
- `export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64` before Gradle. `./gradlew test` runs unit tests, `./gradlew runGameTest` the game tests, `./gradlew build` both. A new game-test class must be listed in `src/gametest/resources/fabric.mod.json`. **Only one Gradle build runs in the tree at a time**, and a real client counts as one.
- Game tests must not depend on the natural schedule: `GameTestSetup` holds every natural countdown off for the test world, the three of this step among them, and each test that changes shared state (time, weather, difficulty, world border) restores it.
- The tasks are done one after another, in this order. Most of them touch `EldritchHorror.java`, `en_us.json` or `ModItems.java`, so no two run at once.

## Review Focus

1. **A floored house is opened from below.** One dirt block in a plank floor, a flower bed on an upper storey, a carpet on bare earth, a cellar lined with cobblestone, a base cut into a hillside: each must be safe or unsafe exactly as the rule says, and every block must be as it was afterwards. Tests `aHouseWithACraftedFloorIsSafe` and its neighbours in Task 2, and `aWholeNightChangesNoBlock` in Task 4.
2. **Waking in a wall, in lava or nowhere.** Whoever walks in their sleep wakes on ground that they could have walked to, in loaded land, with room to stand and with everything they carried. Where there is no such place they sleep on. Tests in Task 6, above all `neverWakesAnywhereHarmful` (200 draws) and `everythingCarriedIsStillCarried`.
3. **A village emptied by a horror night.** A trader walks off, and the land unloads, the server stops, a zombie finds it, or the night is slept away. The same villager, with its trades, its bed and its work, must still be there in the morning. Tests in Task 7.
4. **Ghouls that can be neither fought nor left.** One that sinks and mends for ever, a pack that gnaws at the wall all night so that nobody can sleep, one shut in a box of planks at dawn. Each has an end: two returns, `ghoulProwlSeconds`, and the patience of step 3. Tests in Tasks 3 and 4.
5. **Two friends, one bedroom.** One sleeps badly and the other well, one keeps watch, or half the server may skip the night. Only the one concerned is moved or told anything, nobody sees a body vanish, and a friend's night is never undone. Tests in Task 6.

## Decisions made for this plan

Each is a call made on Levi's behalf and goes into `docs/step-6-decisions.md` in Task 11, with what it costs if wrong.

**Where ghouls come, and how they are kept out**

- **They come at night, from stage 2, to anyone inland in the Overworld who has natural ground near them**, on the surface or in caves down to height 0. Near a coast or a large river they stay away. Reason: the shores belong to the Deep Ones, and the deepest caves are kept for the shoggoth.
- **They come twice as often to villages and to where somebody died in the last three nights**, and come up round the spot where that was. Reason: the game has no graveyards, and these are where its dead lie.
- **They come up through natural ground only: earth, grass, sand, gravel, clay, mud, snow and plain stone.** Ground that a player put down counts too, as nobody can tell the difference. Anything crafted stops them, also a carpet or a slab on bare earth. Farmland and paths are somebody's work, and stop them. Reason: the rule in the design, and what "crafted" means in play.
- **A spot counts only if natural ground leads from it at least 12 blocks away.** So a flower bed upstairs, a planter, and the earth inside a walled cellar are safe. Reason: they come from outside, and not out of a pot.
- **They do not open doors, locked or not.** They walk in where a door stands open, and scratch at a shut one. Reason: opening a player's door changes something that the player built, and the standing rule since step 3 is that no creature does it.
- **What they cannot enter they gnaw at:** for 90 seconds they circle the walls, scrape and scratch, and wear on the mind of whoever hears them. Then they go quiet, and one waits for another minute beside the nearest way in. Reason: a house should keep a player alive, not at ease.
- **Ten seconds of digging and three of heaving earth warn of them**, also inside a room. Reason: time to get onto planks or out of the door.

**The fight**

- **Hurt below three fifths, a ghoul goes to earth in under a second, mends a little, and comes up elsewhere.** It does this twice, and then flees for good. On anything crafted it cannot. Reason: that makes them a creature of their own and not a faster zombie, and the same floor that keeps them out is the place to fight them.
- **When one dies, those near it stop for four seconds to feed.** Reason: they eat the dead, and it gives a lone player a breath.
- **They go for players only.** Reason: a village should not be found dead. Iron golems fight them as they fight any monster.
- **A pack is three or four, and from stage 4 five to seven.** They leave at dawn.

**The bane and the claws**

- **Ghouls drop claws, and nothing else, so that one material has four uses:** the spade, its mending, the bed cord and a ward scroll. Reason: Levi does not want materials that serve one recipe.
- **The bane is the gravedigger's spade: an iron shovel bound with three claws.** A ghoul dies of two blows, and cannot go to earth for ten seconds after one. Reason: it takes away what makes them hard, and no more; the numbers of a pack still tell.
- **The spade also shuts the ground.** Used on natural ground, it keeps ghouls from coming up within 6 blocks for 7 nights, at 10 of its 250 wear. Nothing is placed or changed. Reason: a way to close a garden or a cave base without paving it, and one that has to be renewed.

**Waking elsewhere** (the owner, 2027-01-02: "Yes, have the player sleepwalk too"; it is on by default, and one setting turns it off)

- **It can befall a player who goes to sleep at night with a sanity below 40, or with ghouls within 48 blocks that night**, from stage 2. Reason: both are things that the player can do something about.
- **There is always a warning first.** The first such night they sleep through, and wake to one line of text about earth under their nails. Only in the three nights after that, if they sleep badly again, is there an even chance of a walk. After a walk there are five nights of peace. Reason: rare, never out of nowhere, and the player can mend the cause in between.
- **They wake 12 to 32 blocks from their bed, at a place they could have walked to**, as far as possible in the direction in which the villagers walk. Wooden doors do not stop them, as a player can open those; an iron door does. It is still night, they can go back to bed, and for 15 seconds nothing of this mod hunts them. Reason: "how did I get here" needs a way that they could have gone.
- **They keep everything, and their bed stays theirs.** Nothing is dropped and nothing is taken. Reason: the anti-goal about random events.
- **Nobody sees it happen.** It does not happen while an awake friend within 16 blocks can see the bed. So a friend can keep watch, and friends otherwise find an empty bed. Reason: a body that vanishes looks like a fault, and watching over each other is a reason to play together.
- **The bed cord stops it:** a claw, two strings and an iron nugget, three uses, carried when going to bed. It wakes them in their bed in place of the walk.

**Sleepwalking villagers**

- **Every third night or so, from stage 2, up to 12 villagers get up and walk 32 blocks towards the sleeper, stand there, and walk home before dawn.** The direction is the same everywhere in a world. Reason: players who compare notes find that it all points one way, and step 7 can use it.
- **One without a way out of where it is kept stands and faces that way.** Reason: a trading hall is somebody's build.
- **Other monsters leave them alone while they walk.** Reason: nobody should lose a trader to something they did not choose.
- **Touch or strike one, or follow close behind for 15 seconds, and it turns on you** for 30 seconds or until you are gone.
- **It can be brought back: a bell rung within 48 blocks wakes them all, gently.** So does the dawn. Reason: a bell is what every village has, and it answers the design's open question kindly. One that is killed is dead, as the village will remember.

**The rest**

- **In the Long Dark** packs come half as often again, count two more, and come up even if the player is asleep, and villagers walk every night. Reason: "bolder", said in what the player can notice.
- **Killing ghouls brings no grudge.** Reason: that belongs to the Deep Ones.
- **All sounds are made by the script until Levi has picked recordings**, and the ghoul's look is a proposal in three colours.

## File Structure

```
src/main/java/io/github/thecrayonlord/eldritchhorror/
  core/settings/                GhoulSettings, GraveSpadeSettings, SleepwalkSettings, SleepwalkerSettings
  core/GhoulRules.java          who is visited, how many, how soon, when one goes to earth
  core/GhoulPack.java           the phases of a visit
  core/SleepwalkRules.java, SleepwalkerRules.java, Bearing.java
  core/JournalEntry.java, SanityInputs.java, SanityModel.java, HorrorConfig.java, SettingsFile.java (modify)
  entity/GhoulEntity.java, GhoulVariant.java; ModEntities (modify)
  world/GhoulGround.java        what is natural ground, and where one can come up
  world/GhoulDirector.java, GhoulVisit.java, GhoulWalls.java, DeathPlaces.java
  world/SealedGround.java       saved with the level
  world/WalkSearch.java         where somebody on foot can get to from here
  world/SleepwalkDirector.java, SleepwalkerDirector.java, SleepwalkerWalk.java
  world/SafeStanding.java       what GauntDropPoint knows of harmful blocks, shared
  item/GraveSpadeItem.java, MendGraveSpadeRecipe.java, BedCordItem.java; ModItems, WardScrollItem (modify)
  mixin/VillagerMixin.java, BellBlockMixin.java, TramplingMixin.java
src/client/java/.../client/     GhoulModel, GhoulRenderer, SleepwalkerLids; mixin/VillagerRendererMixin
src/main/resources/             tags ghoul_earth and sleepwalk_passable, damage type, recipes, textures, sounds
tools/                          make_ghoul_assets.py; render_creature.py, make_item_textures.py, make_placeholder_sounds.py (modify)
docs/                           art/ghoul/, art/sleepwalker/, playtest-step-6.md, step-6-decisions.md
```

---

### Task 1: Settings and rules

**Files:**
- Create: `core/settings/GhoulSettings.java`, `GraveSpadeSettings.java`, `SleepwalkSettings.java`, `SleepwalkerSettings.java`, `core/GhoulRules.java`, `GhoulPack.java`, `SleepwalkRules.java`, `SleepwalkerRules.java`, `Bearing.java`
- Modify: `core/HorrorConfig.java`, `core/SettingsFile.java`, `TestConfigs.java`
- Test: `GhoulRulesTest.java`, `GhoulPackTest.java`, `SleepwalkRulesTest.java`, `SleepwalkerRulesTest.java`, `BearingTest.java` (new), `HorrorConfigTest`, `SettingsFileTest`

**Interfaces:**
- `HorrorConfig` gains the groups `ghoul`, `graveSpade`, `sleepwalk` and `sleepwalker`, in this order, at its end.
- Settings, prefix `ghoul` (default, limits):
  - `ghoulFromStage` 2 (1..8; 8 means never), `ghoulLargeFromStage` 4 (1..8; 8 means never)
  - `ghoulMinSeconds` 360 (10..7200), `ghoulMaxSeconds` 1080 (min..7200): time between packs for one player, counted only while one could come; `ghoulRetrySeconds` 15 (1..600)
  - `ghoulPackMin` 3 (1..12), `ghoulPackMax` 4 (min..12); `ghoulLargeMin` 5 (1..16), `ghoulLargeMax` 7 (min..16); `ghoulMaxNearPlayer` 10 (1..32), `ghoulCapRadius` 64 (16..256)
  - `ghoulLowestY` 0 (-64..320)
  - `ghoulScentNights` 3 (0..64; 0 means never), `ghoulScentRadius` 32 (4..96), `ghoulScentHaste` 2.0 (1..10)
  - `ghoulRiseMinDistance` 3 (2..32), `ghoulRiseMaxDistance` 20 (min+4..64, and no more than `ghoulCapRadius`), `ghoulTunnelLength` 12 (4..32)
  - `ghoulDigSeconds` 10 (1..120), `ghoulMoundSeconds` 3 (0.5..20)
  - `ghoulHealth` 24.0 (1..1024), `ghoulDamage` 4.0 (0..100), `ghoulSpeed` 0.3 (0.05..1), `ghoulFollowRange` 32 (8..96)
  - `ghoulSinkBelow` 0.6 (0..1, a share of its health; 0 means never), `ghoulSinkSeconds` 0.75 (0.25..10), `ghoulBelowSeconds` 8 (1..120), `ghoulMend` 6.0 (0..1024), `ghoulReturns` 2 (0..16)
  - `ghoulFeastSeconds` 4 (0..30), `ghoulFeastRadius` 8 (1..32)
  - `ghoulProwlSeconds` 90 (0..600), `ghoulLurkSeconds` 60 (0..600), `ghoulGnawDistance` 12 (0..48), `ghoulGnawDrain` 1.5 (0..60 points a minute)
  - `ghoulClawMin` 0 (0..8), `ghoulClawMax` 2 (min..8), `ghoulHorrorDistance` 16 (0..64), `ghoulPatienceSeconds` 30 (1..600)
  - `ghoulLongDarkHaste` 1.5 (1..10), `ghoulLongDarkExtra` 2 (0..16)
- Prefix `graveSpade`: `graveSpadeDurability` 250 (1..10000), `graveSpadeDamage` 4.5 (1..100), `graveSpadeBonus` 8.0 (0..100), `graveSpadePinSeconds` 10 (0..120), `graveSpadeSealRadius` 6 (1..32), `graveSpadeSealNights` 7 (1..1000), `graveSpadeSealWear` 10 (0..10000, no more than the durability).
- Prefix `sleepwalk` (players): `sleepwalkFromStage` 2 (1..8; 8 means never), `sleepwalkSanityBelow` 40 (0..1000000; 0 means that low sanity never causes it; `HorrorConfig.sanitized()` resets it if it is above `sanityMax`), `sleepwalkGhoulDistance` 48 (0..128; 0 means that ghouls never do), `sleepwalkChance` 0.5 (0..1; 0 means never, and then no warning either), `sleepwalkWarningNights` 3 (1..16), `sleepwalkRestNights` 5 (0..64), `sleepwalkMinDistance` 12 (4..60), `sleepwalkMaxDistance` 32 (min+4..64), `sleepwalkMonsterDistance` 12 (0..32), `sleepwalkWatchDistance` 16 (0..64), `sleepwalkGraceSeconds` 15 (0..120), `sleepwalkDazeSeconds` 4 (0..20), `sleepwalkCordUses` 3 (1..64).
- Prefix `sleepwalker` (villagers): `sleepwalkerFromStage` 2 (1..8; 8 means never), `sleepwalkerNightsBetween` 3 (1..64), `sleepwalkerShare` 0.6 (0..1), `sleepwalkerMax` 12 (1..64), `sleepwalkerVillageRadius` 64 (16..128), `sleepwalkerStartSeconds` 60 (0..500, after dusk), `sleepwalkerHomeShare` 0.6 (0.1..0.9, of the night), `sleepwalkerDistance` 32 (8..64), `sleepwalkerPace` 0.35 (0.1..1, of a villager's own), `sleepwalkerFollowDistance` 8 (2..32), `sleepwalkerFollowSeconds` 15 (1..600), `sleepwalkerDamage` 3.0 (0..100), `sleepwalkerTurnedPace` 0.9 (0.1..2), `sleepwalkerTurnedSeconds` 30 (1..600), `sleepwalkerTurnedReach` 24 (4..64), `sleepwalkerBlowSeconds` 1.0 (0.25..10), `sleepwalkerTurnRadius` 6 (0..32), `sleepwalkerBellRadius` 48 (0..128).
- `GhoulRules.mayCome(int groupStage, boolean night, boolean overworld, boolean nearShore, double y, boolean creativeOrSpectator, boolean asleep, boolean carried, boolean screecherVisitNear, boolean inGrace, boolean peaceful, boolean longDark, HorrorConfig c)`: as `DeepOneRules.mayRaid`, but inland; asleep rules it out except in the Long Dark. `packSize(groupStage, longDark, random01, c)`, never above `ghoulMaxNearPlayer`. `pace(boolean scent, boolean longDark, c)`: ticks that the countdown runs down in one tick, the larger of the two hastes and never their product. `goesToEarth(health, maxHealth, boolean onEarth, boolean pinned, c)`. `mended(health, maxHealth, c)`. `staysBelow(int returns, c)`: it has come back as often as it may.
- `enum GhoulPack.Phase { DIGGING, RISING, HUNTING, PROWLING, LURKING, LEAVING, GONE }`, `record State(Phase phase, int ticksInPhase)` and `next(State, boolean anyLeft, boolean anyReaches, boolean targetGone, boolean night, HorrorConfig c)`: DIGGING and RISING last their seconds; HUNTING → PROWLING when none reaches the prey for 5 seconds (named constant), and back at once when one does; PROWLING → LURKING → LEAVING after their seconds; any → LEAVING by day or when the target is gone; any → GONE when none is left.
- `SleepwalkRules.State(long warnedNight, long walkedNight)` with −1 for never; `isTroubled(stage, sanity, boolean ghoulsNear, c)`; `outcome(State, long night, boolean troubled, double random01, c)` gives `SLEEP`, `WARN` or `WALK`. A night later than the present one (the clock was set back) counts as never.
- `SleepwalkerRules.mayWalk(groupStage, night, peaceful, long lastWalk, long tonight, boolean longDark, c)`, `howMany(int asleep, c)` (the share, rounded up, no more than the maximum), `followed(int ticks, boolean close, c)` (counts up while close and down at half that pace otherwise).
- `Bearing(double radians)` with `of(double random01)`, `along(dx, dz)` (how far a step goes that way).

- [ ] **Step 1:** Unit tests: each default, both limits and each relationship of the settings (`Max` below `Min`, rise distances nearer than 4 apart or beyond the cap radius, wear above durability, walk distances, `sleepwalkSanityBelow` above `sanityMax`); `SettingsFileTest` gains the new keys at the end, and `oldKeysKeepTheirOrderAndValues` still passes with a file of step 5; `mayCome` true for the plain case and false for each flag alone, asleep allowed in the Long Dark, height one below the limit; `packSize` at both ends of the random for stages 2 and 4, in the Long Dark, and at the cap; `pace` for the four flag pairs; `goesToEarth` just above and below the share, off the earth, pinned, and with 0; one test for each rule of `GhoulPack.next`; `SleepwalkRulesTest`: `theFirstBadNightOnlyWarns`, `aWalkComesOnlyWithinTheWarnedNights`, `aGoodNightKeepsTheWarningButDoesNotWalk`, `noWalkInTheNightsOfRest`, `chanceOfZeroNeverEvenWarns`, `aClockSetBackStartsAfresh`; `SleepwalkerRulesTest` for nights between, share, maximum, and following (close for 15 seconds turns it, close for 10 and then away for 20 does not); `BearingTest` for the four quarters.
- [ ] **Step 2:** Run `./gradlew test`; the new tests fail to compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes.
- [ ] **Step 5:** Commit: "Add the settings and rules for ghouls and sleepwalkers".

### Task 2: The ground

**Files:**
- Create: `world/GhoulGround.java`, `world/SafeStanding.java`, `data/eldritchhorror/tags/block/ghoul_earth.json`
- Modify: `world/GauntDropPoint.java` (its `isHarmful`, `isHarmAbout` and `isOpen` move to `SafeStanding`; nothing else changes)
- Test: `GhoulGroundGameTest.java`, `GhoulScene.java` (new; a house, earth and a player within one tick, after `DeepOneScene`), `GauntDropPointGameTest` unchanged

**Interfaces:**
- Tag `ghoul_earth`: dirt, coarse dirt, rooted dirt, podzol, mycelium, grass blocks, mud, clay, sand, red sand, gravel, moss blocks, snow block, stone, granite, diorite, andesite, tuff, calcite, deepslate, dripstone block, and the ores in stone and deepslate. Not in it: cobblestone, anything smoothed, polished, cut or brick, sandstone, terracotta, concrete, farmland, dirt paths, mud bricks, packed mud, powder snow, and every other block. List by id or by the game's own tags only after reading what each tag holds (`#minecraft:dirt`, `#minecraft:base_stone_overworld`, `#minecraft:substrate_overworld`).
- `GhoulGround.isEarth(ServerLevel, BlockPos)`. `canRiseAt(ServerLevel, BlockPos floor, HorrorConfig)`: the floor is earth with a whole top face, two blocks of room above it that hold only air or what gives way as air does (short grass, a dusting of snow), no water, no harm about (`SafeStanding`), inside the world border, not in sealed ground (Task 9 adds that), and `leadsAway`. `leadsAway(ServerLevel, BlockPos floor, int distance)`: connected earth, face to face, reaches a block at least `ghoulTunnelLength` away over the land; a search that tries the outermost first and gives up after `MAX_EARTH` 4096 blocks. Unloaded land is not earth.
- `findRises(ServerLevel, ServerPlayer target, Optional<BlockPos> deathPlace, int most, HorrorConfig c, RandomSource)`: up to that many places, no two within 2 blocks, between the rise distances from the target and at most 6 blocks above or below them; near the death place first if it is within those distances, then those with a way on foot to the target, then the nearest. It tests no more than `MAX_TRIED` 48 of them.

- [ ] **Step 1:** Game tests: `bareEarthIsGround`, `eachCraftedFloorStopsThem` (planks, cobblestone, bricks, glass, wool, terracotta, a slab, a carpet on earth, farmland, a path: none), `plainStoneIsGroundAndPolishedIsNot`; `aHouseWithACraftedFloorIsSafe` (planks all over: places only outside), `oneHoleInTheFloorIsEnough` (one dirt block in the planks, joined to the earth below), `aFlowerBedUpstairsIsSafe`, `aCellarLinedWithCobblestoneIsSafe` (earth inside the lining: none inside), `aCaveBaseInBareStoneIsNotSafe`; `notUnderALowCeiling`, `notBesideLavaOrInWater`; `thoseThatLeadToThePlayerComeFirst`; `aDeathPlaceComesFirst`; `looksAtNoUnloadedLand` (at its edge: nothing is loaded, and the unloaded side does not count); `theSearchHasAnEnd` (a field of stone 64 blocks wide: under 10 ms on average over 20 searches, and the figure goes in the report).
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. Read blocks from chunks taken with `getChunkNow`, as `DeepWater` does, so that no search keeps land loaded.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` three more times.
- [ ] **Step 5:** Commit: "Find the ground that ghouls can come up through".

### Task 3: The ghoul

**Files:**
- Create: `entity/GhoulEntity.java` (with its drops, as the Deep One has them), `entity/GhoulVariant.java`, `mixin/TramplingMixin.java`
- Modify: `eldritchhorror.mixins.json`, `entity/ModEntities.java`, `item/ModItems.java` (`ghoul_claw`), `tools/make_item_textures.py`, `en_us.json`, `CREDITS.md`
- Test: `GhoulGameTest.java` (new)

**Interfaces:**
- `GhoulEntity`: a `Monster`, 0.7 wide and 1.75 high, with GeckoLib hooks left for Task 5 (no renderer yet; say so in the report, as a client that sees one before that crashes). Synced `Posture` `UP`, `RISING`, `SINKING`, `FEEDING`. Rising and sinking happen where it stands: the entity stays on top of the ground, half as tall to hit, does not move or strike, and only its picture goes up or down. So it is never inside a block.
- `beginRise(ServerPlayer target)`; `sink()` (ends in `discard` and tells `GhoulDirector.wentBelow(ghoul)`, where a pack is there to take it back; otherwise it is simply gone); `pin(int ticks)`; `feed(Vec3 place)`; `returns()`; `isPinned()`.
- It hunts players as the Deep One does: it keeps the prey it was sent for, turns on an attacker within its reach, and passes over those below `ghoulFromStage` unless they hurt it first. It strikes with the game's own melee goal. Its navigation opens no door and passes none that is shut.
- `isIgnoringBlockTriggers()` is true, so no plate or wire heeds it. That does not cover farmland and turtle eggs, which the game lets any large monster trample while `mobGriefing` is on: `TramplingMixin` stops `FarmlandBlock.turnToBaseBlock` and `TurtleEggBlock.canDestroyEgg` for a ghoul, and from Task 7 on for a villager that is marked as walking.
- On being hurt: if `GhoulRules.goesToEarth` holds for the block it stands on (`GhoulGround.canRiseAt`), it sinks; blows during the sinking count in full and can kill it.
- On the death of a ghoul, others within `ghoulFeastRadius` go to the place and feed for `ghoulFeastSeconds`, unless one of them is struck, which ends it for that one.
- By day it walks to the nearest ground that it can sink into, within 16 blocks, and is gone. If there is none, or no way there, it is gone after `ghoulPatienceSeconds`. It does not burn. On Peaceful it goes at once.
- Drops `ghoul_claw` between the limits when it dies. One that flees drops nothing. It marks watching players as seeing a horror, by the signature that step 4 gave `SanityTicker.markSeeingHorror`.
- Saved like any monster, with its variant, returns and remaining pin. One that is loaded without a pack hunts alone, and is gone for good when it sinks.

- [ ] **Step 1:** Game tests: `risesAndThenHunts` (no blow and no step before it is up); `isNeverInsideABlock` (its box checked every tick through rise, hunt, sink and return); `doesNotOpenOrPassAShutDoor` (a minute; wood, gate and trapdoor as they were) and `walksInAtAnOpenDoor`; `pressesNoPlateAndTramplesNothing` (plate, tripwire, farmland under a fall, turtle egg); `goesToEarthWhenHurt` and `cannotOnPlanks`; `aBlowWhileItSinksCounts`; `fleesAfterItsReturns` (no claw left); `feedsOnItsDead` and `aBlowEndsTheFeast`; `passesOverVillagersAndNewcomers`; `dropsClawsWithinTheLimits`; `goesToEarthAtDawn`; `shutInABoxOfPlanksItIsGoneAfterItsPatience`; `isSavedAndLoaded` (variant, returns; in the middle of sinking it loads standing up); `isGoneOnPeaceful`; `watchersSeeAHorror`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. `aBlowWhileItSinksCounts` uses health set by the test, not the default.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. The report gives seconds and blows to kill one, standing on earth and on planks, with bare hands, an iron, a diamond and a netherite sword. They should show that a single iron sword kills one on planks in four blows, and on open earth loses it below first.
- [ ] **Step 5:** Commit: "Add the ghoul".

### Task 4: Packs

**Files:**
- Create: `world/GhoulDirector.java`, `GhoulVisit.java`, `GhoulWalls.java`, `DeathPlaces.java`
- Modify: `EldritchHorror.java`, `world/SanityTicker.java`, `core/SanityInputs.java`, `core/SanityModel.java`, `command/EldritchCommand.java`, `sound/ModSounds.java`, `sounds.json`, `tools/make_placeholder_sounds.py`, `en_us.json`, `GameTestSetup`, step 4's ink flask (its list of this mod's creatures)
- Test: `GhoulDirectorGameTest.java`, `GhoulProwlGameTest.java` (new), `SanityModelTest`, `CommandGameTest`, `CrossFeatureGameTest`

**Interfaces:**
- `GhoulDirector`: `register()`, `tick(ServerPlayer)`, `ticksUntilNext` / `setTicksUntilNext` (saved, copied on death), `static int send(ServerPlayer target)` (a pack now; how many will come, 0 if there is nowhere), `isPackNear(ServerLevel, Vec3, double distance)` (above or below), `sendAway(ServerPlayer)` (for the ward scroll), `wentBelow(GhoulEntity)`, `visits(ServerLevel)`.
- The countdown runs while `GhoulRules.mayCome` holds, by `GhoulRules.pace`. `nearShore` is `Shoreline.isNear`, asked once a second through the same kind of memory as `DeepOneDirector` has. Scent is an occupied village bed (`PoiTypeTags.VILLAGE`) or a death place within `ghoulScentRadius`.
- `DeathPlaces`: for each player, where in the Overworld they last died and in which night, saved with them. A place counts for everyone near while its player is online.
- `GhoulVisit`: the target, the `GhoulPack.State`, those above by entity id, and those below by health, returns and the tick at which they are ready. It is not saved: if the server stops, those below are forgotten and those above are saved by themselves. Places are searched for when the digging begins and again when it ends. One that is ready comes up at a new place, with `ghoulMoundSeconds` of warning.
- DIGGING: `ghoul_dig` every second or so at a point that moves from `ghoulTunnelLength` beyond the first place towards it, at the height of the floor. RISING: `ghoul_mound` and dust of the floor's own block (the game's block particle) at each place. Both are for everyone near.
- PROWLING: `GhoulWalls.nearestWall(ghoul, target)` gives a place on foot beside a solid block that stands between them; each goes from one to the next, and plays `ghoul_gnaw` there every 3 to 8 seconds, or `ghoul_scratch` at a shut door. Each player within `ghoulGnawDistance` of such a sound loses sanity at `ghoulGnawDrain` for the five seconds after it, once and not once for each ghoul (`SanityInputs` gains the flag). LURKING: one stands still beside the door or gap nearest to the target, without a sound, and the rest sink. LEAVING: all go to ground that they can sink into, as by day.
- The Long Dark: `GhoulDirector` asks the one question that step 5 has for whether it lies on a level, and its calm days, if step 5 slows creature countdowns in them through a shared hook, slow this one too. Read step 5's code for the names before writing.
- Commands (operators only): `/eldritch ghoul pack <player>` replies `<n> ghouls come for <name>`, `No open ground near <name>` or `Ghouls cannot come for <name> now`; `/eldritch ghoul dismiss <player>`; `/eldritch status` gains a line with the seconds to the next pack, its present pace and the phase of a pack that is there.

- [ ] **Step 1:** Unit test: the drain of the gnawing adds to the others. Game tests, director: `aPackComesForAPlayerInland` (right size, no nearer than the setting, warned for 13 seconds); `noneByDayNearAShoreOrBelowTheLimit`, `noneForASleeperExceptInTheLongDark`, `noneWhileCarriedOrWhenTheScreecherIsNear`; `theLowestStageCounts`; `theCountdownRunsTwiceAsFastByAVillageAndADeathPlace` (and not four times by both); `theyComeUpRoundADeathPlace` (dropped items there are untouched); `largerFromStageFour`; `theCapHolds`; `noGroundNoPack` (an island of planks: 0, and it is tried again after `ghoulRetrySeconds`); `thoseBelowComeBackMendedAndElsewhere`; `aStoppedServerForgetsThoseBelow`; `theWaitSurvivesDeathAndRelog`; `anOldPlayerLoadsWithAFreshWait`; `aPackIsBolderInTheLongDark`; `theInkFlaskMakesThemLoseTheirPrey`; the commands, their refusal to others, and the status line. Prowl: `theyGnawWhereTheyCannotEnter` and `theyComeAtOnceWhenTheDoorOpens`; `gnawingWearsOnTheMindOnce`; `oneLurksByTheDoorAndThenGoes`; `itAllEnds` (shut in all night with no dawn: none is left after prowl, lurk and patience, and sleep is possible again); `aDirtFlooredHovelIsEntered`; **`aWholeNightChangesNoBlock`** (a walled house with garden, farmland, doors, plates and a chest; a large pack for a whole night of ticks: every block state and the chest are as they were).
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. Sounds are made by the script, one channel each, with subtitles and a line in `CREDITS.md`: `ghoul_dig`, `ghoul_mound`, `ghoul_gnaw`, `ghoul_scratch`.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` ten more times. The report gives the server's time per tick with four packs at once, and how long a whole visit to a shut house lasts.
- [ ] **Step 5:** Commit: "Send ghouls up in packs".

### Task 5: The ghoul's look and voice

**Files:**
- Create: `tools/make_ghoul_assets.py`, generated model, animation and texture files, client `GhoulModel.java`, `GhoulRenderer.java`, `docs/art/ghoul/` with `README.md`
- Modify: `tools/render_creature.py`, `tools/make_placeholder_sounds.py`, `sound/ModSounds.java`, `sounds.json`, `entity/GhoulEntity.java` (animation state, sounds), client entry point, `CREDITS.md`, `en_us.json`
- Test: `GhoulAssetsTest.java` (new, with `CreatureFiles`), `GhoulGameTest`

**Interfaces:**
- Look (a proposal): a naked, hairless thing that was perhaps once a person, as tall as a player if it stood straight, which it never does. A short dog's muzzle with its teeth showing, small eyes far back that catch the light, ears laid flat, ribs, a belly drawn in, arms to below the knee with long digging claws, and legs that bend like a dog's. Earth on its hands and forearms in every colour. It must not read as a zombie, a wolf or the screecher: it is low, broad in the shoulder, and always near the ground.
- Animations `idle`, `walk` (upright and stooped), `run` (on all fours, when hunting), `attack`, `gnaw`, `feed`, `rise`, `sink`. `rise` and `sink` move the whole body by its height, so that the ground hides it; their lengths follow `ghoulMoundSeconds` and `ghoulSinkSeconds` by the playing speed.
- Three colours, one for each ghoul for good, saved with it: `bone_pale`, `clay_grey`, `mould_green`.
- Sounds, all from the script until Levi picks: `ghoul_meep` (seldom, a thin yelping chatter, never while lurking), `ghoul_hurt`, `ghoul_death`. Ask for recordings in the report: real dogs, foxes and hyenas, and real digging and gnawing, as made-up sounds have been turned down before.

- [ ] **Step 1:** Assets test: the files that the game loads exist and parse; exactly the eight animations; each names only bones that the model has; the body stays in the hitbox by the same measure as the Deep One's, except in `rise`, `sink` and `run`; in `rise` at its start and `sink` at its end no cube is above the ground; over one `run` cycle a foot on the ground slides at most 0.1 blocks a tick; three textures that paint every face. Game test: `itsPostureAndColourReachTheClient`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Write the generator, the renderer and the sounds. Render `views-<colour>.png` (front, side and back beside a player, for each of the three), `colours.png`, `head.png`, `pose-run.png`, `pose-gnaw.png`, `pose-rise.png` (four moments of it) and `night-garden.png` (a pack round a lit house), each at least 1600 px wide. Look at each, and next to a drowned, a zombie and the screecher at the same scale.
- [ ] **Step 4:** `./gradlew build` passes. Run the real client: `/eldritch ghoul pack @p` by a house at night; take `in-game-rising.png`, `in-game-pack.png`, `in-game-gnawing.png` (from inside, through a window) and `in-game-hovel.png`. Look for the body showing through thin floors and on slopes while it rises. `README.md` calls all of it a proposal and asks which colours to keep.
- [ ] **Step 5:** Commit: "Give the ghoul its look and voice".

### Task 6: Waking elsewhere

**Files:**
- Create: `world/WalkSearch.java`, `world/SleepwalkDirector.java`, `item/BedCordItem.java`, tag `sleepwalk_passable`, recipe `bed_cord.json` with its advancement
- Modify: `world/WorldHorror.java` (the bearing), `world/NightTracker.java`, the directors' choice of prey (grace), `item/ModItems.java`, `command/EldritchCommand.java`, `sound/ModSounds.java`, `sounds.json`, `tools/make_item_textures.py`, `tools/make_placeholder_sounds.py`, `en_us.json`, `CREDITS.md`, `GameTestSetup`
- Test: `SleepwalkGameTest.java`, `WalkSearchGameTest.java` (new), `WorldHorrorGameTest`, `CommandGameTest`

**Interfaces:**
- `WorldHorror.bearing()`: an optional saved field, drawn at random the first time it is asked for, and then the same for good.
- `WalkSearch.from(ServerLevel, BlockPos start, int maxDistance, Predicate<BlockState> passable, HorrorConfig c)`: every place to stand that is reached by steps of at most one up and three down, with the whole body free, on a solid top, out of water, with no harm about (`SafeStanding`), inside the world border and in loaded land; at most `MAX_PLACES` 6000. `sleepwalk_passable` holds the wooden doors and the fence gates, which count as open for a player. Nothing is opened.
- `SleepwalkDirector.onAsleep(ServerPlayer)`, called at 90 of the 100 ticks that the game takes to fall fast asleep (a named constant, tested against `Player.SLEEP_DURATION`), if it is still night. It asks `SleepwalkRules`. "Ghouls near" means a pack within `sleepwalkGhoulDistance` of the bed at any time of this night, and is remembered for the night.
- A walk: choose among the places from beside the bed that are between the two distances from it in a straight line, with no monster within `sleepwalkMonsterDistance`; the five farthest along the bearing, and one of these at random. End the sleep without counting it as slept, move the player with `player.connection.teleport` and the facing of the bearing, give Darkness for `sleepwalkDazeSeconds`, the sound `sleepwalk_wake`, and the line **"Your feet are cold. This is not where you lay down."** above the hotbar, to them alone. Fall distance is set to zero. No experience, item, health, hunger or respawn point is touched.
- No walk, and the night counts as not decided, if: no place is found; an awake player who is no spectator is within `sleepwalkWatchDistance` and has the bed in view, or within twice that and has the new place in view; the player is in creative; the screecher's visit is near. With a cord carried, the walk is used up, the cord takes one wear, and the player wakes in the bed to **"The cord pulls tight."**
- A warning is given when they wake by day from a sleep that was troubled, and only then is it saved: **"There is earth under your nails."** The state is saved with the player and copied on death.
- Grace: `SleepwalkDirector.isInGrace(player)` for `sleepwalkGraceSeconds`. Ghouls, Deep Ones, night-gaunts and the screecher do not choose them, and no countdown of theirs ends in it. It gives no peace from the kraken, as no magic does.
- `bed_cord`: one claw, two strings and an iron nugget; `sleepwalkCordUses` uses; not mended. Unlocked by the claw.
- `/eldritch sleepwalk player <player>`: does a walk now, awake or asleep, whatever the rules say of the night: `<name> walks in their sleep`, or `Nowhere for <name> to walk to`. `/eldritch status` gains the last warning and the last walk, in nights ago, and whether tonight would be a troubled night.
- Step 12 will add dreams: one sleep brings a dream or a walk, and never both. Note it in `docs/step-6-decisions.md`.

- [ ] **Step 1:** Game tests, search: `goesThroughAWoodenDoorAndNotAnIronOne`; `stairsLaddersAndDrops` (up one, down three, no ladder); `notIntoWaterFireOrCactus`; `aSealedRoomHasNowhere`; `loadsNoLand`; its time at the largest distance, in the report. Walks: `theFirstTroubledNightWarnsAndTheNextMayWalk`; `aCalmSleeperIsNeverTouched`; `ghoulsNearTroubleSleepToo`; **`neverWakesAnywhereHarmful`** (200 draws over a scene with lava, a ravine, water, a wall, a one-high gap, unloaded land and the world border: each time the box is free, stands on a solid top, and is within the distances); `wakesAlongTheBearing`; **`everythingCarriedIsStillCarried`** (inventory, armour, off hand, cursor, experience, health, food and effects; bed still the respawn point); `noDoorHasMoved`; `itIsStillNightAndOneCanSleepAgain`; `itDoesNotCountAsSlept`; `noWalkWhenTheNightIsSkippedFirst` (a friend's sleep ends the night at half the players: both wake by day); `onlyTheWalkerIsMovedOrTold` (two beds; packets of the other); `anAwakeFriendKeepsWatch`; `theCordHoldsThreeTimes`; `nothingHuntsThemInTheGrace`; `noneOnPeaceful`; `chanceOfZeroIsOff`; `loggingOutWhileAsleepIsHarmless`; `aWorldFromStepFiveLoads` (no bearing, no state); the command and its refusal to others.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. Check in the real client that the dark of the bed screen goes over into the Darkness without a frame of the new place, and say how it looked.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times.
- [ ] **Step 5:** Commit: "Let a troubled sleeper wake elsewhere".

### Task 7: Villagers who walk

**Files:**
- Create: `world/SleepwalkerDirector.java`, `world/SleepwalkerWalk.java`, `mixin/VillagerMixin.java`, `mixin/BellBlockMixin.java`, damage type `sleepwalker.json`
- Modify: `eldritchhorror.mixins.json`, `EldritchHorror.java`, `command/EldritchCommand.java`, `en_us.json`, `GameTestSetup`
- Test: `SleepwalkerGameTest.java` (new), `CommandGameTest`

**Interfaces:**
- The mark on a villager is a saved attachment, `Walk(Phase phase, BlockPos bed, long night, int followedTicks, Optional<UUID> quarry, int turnedTicks)` with phases `GOING`, `STANDING`, `HOME`, `TURNED`; only the phase is synced. Its last night of walking is a second one. The villager itself is never replaced, converted or discarded.
- `SleepwalkerDirector`: once a night, `sleepwalkerStartSeconds` after dusk, for the villagers asleep in beds within `sleepwalkerVillageRadius` of a player: if `mayWalk` holds and none of them has walked in the last `sleepwalkerNightsBetween` nights, `howMany` of them get up, one every second or two, those farthest along the bearing first, so that they make a line. Children stay in bed. `start(ServerPlayer)` returns how many.
- `VillagerMixin`: while it is marked, the villager's own brain runs with its core behaviour only (walking to a target, doors, swimming), without panic, trade, gossip, work, breeding or bed; `canBeSeenAsEnemy` is false unless it has turned; `mobInteract` turns it in place of opening its trades. Without a mark nothing at all is changed.
- `SleepwalkerWalk`: GOING along the bearing in steps of 8 blocks over ground that it can walk, round what is in the way, at `sleepwalkerPace`, until `sleepwalkerDistance` from its bed or no farther step; STANDING there and facing the bearing; HOME from `sleepwalkerHomeShare` of the night on. One that finds no way from its bed stands beside it and faces the bearing. One in a boat or cart, or on a lead, is left asleep.
- Turning: on a blow, on use, or when `followed` is over `sleepwalkerFollowSeconds` for a player within `sleepwalkerFollowDistance` who is no newcomer (`sleepwalkerFromStage`; below it nothing happens, except for a blow). At half that time it stops for a moment and turns its head to them: that is the warning. TURNED: it follows its quarry at `sleepwalkerTurnedPace`, strikes every `sleepwalkerBlowSeconds` for `sleepwalkerDamage` with its own damage type, and wears on the mind as a horror does. Others within `sleepwalkerTurnRadius` of one that is **struck** turn too. It ends after `sleepwalkerTurnedSeconds`, when the quarry is dead, gone or farther than `sleepwalkerTurnedReach`, and then it goes HOME.
- Waking: a bell rung in any way within `sleepwalkerBellRadius`, or the day. The mark goes, and the brain goes on as the game would have it. Waking by a bell harms nothing and costs no reputation. A mark of a past night found on loading is taken off at once.
- Commands: `/eldritch sleepwalk village <player>` replies `<n> villagers leave their beds near <name>` or `Nobody is asleep near <name>`; `/eldritch sleepwalk wake <player>` wakes those near.

- [ ] **Step 1:** Game tests: `theyGetUpAndWalkOneWay` (all within 20 degrees of the bearing on open ground, and in a second village the same way); `theyOpenTheirOwnDoorsAndShutThem`; `theyComeHomeBeforeDawn`; `theyTrampleNoFarmland`; **`itIsTheSameVillagerInTheMorning`** (uuid, trades, level, experience, bed, work place, inventory and name as before: after a whole walk; after the night is skipped; after unloading and loading in each phase; after saving in TURNED); `monstersPassThemBy` (a zombie at 4 blocks for a minute) and `aTurnedOneIsFairGame`; `oneWithoutAWayOutStandsAndFaces`; `childrenAndThoseInCartsStay`; `followingTooCloseTurnsIt` with its warning at half, and `followingFromAfarDoesNot`; `aTouchTurnsIt`, `aBlowTurnsThoseBesideIt`; `itLetsGoOfWhoeverRunsFar`; `aBellWakesThemAll` (rung by hand, by an arrow and by redstone; also the turned); `dayWakesThem`; `nobodyBelowStageTwoIsFollowedByOne`; `notTwoNightsInARow`, `everyNightInTheLongDark`; `aVillageWithoutPlayersSleeps`; `anUnmarkedVillagerIsUntouched` (a day and a night of schedule, trades and doors with and without the mod's settings at never); the commands.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. Read how the brain chooses its activity before writing the mixin, and keep to one or two small injections. If the core behaviour does not open doors by itself, say so and use the game's own door behaviour, not one of this mod.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` ten more times.
- [ ] **Step 5:** Commit: "Let villagers walk in their sleep".

### Task 8: How a sleepwalker looks

**Files:**
- Create: client `mixin/VillagerRendererMixin.java`, `SleepwalkerLids.java`, texture `sleepwalker_lids.png` from `tools/make_ghoul_assets.py`, `docs/art/sleepwalker/` with `README.md`
- Modify: `eldritchhorror.client.mixins.json`, `sound/ModSounds.java`, `sounds.json`, `tools/make_placeholder_sounds.py`, `tools/render_creature.py`, `en_us.json`, `CREDITS.md`
- Test: `SleepwalkerPoseTest.java` (client, new), `SleepwalkerGameTest`

**Interfaces:**
- As in `mockups/sleepwalkers.jpg`: the head hangs over to one side, each to its own, and it does not look about. Closed lids are a thin layer over the eyes that the script paints; the villager's own texture is not copied or changed. A turned one holds its head straight and its eyes are open and black. The pose is added at the end of the render state, as `AvatarRendererMixin` does, for villagers with the synced phase only.
- Sounds: `sleepwalker_breath` (slow, and only within 6 blocks), `sleepwalker_turn`. Their steps are the game's own. They say nothing else: the villager's own voice is silent while it is marked.

- [ ] **Step 1:** `SleepwalkerPoseTest`: for each phase, the head's tilt is within its limits, the same for the same villager every time, and differs between villagers; an unmarked one is unchanged to the last digit. The lids' texture has the size of their cubes and no half-clear pixel. Game tests: `thePhaseReachesTheClient`, `theyAreSilentWhileTheyWalk`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. Render `views.png` (front, side and back: walking and turned), and look at it beside an ordinary villager.
- [ ] **Step 4:** `./gradlew build` passes. Real client, in a real village of each of three biomes: `/eldritch sleepwalk village @p`; take `in-game-line.png`, `in-game-standing.png`, `in-game-turned.png`, and one in which a villager with a hat of its trade walks; see that the lids lie right under every hat, and that all is as before after a bell. `README.md` calls the look a proposal.
- [ ] **Step 5:** Commit: "Show that a villager walks in its sleep".

### Task 9: The gravedigger's spade and what claws are for

**Files:**
- Create: `item/GraveSpadeItem.java`, `item/MendGraveSpadeRecipe.java`, `world/SealedGround.java`, recipes `grave_spade.json`, `mend_grave_spade.json` and `ward_scroll_ghoul.json` with their advancements, models and textures
- Modify: `item/ModItems.java`, `item/WardScrollItem.java`, `entity/GhoulEntity.java`, `world/GhoulGround.java`, the game's item tag for shovels, `tools/make_item_textures.py`, `en_us.json`, `CREDITS.md`, `docs/art/items/`
- Test: `GraveSpadeGameTest.java` (new), `MoreItemsGameTest`, `ItemAssetsTest`

**Interfaces:**
- `grave_spade`: shaped, ` C `, `CSC` (C ghoul claw, S iron shovel). Digs as an iron shovel, wears as a tool does, `graveSpadeDurability`. Takes a shovel's enchantments except Mending; no anvil or grindstone mends it. `MendGraveSpadeRecipe`: a worn spade and two claws give the same spade unworn, with its enchantments.
- Against a `GhoulEntity` a full blow does `graveSpadeBonus` more, and a hurried one its share (`SeaBane.withBonus`), and each blow pins it for `graveSpadePinSeconds`. To all others it is an iron shovel. Judged by the weapon of a direct blow, as the sea blade is.
- Used on a block of `ghoul_earth` from above while sneaking (so that making a path stays as it is), it seals: `SealedGround.seal(ServerLevel, BlockPos, c)`, a saved list of places with the night in which each ends. `isSealed(level, pos)` within `graveSpadeSealRadius` over the land and in height. Sealing a place again renews it and does not add one. Whatever is over is dropped from the list at dusk. Cost: `graveSpadeSealWear`. Ghouls neither rise nor sink there. They may walk in from elsewhere.
- While a player holds the spade, they alone see a thin ring of dust at the edge of each sealed place within 24 blocks (the game's own particle, sent by the server once a second).
- The ward scroll's row: a torn page and a ghoul claw; read, it calls off the pack that is after the reader, still digging or already up (`GhoulDirector.sendAway`), without drops. The wait for the next one is drawn afresh. Kept if there is no pack.
- Tooltips say in plain words what each is for; the claw's names all four uses, without numbers.

- [ ] **Step 1:** Game tests: `twoBlowsKillAGhoul`; `hurriedBlowsGainOnlyTheirShare`; `aStruckOneCannotGoToEarth` (and can after the time); `toOthersItIsAnIronShovel` (zombie, player, screecher, Deep One); `itWearsOutAndOnlyClawsMendIt`; `nothingComesUpInSealedGround` (and something does one block outside); `sealingChangesNoBlock`; `itEndsAfterItsNights` (also with the land unloaded, and with the clock set back it lasts no longer than its nights from then); `renewingDoesNotPileUp`; `isSavedWithTheWorld` and `aWorldFromStepFiveHasNone`; `onlyTheHolderSeesTheRing`; `aPathCanStillBeMade`; `aScrollCallsAPackOff` in both phases and `isKeptWhenThereIsNone`; recipes and unlocks.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. Icons of claw, cord, spade and scroll go to `docs/art/items/` as proposals.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. The report gives these measured figures: seconds to kill a pack of four and one of seven, on open earth and on planks, with an iron sword, a netherite sword and the spade, and the health left alone in iron and in the best armour. They must show that one player in iron with an iron sword gets through a pack of four on planks, and that a pack of seven on open earth is still a danger to one with the spade. If not, change the pack's numbers or `graveSpadeBonus`, and report the old and new figures.
- [ ] **Step 5:** Commit: "Add the gravedigger's spade and more uses for claws".

### Task 10: The journal's pages

**Files:**
- Modify: `core/JournalEntry.java`, `world/Journals.java`, `entity/GhoulEntity.java`, `world/SleepwalkerWalk.java`, `world/SleepwalkDirector.java`, client `JournalScreen.java` (only if its order is not read from `JournalEntry.all()`), `en_us.json`
- Test: `JournalEntryTest`, `JournalPagesTest`, `JournalGameTest`

**Interfaces:**
- New ids `ghoul.met`, `ghoul.known`, `sleepwalker.met`, `sleepwalker.known`, after the other creatures. `ghoul.met` when one is really seen, or has been heard gnawing for ten seconds; `ghoul.known` on opening the journal with a claw in hand, like the others.
- Sleepwalkers leave nothing, so their second half comes otherwise: when a bell wakes one within the player's sight, or when the player has woken elsewhere themselves. Reason: both teach the same thing.
- **Draft texts, for Levi's review:**

| Entry | Text |
| --- | --- |
| `ghoul.met` | First the digging, under the garden, then nothing, then the dog-faced ones at the wall. They took no board and no brick. They only let us hear that they wanted to. |
| `ghoul.known` | They swim in plain earth and raw stone. What a hand has made is shut to them, a plank as much as a wall. Hurt, they go under, and come up whole. Bind a spade with their own claws and the ground will not have them. Turn the earth with it round a house, and it stays shut for a week. |
| `sleepwalker.met` | The whole street was out, all facing one way. We did not call to them. Anna touched her brother's sleeve. |
| `sleepwalker.known` | The bell brings them back. They remember nothing, and their feet are cut. I have begun to tie a cord to my wrist at night. |

- [ ] **Step 1:** Tests: ids are unique and each has its text; the old ids keep their place in `all()` before the new; `JournalPagesTest` at every GUI scale for the longest of the four; `seeingAndHearingGhoulsNotesTheFirstHalf`; `aClawInHandTeachesTheSecond`; `aBellTeachesAboutSleepwalkers` and `soDoesWakingElsewhere`; `aFriendOutOfSightLearnsNothing`; `aJournalFromStepFiveKeepsItsPages`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes. Real client: `docs/art/journal/in-game-ghoul.png`; no line is cut off.
- [ ] **Step 5:** Commit: "Write the journal's pages on ghouls and sleepwalkers".

### Task 11: Playtest notes and the full check

**Files:**
- Create: `docs/playtest-step-6.md`, `docs/step-6-decisions.md`
- Modify: `README.md`, `docs/superpowers/specs/2027-01-01-eldritch-horror-mod-design.md` (5.1, 5.4, 5.12, 5.15 and section 6: what is built), `docs/dev/api-notes-26.4.1.md`, earlier decisions files where something is now answered
- Test: `CrossFeatureGameTest`

- [ ] **Step 1:** Game tests across features: `ghoulsAndDeepOnesDoNotShareAPlace` (at the edge of a shore one or the other, never both); `aNightGauntsPreyIsLeftAlone`; `aTurnedVillagerAndAPackAtOnce`; `aFreshPlayerBesideAVeteranSeesNone`; `aSettingsFileOfStepFiveGainsTheNewKeysAndKeepsTheRest`.
- [ ] **Step 2:** Write `docs/playtest-step-6.md` in the shape of `docs/playtest-step-3.md`: what is new; a walkthrough with the real commands and replies (a pack at a floored house, at a dirt-floored hovel and in a cave base; the fight on earth and on planks; the spade and its ring; a death place; the warning and a walk, with and without the cord; a village's line, followed, touched and woken by a bell; the Long Dark; two players, one keeping watch); every step-6 setting with default and limits read from `core/settings/`; a block of settings for a quick look; the measured figures of Tasks 3, 4 and 9; and what was not verified. Say in one plain list **what keeps ghouls out**: any crafted floor, sealed ground, a shut door; and that bare stone, also smelted stone, does not.
- [ ] **Step 3:** Write `docs/step-6-decisions.md` in the shape of `docs/step-3-decisions.md`. Under "Answered by Levi": the player sleepwalks too ("Yes, have the player sleepwalk too", 2027-01-02). Questions waiting for Levi: is the line about earth under the nails warning enough; the ghoul's look and which colours stay; recordings for its voice, the digging and the gnawing; that plain stone counts as natural; that they never open a door; the spade's strength and its week of shut ground; the four journal texts. Then every decision from this plan and from the work with what it costs if wrong, known small things, and what was not verified.
- [ ] **Step 4:** `./gradlew clean build`, then `./gradlew runGameTest` twenty times in a loop that stops on the first failure. A failure is diagnosed, not rerun past. Start the built jar once on a dedicated server with a settings file and a world from step 5: the old keys are unchanged and in order, and the world loads.
- [ ] **Step 5:** Commit: "Write the step 6 playtest notes".
