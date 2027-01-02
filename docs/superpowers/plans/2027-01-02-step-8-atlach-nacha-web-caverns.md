# Step 8: Atlach-Nacha and the Web Caverns Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a cavern of webs under the ground that feels whoever walks on it: silk that carries tremors and burns, cocoons with something in them, lesser spinners that come to where it shook, and Atlach-Nacha asleep in her pit, who wakes, is strongest where her silk is whole, can be killed, and is back after many nights. And give the silk uses of its own.

**Architecture:** As in steps 1 to 7: decisions live in pure Java under `core`, and thin adapters in `world`, `worldgen`, `entity`, `block`, `item`, `mixin`, `command` and `client` apply them to the game. Three pure parts carry this step. **The shape of a cavern** is a function of its seed, its size and a position, so the world generator, the re-spinning, the tests and a drawn map all ask the same thing, and nothing ever has to remember where silk was. **The mind of a cavern** is a map of tremors that fade, and one number, its unrest. **Her fight** is a set of phases with the share of whole silk as an input. She does not see: she and the spinners go by the mind alone.

**Tech Stack:** Minecraft 26.4.1 (Java 25), Fabric Loader 0.20.1, Fabric API 0.170.1+26.4.1, GeckoLib 5.6, JUnit 5, Fabric game tests. Python 3 with numpy and Pillow for generated models, textures, pictures and placeholder sounds.

