# Step 7: Dagon and the Drowned Temple Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Put a rare drowned temple on the floor of the deep ocean, let the sea idols point the way to it, and let Dagon rise there: a great one who can only be fled from until the player has made his bane, and who is then banished for a long time, which brings quiet coasts and ends the Deep Ones' grudge.

**Architecture:** As in steps 1 to 6: decisions live in pure Java under `core`, and thin adapters in `world`, `entity`, `net`, `item`, `block`, `command` and `client` apply them to the game. The temple is the mod's first structure: template files written by a script, a template pool, and a structure and placement type of the mod's own that read its settings. Where temples lie is worked out from the seed and never by looking at land. Everything that happens in one hangs on its altar block. Dagon is an encounter like the kraken's: held in memory by a director, with a body and two hands as entities that are never saved, a state machine in `core`, and no collision with anything.

**Tech Stack:** Minecraft 26.4.1 (Java 25), Fabric Loader 0.20.1, Fabric API 0.170.1+26.4.1, GeckoLib 5.6, JUnit 5, Fabric game tests. Python 3 with numpy and Pillow for templates, models, textures, pictures and placeholder sounds.

**Spec:** `docs/superpowers/specs/2027-01-01-eldritch-horror-mod-design.md` (Dagon and the temple in 5.16; Deep Ones and the kraken in 5.3; banes in 5.4; lore and carvings in 5.6; the journal in 5.12; the sea weapon in 5.13; the Long Dark in 5.14; standing rules in 3.1; step 7 in section 6). Levi's words for it: "Dagon would fit very well with the deep ones and would be the underwater structure written about in the idols"; "I think temples should be rare"; great ones "should be banished for a long time, not permanent. Banes wear out like tools"; about 30 in-game days "is good for now, hard to tell without a test". Earlier decisions: `docs/step-1-decisions.md` to `docs/step-6-decisions.md`. API names found so far: `docs/dev/api-notes-26.4.1.md`.

**Starts from:** step 6 finished and merged. This plan was written while step 4 was being built, so what it says about classes of steps 4 to 6 comes from their plans. Where a name turned out differently, use the real one and say so in the report.

## Global Constraints