**Spec:** `docs/superpowers/specs/2027-01-01-eldritch-horror-mod-design.md` (Atlach-Nacha in 5.17; banes in 5.4; journal in 5.12; the draught's "spinner silk" in 5.7; the Long Dark in 5.14; standing rules in 3.1; step 8 in section 6). Levi's words: "a giant spider like boss ... a new web block or something for the enemys area to be covered in- so it knows if you are walking on its web at all"; "temples should be rare, however i dont think the spider cavern should be as rare. Still unlikely, but not as rare. It would make more sense to then have atlach nacha be a mini boss instead." Earlier decisions: `docs/step-1-decisions.md` to `docs/step-7-decisions.md`. API names found so far: `docs/dev/api-notes-26.4.1.md`, and for structures in world generation `docs/dev/structures-26.4.1.md`, the answer of step 7's trial.

**Starts from:** step 7 finished and merged. This plan was written before they were built, so what it says of their classes comes from their plans, and what it says of structures from step 7's plan and the game's own source. If step 7's trial found something else, its document holds. Where a name turned out differently, use the real one and say so in the report.

## Global Constraints

- Mod id `eldritchhorror`; base package `io.github.thecrayonlord.eldritchhorror`.
- `core` imports nothing from `net.minecraft`, `net.fabricmc` or `com.geckolib`.
- Every gameplay number is a setting with validation in `sanitized()` (lower and upper limits; a bad value falls back to its default; a broken relationship between settings resets that group) and a test. No gameplay number is a literal in an adapter or in a data file: how common caverns are is a setting, too. Steering and smoothing constants, and limits on how much a search may cost, may be named constants. So may what client and server must agree on about a block (its shape, hardness, and how much it slows), as settings are not sent to clients.
- New fields in saved data use optional codec fields, so worlds saved by steps 1 to 7 load. A settings file written by an earlier step gains the new settings at their defaults and keeps its existing values. New groups go at the end of `HorrorConfig`, and a new setting at the end of its group, so the old keys keep their order.
- Server-authoritative. Nothing ever tells a player their sanity, their stage, their night count or their grudge, except the operator-only `/eldritch status`. **Nothing tells a player how awake a cavern is but signs in it:** no bar, no number, no boss bar. A modified client gains nothing.
- The common source set references no client-only class. The mod must start on a dedicated server.
- **No creature destroys or changes what players have built.** No creature of this mod breaks a block, opens a door, or picks up items. **The one thing that her court places is its own silk, and only where the cavern had silk when it was made, in empty air, inside the cavern's bounds, and never within `webCavernSpinClearance` blocks of anything a player put there.** It replaces nothing, but her silk smothers fire on such a spot.
- A world query never loads or generates land; unloaded land counts as unsuitable. For structures this also forbids the game's own search (`findNearestMapStructure`, `getStructureAt`), as step 7 found.
- On Peaceful, no creature of this mod comes. The silk is there, and feels nothing.
- Dying only loses items. Night count, sanity, grudge and the journal's contents survive death.
- Nothing from any other mod is copied: no code, model, texture or sound. Vanilla textures and sound files are not copied into this mod either, the cobweb's included. A recording is added only if its source page was opened and says CC0, and `CREDITS.md` names the page and the author. No text from the stories that she comes from is quoted.
- **Generated structures of this mod are original work**: made by its own code or its own templates, and not taken from the game's, a data pack's or anybody's download.
- Models stay as GeckoLib/Blockbench JSON written by a script in `tools/`, so they can be regenerated and adjusted by hand. Each creature's pictures go in `docs/art/<creature>/` for Levi's approval; what is in the game before that approval is a proposal and says so in the notes.
- No model name or identifier of any AI system in code, comments, commit subjects or docs.
- `export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64` before Gradle. `./gradlew test` runs unit tests, `./gradlew runGameTest` the game tests, `./gradlew build` both. A new game-test class must be listed in `src/gametest/resources/fabric.mod.json`. **Only one Gradle build runs in a tree at a time**, and a real client counts as one.
- Game tests must not depend on the natural schedule: `GameTestSetup` holds every natural countdown off for the test world, and each test that changes shared state (time, weather, difficulty, world border, **the season, Dagon's banishment, caverns, her life and the night she died**) restores it. The world of the game tests is kept between runs: a scene puts back every block it changed.
- Tasks 1 to 3 come first, one after the other. Then two builders may work in two trees: Tasks 4 and 5 in one, Task 8 in the other. Merge; then Tasks 6 and 7 in one, and Task 11 in the other, whose snare and ward scroll wait for Task 6. Tasks 9, 10, 12 and 13 come last, in the merged tree. Both lanes touch `EldritchHorror.java`, `en_us.json` and `ModItems.java`, so keep each change there small and merge after every task. Alone, do them in the order of their numbers.

## Review Focus

1. **A base inside her cavern.** A player clears a gallery, puts in a floor, torches, a chest and a bed, and lives there while she mends and, after many nights, returns. Or the cavern lies at the edge of old land, where its shape runs through somebody's cellar. Every block of theirs must stand, and no silk may be in their rooms. Tests in Task 5, above all `aHouseInTheCavernIsLeftAlone` and `oldLandIsNeverSpunOver`.
2. **Winning with a flint and steel.** One lights the mouth and goes home; one burns the pit, runs out, and comes back to a helpless spider; one shoots her from a tunnel she does not fit into. None may be a cheap kill. Tests `fireCannotCross` in Task 2, `fireStopsAtTheGaps` in Task 3, and `aBurntPitIsSpunAgainWhenTheyLeave` and `shotsFromWhereSheCannotComeCountLittle` in Task 9.
3. **The silk that lies.** Standing still must be silent and sneaking must be nearly so, also with a slow connection, on a horse, after a pearl, when pushed by a friend, hopping in place of running, or logging out on the web. A player who did it right and is woken upon will never trust it again. Tests in Task 5.
4. **Stuck in the web for good.** Bound, held in thick web, shut in a cocoon gallery by her spinning, or asleep when the silk comes back: everybody can always get out with bare hands, and nobody is smothered. Tests in Tasks 3, 5 and 9.
5. **Two friends, one spider; two caverns, one spider.** One sneaks and the other sprints; one dies, one logs out in the fight; both strike her; a third finds another cavern in that moment. One mind, one fight, her wounds kept, a spindle for each who fought, and never two of her. Tests in Tasks 5, 9 and 10.

## Decisions made for this plan

Each is a call made on Levi's behalf and goes into `docs/step-8-decisions.md` in Task 13, with what it costs if wrong.

**The silk**

- **Three kinds: a sheet to walk on, strands that hang, and thick web that shuts a way.** A sheet bears everybody and spans gaps. Strands can be walked through, slowly. Thick web is soft but solid, and has to be cut or burnt. A fourth, **fresh silk**, is what she has just spun: it does not burn until it is dry. Reason: the walkable web is what Levi asked for; the others make rooms of it; and the fourth keeps fire from being the whole answer.
- **Silk is never an item that can be placed.** Cut, it gives spinner silk sometimes, and string otherwise. Reason: so a tremor always means her, and nobody's wool house is spun from her cavern.
- **What shakes it:** a step 1, a running step 3, a sneaking step 0.2, standing still nothing; a landing 2 and more the farther the fall; cutting 6, or half with shears; a cocoon 10; each block that burns 4; a shot or thrown thing 4; a strand one walks through 1. What it does with these is two things:
  - **Where it shook**, for some seconds, spinners come. Reason: a place is something a player can leave, and an arrow shot into a far corner is a trick worth finding.
  - **How much it shook altogether** is the unrest. It sinks by itself by 1 a second. At 50 she stirs, which everybody hears; at 100 she wakes. A tremor in the pit counts whole, in the galleries 0.6, in the outer strands 0.25.
- **So sneaking alone can never wake her, walking through the galleries does in about a minute, and running in eleven seconds.** Reason: a rule that can be learned by feeling it.
- **She and the spinners are blind.** They go to tremors, and feel who is within arm's reach. Standing still before her as she gropes past is the scene that this step is for.

**Fire**

- **She notices it, and it costs the player.** Every burnt block shakes the web, so about forty in the galleries wake her; silk, cocoons and whoever is in them burn with nothing left. Bare rock lies between the strands, the galleries and the pit, so a fire never runs through all of it. Reason: fire clears a way, as decided, and is the loud way.
- **It is the game's own fire**, with its game rule. Where an operator has turned the spread of fire off, silk does not burn, and has to be cut. Reason: one fire, known to everybody, and no second one that could reach a house.

**The cavern**

- **About one to every 800 by 800 blocks of land, under most of it but not under the sea**, its heart between heights −24 and 16. That is less than half as common as trial chambers, and more than one and a half times as common as step 7's temples, which also lie only in deep oceans; a test holds it, whatever their number turns out to be. Reason: "still unlikely, but not as rare".
- **It is made by the mod's own code: a throat that opens at the surface, outer strands, galleries of cocoons in a ring, and her pit in the middle.** The outer strands are too narrow for her. Reason: one always has somewhere to run to.
- **Signs at the surface:** white threads in grass and trees at four places up to 64 blocks out, thicker towards the mouth, and no beast of the land near it. Reason: findable by looking, not by luck.
- **No other monsters appear inside.** Reason: a creeper must not spoil a silent walk.
- **It needs new land.** A world that is already explored has caverns only where nobody has been. An operator can build one. Reason: nothing is ever dug under land that players know.

**The cocoons**

- **Half hold things that somebody carried, some a husk, one in five a spinner, one in ten a beast, one in twenty a villager.** Using one with an empty hand is listening at it: nothing, breath, or skittering. Reason: a choice with a clue, not a lottery.
- **A villager who is freed follows their rescuer, makes tremors too, and under the open sky remembers it for good** with the prices of somebody healed. Reason: a rescue that is hard at every step, and worth it.

**Atlach-Nacha**

- **There is one of her in the whole world.** She sits in the cavern that players are in, with her wounds, and when she is dead all caverns are without her. Reason: a name, and not a kind of monster.
- **Anyone may meet her, from the first night on.** Reason: she keeps a place and hunts nobody, as the kraken does. Who goes down there chose it.
- **Her silk is her armour.** With the pit's web whole she takes a fifth of each blow and mends; with none, all of it, and she is slow. Cutting and burning it is the fight, and she spins against it.
- **Without her bane she can be killed, and it is very hard.** Reason: she is the mini-boss that Levi asked for; the bane makes it likely, not possible.
- **She returns after 40 nights**, and the cavern is whole again then, cocoons too. While she lives, silk that was cut is mended every third night, cocoons never. While she is dead nothing is mended and no new spinners come. Reason: a cleared cavern should stay cleared for a good while.
- **No music and no boss bar.** Reason: the anti-goal about meters, and a silent room is worse.

**The bane and what silk is for**

- **The bane is the threadcutter: shears beaten into a hooked blade, with two spinner fangs, bound in silk.** All of it comes from spinners and cocoons, so it can be made before she was ever met awake. It cuts silk in a moment and without a tremor, what it cut is not spun again for a minute, and her silk guards her from it by no more than two fifths. Against all others it is an iron sword. Reason: it takes her web from her, which is what makes her hard.
- **Silk** goes into the muffled boots, the snare, the rope ladder, the threadcutter, the ward scroll, and in step 12 the draught. **Fangs** go into the threadcutter, its mending and the snare. **Her spindle** makes a worn threadcutter whole, or a rope that winds itself up again. Each has two uses or more, as Levi wants.
- **Muffled boots make steps silent, running too, and wear out by being walked on silk.** Cutting, cocoons, fire and long falls are still felt. They do nothing against what does not listen: the screecher, the stranger, night-gaunts and the kraken. Reason: a tool for one place, and no immunity.

**The look** is a proposal with three pictures; the plan builds the first until Levi has picked. **All sounds are made by the script until he has picked recordings.**

## File Structure

```
src/main/java/io/github/thecrayonlord/eldritchhorror/
  core/settings/                WebCavernSettings, TremorSettings, SpinnerSettings, AtlachSettings, SilkSettings
  core/CavernShape.java         what is at a place of a cavern; its zones
  core/TremorMap.java, Tremors.java, Unrest.java
  core/AtlachFight.java         phases, guard, mending, when she falls
  core/CocoonContents.java, JournalEntry.java, LongDarkRules.java, HorrorConfig.java (modify)
  worldgen/WebCavernStructure.java, WebCavernPiece.java, WebSignPiece.java; SettingsPlacement, ModStructures (modify)
  world/WebCaverns.java         all known caverns, her seat and her life; saved
  world/CavernMind.java         one cavern while players are near
  world/WebSteps.java           turns what players do into tremors
  world/WebSpinning.java        puts silk back
  world/SpinnerCourt.java, AtlachDirector.java
  block/SilkSheetBlock.java, SilkStrandBlock.java, ThickWebBlock.java, FreshSilkBlock.java, CocoonBlock.java,
        CocoonBlockEntity.java, SnareBlock.java, SilkRopeBlock.java, ModBlocks.java (modify)
  entity/SpinnerEntity.java, AtlachEntity.java, SilkShot.java, Bound.java, ModEntities.java (modify)
  item/ThreadcutterItem.java, MendThreadcutterRecipe.java, MuffledBoots.java, SilkRopeItem.java, SpindleRopeItem.java,
       WardScrollItem.java, ModItems.java (modify)
  mixin/QuietStepsMixin.java    how far the wearer of the boots is noticed
  command/WebCommand.java
src/client/java/.../client/     SpinnerRenderer, AtlachRenderer, their models, CocoonRenderer, SilkShotRenderer
src/main/resources/             structure, structure set, biome, block and item tags, loot tables, recipes, textures, sounds
tools/                          make_spinner_assets.py, make_atlach_assets.py, draw_cavern_map.py; the shared scripts (modify)
docs/                           art/web-cavern/, art/spinner/, art/atlach-nacha/, playtest-step-8.md, step-8-decisions.md
```

---

### Task 1: Settings and rules

**Files:**
- Create: the five settings groups, `core/TremorMap.java`, `Tremors.java`, `Unrest.java`, `CocoonContents.java`, `src/test/resources/settings-step-7.json`
- Modify: `core/HorrorConfig.java`, `core/SettingsFile.java`, `TestConfigs.java`
- Test: `TremorMapTest.java`, `TremorsTest.java`, `UnrestTest.java`, `CocoonContentsTest.java` (new), `HorrorConfigTest`, `SettingsFileTest`

**Interfaces:**
- `HorrorConfig` gains `webCavern`, `tremor`, `spinner`, `atlach` and `silk`, in this order, at its end. All settings of this step are made here; the later tasks use them (default, limits):
- Prefix `webCavern`:
  - `webCavernSpacing` 42 (16..4096 chunks), `webCavernSeparation` 16 (0..spacing − 1), `webCavernShare` 0.7 (0..1; 0 means none): one possible place in each square, and the share of them that has one
  - `webCavernMinY` −24, `webCavernMaxY` 16 (−48..48, min no higher than max): the height of its heart
  - `webCavernPitRadius` 14 (10..18), `webCavernGalleries` 6 (3..8), `webCavernCocoons` 18 (0..64), `webCavernSigns` 4 (0..8), `webCavernSignDistance` 64 (16..80)
  - `webCavernMendNights` 3 (0..64; 0 means never), `webCavernSpinPerTick` 64 (1..1024 blocks), `webCavernSpinClearance` 2 (1..8)
  - `webCavernLootWeight` 50, `webCavernHuskWeight` 15, `webCavernSpinnerWeight` 20, `webCavernBeastWeight` 10, `webCavernPersonWeight` 5 (each 0..1000; all 0 resets the group)
  - `webCavernFollowBlocks` 24 (8..64): how far a freed villager may fall behind
  - `webCavernDarkWake` 0.7 (0.1..1), `webCavernDarkReach` 32 (0..64), `webCavernCalmDrain` 2.0 (1..10): the Long Dark (Task 12)
- Prefix `tremor`:
  - `tremorStep` 1.0, `tremorRun` 3.0, `tremorSneak` 0.2 (each 0..100, for a block of way; sneak no more than step, step no more than run), `tremorStrand` 1.0, `tremorLanding` 2.0, `tremorFallBlock` 1.5 (for each block fallen beyond the first), `tremorCut` 6.0, `tremorShearsShare` 0.5 (0..1), `tremorPlace` 2.0, `tremorCocoon` 10.0, `tremorBurn` 4.0, `tremorShot` 4.0 (the rest 0..100)
  - `tremorHalfLifeSeconds` 6 (1..120), `tremorOuterShare` 0.25, `tremorGalleryShare` 0.6 (0..1, outer no more than gallery)
  - `tremorUnrestDrain` 1.0 (0..100 a second), `tremorStirsAt` 50, `tremorWakesAt` 100 (1..10000, stirs below wakes)
- Prefix `spinner`: `spinnerPerCavern` 8 (0..32), `spinnerNearPlayer` 6 (0..32), `spinnerReturnSeconds` 300 (10..7200), `spinnerHealth` 12.0 (1..1024), `spinnerDamage` 3.0 (0..100), `spinnerSpeed` 0.32 (0.05..1), `spinnerFeelsFrom` 3.0 (0..100), `spinnerFeelsWithin` 40 (4..96), `spinnerReach` 1.5 (0.5..8, where it feels who stands still), `spinnerForgetSeconds` 10 (1..120), `spinnerSilkMin` 0, `spinnerSilkMax` 2 (0..16), `spinnerFangChance` 0.35 (0..1), `spinnerHorrorDistance` 12 (0..64).
- Prefix `atlach`:
  - `atlachHealth` 240.0 (1..1024), `atlachHealthPerPlayer` 0.5 (0..4, more for each player beyond the first), `atlachDamage` 8.0 (0..100), `atlachPoisonSeconds` 5 (0..60), `atlachSpeed` 0.32 (0.05..1), `atlachSilkSpeed` 1.35, `atlachBareSpeed` 0.65 (0.1..3)
  - `atlachFeelsFrom` 1.5 (0..100), `atlachReach` 4.0 (1..16), `atlachGiveUpSeconds` 30 (5..600)
  - `atlachSilkGuard` 0.8 (0..1), `atlachMendPerSecond` 3.0 (0..100), `atlachSpinPerSecond` 3.0 (0..64), `atlachFreshSeconds` 20 (0..600)
  - `atlachBindSeconds` 4 (0..30), `atlachBindEverySeconds` 10 (1..120), `atlachBindRange` 16 (4..48), `atlachBindCuts` 4 (1..32), `atlachBoundBite` 6.0 (0..100)
  - `atlachClimbsBelow` 0.6, `atlachDesperateBelow` 0.25 (0..1, the second below the first), `atlachBrood` 3 (0..16), `atlachBroodSeconds` 20 (1..600), `atlachKnotSeconds` 45 (1..600), `atlachStunSeconds` 6 (0..60), `atlachStunFactor` 2.0 (1..10)
  - `atlachFarShare` 0.1 (0..1), `atlachMendHours` 8 (1..1000, of the game's clock, for a full healing once left alone), `atlachPitSeconds` 300 (1..7200), `atlachReturnNights` 40 (1..1000)
  - `atlachSilkMin` 8, `atlachSilkMax` 14 (0..64)
- Prefix `silk`: `silkDropShare` 0.1, `silkThickDropShare` 0.25 (0..1); `silkCutterDurability` 220 (1..10000), `silkCutterDamage` 6 (1..100), `silkCutterBonus` 5 (0..100), `silkCutterGuard` 0.4 (0..1), `silkCutterKeepsSeconds` 60 (0..3600); `silkBootsDurability` 160 (1..10000), `silkBootsBlocks` 16 (1..1024, of way on silk for one wear), `silkBootsFall` 3.0 (0..64), `silkBootsNotice` 0.6 (0..1); `silkSnareSeconds` 6 (0..60), `silkSnareUses` 3 (1..64); `silkRopeLength` 16 (1..64), `silkSpindleRopeLength` 32 (1..64); `silkScrollSeconds` 120 (10..1800).
- `TremorMap`: `add(x, y, z, strength, now)`, `at(x, y, z, now)`, `loudest(x, y, z, within, from, now)` gives the place of the strongest within a distance that is above a strength, if any. It counts by cells of 4 blocks and keeps the last exact place in each. Each cell halves every `tremorHalfLifeSeconds` and is dropped when it is below 0.05.
- `Tremors`: `way(double blocks, Gait gait, boolean muffled, c)` with `Gait` `STILL`, `SNEAKING`, `WALKING`, `RUNNING`, `RIDING` (as walking, whoever sneaks); `landing(double fallen, boolean running, boolean muffled, c)`: three times as much while running, by the ratio of run to step, so that hopping is no quieter; `cut(boolean shears, boolean cutter, c)`.
- `Unrest(double value)` with `after(double tremors, Zone zone, c)` and `drained(int ticks, c)`; `state(c)` `QUIET`, `STIRRING`, `AWAKE`. It never goes above twice `tremorWakesAt`.
- `CocoonContents` `LOOT`, `HUSK`, `SPINNER`, `BEAST`, `PERSON`, with `of(double random01, c)` and `sound()` `SILENCE`, `BREATH`, `SKITTER`.

- [ ] **Step 1:** Keep the settings file that the finished step 7 writes as `settings-step-7.json`. Unit tests: each default, both limits and each relationship; `SettingsFileTest` reads that file with every old value kept and the new keys last. `TremorMapTest`: `fadesByHalf`, `twoInOnePlaceAddUp`, `theLoudestIsTheNearestOfEquals`, `belowTheStrengthIsNothing`, `isEmptyAfterALongTime`. `TremorsTest`: `standingStillIsNothing`, `muffledStepsAreNothing`, `aLongFallIsStillFelt`, `hoppingIsNotQuieterThanRunning` (20 blocks of way each, with the game's own hop). `UnrestTest`, in ticks at the game's speeds (sneaking 1.3, walking 4.3, running 5.6 blocks a second): `sneakingNeverWakesHer` (three players in the pit for ten minutes), `walkingInTheGalleriesWakesHerInAboutAMinute` (50 to 75 seconds), `runningDoesInSeconds` (8 to 15), `theOuterStrandsForgiveAWalk`, `itSettlesAgain`. `CocoonContentsTest`: both ends of the random, a weight of 0 is never drawn.
- [ ] **Step 2:** Run `./gradlew test`; the new tests fail to compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes.
- [ ] **Step 5:** Commit: "Add the settings and rules for the web caverns".

### Task 2: The shape of a cavern

**Files:**
- Create: `core/CavernShape.java`, `tools/draw_cavern_map.py`, `docs/art/web-cavern/` with `README.md`
- Test: `CavernShapeTest.java` (new)

**Interfaces:**
- `CavernShape(long seed, Size size)`, `Size(int pitRadius, int galleries, int cocoons, int throatTop)`, where `throatTop` is how far the mouth lies above the heart. Everything is measured from the heart, so that it does not matter where in the world it is. The size is saved with the cavern, so that changing a setting never moves one that exists.
- `Cell at(int dx, int dy, int dz)`: `ROCK` (left as the land has it), `SHELL` (must be solid: a fluid or loose ground here becomes stone), `OPEN`, `SHEET`, `STRAND`, `THICK`, `KNOT`, `COCOON`. It looks at nothing but its arguments, so that each chunk can be made by itself. `zone(dx, dy, dz)`: `THROAT`, `OUTER`, `GALLERY`, `PIT` or none. `bounds()`, `mouth()`, `nests()` (where spinners come from), `seat()` (where she sleeps), `knots()` (four).
- **The layout:** the pit, a dome with a radius of `pitRadius` and 12 high, with her sheet across it, and 6 blocks below that a floor of bare rock. Her seat is the hub in the middle of the sheet. Four knots of thick web at its rim, at the height of the sheet, each with a strand up to the top of the dome. Round it a ring of galleries, each 7 to 11 wide and 5 or more high, joined with their neighbours, and at least two with the pit, by ways 5 wide and 4 high. Round those the outer strands, tunnels 3 wide and 3 high. One of them leads to the throat, a winding way up to the surface, never steeper than one can walk.
- **Bare rock:** no silk within 4 blocks on either side of a border between two zones, as the game's fire reaches 2 blocks to a side.
- Cocoons hang or stand in the galleries, never in the only way through. Sheets cover the floors and span the gaps in them; a fall through one is at most 6 blocks.
- `tools/draw_cavern_map.py` draws a plan and a section of it in colours from a dump that a test writes on request.

- [ ] **Step 1:** Tests, each over 200 seeds and for the smallest, usual and largest size: `theMouthLeadsToHerSeat` (on foot, with thick web counted as open) and `thereIsAWayAroundMostThickWeb` (at least half the galleries without cutting); `sheFitsInPitAndGalleriesAndNotOutside` (a box of 3.4 by 2.4); `fireCannotCross` (spread it by the game's reach from any silk: it stays in its zone); `nothingHangsInTheAir` (every strand and cocoon has silk or rock above or below); `theShellIsWhole` (no open cell touches rock without shell between); `fourKnotsWithinReachOfTheFloor`; `cocoonsAsManyAsAsked` and `noneBlocksTheWay`; `theThroatCanBeWalked` at heights of 30, 60, 120 and 200; `theSameSeedIsTheSameCavern`, `asksOnlyForItsPlace` (cells asked in any order are the same); `isInsideEightChunks` (signs included).
- [ ] **Step 2:** Run; they fail to compile.
- [ ] **Step 3:** Implement. Draw `plan.png` and `section.png` for three seeds and look at each: galleries must not look like six equal beads on a ring.
- [ ] **Step 4:** `./gradlew build` passes. The report gives the silk in a usual cavern by kind and zone, and the time to ask for one chunk.
- [ ] **Step 5:** Commit: "Work out the shape of a web cavern".

### Task 3: Silk

**Files:**
- Create: `block/SilkSheetBlock.java`, `SilkStrandBlock.java`, `ThickWebBlock.java`, `FreshSilkBlock.java`, block states, models, textures, loot tables, block tag `eldritchhorror:silk`
- Modify: `block/ModBlocks.java`, `item/ModItems.java` (`spinner_silk`, `spinner_fang`, `black_spindle`: the three materials, without a use yet), the game's block tags for shears and swords as its cobweb has them, client entry point (cut-out layer), `tools/make_item_textures.py`, `en_us.json`, `CREDITS.md`
- Test: `SilkBlockGameTest.java` (new), `ItemAssetsTest`

**Interfaces:**
- `silk_sheet`: two pixels thick at the **top** of its block, so that one stands on it as on whole ground and creatures find their way over it. It bears everything and slows nobody. `silk_strand`: no collision; whoever goes through is slowed a little. `thick_web`: whole and solid, with a `knot` property; a knot takes longer to cut. `fresh_silk`: has `becomes` (`sheet`, `strand`, `thick`, `knot`) and the shape of what it will be; by a scheduled tick that is saved with the land, it is that after `atlachFreshSeconds`.
- All can be cut by bare hands: a sheet or strand in under a second, thick web in 3, a knot in 5; shears and swords take a quarter of that. All pop off a piston, resist nothing in a blast, and have no item of their own. What is cut with shears or a sword gives one `spinner_silk` by the drop shares, otherwise string or nothing. Burnt and blown-up silk gives nothing.
- Fire: `FlammableBlockRegistry` for the first three, as easily as dry grass. Fresh silk is not in it. Nothing in this mod lights a fire.
- None of it can suffocate, and none carries redstone, snow or plants.

- [ ] **Step 1:** Game tests: `aSheetBearsAPlayerAHorseAndAnItem`; `aCreatureFindsItsWayOverASheet` (a zombie across a gap); `strandsSlowAndLetThrough`; `thickWebIsCutByHandInTime` and `…FasterWithShears`; `nobodyInsideThickWebIsSmothered` (placed over a player: no harm, and they can cut their way out); `fireEatsSilk` (10 by 10 sheets, one lit: none left within 60 seconds) and `fireStopsAtTheGaps` (two sheets 4 blocks apart: the second is whole after 5 minutes of ticks); `withTheGameRuleOffItDoesNotBurn`; `freshSilkDoesNotBurnAndThenDries` (each of the four, also after saving and loading); `silkDropsByItsShares` (counted over 400, with and without shears, burnt: none); `silkHasNoItem`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. Textures from the script, of thread and not of the game's cobweb: pale grey, with a sheen; a sheet shows the spokes and rings of a web across several blocks, by where it lies.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. Real client: `docs/art/web-cavern/in-game-silk.png` with the four kinds side by side by torchlight.
- [ ] **Step 5:** Commit: "Add the silk".

### Task 4: Caverns in the world

**Files:**
- Create: `worldgen/WebCavernStructure.java`, `WebCavernPiece.java`, `WebSignPiece.java`, `data/eldritchhorror/worldgen/structure/web_cavern.json`, `worldgen/structure_set/web_caverns.json`, biome tag `has_structure/web_cavern.json`
- Modify: step 7's `worldgen/SettingsPlacement.java`, `worldgen/ModStructures.java` and `StructureSurvey.java`, `docs/dev/structures-26.4.1.md`, `docs/dev/api-notes-26.4.1.md`, `en_us.json`
- Test: `WebCavernGenerationGameTest.java` (new), `WebCavernSurveyGameTest.java` (new)

**What step 7 leaves to build on, and where this differs** (read `docs/dev/structures-26.4.1.md` first, above all its question (i)):
- The temple is made of templates and a jigsaw pool. A cavern cannot be, as its silk has to be known block by block for ever. So it is pieces made by code: a structure type and two piece types of its own, registered beside step 7's. `postProcess` of a piece is called for each chunk that it touches, with the box it may write in. A piece may lie up to 8 chunks from the start.
- Kept from step 7: `SettingsPlacement`, which reads its numbers from the settings and gets a field that says which group; the survey over many seeds; and the safe ways of asking.
- `StructureManager.getStructureAt` loads the chunk of the start. `getAllReferences` of a chunk that is there does not.
- `/place structure` leaves no record, so what it makes is a cavern without a mind: silk that feels nothing. The notes say so and name `/eldritch web build` in its place.

**Interfaces:**
- `structure_set`: `SettingsPlacement` with the numbers of `c.webCavern()`, and a salt of its own. Biomes: every land biome of the Overworld but beaches, rivers, mushroom fields and the deep dark. `spawn_overrides`: no monster and no beast, in the whole box. No terrain adaptation.
- `WebCavernStructure` picks the heart's height by the settings and the seed, at least 24 blocks below the lowest surface over it, and gives up if that leaves no room or the mouth would lie in water. `WebCavernPiece` saves seed, heart, `Size` and the way it is turned, and puts `CavernShape` into the world: `ROCK` untouched, `SHELL` closed with the stone of that depth wherever it holds a fluid, gravel or sand, `OPEN` cleared. It never writes bedrock. `COCOON` stays empty until Task 7; say so in the report.
- `WebSignPiece`: at each of `webCavernSigns` places, and round the mouth, strands from leaves and silk in the grass, more the nearer the mouth. Only in air, only on natural ground and leaves. Choose the step of generation at which trees stand already, by what step 7 found; if the cavern and its signs cannot share one, make the signs a structure of their own with the same salt and say so.
- `/locate structure eldritchhorror:web_cavern` works by itself.

- [ ] **Step 1:** Write down in the report what step 7's document says to each of the four points above, and what differs from this plan. Tests, with the survey: `lessRareThanTheTemple` (at the defaults of both, over 50 seeds, at least 1.5 times as many to a square kilometre as temples) and `aboutOneToEightHundredBlocks` (of land). Game tests, in an own environment and on land of their own, with a structure made for a given seed: `theWorldIsWhatTheShapeSays` (each cell of a whole cavern); `chunkByChunkInAnyOrderIsTheSame`; `waterAndLavaStayOut` (a cavern through a lake and a lava lake: no fluid inside, none flows after 200 ticks); `noneInTheSeaOrWithoutRoom`; `aChanceOfZeroMakesNone`; `signsHangOnlyInAirOnNaturalGround`; `noMonsterAppearsInside`; `oldLandIsNotTouched` (chunks that exist before: every block as it was).
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. With a dedicated server and a new world: find five caverns with `/locate`, and say for each its biome, its height, whether the mouth can be found and walked from, and what of the land's own caves runs into it. Report the time that a chunk with a cavern takes to make beside one without. Real client: `in-game-mouth.png`, `in-game-sign.png`, `in-game-outer.png`, `in-game-gallery.png`, `in-game-pit.png` in `docs/art/web-cavern/`, by day and with a torch in hand. `README.md` calls all of it a proposal.
- [ ] **Step 5:** Commit: "Put web caverns under the land".

### Task 5: The mind of a cavern

**Files:**
- Create: `world/WebCaverns.java`, `world/CavernMind.java`, `world/WebSteps.java`, `world/WebSpinning.java`, `command/WebCommand.java`, sounds `silk_thrum`, `silk_shiver`, `atlach_stir`
- Modify: `EldritchHorror.java`, `command/EldritchCommand.java`, `block/` silk blocks (what becomes of them), `sound/ModSounds.java`, `sounds.json`, `tools/make_placeholder_sounds.py`, `en_us.json`, `CREDITS.md`, `GameTestSetup`
- Test: `WebStepsGameTest.java`, `CavernMindGameTest.java`, `WebSpinningGameTest.java`, `WebScene.java` (new; a small cavern by its shape, put up and taken away within a test), `CommandGameTest`

**Interfaces:**
- `WebCaverns`: saved with the Overworld, every field optional. For each known cavern: its start, seed, heart, size and turn, and `mendedNight`, how often it was spun (`spun`) and whether cocoons belong to that. For the world: her `seat` (which cavern), her wounds, and the night she died, if she is dead. `at(ServerLevel, Vec3)` gives the cavern whose bounds hold a place. A cavern becomes known when a player is near it, read from the references of chunks that are there; if its start is not loaded yet it is asked again a second later.
- `CavernMind`: made when a player enters the bounds and dropped 60 seconds after the last has left. Holds the `TremorMap` and the `Unrest`, and is not saved. `feel(Vec3 place, double strength)`, `loudest(...)`, `unrest()`, `listeners()`. On reaching `STIRRING` everyone inside hears `atlach_stir` and the strands near them shiver; not again within 30 seconds.
- `WebSteps`, once a tick, for players inside who are neither spectators nor in creative: the way that the server saw them go since the last tick while silk bore them, or while they were in strands or thick web, and by gait. Nothing counts while they are in the air; a landing on silk does, by how far they fell. **A move of more than 1.5 blocks in a tick, a teleport, a respawn and logging in count as nothing but one landing.** Being pushed counts as sneaking. What they ride counts as `RIDING`. Cutting, placing a block on or beside silk, and shots that hit it, by the game's events; any silk that is gone with fire beside it, as a burn, whoever lit it.
- A strong tremor (4 or more) is shown by a short run of dust along the silk, for everyone near. A weak one is not shown.
- `WebSpinning`: silk comes back only where `CavernShape` has it, and only if the block there is air, or fire over such a place; the chunk was made with this cavern (it has the reference, or the mark that the command sets); no creature or item is in the way; and **no block within `webCavernSpinClearance` that is not natural, silk or a cocoon.** It works through at most `webCavernSpinPerTick` blocks a tick, in chunks that are loaded by themselves.
- When (her spinning in the fight is Task 9's): every `webCavernMendNights` nights while she lives, silk alone; on her return, cocoons too. Only while no player is inside. A chunk that was not loaded is caught up when it is.
- Commands, operators only, all under `/eldritch web`: `status` (the cavern here: start, zone, unrest, loudest place, spinners, silk left in the pit, her state, her wounds, nights until her return), `wake`, `calm`, `mend`, `slay`, `return`, `build` (a whole cavern whose mouth is where one stands; it says first how many blocks it would change, and does it only as `build confirm`), `goto` (to the mouth of the nearest known one).

- [ ] **Step 1:** Game tests, steps: `standingStillIsSilent` (a minute, also with a friend beside who pushes: no more than sneaking), `aStepARunAndASneakWeighAsSet` (to within a tenth over 10 blocks), `hoppingIsNoTrick`, `aRiderIsFeltHoweverTheySneak`, `aLateConnectionIsFeltOnce` (five moves in one tick after none: their way, once), `aPearlIsOneLanding`, `loggingInOnSilkIsSilent`, `bareRockIsSilent`, `cuttingBurningAndShotsAreFelt` (an arrow's place is where it hit), `creativeAndSpectatorsAreNotFelt`. Mind: `sheStirsAndEverybodyInsideHears`, `itIsForgottenAfterTheyLeave`, `twoPlayersAddUp`, `twoCavernsHaveTwoMinds`, `onPeacefulItFeelsNothing`. Spinning: `cutSilkIsMendedAfterItsNights` and not before, `cocoonsAreNot`; `notWhileSomebodyIsInside`; **`aHouseInTheCavernIsLeftAlone`** (floor, torch, chest, bed, a door, a flower pot: no silk within the clearance, every block as it was, over ten mendings and a return); **`oldLandIsNeverSpunOver`**; `replacesNothingButAirAndFire`; `aSleeperIsNotSpunOver`; `whatWasUnloadedIsCaughtUp`; `aChangedSettingMovesNoCavern` (radius changed after it was made); `loadsNoLand`; `survivesSaving`; `aWorldFromStepSevenHasNone`. The commands, and their refusal to others; `buildAsksFirst`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. Read blocks from chunks taken with `getChunkNow`, as `DeepWater` does.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` ten more times. With a dedicated server and a real client, with 200 ms put on the connection: sneak, walk, run and stand for a minute each, and report the unrest after each beside what Task 1 worked out. Report the server's time per tick with four players inside.
- [ ] **Step 5:** Commit: "Let a cavern feel who walks in it".

### Task 6: The lesser spinners

**Files:**
- Create: `entity/SpinnerEntity.java`, `world/SpinnerCourt.java`, client `SpinnerModel.java`, `SpinnerRenderer.java`, `tools/make_spinner_assets.py`, generated files, `docs/art/spinner/` with `README.md`, sounds `spinner_skitter`, `spinner_hurt`, `spinner_death`
- Modify: `entity/ModEntities.java`, `tools/render_creature.py`, step 4's ink flask (its list of this mod's creatures), the usual lists
- Test: `SpinnerGameTest.java`, `SpinnerCourtGameTest.java`, `SpinnerAssetsTest.java` (new)

**Interfaces:**
- **Look** (a proposal): as large as a big dog and as flat as a crab, bone-pale and hairless, so thin-skinned that something dark shows through. Seven legs and not eight, each one different in length, the front pair long and held out, feeling. No eyes at all. It must not read as the game's spider: no red eyes, no black fur, no round body. Three: whole, one that has lost two legs, one with egg-thread on its back. Animations `idle`, `walk`, `grope`, `bite`, `hang`, `flinch`.
- `SpinnerEntity`, a `Monster` of its own, 1.1 wide and 0.7 high. It climbs walls and crosses ceilings of silk. Synced `GROPING`. It has `ears`, a small interface `TremorSense` with `loudest(...)`, which is the cavern's mind, or nothing outside of one; tests give it one of their own.
- It goes to the loudest tremor of `spinnerFeelsFrom` or more within `spinnerFeelsWithin`, and there gropes about for `spinnerForgetSeconds`. It bites a player (and, from Task 7 on, a freed villager) who is within `spinnerReach`, or whose tremor is the one it came for and who is within 4 blocks of it. Who stands still farther off than `spinnerReach` is passed by, in full light too. Whoever strikes it is known to it until they have been still for that time. It notices nobody by sight.
- It flees from fire within 6 blocks. On anything but silk it is a third slower. It never leaves the cavern's bounds (outside of one it is an ordinary slow monster that looks for the dark), opens no door, and goes through none.
- Drops: `spinner_silk` between the limits, and a `spinner_fang` by its chance.
- `SpinnerCourt`: keeps up to `spinnerPerCavern` in a cavern with players in it while she lives, and no more than `spinnerNearPlayer` within 24 blocks of one. They come from `nests()` out of every player's view; one that was killed is replaced after `spinnerReturnSeconds`. Saved like any monster, and counted again after loading.

- [ ] **Step 1:** Game tests: `comesToWhereItShook`, `anArrowDrawsItAway`; `passesByWhoeverStandsStill` (at 2 blocks, by torchlight, for a minute) and `feelsWhoeverItTouches`; `aBlowGivesOneAway`, `andStandingStillIsForgotten`; `fleesFromFire`; `crossesWallAndCeiling`; `staysInTheBounds`; `isSlowerOnRock`; `opensNoDoor`; `dropsWithinTheLimits`; `isSavedAndLoaded`; `isGoneOnPeaceful`. Court: `keepsItsNumber`, `comesOutOfSight`, `noneComeWhileSheIsDead`, `noneDoubleAfterLoading`. Assets: the files parse; exactly the six animations; the body stays in its box but for legs; feet slide at most 0.1 blocks a tick; every face is painted.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. Render `views.png`, `variants.png`, `head.png`, `pose-grope.png` and `beside-a-spider.png`, each at least 1600 px wide, with a player for scale, and look at each.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` ten more times. Real client: `in-game-groping.png` (past a player who stands still), `in-game-ceiling.png`. The report gives the blows and seconds to kill one with bare hands, an iron and a netherite sword.
- [ ] **Step 5:** Commit: "Add the lesser spinners".

### Task 7: The cocoons

**Files:**
- Create: `block/CocoonBlock.java`, `CocoonBlockEntity.java`, client `CocoonRenderer.java` (if its stirring cannot be done with block states), `loot_table/chests/web_cocoon.json`, entity type tag `cocoon_beasts.json`, sounds `cocoon_breath`, `cocoon_skitter`, `cocoon_cut`
- Modify: `worldgen/WebCavernPiece.java`, `block/ModBlocks.java`, `world/WebSpinning.java`, `core/JournalEntry.java`, `item/ModItems.java` (two torn pages more), the usual lists of sounds, texts and credits
- Test: `CocoonGameTest.java` (new), `JournalEntryTest`, `ItemAssetsTest`

**Interfaces:**
- One block, drawn up to 1.8 high, hanging or standing. What is in it is drawn by `CocoonContents` when it is made, and saved; clients are not told. Used with an empty hand, it is listened at: `SILENCE` gives **"Nothing stirs in it."**, the other two their sound alone, to the listener. Listening is felt as a sneaking step.
- Cut by hand in 3 seconds, by shears or a sword in 1. It is felt as `tremorCocoon`. Broken in any other way, by fire or a blast, it holds nothing and nobody any more.
  - `LOOT`: from the loot table: bread, arrows, a lantern, string, iron, emeralds, worn tools and boots, seldom a name tag or a saddle, spinner silk, and with a chance of 0.15 one of the two new torn pages, which are found nowhere else. Nothing better than iron.
  - `HUSK`: bones, rotten flesh, string. `SPINNER`: one, at once, awake.
  - `BEAST`: one from the tag, alive, at 4 health, as it is found in that land.
  - `PERSON`: a villager without work, grown up, of the land's own kind. They follow whoever freed them, no farther behind than `webCavernFollowBlocks`, at a walk, and sneak when their rescuer does, and are felt as a player is. Spinners take them for prey. Under the open sky they stop following, and their rescuer has the same standing with them as somebody who healed one. Saved as an attachment of the villager. If the rescuer dies or leaves, they stand still and wait, and follow whoever uses them next.
- Two torn pages, `page.11` and `page.12`, after those of step 7; the stranger never leaves them. **Draft texts, for Levi's review:** "Put your hand flat on it and wait. If it answers, take your hand away slowly." and "We counted eleven in the long room. Ten were old. The eleventh was Martin, who was at supper on Sunday."

- [ ] **Step 1:** Game tests: `eachKindIsWhatItSounds` (each of the five), `onlyTheListenerHears`; `thingsComeOutOnce` (also if the land is unloaded between), `nothingBetterThanIron` (400 draws); `aFreedVillagerFollowsSneaksAndIsFelt`; `underTheSkyTheyRemember` (the prices, and after saving); `theyWaitForSomebodyElse`; `theyAreAnOrdinaryVillagerAfterwards` (takes work and a bed, trades, breeds); `burntCocoonsGiveNothing`; `aClientIsNotToldWhatIsInside` (the block entity's packet); `noneIsMendedWhileSheLives` and `allComeBackWithHer`; `onPeacefulASpinnerIsAHusk`; the pages have texts and a place in the journal.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. What hangs there must be told at a glance from thick web, and be of three sizes: small, a beast's and a person's, which say nothing for certain of what is inside.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. Real client: `docs/art/web-cavern/in-game-cocoons.png`; lead a villager from a gallery to the surface by hand, and report how often they got stuck.
- [ ] **Step 5:** Commit: "Hang cocoons in the galleries".

### Task 8: Atlach-Nacha's look

**Files:**
- Create: `entity/AtlachEntity.java` (body, size and animation state only), client `AtlachModel.java`, `AtlachRenderer.java`, `tools/make_atlach_assets.py`, generated files, `docs/art/atlach-nacha/` with `README.md`, sounds `atlach_wake`, `atlach_step`, `atlach_bite`, `atlach_spin`, `atlach_fall`, `atlach_hurt`, `atlach_death`
- Modify: `entity/ModEntities.java`, `tools/render_creature.py`, the usual lists
- Test: `AtlachAssetsTest.java` (new)

**Interfaces:**
- **Three proposals, each drawn in full before any is built into the game:**
  - **A, the Weaver:** a low black body as wide as a boat is long, on legs that bend above it like the ribs of a tent. Low at the front, too far down, a small pale face, smooth as a mask, that never moves. What moves is the two short arms beside it, which never stop spinning. **Recommended, and built until Levi picks.**
  - **B, the Lantern:** pale and thin-skinned as her brood, on needles for legs; through her swollen hind part show the shapes of what she has eaten, curled up.
  - **C, the Shroud:** nobody sees a body. A heap of old web that walks, with bones and a lantern caught in it, and too many black legs out of it; where a blow falls, something dark shows beneath.
- Her box is 3.2 wide and 2.2 high, as `CavernShape` counts on; legs reach beyond it. Animations `sleep`, `stir`, `wake`, `walk`, `charge`, `bite`, `throw`, `spin`, `climb`, `hang`, `fall`, `stunned`, `thrash` (the last phase) and `die`. Blows at her legs count as at the body, if step 4's parts of the screecher can be used again for her; otherwise they pass, and the notes say so.
- Sounds are made by the script. The report asks for recordings: wood and rope under strain, a loom, dry branches, real spiders' legs on paper; nothing made by a program, as Levi has turned down every sound that seemed robotic.

- [ ] **Step 1:** Assets test: the files parse; exactly the fourteen animations, each only with bones that there are; `sleep`, `walk` and `hang` keep the body in its box; feet slide at most 0.1 blocks a tick in `walk` and `charge`; every face is painted.
- [ ] **Step 2:** Run; it fails.
- [ ] **Step 3:** Draw `proposal-a.png`, `proposal-b.png` and `proposal-c.png` (front, side and from above, with a player for scale, in the dark with one lantern), `faces.png`, and for A `views.png`, `pose-sleep.png`, `pose-charge.png`, `pose-hang.png` and `pose-stunned.png`, each at least 1600 px wide. Look at each: none may look like the game's spider made large.
- [ ] **Step 4:** `./gradlew build` passes. Real client: `in-game-asleep.png` in the pit, from the way in, by what light a player would have. `README.md` asks Levi to pick one of the three.
- [ ] **Step 5:** Commit: "Draw Atlach-Nacha".

### Task 9: The fight in the pit

**Files:**
- Create: `core/AtlachFight.java`, `world/AtlachDirector.java`, `entity/SilkShot.java`, `entity/Bound.java`, client `SilkShotRenderer.java`, damage type `atlach_bite.json`
- Modify: `entity/AtlachEntity.java`, `world/WebCaverns.java`, `world/CavernMind.java`, `world/WebSpinning.java`, `world/SpinnerCourt.java`, `command/WebCommand.java`, `EldritchHorror.java`, `en_us.json`, `CREDITS.md`
- Test: `AtlachFightTest.java`, `AtlachGameTest.java`, `AtlachMultiplayerGameTest.java` (new), `CommandGameTest`

**Interfaces:**
- `AtlachFight` (pure): `Phase` `ASLEEP`, `HUNTING`, `HANGING`, `STUNNED`, `DESPERATE`, `HOMING`, `DEAD`; `record State(Phase phase, int ticks, double health, int knotsLeft)` and `next(...)`. `harm(blow, silkShare, stunned, byCutter, fromFar, c)`; `mends(silkShare, c)`; `speed(onSilk, c)`; `healthFor(players, c)`.
- **`AtlachDirector`** puts her on her seat when players are in a cavern, no other cavern is her seat and she lives. She is not saved as a creature; her wounds are, with the world. The seat is given up 60 seconds after the last player has left. Whoever is in a second cavern at that time finds its pit empty, and its spinners as ever.
- **Silk share:** whole silk and knots in the pit against what its shape has, counted once a second. Fresh silk counts half.
- **Asleep** on the hub. She wakes at `tremorWakesAt`, by a blow, or when somebody comes within `atlachReach`. Then it is silent for a second, and she comes.
- **Hunting** (the web): she goes to the loudest tremor of `atlachFeelsFrom` or more, in the pit and the galleries, faster on silk and much slower on rock. She bites who is there, or within `atlachReach`, for `atlachDamage` and poison, which armour lessens as usual. Every `atlachBindEverySeconds` she throws silk at whoever shook the web last: a hit binds them. **Bound**, one cannot walk or jump for `atlachBindSeconds`, but can strike: `atlachBindCuts` blows at anything free one, a friend's one blow does too. If she reaches somebody bound she bites once for `atlachBoundBite`, which armour does not lessen, and tears the silk with it. On whole silk she mends. She spins up to `atlachSpinPerSecond` in the pit, by the rules of `WebSpinning`, as fresh silk.
- **Hanging** (below `atlachClimbsBelow`): she climbs to the top of the dome, where only shots reach her, calls `atlachBrood` spinners every `atlachBroodSeconds`, spins twice as fast, and drops on the loudest tremor every 8 seconds, to climb up again. **She hangs by the four knots at the rim.** Each that is cut or burnt makes her sag; with the fourth she falls, and lies **stunned** for `atlachStunSeconds`, with all her blows taken whole and times `atlachStunFactor`. Then she hunts below, until the knots are spun again after `atlachKnotSeconds`.
- **Desperate** (below `atlachDesperateBelow`): her silk goes slack and guards her no more; she spins, mends and climbs no more, and runs as fast on rock as on silk, straight at whoever moves, and bites twice as often.
- **Homing:** with no tremor and nobody in reach for `atlachGiveUpSeconds`, or with everybody gone or dead, she goes back to her hub and sleeps; the unrest is 0. Left alone, she heals in `atlachMendHours`, and the pit is spun whole in `atlachPitSeconds`, also while players stand outside of it.
- Blows by someone who stands where she cannot come (throat, outer strands or outside) count by `atlachFarShare`, and she goes home. Fire hurts her as it does anything, without the guard, but she does not burn on. Nothing but players' blows, fire and falls with cut knots hurts her. She is not pushed, cannot be snared, leashed, ridden or carried.
- Her health is set for the players inside when she wakes, and never falls or rises by who comes or goes; only her share of it is saved.

- [ ] **Step 1:** Unit tests: one for each change of phase, and for each that must not be; harm at silk 1, 0.5 and 0, by cutter, stunned, from afar and desperate; no mending below the last mark; health for 1, 2 and 4. Game tests: `wakesAtTheMark`, `wakesByABlowAndByATouch`; `goesToTheTremorAndNotToWhoStandsStill` (5 blocks away, for a minute, while a friend's arrows draw her off); `isFastOnSilkAndSlowOnRock`; `wholeSilkGuardsHer` and `bareRockDoesNot`; `mendsOnlyOnSilk`; `aBoundPlayerCutsThemselvesFree`, `aFriendDoesItAtOnce`, `bindingEndsWithHerWithDeathAndWithLeaving` (none of it is saved); `cuttingTheKnotsBringsHerDown` (each by hand, by fire, and mixed) and `threeAreNotEnough`; `knotsComeBack`; `desperateSheSpinsNoMore`; `spinsNothingNearWhatPlayersPut` (a torch in the pit) and `placesSilkOnlyInThePit`; `neverShutsAnybodyIn` (spun all round a player: out by hand); `smothersFireOnlyOnHerOwnSilk` (a campfire burns on); `staysInside`, `cannotEnterTheOuterStrands`; **`shotsFromWhereSheCannotComeCountLittle`**; **`aBurntPitIsSpunAgainWhenTheyLeave`**; `goesHomeWhenItIsStill`; `herWoundsAreKept` (left, saved, loaded) and `healWithTheHours`; `noneOnPeaceful` (switched in the fight: gone, wounds kept). Players: `oneSneaksAndOneRuns`, `oneLogsOutInTheFight`, `allDieAndSheGoesHome`, `neverTwoOfHer` (two caverns at once), `noBarAndNoNumberIsSent`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` ten more times. **The report gives measured figures**, by test players who strike in full blows half of the time, for an iron, a diamond and a netherite sword and a bow, alone and for two, in iron and in the best armour: seconds and health spent to kill her with the web left whole, with half of it burnt and with all knots cut each time. They must show: with the web whole nobody does it alone, with any weapon; one alone in iron with an iron sword does not do it at all; one in diamond who burns and cuts can do it in 4 to 8 minutes; two in iron who do so can. If not, change `atlachHealth`, `atlachSilkGuard`, `atlachMendPerSecond` or `atlachDamage`, and report the old and the new figures. Real client: `in-game-charge.png`, `in-game-bound.png`, `in-game-hanging.png`, `in-game-stunned.png`.
- [ ] **Step 5:** Commit: "Let Atlach-Nacha fight for her web".

### Task 10: The threadcutter, her death and her return

**Files:**
- Create: `item/ThreadcutterItem.java`, `item/MendThreadcutterRecipe.java`, recipes `threadcutter.json`, `mend_threadcutter.json`, advancements (`kill_atlach_nacha.json` among them), item tag `eldritchhorror:banes`, models and textures
- Modify: `item/ModItems.java`, `world/AtlachDirector.java`, `world/WebCaverns.java`, `world/WebSpinning.java`, `world/WebSteps.java`, `entity/SpinnerEntity.java`, `tools/make_item_textures.py`, `docs/art/items/`, the usual lists
- Test: `ThreadcutterGameTest.java`, `AtlachReturnGameTest.java` (new), `AtlachGameTest`, `ItemAssetsTest`

**Interfaces:**
- `threadcutter`, shaped: `F F`, `SXS` (F spinner fang, S spinner silk, X shears). As a weapon an iron sword with `silkCutterDamage`; takes a sword's enchantments except Mending; wears by one for a blow or for 4 blocks of silk. `MendThreadcutterRecipe`: a worn one and two fangs, or a worn one and a black spindle, give it whole with its enchantments; the fangs mend half, the spindle all. No anvil and no grindstone. It is no shears: it cuts no wool and no leaves.
- It cuts any silk at a touch, a knot in a second, without a tremor. Where it cut, nothing is spun for `silkCutterKeepsSeconds`; the mind remembers the places, and forgets them as it is dropped. It opens a cocoon in a second, and that is felt by half.
- Against her and spinners a full blow does `silkCutterBonus` more, and a hurried one its share (`SeaBane.withBonus`). Her guard against it is never more than `silkCutterGuard`. Judged by the weapon of a direct blow, as the sea blade is.
- **Her death:** her legs fold and the pit's web goes slack. Each player who struck her in this fight or cut a knot, and is in the cavern, alive or not, gets one `black_spindle`: dropped at her body, and only they can take it up for a minute. Spinner silk between the limits, once, and experience as for a wither skeleton ten times over. The spinners that are there stay; no more come.
- She is away for `atlachReturnNights` nights of the world from the night in which she died, everywhere. At the dusk after, every known cavern is due to be spun whole, cocoons with it, by the rules of Task 5; players who live in one find silk in what they left open, and not in their rooms. A clock set back does not make it longer than that many nights from then. Who is in the Overworld at that dusk hears `silk_thrum` once, from no direction.
- The price of a kill (design 5.4, a proposal): step 7 settles none for Dagon, so she has none either, and it goes into the questions.
- `banes` holds every bane that there is so far: sea blade, sea arrow, gravedigger's spade, pale harpoon, threadcutter. Nothing asks for it yet: a later great fight, which Levi means to open only to those who hold the other banes, can.

- [ ] **Step 1:** Game tests: `cutsSilkAtATouchAndInSilence`; `whatItCutStaysCut` and for no longer than set; `herSilkGuardsHerLessFromIt`; `hurriedBlowsGainOnlyTheirShare`, `swappingGainsNothing`; `onOthersItIsAnIronSword`; `isNotShears`; `fangsMendHalfAndASpindleAll`, `nothingElseMendsIt`. Death: `aSpindleForEachWhoFought` (also who died in it, not who only watched, and nobody gets two) and `nobodyElseCanTakeIt`; `noneOfItComesTwice` (killed in the tick in which the server stops). Return: `sheIsAwayEverywhere`, `comesBackAfterItsNights`, `aClockSetBackDoesNotKeepHerAway`, `theCavernIsWholeAgain` (each cell of its shape, but round what players built), `survivesSaving`; recipes and unlocks; all banes are in the tag.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. The report adds the threadcutter to Task 9's figures, and how much of one is worn by a fight. They must show: one alone in iron with it can kill her, in 3 to 6 minutes, and is in danger all the way; nobody does it in less than 90 seconds. If not, change `silkCutterBonus` or `silkCutterGuard`, not her.
- [ ] **Step 5:** Commit: "Add the threadcutter, and let her return".

### Task 11: What silk is for

**Files:**
- Create: `item/MuffledBoots.java` (or an armour material, as 26.4.1 has it), `mixin/QuietStepsMixin.java`, `block/SnareBlock.java`, `block/SilkRopeBlock.java`, `item/SilkRopeItem.java`, `item/SpindleRopeItem.java`, recipes `muffled_boots.json`, `silk_snare.json`, `silk_rope.json`, `spindle_rope.json`, `ward_scroll_spinner.json` with their advancements, block states, models, textures, loot tables
- Modify: `eldritchhorror.mixins.json`, `block/ModBlocks.java`, `item/ModItems.java`, step 4's `item/WardScrollItem.java`, `world/WebSteps.java` (after the lanes are merged), `tools/make_item_textures.py`, `docs/art/items/`, the usual lists
- Test: `SilkItemsGameTest.java` (new), `MoreItemsGameTest`, `ItemAssetsTest`

**Interfaces:**
- **Muffled boots** (leather boots and 4 silk; armour as leather, `silkBootsDurability`): steps on silk make no tremor, in any gait; a landing none up to `silkBootsFall` blocks, and half beyond. Each `silkBootsBlocks` of way on silk wears them by one. Creatures that notice by the game's own rule (`LivingEntity.getVisibilityPercent`) do so at `silkBootsNotice` of the distance, the sneaking bonus on top of it; a sculk sensor and a warden do not hear the steps (`Entity.dampensVibrations`). Creatures of this mod that ask that rule are covered by it: Deep Ones, ghouls. The screecher, the stranger, night-gaunts, the kraken and Dagon do not ask it. The tooltip says so in plain words.
- **Snare** (2 silk, a fang, a stick; makes 2): a block laid on solid ground, flat and hard to see. The first monster that steps in is held for `silkSnareSeconds`, and can still strike who is beside it; a held ghoul cannot go to earth. It takes `silkSnareUses`, and then is gone. It holds monsters that walk: not players, villagers or pets, and none of the great ones, nor the screecher for more than a quarter of the time. It breaks at a touch and gives itself back with its uses.
- **Silk rope** (3 silk and a stick; makes 1): used on the edge or the underside of a block, it lets down a ladder of up to `silkRopeLength` blocks through air, to the first thing in its way. It is climbed from any side, without a wall. Breaking any part takes all of it and gives the one item back, where the player stands. It burns. Fixed to silk in a cavern, climbing is felt as sneaking. Only a player lays it.
- **Spindle rope** (a black spindle and a silk rope): the same with `silkSpindleRopeLength`, does not burn, is not used up, and winds itself up into the hand when used from anywhere within its length, also from its lower end.
- **Ward scroll row** (a torn page and spinner silk): read inside a cavern, it sends every spinner within 48 blocks back to the nests for `silkScrollSeconds`, and quiets the unrest to 0 if she sleeps. Awake, she does not heed it; the scroll is kept if there was nothing to do. A lasting scroll of step 5 works with it as with the others.
- `spinner_silk` is the draught ingredient of step 12. Its tooltip, and that of the fang and the spindle, names every use that there is.

- [ ] **Step 1:** Game tests: `bootsMakeStepsSilent` (walking and running), `aLongFallIsHalfFelt`, `cuttingInBootsIsStillFelt`, `bootsWearBySilkAlone`; `aZombieNoticesLater`, `aDeepOneToo`, `theScreecherDoesNot`, `aSculkSensorHearsNoStep`; `theSnareHoldsAndLetsGo` (zombie, ghoul, spinner), `…NotPlayersVillagersOrPets`, `…NotGreatOnes`, `itIsUsedUp`, `aHeldGhoulCannotGoToEarth`; `theRopeEndsAtTheGroundOrItsLength`, `goesThroughNothing`, `breakingItGivesOneBack`, `canBeClimbedFromEachSide`, `isFeltWhenTiedToSilk`; `theSpindleRopeWindsUp` (from below, and with the land above unloaded: it is not lost); `theScrollSendsTheCourtHome`, `isKeptWhenNothingIsNear`, `doesNotMoveHer`, `aLastingOneCountsItsReadings`; recipes, unlocks, textures; `noMaterialHasOnlyOneUse` (every drop of every creature of this mod is in at least two recipes, or is named in a short list of known exceptions that the report explains).
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. Real client: `in-game-rope.png`, `in-game-snare.png` and the icons; `README.md` calls them proposals. The report says how far a pair of boots goes in a usual cavern: it should be enough for one way in and out, and not for three.
- [ ] **Step 5:** Commit: "Make things of spinner silk".

### Task 12: The journal and the Long Dark

**Files:**
- Modify: `core/JournalEntry.java`, `world/Journals.java`, client `JournalScreen.java` (only if its order is not read from `JournalEntry.all()`), `core/LongDarkRules.java`, `world/LongDark.java`, `world/CavernMind.java`, `world/SpinnerCourt.java`, `world/SanityTicker.java`, `en_us.json`
- Test: `JournalEntryTest`, `JournalPagesTest`, `JournalGameTest`, `LongDarkRulesTest`, `LongDarkCreaturesGameTest`, `CrossFeatureGameTest`

**Interfaces:**
- New ids `atlach.met` and `atlach.known`, after the other creatures. `met` when she or a spinner in a cavern was really seen; `known` on opening the journal with spinner silk in hand. Spinners have no page of their own: theirs is hers.
- **Draft texts, for Levi's review:**

| Entry | Text |
| --- | --- |
| `atlach.met` | There is white thread in the hedges and no birds. We went down after the dog. It is all one web below, and it is listening. She has no eyes for us. She has the floor. |
| `atlach.known` | Go as if the house were asleep, and when something comes, be furniture. Fire opens the way and rings every bell. She is armoured in her own weaving: take the web from her and she is only large. She hangs by four knots. Two fangs on a pair of shears will cut it, and the web does not feel the cut. |

- **In a dark night** of the Long Dark she wakes at `webCavernDarkWake` of the mark, and spinners come out of the mouth, up to `webCavernDarkReach` blocks from it and no farther, in the dark alone; they lay no silk there, go by steps within 8 blocks in place of tremors, and are back or gone by dawn. **In the calm** the unrest sinks `webCavernCalmDrain` times as fast. Asked through `LongDark.config(level)`, with one more row in the table of step 5's rules.
- Spinners wear on the mind within `spinnerHorrorDistance`, and she does wherever she is seen, awake or asleep.

- [ ] **Step 1:** Tests: ids and texts, the spread for none, one and both halves, no line cut off at any GUI scale; `seeingHerAsleepIsEnough`, `silkInHandTeachesTheSecond`, `aJournalFromStepSevenKeepsItsPages`. Long Dark: `theDerivedSettingsAreLegal` with the new rows; `sheWakesSooner`, `spinnersComeOutOfTheMouth`, `andNoFarther`, `placeNothingOutside`, `areGoneAtDawn`, `inTheCalmItSettlesFaster`. Across features: `noOtherHunterStartsInsideACavern` (a screecher's visit, ghouls and a night-gaunt for a player in a gallery: each does what it does for anyone underground, and none is stuck in silk for good); `anInkFlaskMakesSpinnersForget`; `aSteadyingDraughtHelpsHereToo`; `villagersWhoSleepwalkStayOutOfTheMouth`; `aNewcomerBesideAVeteran`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. Real client: `docs/art/journal/in-game-atlach.png` at GUI scales 2 and 4.
- [ ] **Step 5:** Commit: "Write her into the journal and the Long Dark".

### Task 13: Playtest notes and the full check

**Files:**
- Create: `docs/playtest-step-8.md`, `docs/step-8-decisions.md`
- Modify: `README.md`, `docs/superpowers/specs/2027-01-01-eldritch-horror-mod-design.md` (5.4, 5.7 for the ingredient, 5.12, 5.17 and section 6: what is built), `docs/dev/api-notes-26.4.1.md`, earlier decisions files where something is now answered
- Test: `WebCavernWalkGameTest.java` (new)

- [ ] **Step 1:** Add `aWholeVisit`: two players go in by the mouth, one sneaks to the pit's rim with her asleep, listen at and open one cocoon of each kind, wake her, cut the knots, kill her, go out with a villager; then the nights until her return pass, and the cavern is whole. At each point it checks the unrest, her state, the silk, what was dropped and the journal.
- [ ] **Step 2:** Write `docs/playtest-step-8.md` in the shape of `docs/playtest-step-3.md`: what is new; **that caverns are only in land that nobody has been to**, how to find one (`/locate structure eldritchhorror:web_cavern`, then the signs) and how to build one for a test, with a warning that it digs; a walkthrough with the real commands and replies (standing, sneaking, walking and running on the web with `/eldritch web status` beside it; an arrow as a lure; fire in one gallery; listening at cocoons; a villager led out; spinners by a player who stands still; the fight by its phases, with sword, fire and threadcutter; boots, snare, both ropes, the scroll; `slay` and `return`; the Long Dark at the mouth; two players); every step-8 setting with default and limits read from `core/settings/`; settings for a quick look; the measured figures of Tasks 5, 6, 9 and 10; and what was not verified. Say in one plain list what the web feels and what it does not.
- [ ] **Step 3:** Write `docs/step-8-decisions.md` in the shape of `docs/step-3-decisions.md`. Questions waiting for Levi, first of all **which of the three looks she gets**; then: how common caverns are; whether killing her should move the timeline on; whether two minutes of sneaking is tense or dull; whether fire is too strong or too dear; whether she is hard enough without the bane and not too easy with it; 40 nights; what cocoons hold, and that people are in some; the boots; the sounds; the four texts. Then every decision from this plan and from the work with what it costs if wrong, known small things, and what was not verified.
- [ ] **Step 4:** `./gradlew clean build`, then `./gradlew runGameTest` twenty times in a loop that stops on the first failure. A failure is diagnosed, not rerun past. Start the built jar once on a dedicated server with a settings file and a world from step 7: the old keys are unchanged and in order, the world loads, its old land is as it was, and new land beyond it has caverns. Start that world once without the mod, and say what the game does with the silk and the saved caverns. Play one whole visit by hand with two real clients.
- [ ] **Step 5:** Commit: "Write the step 8 playtest notes".