- Mod id `eldritchhorror`; base package `io.github.thecrayonlord.eldritchhorror`.
- `core` imports nothing from `net.minecraft`, `net.fabricmc` or `com.geckolib`.
- Every gameplay number is a setting with validation in `sanitized()` (lower and upper limits; a bad value falls back to its default; a broken relationship between settings resets that group) and a test. No gameplay number is a literal in an adapter **or in a data file**: how rare temples are is read from the settings, too. Steering and smoothing constants, and limits on how much a search may cost, may be named constants.
- New fields in saved data use optional codec fields, so worlds saved by steps 1 to 6 load. A settings file written by an earlier step gains the new settings at their defaults and keeps its existing values. New groups go at the end of `HorrorConfig`, and a new setting at the end of its group, so the old keys keep their order.
- Server-authoritative. Nothing ever tells a player their sanity, their stage, their night count or their grudge, except the operator-only `/eldritch status`. **No client is ever sent where a temple is:** an idol's lean reaches it as one of sixteen directions and no more. A modified client gains nothing.
- The common source set references no client-only class. The mod must start on a dedicated server.
- No creature of this mod breaks, places or changes a block, opens a door, or picks up items. Dagon is no exception, also not in his own temple. The only blocks that change by themselves are the temple's altar, which opens and shuts.
- **A prebuilt structure of this mod is original work, built for it.** No part of a template is taken from the game's own structures, another mod or a shared schematic. It may use the game's blocks. It must not be mistaken for an ocean monument or an ocean ruin.
- A world query never loads or generates land; unloaded land counts as unsuitable. **For structures this also forbids the game's own search** (`findNearestMapStructure`, maps, `/locate` from code), which generates a chunk's beginnings.
- The stranger's sightings stay private: only the player who is watched is sent anything.
- On Peaceful, no creature of this mod comes.
- Dying only loses items. Night count, sanity, grudge and the journal's contents survive death.
- Nothing from any other mod is copied: no code, model, texture or sound. Vanilla textures and sound files are not copied into this mod either. A recording is added only if its source page was opened and says CC0, and `CREDITS.md` names the page and the author.
- Models stay as GeckoLib/Blockbench JSON, and templates as the game's `.nbt`, written by scripts in `tools/`, so they can be regenerated. Pictures go in `docs/art/` for Levi's approval; what is in the game before that approval is a proposal and says so in the notes.
- No model name or identifier of any AI system in code, comments, commit subjects or docs.
- `export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64` before Gradle. `./gradlew test` runs unit tests, `./gradlew runGameTest` the game tests, `./gradlew build` both. A new game-test class must be listed in `src/gametest/resources/fabric.mod.json`. **Only one Gradle build runs in a tree at a time**, and a real client counts as one.
- Game tests must not depend on the natural schedule: `GameTestSetup` holds every natural countdown off for the test world, the temple guards' among them, and each test that changes shared state (time, weather, difficulty, world border, the season, **Dagon's banishment**) restores it.
- Tasks 1 and 2 come first, one after the other. After them two builders may work in two trees: Tasks 3, 4 and 5 (the temple) in one, Task 6 (Dagon's body, in a plain pit until Task 3 is merged) in the other. Both touch `EldritchHorror.java`, `ModEntities.java`, `ModSounds.java` and `en_us.json`, so keep each change there small and merge after every task. Tasks 7 to 12 need both, and come in order in the merged tree. Alone, do them in the order of their numbers.

## Review Focus

1. **Leaving the fight the unplanned way.** Somebody logs out, dies, pearls away or is teleported while a hand holds them; the land unloads; the server stops. Nobody stays frozen, no part of him stays behind, and the crown is neither lost from the altar nor there twice. Test `everyUnplannedWayOut` in Task 7 and `takenOnceAndOnlyOnce` in Task 5.
2. **A world where there is no temple to point to.** An old world with all its near sea explored, a world made without structures, the Nether, or settings changed since: the idol stands straight, the server does not stutter, and not one chunk is made. Tests in Task 4, above all `asksWithoutMakingLand`.
3. **Stuck for good.** The crown burnt or lost with its owner, the harpoon broken with him nearly beaten, the last pale gold spent on an idol: there is always a way to the next try. Test `thereIsAlwaysAnotherWay` in Task 9.
4. **Dying before it has begun.** A player without potions swims down 30 blocks in the kraken's waters: a bell of air is in reach of one breath, stays dry after a reload and a block update beside it, and the kraken does not come. Tests `aBellIsWithinOneBreath`, `bellsStayDry` in Task 3 and `theKrakenKeepsAway` in Task 5.
5. **Friends.** Two use the altar in the same tick, a newcomer swims along, one dies a minute before the end, one stays at home. Each gets exactly what the rules below give them, and no newcomer is chosen only because a veteran woke him. Tests in Tasks 5, 7 and 9.

## Decisions made for this plan

Each is a call made on Levi's behalf and goes into `docs/step-7-decisions.md` in Task 12, with what it costs if wrong.

**The temple**

- **It lies on the floor of deep oceans only, one at most in each square of 1,024 by 1,024 blocks, and only where the sea is deep and the floor fairly level.** So there is none in most squares, and finding one means a voyage of one to three thousand blocks. Reason: "temples should be rare", and yet an idol must have something to point at. Task 1 measures it before the number is fixed.
- **Only new land has them.** Sea that was explored before this step stays as it is. Reason: the mod does not change land that exists. An operator can place one with the game's own `/place structure`.
- **It is an open court, not a building to fight through:** a stair leads down between leaning pillars to a black pit, with a monolith at its edge and the altar before it. Round it lie broken halls and three **bells of old air**, in which one can breathe. Reason: he needs open water to rise into, and a player without potions needs a chance.
- **It is made of deepslate, tuff, blackstone, green copper and dead coral, and has no prismarine.** Reason: nobody should take it for a monument.
- **Being there wears on the mind, and that is what lets one read its carvings:** below a sanity of 70 the marks hold still, above it they do not. Reason: the design has wanted carvings since the beginning, and this is the place for the first.
- **Three Deep Ones guard it by day and by night, whatever the player's stage.** The kraken does not come within 64 blocks, whether Dagon is there or not. Reason: like the kraken, the temple guards a place and not a night; and two horrors at once would leave no fair way down.

**How idols point**

- **A placed idol leans towards the nearest temple within 3,072 blocks**, in one of sixteen directions, and deeper the nearer it is; within 256 blocks it trembles. Reason: it is a sign that one reads and not a number, and it explains the line that says the harbour was built to face it.
- **In the hand, used in the air or under water, it lets a few drops run off** in the same direction, seen only by who holds it. Reason: nothing can be placed from a boat.
- **Cracked ones point as well.** Reason: that gives them a use. **While Dagon is banished all idols stand straight, and when he is back they lean again.** Reason: so the world itself shows that he has returned, and nothing has to be announced.

**How he rises**

- **The relic, a crown of pale gold, lies on the altar. Taking it wakes him.** Six seconds of silt and breathing warn of it, and then he rises from the pit to the waist. Swimming into the temple, looking round and reading wakes nobody. Reason: the player chooses the moment, and greed is a better trigger than a line on the floor.
- **Later he is called by laying a sea idol on the empty altar**, in any state; it is used up. Reason: one comes back for the fight without the crown being there, and it is a second use for cracked idols.
- **There is one Dagon in the world.** While he is risen anywhere or banished, every altar is shut: nothing can be taken or offered. Otherwise a crown lies on an altar again 10 days after it was taken, and on all of them when he returns. Reason: nobody can empty other temples in the quiet, and nobody is stuck.

**The fight**

- **He stays in his pit and is never killed.** His hands reach 32 blocks. Whoever is farther away, or within 6 blocks of the surface, has fled; when nobody has been in reach for 8 seconds he sinks back. Reason: "without his bane he can only be fled from" has to mean that fleeing works.
- **Nothing harms him but his bane, and only at his gills, which open when he bows and calls**, for 6 seconds. The call draws everyone towards the pit. So one has to go where one least wants to be, and that in the one moment in which both hands are on the stone.
- **His hands can be fought by anyone.** They strike, or close round a swimmer and squeeze; enough blows open the fist. The sea blade and sea arrows do their bonus there, as against a tentacle. Reason: this settles what step 4 left open. **At the gills the sea weapon counts only after the bane has struck in the same call, and then half.** Reason: friends without a bane have something to do, and none of them can do without it.
- **Three thirds:** first one hand at a time; then both, and two of the court with each call; then shorter pauses and a stronger pull. Alone it should take about three minutes. Reason: each third changes what the player does, and not only the numbers.
- **Walls and bells shelter from his hands, but he mends after 15 seconds without a wound from the bane, and everything he lost comes back when he sinks.** Reason: resting is fair, and winning from a hole in the wall is not. The kraken keeps its wounds, as Levi chose; a great one does not.

**The bane, the crown and the gold**

- **The bane is the pale harpoon:** three pieces of pale gold, a deep scale and a kraken tendon. A crown breaks into four pieces. It reaches a block and a half farther than a sword, takes no enchantments, and lasts 60 blows; one fight takes about 30. One pale gold makes it whole. Reason: made from his relic and the sea's own materials, it wears out like a tool, and no gear makes the fight shorter.
- **To make it, the crown has to be got away from him first.** Reason: "making one means meeting the creature without it first".
- **Or the crown is kept and worn:** then Deep Ones leave the wearer alone until they strike first, and no raid comes for them. It wears on the mind, lasts 20 minutes of Deep Ones nearby, and is worth nothing in the fight. Reason: a real choice between two uses, and not immunity.
- **Pale gold also gilds a sea idol, which then wards for 9 nights more**, cracked or not. Four pieces make a crown again. Reason: no material for one recipe only.

**What banishing brings**

- **30 days of the game's time, which is 10 hours of play**, counted as the kraken's quiet days are, so that sleeping does not shorten them. Then he is back.
- **No raid comes for anyone in the world in that time**, also not in the Long Dark. Reason: coasts are quiet for all or for none. **The grudge is cleared, and does not grow, only for those who fought.** Who fought: whoever struck him, his hands or his court in that fight, or was struck there, also if they died or logged out since.
- **He leaves two to four pieces of pale gold and a good deal of experience.** Reason: enough to mend the harpoon for the next time.

**Other things**

- **Idols ward nothing within 48 blocks of an altar.** Reason: they are his. Ward scrolls and the ink flask work there on his court; the flask also hides one from his hands, but opens no fist.
- **In a dark night of the Long Dark he also rises for whoever stays at the altar for 20 seconds**, and his court counts two more.
- **All sounds are placeholders from the script until Levi has picked recordings, and the looks of Dagon, the temple and the items are proposals.**

## File Structure

```
src/main/java/io/github/thecrayonlord/eldritchhorror/
  core/settings/                TempleSettings, DagonSettings, PaleGoldSettings
  core/DagonFight.java          the course of one encounter; DagonHand.java what a hand does; DagonWounds.java
  core/DagonBanishment.java     until when, for whom; AltarRules.java when it is open and what lies on it
  core/IdolBearing.java         one of sixteen directions, and how deep an idol leans
  worldgen/                     SitedJigsawStructure, SettingsPlacement, ModStructures (structure and placement types)
  world/TempleFinder.java       the nearest temple, from the seed; TempleAltars.java altars in loaded land
  world/TempleGuards.java, Carvings.java
  world/DagonDirector.java, DagonVisit.java, DagonHands.java, DagonCourt.java, DagonEnd.java
  world/SwimmerTether.java, KrakenDirector.java, DeepOneDirector.java, SeaIdols.java, WorldHorror.java,
  SanityTicker.java, LongDark's rules, Journals.java (modify)
  entity/DagonEntity.java, DagonHandEntity.java; DeepOneEntity (modify)
  block/DrownedAltarBlock.java (and its block entity), CarvedStoneBlock.java; SeaIdolBlockEntity (modify)
  item/PaleCrownItem.java, PaleHarpoonItem.java, BreakCrownRecipe.java, MendHarpoonRecipe.java, GildIdolRecipe.java
src/client/java/.../client/     DagonModel, DagonRenderer, DagonHandRenderer, SeaIdolRenderer
src/main/resources/data/eldritchhorror/
  structure/drowned_temple/*.nbt, worldgen/{structure,structure_set,template_pool}/, tags/worldgen/biome/has_drowned_temple.json
  loot_table/chests/drowned_temple.json, recipes, advancements, damage types
tools/                          nbt_file.py, make_drowned_temple.py, render_structure.py, make_dagon_assets.py
docs/                           dev/structures-26.4.1.md, art/drowned-temple/, art/dagon/, playtest-step-7.md, step-7-decisions.md
```

---

### Task 1: How a prebuilt structure gets into the world

A trial with a written answer, which steps 8 (web caverns) and 9 (the ice manor) use again. A small hut of planks stands in for the temple, and goes at the end; the document, the NBT writer and the survey stay.

**Files:**
- Create: `docs/dev/structures-26.4.1.md`, `tools/nbt_file.py`, `tools/test_nbt_file.py`, `src/gametest/.../StructureSurvey.java`, `StructureTrialGameTest.java`
- Modify: `docs/dev/api-notes-26.4.1.md`; this plan, where the answer differs

**What reading the game has shown already** (to be confirmed by running it):
- **Four kinds of data file:** `structure/<name>.nbt` (the template), `worldgen/template_pool/`, `worldgen/structure/` (type, `biomes` tag, `step`, `terrain_adaptation`, `spawn_overrides`) and `worldgen/structure_set/` (placement). They load from a mod's own data without Fabric API. For comparison, `random_spread` has spacing 32 for monuments, 80 for mansions and 24 for ancient cities, in chunks.
- `JigsawStructure` is final. It stands a pool on `OCEAN_FLOOR_WG` with `project_start_to_heightmap`, but asks neither how deep the water is nor how level the floor. `liquid_settings: ignore_waterlogging` keeps dry what the template has dry. `max_distance_from_center` and terrain adaptation together stay within 128 blocks.
- `RandomSpreadStructurePlacement` can be extended, and `BuiltInRegistries.STRUCTURE_PLACEMENT` and the one for structure types can be added to. The mod's settings are read before any data.
- **The game's own search is not safe for us:** once the seed says that a structure could be there, `getStructureGeneratingAt` calls `level.getChunk(..., STRUCTURE_STARTS)`, which makes a chunk. Without that: `getPotentialStructureChunk(seed, x, z)` for each square, then `placement.isStructureChunk(state, x, z)`, which knows of exclusion zones, and then `level.structureManager().checkStructurePresence(...)`. It answers from memory, from the saved chunk's own record, or from the seed: `CHUNK_LOAD_NEEDED` means "would be there", and `START_NOT_PRESENT` also covers land that was made before the mod. It reads from the disk, so not many in one tick.
- `/place structure` builds one but leaves no record of it, so neither `/locate` nor the search finds it. Hence everything in the temple must hang on its altar and not on the game's record of structures.
- The game tests' world is flat and has no oceans. `StructureCheck` and `ChunkGeneratorStructureState.createForNormal` have public constructors, so a survey over many seeds can ask the real generator without a world.

- [ ] **Step 1:** Write the questions into the document, each with room for an answer and its proof: (a) Is a template written by a script, gzipped with `DataVersion` 5141, `size`, `palette`, `blocks` and `entities`, read just as one saved by a structure block in the real client? Compare one small build made both ways. (b) What is the largest piece, and how do pieces join (jigsaw blocks, names, rotation)? (c) Does a structure type of the mod's own, which asks for depth and a level floor and then calls `JigsawPlacement.addPieces`, work, and how many of 1,000 sites does it turn down against the plain one? (d) Can a placement type read spacing, separation and share from `EldritchHorror.config()`, and do `/locate` and a changed setting behave? (e) What does each terrain adaptation do to a floor under water? (f) Does air in a template stay, when made, after a reload, and when a block beside it changes? (g) What happens at the edge of old land, and in a world from step 6? (h) How does a test find and build one: from the template alone, by `/place`, and by the survey? (i) What has to differ for a cavern underground and for a house on a snowy surface?
- [ ] **Step 2:** Answer them with game tests (`aScriptedTemplateLoads`, `piecesJoin`, `airStaysUnderWater`, `theSafeSearchMakesNoChunk`, which compares the count and the saved files of chunks before and after, and `theSafeSearchAgreesWithTheGames`), and a real normal world on a dedicated server with a fixed seed.
- [ ] **Step 3:** `StructureSurvey`: for a structure and a list of seeds, gives how many there are to a square kilometre, and from 200 random coasts to each seed the distance to the nearest. Run it for 50 seeds at spacings 48, 64 and 96. **Wanted: from a coast by a deep ocean, half the temples nearer than 2,000 blocks and nine in ten within `templeIdolDistance`, and on average no more than one to 3 square kilometres.** Set the defaults of Task 2 by it and say so here.
- [ ] **Step 4:** Write the recipe at the top of the document: the files in order, the calls, and what failed. If a structure type of its own (c) turns fewer than one site in twenty down, use the plain `minecraft:jigsaw` and strike `SitedJigsawStructure` and its two settings from this plan. If (d) fails, the numbers stand in the data file, and the document says so as the one exception.
- [ ] **Step 5:** `./gradlew build` passes, and `python3 tools/test_nbt_file.py`. Commit: "Find out how a prebuilt structure is added".

### Task 2: Settings and rules

**Files:**
- Create: `core/settings/TempleSettings.java`, `DagonSettings.java`, `PaleGoldSettings.java`, `core/DagonFight.java`, `DagonHand.java`, `DagonWounds.java`, `DagonBanishment.java`, `AltarRules.java`, `IdolBearing.java`, `src/test/resources/settings-step-6.json`
- Modify: `core/HorrorConfig.java`, `core/SettingsFile.java`, `TestConfigs.java`
- Test: `DagonFightTest.java`, `DagonHandTest.java`, `DagonWoundsTest.java`, `DagonBanishmentTest.java`, `AltarRulesTest.java`, `IdolBearingTest.java` (new), `HorrorConfigTest`, `SettingsFileTest`

**Interfaces:**
- `HorrorConfig` gains the groups `temple`, `dagon` and `paleGold`, in this order, at its end, with these prefixes. All settings of the step are made here (default, limits):
- **`temple`:**
  - `templeSpacing` 64 (32..4096 chunks), `templeSeparation` 24 (0..spacing − 1), `templeShare` 1.0 (0..1; 0 means none), `templeMonumentDistance` 10 (0..16 chunks; 0 means it does not matter)
  - `templeMinDepth` 28 (20..64 blocks of water over the court), `templeMaxSlope` 8 (1..32 blocks between its highest and lowest floor)
  - `templeIdolDistance` 3072 (0..8192; 0 means that idols never lean), `templeIdolNear` 256 (0..idol distance), `templeIdolAskSeconds` 3 (0..60)
  - `templeRadius` 24 (8..64): who is "in the temple"; `templeNoWardRadius` 48 (0..128); `templeKrakenDistance` 64 (0..128)
  - `templeGuards` 3 (0..12), `templeGuardDistance` 48 (16..128), `templeGuardSeconds` 1200 (10..72000), `templeGuardLeaveSeconds` 60 (1..3600)
  - `templeDrain` 3.0 (0..60 points a minute), `templeCarvingSanityBelow` 70 (0..1000000)
  - `templeCrownDays` 10 (0..1000)
- **`dagon`:**
  - `dagonStirSeconds` 6 (1..60), `dagonRiseSeconds` 4 (1..30), `dagonSinkSeconds` 8 (1..30), `dagonReach` 32 (16..64), `dagonSurfaceSafe` 6 (0..32), `dagonFleeSeconds` 8 (1..60): nobody in reach, `dagonWaitSeconds` 90 (5..600): nobody he could strike
  - `dagonHealth` 240 (20..5000), `dagonMendAfterSeconds` 15 (1..600), `dagonMendPerSecond` 4.0 (0..1000), `dagonFriendFactor` 0.5 (0..1)
  - `dagonCallSeconds` 6 (1..30), `dagonCallPause` 18 (2..120), `dagonThirdHaste` 0.8 (0.25..1; each third shortens the pauses by it), `dagonPull` 0.05 (0..0.5 blocks a tick), `dagonCallDrain` 12.0 (0..600 points a minute)
  - `dagonHandPause` 5 (1..60), `dagonHandWarnSeconds` 1.25 (0.25..10), `dagonHandDamage` 8.0 (0..100), `dagonHandPush` 0.8 (0..3), `dagonGraspChance` 0.35 (0..1), `dagonGraspDamage` 3.0 (0..100 a second), `dagonGraspSeconds` 6 (1..60), `dagonGraspAirSeconds` 1 (0..15 taken each second), `dagonGraspGraceSeconds` 5 (0..60), `dagonHandHealth` 30 (1..1024), `dagonHandRestSeconds` 12 (0..120)
  - `dagonCourtPerCall` 2 (0..12), `dagonCourtMax` 6 (0..24)
  - `dagonBanishDays` 30 (0..1000; 0 means he can be called again at once), `dagonGoldMin` 2 (0..16), `dagonGoldMax` 4 (min..16), `dagonExperience` 300 (0..10000), `dagonHorrorDistance` 48 (0..128)
  - `dagonCourtScrollSeconds` 60 (5..600)
  - `dagonDarkWaitSeconds` 20 (0..600; 0 means never), `dagonDarkWaitRadius` 4 (1..16), `dagonDarkCourtExtra` 2 (0..12)
- **`paleGold`:** `paleGoldHarpoonDurability` 60 (1..10000), `paleGoldHarpoonDamage` 9.0 (1..100), `paleGoldHarpoonSpeed` 1.1 (0.25..4 blows a second), `paleGoldHarpoonReach` 1.5 (0..3 blocks more), `paleGoldCrownSeconds` 1200 (1..100000), `paleGoldCrownDrain` 3.0 (0..60 points a minute), `paleGoldCrownDistance` 24 (4..64), `paleGoldCrownStruckSeconds` 60 (0..3600), `paleGoldIdolNights` 9 (0..64).
- `DagonFight.Phase { STIRRING, RISING, HANDS, CALLING, SINKING, BANISHED, GONE }`; `State(Phase phase, int ticksInPhase, double health, int ticksSinceWound, int ticksIdle)`; `next(State, int inReach, boolean canStrikeAnyone, boolean peaceful, c)`: STIRRING and RISING last their time, and with nobody in reach at the end of STIRRING he does not come; HANDS → CALLING after the pause of its third, and back after the call; any → SINKING when nobody has been in reach for `dagonFleeSeconds`, when he could strike nobody for `dagonWaitSeconds`, or on Peaceful; health 0 → BANISHED; both → GONE. `third(health, c)` gives 1, 2 or 3; `handsAtOnce(third)` 1, 2, 2.
- `DagonWounds.after(State, double blow, boolean bane, boolean baneStruckInThisCall, c)`: nothing outside CALLING; the bane in full; any other sea weapon times `dagonFriendFactor` once the bane has struck in this call; anything else nothing.
- `DagonHand.Phase { RESTING, REACHING, STRIKING, HOLDING, BROKEN }` with its own `next`: REACHING lasts `dagonHandWarnSeconds` and aims at where its prey is when it begins, so that one who moves is missed; HOLDING ends with its time, its health or the call; BROKEN rests `dagonHandRestSeconds` and then has its full health.
- `DagonBanishment(long until)`: `isBanished(gameTime)`, `after(gameTime, c)`, `isTruce(long notedUntil, long until, gameTime)` (the player's note is worth something only while it is the same banishment). `AltarRules.look(boolean risenOrBanished, long takenAt, long lastReturn, long gameTime, c)` gives `SHUT`, `CROWNED` or `EMPTY`.
- `IdolBearing.of(dx, dz)` gives 0 to 15, `lean(distance, c)` gives `STRAIGHT`, `SLIGHT`, `DEEP` or `TREMBLING`.

- [ ] **Step 1:** Keep the settings file that the finished step 6 writes as `settings-step-6.json`. Unit tests: every setting's default, both limits and each relationship; `SettingsFileTest` reads that file with every old value kept and the new keys last; one test for each rule of `DagonFight.next`, among them `whoLeavesDuringTheWarningIsNotFollowed`, `aSecondInReachKeepsHimUp`, `theThirdsShortenThePauses`, `peacefulSendsHimDown`; `DagonWoundsTest`: `nothingButTheBaneOpensAWound`, `friendsCountHalfAfterTheBane`, `notOutsideTheCall`, `mendsOnlyAfterTheWait`, `neverAboveHisFullHealth`; `DagonHandTest`: a mover is missed and a still one hit, a fist opens by time, by blows and by the call, a broken hand rests; `DagonBanishmentTest`: 0 days, the last tick, an old note; `AltarRulesTest` for each of the three and for a crown taken before his return; `IdolBearingTest` for the sixteen directions and the four leans at their edges.
- [ ] **Step 2:** Run `./gradlew test`; the new tests fail to compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes.
- [ ] **Step 5:** Commit: "Add the settings and rules for Dagon and his temple".

### Task 3: The drowned temple

**Files:**
- Create: `tools/make_drowned_temple.py`, `tools/render_structure.py`, templates, pools, structure, structure set, biome tag, loot table, `worldgen/SitedJigsawStructure.java`, `SettingsPlacement.java`, `ModStructures.java`, `block/DrownedAltarBlock.java`, `DrownedAltarBlockEntity.java`, `CarvedStoneBlock.java`, block states, models, textures, `docs/art/drowned-temple/`
- Modify: `block/ModBlocks.java`, `item/ModItems.java`, `EldritchHorror.java`, `tools/make_item_textures.py`, `en_us.json`, `CREDITS.md`
- Test: `DrownedTempleGameTest.java`, `TempleScene.java` (new: the court from its template under water, a diver, all within one tick, after `KrakenScene`), `DrownedTempleAssetsTest.java`

**Interfaces:**
- **The centre, one piece, about 41 by 41:** the court, 31 across, sunk 3 below the floor of the sea, with a ring of twelve pillars, five of them broken and no two alike; the processional stair on one side; on the other the **pit**, 13 across and 12 deep, and at its edge a monolith 11 high, all faces carved, with the altar at its foot towards the stair. Over court and pit there is open water up to the surface. Nothing in the pit but darkness: black blocks, no light.
- **Round it by jigsaw, two or three variants each, placed in any rotation:** the hall of carvings; the counting house, built by people from above, of planks that have not rotted, with a desk, a chest and a page (the harbour of the idol's first line traded here); the nets, full of bones and coral; and broken walls. **Three bells** of green copper hang at the court's edge, 3 by 3 by 2 of air each, open below. Light is sparse and low: froglight behind copper grates at the stair and under each bell, enough to find the bells from the court.
- `drowned_altar`: a low stone table with two cupped hands. State `look` (`crowned`, `empty`, `shut`): shut, the hands are closed. Cannot be broken, pushed or blown up in survival. Its block entity saves `taken_at`. It is a point of interest (`TempleAltars`, as `WardingLanterns` does it). It gives a light of 3 while crowned.
- `carved_stone`: in the temple four of them, each with its line (Task 10). Using one shows the line above the hotbar if the player's sanity is below `templeCarvingSanityBelow`, and otherwise **"The marks will not hold still."** It drops nothing when broken, so that the lore stays where it is.
- `SitedJigsawStructure`: asks for `templeMinDepth` at the centre and `templeMaxSlope` over nine points of the footprint, from the generator alone, and then places the pool. `SettingsPlacement` is a random spread, triangular, with numbers from `c.temple()`, and keeps away from monuments. Biomes: the four deep oceans. `spawn_overrides`: no drowned and no guardians; fish as usual.
- Loot, two or three chests: nautilus shells, gold, lapis, a map, ink, `deep_scale`, rarely a `sea_idol` with one of its lines. Nothing that the crown or the bane is made of.

- [ ] **Step 1:** Assets test: each template parses, holds only blocks that exist, and no block of prismarine; exactly one altar, one monolith, three bells; the pit and the court have nothing over them; each pool names templates that exist, and every jigsaw finds a partner. Game tests: `theCourtIsBuiltAsDrawn` (from the template; altar, stair, pit, bells), `everyRotationAndVariantJoins` (each block entity still there, no piece overlaps the court), `bellsStayDry` (when built, after a block update beside and below, after saving and loading), **`aBellIsWithinOneBreath`** (from the surface over the court a player of usual swimming speed and 15 seconds of air is at a bell with 3 to spare, at the smallest depth and 8 deeper), `theAltarCannotBeBroken` (hand, blast, piston), `aCarvingIsReadAtLowSanityOnly`, `noStandingAirButInTheBells`. Survey (Task 1's tool, 50 seeds): `templesAreAsRareAsWanted`, `noneNearAMonument`, `noneInShallowSea`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. The script draws the temple from shapes (rings, stairs, a noise of decay) with a fixed seed, and `render_structure.py` draws plan, section and a view from above out of the same files: look at these before the game.
- [ ] **Step 4:** `./gradlew build` passes, and the mod starts on a dedicated server. Real client in a normal world: find three by `/locate`, on different seeds, and take `in-game-above.png`, `in-game-court.png`, `in-game-pit.png`, `in-game-bell.png`, `in-game-hall.png`, at default brightness and with night vision. Look for floating pieces, buried stairs and dry holes. `README.md` calls it a proposal and has the plan beside the pictures. Report how long it takes to make a chunk with a temple in it, and one without.
- [ ] **Step 5:** Commit: "Build the drowned temple".

### Task 4: The idol points the way

**Files:**
- Create: `world/TempleFinder.java`, client `SeaIdolRenderer.java`
- Modify: `item/SeaIdolItem.java`, `block/SeaIdolBlock.java`, `SeaIdolBlockEntity.java`, `world/SeaIdols.java`, `EldritchHorror.java`, client entry point, `tools/make_item_textures.py`, `sound/ModSounds.java`, `sounds.json`, `tools/make_placeholder_sounds.py`, `en_us.json`, `CREDITS.md`, `docs/art/sea-idol/`
- Test: `TempleFinderGameTest.java`, `IdolLeanGameTest.java` (new), `SeaIdolGameTest`

**Interfaces:**
- `TempleFinder.ask(ServerLevel, BlockPos from, c)` gives `Answer.PENDING`, `NONE` or `Found(dx, dz)` to the nearest temple within `templeIdolDistance`, by the safe search of Task 1: squares from the inside out, no more than `SQUARES_PER_TICK` 2 for the whole server, and no square farther than the nearest found. What it learns of a square is kept for as long as the server runs, and a question from nearby is answered from that. In any other dimension, and in a world without structures, `NONE` at once. Land of before this step counts as it is.
- The placed idol: its block entity holds a bearing from 0 to 15 and a lean, asks when placed, when its land loads and every 60 seconds after that, and syncs only these two. `SeaIdolRenderer` tilts the figure about its foot that way: 8 degrees for `SLIGHT`, 20 for `DEEP`; `TREMBLING` is deep with a shiver. It turns slowly from one to the next. Its facing, its writing, its states and its three nights stay as step 4 made them.
- In the hand: used in the air, in a boat or under water (not on a block, where it is placed as before), five drops or bubbles of the game's own particles run off about 2 blocks along the bearing, sent to that player alone, with `idol_drip` and a wait of `templeIdolAskSeconds`. With nothing to point at the drops fall straight down.
- While `DagonDirector.isBanished(server)`: straight. (Until Task 9 that is never so.)

- [ ] **Step 1:** Game tests: **`asksWithoutMakingLand`** (200 questions all over a normal generator: no chunk is loaded, made or saved, and the longest tick is reported), `findsTheNearestAndNotTheFirst`, `agreesWithLocate` (20 places of one seed, in a generator of the test's own), `aSquareIsAskedOnce`, `noStructuresNoAnswer`, `noneInTheNether`, `oldLandHasNone` (a saved chunk without a record of one), `beyondItsDistanceNothing`. Idol: `aPlacedIdolLeansThatWay` (each of the sixteen), `itStandsStraightWithoutATemple`, `itTremblesNear`, `aCrackedOneLeansToo`, `dropsRunThatWayForTheHolderOnly` (packets), `usedOnABlockItIsStillPlaced`, `onlyABearingIsSent` (the update tag holds two small numbers and nothing else), `itsNightsAndLineAreUntouched`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. The reach of an idol from step 4 that is already placed in a world: it begins to lean when its land is next loaded.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. Real client and normal world: from a coast follow an idol, by boat and by setting it down on islands, to a temple; report how often it was asked, the way made against the straight line, and whether 16 directions are fine enough over the last 300 blocks. `docs/art/sea-idol/in-game-leaning.png` with straight, slight and deep.
- [ ] **Step 5:** Commit: "Let sea idols lean towards the temple".

### Task 5: What lives in the temple

**Files:**
- Create: `world/TempleAltars.java`, `TempleGuards.java`, `Carvings.java` (if the block does not do it alone), item `pale_crown` (its use comes in Task 8)
- Modify: `block/DrownedAltarBlock.java` and its entity, `entity/DeepOneEntity.java`, `world/KrakenDirector.java`, `world/SeaIdols.java`, `world/SanityTicker.java`, `core/SanityInputs.java`, `core/SanityModel.java`, `item/ModItems.java`, `GameTestSetup`, `sound/ModSounds.java`, `sounds.json`, `en_us.json`
- Test: `TempleGameTest.java` (new), `SanityModelTest`, `KrakenSwimGameTest`, `DeepOneGameTest`, `SeaIdolGameTest`

**Interfaces:**
- `TempleAltars.nearest(ServerLevel, Vec3, double radius)` (points of interest, loaded land only), `isInTemple(ServerPlayer, c)` (within `templeRadius` of an altar, over the land and no higher than 24 above it).
- Using a crowned altar with any hand: the altar notes the time, becomes `empty` and only then gives one `pale_crown` (into the inventory, or at the player's feet without a leap), and calls `TempleAltars.DISTURBED`, an event with the altar and the player, on which Task 7 listens. Using an empty one with a sea idol in hand lays it there: one idol is used up, and the same event is called. A shut altar does nothing but a dull sound. A spectator can do neither; on Peaceful every altar is shut.
- The altar looks once a second, while its land is loaded, whether its `look` still holds by `AltarRules`.
- `TempleGuards`: when a player in survival or adventure comes within `templeGuardDistance` and there are fewer guards than `templeGuards`, those missing come up out of the pit, unless that was less than `templeGuardSeconds` ago (saved in the altar). A guard is a `DeepOneEntity` with a saved `guarded` place: it has that as its home water, does not go at dawn, does not go farther than `templeGuardDistance`, hunts whoever is in the temple whatever their stage, keeps its own idle round of the court, and goes when no player has been near for `templeGuardLeaveSeconds`. Killing one is a kill like any other, with drops and grudge.
- Sanity: `templeDrain` while `isInTemple`, and the whole temple counts as dark. Kraken: neither countdown runs, and none begins, within `templeKrakenDistance` of an altar; asked only when one is due. Idols: `SeaIdols.isWarded` is false within `templeNoWardRadius` of an altar.
- `temple_hum`: a low sound every 20 to 40 seconds for whoever is in the temple.

- [ ] **Step 1:** Game tests: **`takenOnceAndOnlyOnce`** (two players in one tick; a full inventory; the server stopped right after; the land unloaded and loaded: always one crown in all), `aCrownComesBackAfterItsDays` and `notBefore`, `anIdolIsLaidDownInAnyState` (whole, worn, cracked, gilded later) and `anythingElseIsNot`, `aShutAltarTakesAndGivesNothing`, `lookingRoundWakesNobody` (five minutes in the court without touching it: no event); guards: `threeComeUpOutOfThePit`, `byDayAsWell`, `theyHuntANewcomerWhoGoesIn` (and not one who passes 60 blocks away), `theyDoNotFollowFar`, `noMoreForTwentyMinutes`, `killedOnesCountForTheGrudge`, `theyAreSavedAsGuards`; `theTempleWearsOnTheMind`; **`theKrakenKeepsAway`** (swimmer, diver and boat over the temple, with the countdown due: nothing; one block beyond the distance: it comes); `anIdolWardsNothingHere`; `onPeacefulItIsShut`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. Report health, air and seconds of a lone player in iron armour without potions who swims down, breathes at a bell, takes the crown and comes up again past the guards, with an iron sword and with the sea blade. It must be possible, and it must not be certain.
- [ ] **Step 5:** Commit: "Set guards and an altar in the temple".

### Task 6: Dagon's look

**Files:**
- Create: `tools/make_dagon_assets.py`, generated model, animation and texture files, `entity/DagonEntity.java`, `entity/DagonHandEntity.java` (bodies without a will), client `DagonModel.java`, `DagonRenderer.java`, `DagonHandRenderer.java`, `docs/art/dagon/` with `README.md`
- Modify: `entity/ModEntities.java`, `tools/render_creature.py`, client entry point, `en_us.json`, `CREDITS.md`
- Test: `DagonAssetsTest.java` (new, with `CreatureFiles`), `DagonEntityGameTest.java`

**Interfaces:**
- **Look, three concepts first, drawn with the script before anything else** (`concepts.png`, one pose, a player for scale, on dark water): **A, the Bowed King** (proposal): a vast man-shape of stone-grey hide and barnacles that bends over his own hands, the head long and low like an angler's, one great lidless eye, and a collar of gills from ear to ear; **B, the Old Father**: a Deep One grown past all measure, both eyes blind white, weeds and nets in his skin; **C, the Drowned Idol**: the carving itself, scale and stone in one, with a face that one can hardly tell from the monolith. Build A, so that head, skin and gills can be changed for those of another.
- About 16 blocks from the pit's edge to his crown, and 14 across the shoulders. Below the waist there is nothing; the dark of the pit hides it, by the same fading as the kraken's. He must be as good as invisible at the bottom of the pit and grow out of the dark, never pop up. At no angle may the cut show from the court.
- Hands: each 4 blocks long with webbed fingers. The arm between shoulder and hand is drawn by the hand's renderer as a chain of bones, as `TentacleShape` does, so that no arm ends in the water.
- `DagonEntity` and `DagonHandEntity`: `noSummon`, never saved by the manner of `KrakenShadowEntity`, without collision, not ridden, pushed, leashed or named. `DagonEntity` is hit only at the gills' box (4 by 3 by 3), which lies where the model has them, standing and bowed. A hand is hit as a box of 3.
- Animations: `stir`, `rise`, `idle`, `call` (he bows over the monolith with both hands on it, the gills wide open and pale inside), `hurt`, `banished` (dragged under by his own weight, hands last), `sink`; for a hand `rest`, `reach` (the fingers spread: that is the warning), `strike`, `grasp`, `broken`.

- [ ] **Step 1:** Assets test: files exist and parse; exactly these animations, naming only bones that the model has; in `idle` and in `call` the gills' cubes lie within the box that is hit, to within 0.5 blocks; in `call` the lowest gill is no more than 6 blocks over the court; in `stir` at its start and `sink` at its end no cube is above the pit's edge; no joint of an arm gapes at any reach from 4 to 32 blocks; textures paint every face. Game tests: `theyAreNeverSaved`, `nothingCollidesWithThem`, `onlyTheGillsAreHit`, `theyFadeAndDoNotPop` (the synced values over a rise and a sinking).
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Write the script, the entities and the renderers. Draw `views.png`, `scale.png` (beside a player, a Deep One and the kraken), `pose-call.png`, `pose-grasp.png`, `pose-banished.png`; look at each.
- [ ] **Step 4:** `./gradlew build` passes. Real client in a built court, with the poses set by a test: `in-game-pit.png` (only the eye, far down), `in-game-risen.png` from the stair, `in-game-call.png`, `in-game-hand.png`. Check culling (he is drawn while only an arm is in view) and the frame time beside the kraken's. `README.md` calls it a proposal and asks which concept.
- [ ] **Step 5:** Commit: "Give Dagon a body".

### Task 7: The fight

**Files:**
- Create: `world/DagonDirector.java`, `DagonVisit.java`, `DagonHands.java`, `DagonCourt.java`, damage types `dagon_hand.json`, `dagon_grasp.json`
- Modify: `world/SwimmerTether.java` (speed as a parameter), `world/KrakenDirector.java` (`mayGetOnto`, `onTeleport` and `onMoved` ask both), `world/SanityTicker.java`, `entity/DagonEntity.java`, `DagonHandEntity.java`, `EldritchHorror.java`, `command/EldritchCommand.java`, `sound/ModSounds.java`, `sounds.json`, `tools/make_placeholder_sounds.py`, `en_us.json`
- Test: `DagonFightGameTest.java`, `DagonHandsGameTest.java` (new, in `TempleScene`), `CommandGameTest`, `KrakenSwimGameTest` unchanged

**Interfaces:**
- `DagonDirector`: `register()`, `visit(MinecraftServer)` (one at most), `rise(ServerLevel, BlockPos altar)`, `end(server)`, `isRisen`, `isBanished` (false until Task 9), `holds(ServerPlayer)`. It listens on `TempleAltars.DISTURBED`. The visit is in memory only. It ends at once, with the altar open, when the altar's land unloads or the server stops.
- **Whom he goes for:** players in survival or adventure within `dagonReach` of the altar, more than `dagonSurfaceSafe` below the surface, and not carried by a night-gaunt. A newcomer (whose own stage is 1) who came along is the last he chooses, and only if nobody else is in reach, or if they struck him or his hands.
- **STIRRING:** silt (the game's particles) out of the pit, `dagon_breath`, the guards turn and swim to the pit's edge, and the eye opens below. **RISING:** nobody is struck yet.
- **HANDS:** each free hand in its turn picks one in reach to whom there is a clear way through water (`DeepWater.isClearBetween`, asked of the hand's place, not through rock, doors or a bell), warns, and strikes where they were: `dagonHandDamage`, lessened by armour, and a push. By `dagonGraspChance` it grasps instead, never two people at once with one hand, and never somebody who was let go within `dagonGraspGraceSeconds`. Held, one is carried to 6 blocks before his face by `SwimmerHoldPayload` and the tether, squeezed each second and robbed of air, can strike the hand, and is never carried through a block.
- **CALLING:** hands let go and lie on the stone; `dagon_call`; everyone in the temple's water is drawn towards the pit by `dagonPull` times the third, `dagonCallDrain` wears on them, and from the second third on `dagonCourtPerCall` Deep Ones come up, to at most `dagonCourtMax`. They are guards for this fight and go down with him. Sheltered in a bell or behind a wall, one is not drawn.
- What counts as a bane is an item tag of the mod, `dagon_bane`. It is empty until Task 8, and the game tests of this task put an item of their own in it.
- A blow at closed gills, and any without a bane, rings dull (`dagon_dull`) and does nothing; nothing is written on the screen. `KrakenKill.Blow` (moved to a name that both use) is the pause between blows.
- Commands, operators only: `/eldritch dagon rise <player>` (`Dagon rises at the temple near <name>`, `No temple near <name>`, `Dagon cannot rise now`), `/eldritch dagon end`, `/eldritch dagon status` (phase, third, health, hands, who is in reach; or for how many days he is banished), `/eldritch temple <player>` (`Nearest temple to <name>: <x> <z>, <n> blocks`, by `TempleFinder`). Those of Task 9 come there.

- [ ] **Step 1:** Game tests, course: `takingTheCrownWakesHim`, `anOfferingWakesHim`, `leavingDuringTheWarningIsEnough` (and the crown is kept), `heGoesDownWhenAllHaveFled` (by distance and by rising to the surface), `heStaysForTheSecondPlayer`, `heIsWholeAgainNextTime`, `onlyOneInTheWorld` (two temples: the other altar is shut), `hePicksANewcomerLast`, `creativeAndSpectatorsAreLeftAlone`, `peacefulSendsHimDown`, `breaksNothing` (every block of the court, and a wall and a torch put there by a player, are as they were after a whole fight), `theCourtGoesDownWithHim`. Hands: `aHandWarnsAndMissesWhoMoves`, `itHitsWhoStaysStill`, `notThroughAWallOrABell`, `aFistIsOpenedByBlows` (own, a friend's, an arrow), `andByTheCall`, `aHeldPlayerGetsIntoNoBoat`, `aBrokenHandRests`, `seaWeaponsDoTheirBonusOnAHand`, `itHoldsThoseWhoseClientDisobeys`. Call: `theCallDrawsTowardsThePit`, `notWhoIsInABell`, `nothingButTheBaneHurtsHim` (every weapon of the game and the mod, TNT, a wither's skull, `/damage` by a player), `hidingLetsHimMend`. **`everyUnplannedWayOut`**: log out, die, pearl, chorus fruit, operator's teleport, another dimension, a frozen game, the land unloaded, a server stop, each while held and while free: nobody is held after it, no part is left, the next altar use works. All four commands.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. He counts as a horror within `dagonHorrorDistance`. `dagon_call` is heard as far as `dagonHorrorDistance` and not through the whole world.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` ten more times, and `KrakenSwimGameTest` above all. Report the server's time per tick with four players and a full court. Report also whether one without a bane, in iron and in the best armour, gets out with the crown if they flee at once, after 10 and after 30 seconds: at once nearly always, after 30 seconds seldom.
- [ ] **Step 5:** Commit: "Let Dagon rise".

### Task 8: The pale gold, the harpoon and the crown

**Files:**
- Create: `item/PaleCrownItem.java`, `PaleHarpoonItem.java`, `BreakCrownRecipe.java`, `MendHarpoonRecipe.java`, `GildIdolRecipe.java`, recipes with their advancements, item models and textures, the crown's worn model
- Modify: `item/ModItems.java`, `core/SeaBane.java`, `core/SeaIdolRules.java`, `world/DagonVisit.java`, `world/DeepOneDirector.java`, `core/DeepOneRules.java`, `entity/DeepOneEntity.java`, `world/SanityTicker.java`, `core/SanityInputs.java`, `tools/make_item_textures.py`, `en_us.json`, `CREDITS.md`, `docs/art/items/`
- Test: `PaleGoldGameTest.java` (new), `SeaIdolRulesTest`, `DeepOneRulesTest`, `ItemAssetsTest`, `DagonFightGameTest`

**Interfaces:**
- `pale_gold`: four from one crown that was never worn (`BreakCrownRecipe`; a worn one cannot be broken, or a crown could be renewed for nothing). Four in a square with nothing else make a `pale_crown`.
- `pale_harpoon`, shaped: ` GG`, ` SG`, `T  ` (G pale gold, S deep scale, T kraken tendon), learned with the first pale gold. Reach by the game's own attribute. No enchantment, anvil or grindstone takes it. It is the one item in `dagon_bane`. Each blow that lands wears it by one, also on closed gills. To all others it is a slow weapon that does an iron sword's damage. `MendHarpoonRecipe`: a worn harpoon and one pale gold give it unworn.
- Gilding: a sea idol in any state and one pale gold give a gilded one, which has `paleGoldIdolNights` nights from then on and looks whole with pale seams. New component `gilded`; the same rule of wear as step 4's otherwise, and it can be gilded again only once it has cracked.
- `pale_crown`, worn on the head: a Deep One does not choose the wearer, unless the wearer has struck one within `paleGoldCrownStruckSeconds`, or Dagon is risen and they are in reach. `DeepOneRules.mayRaid` gains the flag `crowned`: no raid comes, and the countdown stands still. Each second with a Deep One within `paleGoldCrownDistance` that would have chosen them costs one of its `paleGoldCrownSeconds`; `paleGoldCrownDrain` runs as long as it is worn. It gives no armour and takes no enchantments.
- Tooltips say in plain words what each is for and, of the gold, all four uses, without numbers. The harpoon's says "It will not hold for ever, and neither will he stay away."

- [ ] **Step 1:** Unit tests: nights of a gilded idol, from new and from cracked; the raid flag. Game tests: `theHarpoonWoundsHimInTheCallOnly`, `friendsHelpOnlyAfterIt` (sea blade, sea arrow, iron sword; before and after the harpoon's blow in one call, and in the next call anew), `itReachesFarther`, `hurriedBlowsGainNothing`, `itWearsOutAndOnlyGoldMendsIt`, `nothingEnchantsIt`, `toOthersItIsPlain`; `aCrownBreaksIntoFour`, `aWornCrownIsNotBrokenUp`, `fourMakeACrownAgain`; `deepOnesPassTheWearerBy`, `untilTheWearerStrikes`, `aFriendBesideThemIsHunted`, `noRaidComesForTheWearer`, `notInHisPresence`, `theCrownWearsOnlyNearDeepOnes`, `itWearsOnTheMind`; `aGildedIdolWardsForItsNights`, `andPointsAsBefore`; recipes and unlocks. `ItemAssetsTest` for the textures.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. **The report gives these measured figures:** seconds, calls and blows for a whole fight alone in iron and in the best armour with a Strength potion and without, and for two and four players with one harpoon; health lost in each third; wear of the harpoon. They must show: nobody in plain iron wins alone without healing; one well prepared wins in two and a half to four minutes; four do not take less than 75 seconds; one new harpoon is enough for one fight. If not, change `dagonHealth`, `dagonFriendFactor` or `paleGoldHarpoonDamage`, and report the old and new figures.
- [ ] **Step 5:** Commit: "Make the bane from pale gold".

### Task 9: Banished

**Files:**
- Create: `world/DagonEnd.java`, `advancement/banish_dagon.json`
- Modify: `world/WorldHorror.java`, `DagonDirector.java`, `DagonVisit.java`, `DeepOneDirector.java`, `core/DeepOneRules.java`, `entity/DeepOneEntity.java`, `world/SeaIdols.java`, `block/DrownedAltarBlockEntity.java`, `command/EldritchCommand.java`, `en_us.json`, `WorldState.java`
- Test: `DagonBanishedGameTest.java` (new), `DeepOneDirectorGameTest`, `WorldHorrorGameTest`, `CommandGameTest`

**Interfaces:**
- `WorldHorror` saves the optional field `dagon` (`banished_until`, `last_return`, in game time). `DagonDirector.isBanished(server)`, `daysLeft(server)`, `banish(server)`, `bringBack(server)`.
- At health 0: hands fall, he goes down in `dagonSinkSeconds` with his call breaking off, and his court with him. At the altar appear `pale_gold` between the limits for the world and not for each player, and `dagonExperience`. The banishment is written before the drops are made, so that a crash there gives no second chance. Those in the temple see it; whoever fought and is in the game gets the advancement.
- **Who fought:** kept in the visit by id, as decided above. Each has their grudge set to 0 and a saved attachment `deep_one_truce` with the same `until`; one who is not in the game gets it at their next login from a list in `WorldHorror`, which is dropped when he returns. While it holds, `onKill` adds nothing.
- While banished: `DeepOneDirector` begins no raid for anyone and its countdowns stand still; Deep Ones who are ashore go home; operators' `/eldritch deepone raid` still works. Temple guards are still there, as is the drain: it is his house. Altars are shut, and idols stand straight.
- When he returns, by time, by command or by a lowered setting (`until` is never more than `dagonBanishDays` away): the next dusk is an ordinary one, every altar has its crown, idols lean again within a minute. Nobody is told.
- Commands: `/eldritch dagon banish` (without a fight, drops or truce), `/eldritch dagon return`. `/eldritch status` gains the truce.

- [ ] **Step 1:** Game tests: `hisFallIsTheSameForAll` (one banishment, drops once, also if two strike in the same tick), `coastsAreQuietForEveryone` (also for one who was not there, and in a dark night), `theGrudgeIsClearedForThoseWhoFought` and `notForWhoStayedAtHome`, `itDoesNotGrowInThatTime`, `whoDiedOrLoggedOutStillCounts`, `aDeepOneAshoreGoesHome`, `allAltarsAreShut`, `idolsStandStraightAndLeanAgain`, `heReturnsAfterHisDays` (and raids, grudge and crowns with him), `sleepingDoesNotShortenIt`, `aShorterSettingBringsHimBackSooner`, `itSurvivesSavingAndACrash`, `aWorldFromStepSixHasHimThere`. **`thereIsAlwaysAnotherWay`**: the crown destroyed; the harpoon broken with him at one blow's health; all gold spent on idols; the altar empty and no idol in hand: in each, name and test the next step that brings a player back to a fight. Commands and their refusal to others.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times.
- [ ] **Step 5:** Commit: "Banish Dagon for a long time".

### Task 10: What is written about it

**Files:**
- Modify: `core/JournalEntry.java`, `world/Journals.java`, `world/TempleAltars.java`, `world/DagonVisit.java`, `item/ModItems.java`, `item/SeaIdolItem.java`, `block/CarvedStoneBlock.java`, `world/StrangerDirector.java` (only if it would leave the new pages), client `JournalScreen.java` (only if its order is not read from `JournalEntry.all()`), the temple's script and loot, `en_us.json`
- Test: `JournalEntryTest`, `JournalPagesTest`, `JournalGameTest`, `SeaIdolGameTest`, `StrangerGameTest`

**Interfaces:**
- Entries `dagon.met` (when he is really seen) and `dagon.known` (on opening the journal with a crown or pale gold in hand), one spread after the other creatures; `carving.1` to `carving.4`, noted when one is read; `idol.5` and `idol.6`, two more lines that idols can carry; `page.9` and `page.10`, which lie in the counting house and come from nowhere else.
- **Draft texts, for Levi's review:**

| Entry | Text |
| --- | --- |
| `dagon.met` | We thought it was the floor of the pit. Then it opened its eye. It did not follow us up. It did not need to. It only put out its hands. |
| `dagon.known` | Iron rings on him like a bell. When he bows to his stone and calls, his throat stands open, and his own gold, bound to a shaft with tendon and scale, goes in. He is not killed. He is sent down, and the shore is quiet, and the carvings forget which way to lean. One day they remember. |
| `carving.1` | Here the first of them went down and did not drown. |
| `carving.2` | He wears no crown. He keeps them for the heads that bow. |
| `carving.3` | Lay his likeness in the open hands and he will come to see who asks. |
| `carving.4` | Under him is the other, who sleeps. He sings so that it may not hear us. Or so that it may. |
| `idol.5` | Set it down and it leans. It has somewhere to be. |
| `idol.6` | Go out to where the water turns black, and then down, until the bells. |
| `page.9` | They pay in pale gold and ask for nothing but that we leave the lamps out. My brother says the crowns are too narrow. I said, for whom? |
| `page.10` | The diver came up after an hour. He had been breathing in the bells. He will not say what tolls them. |

- [ ] **Step 1:** Tests: ids are unique, each has its text and its place, and the old ones keep theirs before the new; `JournalPagesTest` at every GUI scale for the longest; `seeingHimNotesTheFirstHalf`, `hisGoldTeachesTheSecond`, `aCarvingIsNotedWhenItCanBeRead` (and not otherwise), `idolsCarryOneOfSixLines` and `anOldIdolKeepsItsLine`, `theStrangerNeverLeavesTheHousesPages` (300 draws), `aJournalFromStepSixKeepsItsEntries`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. Nothing in the texts is a number that is a setting, and none says "altar", "phase" or "thirty days".
- [ ] **Step 4:** `./gradlew build` passes. Real client: `docs/art/journal/in-game-dagon.png` at GUI scales 2 and 4; no line is cut off.
- [ ] **Step 5:** Commit: "Write about Dagon and his house".

### Task 11: Together with everything else

**Files:**
- Modify: step 4's `item/WardScrollItem.java` and `entity/InkFlaskEntity.java`, `core/LongDarkRules.java`, `world/DagonDirector.java`, `world/DagonHands.java`, `sound/ModSounds.java`, `sounds.json`, `CREDITS.md`
- Test: `CrossFeatureGameTest`, `LongDarkRulesTest`, `MoreItemsGameTest`, `SoundFilesTest`

**Interfaces:**
- **Ward scroll for Deep Ones:** read in the temple, it turns guards and court who hunt the reader to the pit for `dagonCourtScrollSeconds`, and is used up; Dagon himself does not heed it, and with nobody hunting the reader it is kept.
- **Ink flask:** court and hands cannot choose anyone in the cloud, and a hand on its way misses; a closed fist stays closed; the call goes on.
- **The Long Dark:** `LongDarkRules.settings` in a dark night adds `dagonDarkCourtExtra` to `courtMax` and `courtPerCall` stays; `DagonDirector` rises for a player within `dagonDarkWaitRadius` of an open altar for `dagonDarkWaitSeconds`, who is warned as ever. In the calm nothing changes. A visit keeps the settings that it began with. The season changes nothing about a banishment.
- **The rest, guarded by tests only:** a warding float does nothing below; the steadying draught halves the drain of temple and call; scale-mail helps one swim against the call; the gaunt cloak and the spade do nothing; night-gaunts and the screecher do not go for anyone in the temple.
- **Sounds:** look for three CC0 recordings each for `dagon_call` and `dagon_breath`: whales, elephant seals, a ship's hull, a large bell under water, slowed down. **No voice made by a program.** Leave the candidates in the scratchpad for Levi with their pages, and name the paths in the report. Until he has picked, the script's placeholders stay.

- [ ] **Step 1:** Game tests: `aScrollTurnsTheCourtAndNotHim`, `aScrollIsKeptWhenNobodyHunts`, `inkHidesFromHandsAndOpensNoFist`, `inADarkNightWaitingIsEnough` and `notOtherwise`, `theCourtIsLargerInTheDark`, `aBanishmentHoldsInTheLongDark`, `theDraughtHelpsInTheTemple`, `noGauntTakesAnyoneFromTheTemple`, `noScreecherVisitPicksThem`, `aKrakenThatWasThereFirstGoesItsWay` (an encounter under way drifts within 64 blocks: it ends as any other and none follows). `aWholeStory`: one test from an idol in the hand to a crown, a harpoon, a fight, a banishment and his return, with two players, and at its end the world's state is as at its start.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` ten more times.
- [ ] **Step 5:** Commit: "Fit Dagon in with the rest".

### Task 12: Playtest notes and the full check

**Files:**
- Create: `docs/playtest-step-7.md`, `docs/step-7-decisions.md`
- Modify: `README.md`, `docs/step-3-decisions.md`, `docs/step-4-decisions.md`, `docs/superpowers/specs/2027-01-01-eldritch-horror-mod-design.md` (5.3, 5.4, 5.6, 5.12, 5.13, 5.16 and section 6: what is built), `docs/dev/api-notes-26.4.1.md`, `docs/dev/structures-26.4.1.md`

- [ ] **Step 1:** Write `docs/playtest-step-7.md` in the shape of `docs/playtest-step-6.md`: what is new; a walkthrough with the real commands and replies (an idol set down and used in a boat; `/eldritch temple @s`; the dive, the bells, the guards, a carving at high and at low sanity; taking the crown and fleeing; gold and harpoon; an offering; the three thirds; the quiet coast; `/eldritch dagon return`; the crown worn on a beach at night; a gilded idol; two players with one harpoon); what to bring for a first try; a block of settings for a quick look (`templeSpacing` 32, `dagonHealth` 60, `dagonBanishDays` 1); every step-7 setting with default and limits read from `core/settings/`; the measured figures of Tasks 1, 3, 4, 5, 7 and 8; what was not verified. Say plainly that **only sea that nobody has been to yet has temples**, how to place one in an old world, that **a changed `templeSpacing` moves all temples that have not been made yet and idols lose those that have**, and that 30 days are 10 hours of play.
- [ ] **Step 2:** Write `docs/step-7-decisions.md` in the shape of `docs/step-3-decisions.md`: questions waiting for Levi (which of the three looks; the temple's look; how rare it is and whether an idol leads there too easily; that taking the crown wakes him and looking round does not; the fight's length alone and with friends; quiet coasts for the whole world; the crown's use when worn; the harpoon; whether his wounds should last from one try to the next, as the kraken's do; the sounds, with candidates; the texts), every decision from this plan and from the work with what it costs if wrong, the answer of Task 1 in three sentences, known small things, not verified. For step 12: kraken's ink leads to the Sunken City, his dream, and the temple's blocks can be used there. In the earlier files and the design, mark as built what now is.
- [ ] **Step 3:** `./gradlew clean build`, then `./gradlew runGameTest` twenty times in a loop that stops on the first failure. A failure is diagnosed, not rerun past. Start the built jar once on a dedicated server with a settings file and a world from step 6: the old keys are unchanged and in order, the world loads, its explored sea is as it was, and a temple is found in new sea. Play the whole story once on that server with two clients, by commands where a voyage would be too long, and say which.
- [ ] **Step 4:** Commit: "Write the step 7 playtest notes".
