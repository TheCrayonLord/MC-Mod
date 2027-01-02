# Step 9: Ithaqua and the Ice Manor Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Put a rare, abandoned manor in the snow that tells what happened in it, and let Ithaqua the Wind-Walker pass over snowy land on snowy nights: first heard, then seen as a vast thin shape with two red stars for eyes, and dangerous only to whoever looks at him in the open. Whom he takes is carried far off and set down in the cold. With a bane made from the manor's relic he can be faced, and then he is banished for a long time.

**Architecture:** As in steps 1 to 8: decisions live in pure Java under `core`, and thin adapters in `world`, `worldgen`, `entity`, `net`, `item`, `block`, `command` and `client` apply them to the game. The manor is made the way step 7 made the temple: template files from a script, pools, and the mod's own structure and placement types. Everything in it hangs on one block, the relic's case. Ithaqua far off is **no entity**: the server knows a point in the sky, sends it, and judges looking by it; each client draws him there, behind the land. Near, in the fight, he is a foot, a face and a hand: entities that are never saved. Carrying a player off is the night-gaunt's code, taken out into a class that both use.

**Tech Stack:** Minecraft 26.4.1 (Java 25), Fabric Loader 0.20.1, Fabric API 0.170.1+26.4.1, GeckoLib 5.6, JUnit 5, Fabric game tests. Python 3 with numpy and Pillow for templates, models, textures, pictures and placeholder sounds.

**Spec:** `docs/superpowers/specs/2027-01-01-eldritch-horror-mod-design.md` (Ithaqua and the manor in 5.18; night-gaunts in 5.3; banes in 5.4; lore in 5.6; the journal in 5.12; the Long Dark in 5.14; standing rules in 3.1; step 9 in section 6). Levi's words for it: "Can we fit in a prebuilt manor in the ice biome by chance? Does that fit with any lovecraft person? Like ithaqua or something"; on the manor, "Rare, nothing living in it. Lore inside"; on great ones, "They should be banished for a long time, not permanent. Banes wear out like tools"; about 30 in-game days "is good for now"; and that materials should not be "only used for one crafting recipe". Earlier decisions: `docs/step-1-decisions.md` to `docs/step-8-decisions.md`. API names found so far: `docs/dev/api-notes-26.4.1.md`, and for structures `docs/dev/structures-26.4.1.md`, the answer of step 7's trial.

**Starts from:** step 8 finished and merged. This plan was written while step 4 was being built, so what it says about classes of steps 4 to 8 comes from their plans. Where a name turned out differently, use the real one and say so in the report. If step 7's trial found something else about structures, its document holds.

**Reused, not made again:** from step 2 `GauntDropPoint`, the flight of `NightGauntEntity`, and the limit on a fall and the set-down after logging out in `GauntDirector`; from step 5 `LongDark.config`, `LongDark.pace` and the fog layers of `LongDarkView`; from step 7 `nbt_file.py`, `render_structure.py`, `SitedJigsawStructure`, `SettingsPlacement`, `StructureSurvey`, `TempleFinder`'s safe search, `IdolBearing`, `AltarRules`, `DagonBanishment`, and its rule that a great one is kept in memory; from step 8 the tag `eldritchhorror:banes`.

## Global Constraints

- Mod id `eldritchhorror`; base package `io.github.thecrayonlord.eldritchhorror`.
- `core` imports nothing from `net.minecraft`, `net.fabricmc` or `com.geckolib`.
- Every gameplay number is a setting with validation in `sanitized()` (lower and upper limits; a bad value falls back to its default; a broken relationship between settings resets that group) and a test. No gameplay number is a literal in an adapter **or in a data file**: how rare manors are is read from the settings, too. Steering and smoothing constants, and limits on how much a search may cost, may be named constants.
- New fields in saved data use optional codec fields, so worlds saved by steps 1 to 8 load. A settings file written by an earlier step gains the new settings at their defaults and keeps its existing values. New groups go at the end of `HorrorConfig`, and a new setting at the end of its group, so the old keys keep their order.
- Server-authoritative. Nothing ever tells a player their sanity, their stage, their night count, their grudge **or how much of his attention they have**, except the operator-only `/eldritch status` and `/eldritch ithaqua status`. **No client is ever sent where a manor is:** the bell reaches it from one of sixteen directions and no more. **Who is marked is decided on the server alone**, by the head's direction that the server knows. A modified client can take the whiteout away, as it can the game's own fog, and gains nothing else.
- The common source set references no client-only class. The mod must start on a dedicated server.
- No creature of this mod breaks, places or changes a block, opens a door, puts out a fire, or picks up items. Ithaqua is no exception: his fresh footprints are not blocks. The only blocks that change by themselves are the relic's case, which fills again, and the frozen figures, which bow and lift their heads.
- **A prebuilt structure of this mod is original work, built for it.** No part of a template is taken from the game's own structures, another mod or a shared schematic. It may use the game's blocks. It must not be mistaken for a woodland mansion or an igloo. **No text from the stories that he comes from is quoted.**
- A world query never loads or generates land; unloaded land counts as unsuitable. **For structures this also forbids the game's own search** (`findNearestMapStructure`, maps, `/locate` from code), which generates a chunk's beginnings. Flying a carried player over land loads it as any journey does, and no faster than the game's own fastest flight.
- The stranger's sightings stay private: only the player who is watched is sent anything.
- On Peaceful, no creature of this mod comes. The manor stands, and no bell rings.
- Dying only loses items. Night count, sanity, grudge and the journal's contents survive death.
- Nothing from any other mod is copied: no code, model, texture or sound. Vanilla textures and sound files are not copied into this mod either. A recording is added only if its source page was opened and says CC0, and `CREDITS.md` names the page and the author.
- Models stay as GeckoLib/Blockbench JSON, and templates as the game's `.nbt`, written by scripts in `tools/`, so they can be regenerated. Pictures go in `docs/art/` for Levi's approval; what is in the game before that approval is a proposal and says so in the notes.
- No model name or identifier of any AI system in code, comments, commit subjects or docs.
- `export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64` before Gradle. `./gradlew test` runs unit tests, `./gradlew runGameTest` the game tests, `./gradlew build` both. A new game-test class must be listed in `src/gametest/resources/fabric.mod.json`. **Only one Gradle build runs in a tree at a time**, and a real client counts as one.
- Game tests must not depend on the natural schedule: `GameTestSetup` holds every natural countdown off for the test world, his visits and the bell among them, and each test that changes shared state (time, **weather**, **biome**, difficulty, world border, the season, **Dagon's and Ithaqua's banishment**) restores it.
- Tasks 1 and 2 come first, one after the other. After them two builders may work in two trees: Tasks 3 and 4 (the manor) in one, Tasks 5 and 6 (the carry and his look) in the other. Both touch `EldritchHorror.java`, `ModEntities.java`, `ModSounds.java` and `en_us.json`, so keep each change there small and merge after every task. Tasks 7 to 14 come in order in the merged tree. Alone, do them in the order of their numbers.

## Review Focus

1. **"I did not look at him."** He rises where one happens to be looking, a friend calls "look!", the player is under a roof with a window, behind a hill, in a cave mouth, on a slow connection, or turns past him for a moment. None of these may mark anyone. Tests in Task 7, above all `aGlimpseIsForgiven` and `underARoofOneMayLook`.
2. **A bad night that becomes a death or a lost player.** Set down with one heart left, in leather or without, over frozen sea, at the world's border, in a strip of snow ten blocks wide, or when the server stops in mid-air: everyone stands on solid ground in the cold, alive, where they can walk. Tests in Task 8: `theColdNeverKills` and `everyUnplannedWayDown`.
3. **The base in the manor.** Friends move in, cut windows, put up torches, and one sleeps elsewhere. Every block of theirs stands after twenty visits and a fight on the lawn, attention is each player's own, and there is always a sign before he comes. Tests `whoSleepsElsewhereHasNone` in Task 4 and `breaksNothing` in Task 10.
4. **The fight that will not begin or end.** The snow stops, the sun rises, the bane breaks on the last blow, everybody hides in the house, one stands on a pillar or in a wood where no foot fits. He always ends up gone or banished, the weather is given back, and there is a way to the next try. Tests `everyEndOfTheFight` in Task 10 and `thereIsAlwaysAnotherWay` in Task 11.
5. **Friends beside the marked one.** One is taken and two stay: the two are not touched, see who was taken and which way, and a newcomer who came along can be neither marked nor trodden on for a veteran's sake. Tests in Tasks 7, 8 and 10.

## Decisions made for this plan

Each is a call made on Levi's behalf and goes into `docs/step-9-decisions.md` in Task 14, with what it costs if wrong.

**The manor**

- **It stands in snowy plains, snowy taiga and ice spikes only, one at most in each square of 768 by 768 blocks, and only on fairly level ground.** Reason: "rare", and snowy land is small already. Task 3 measures it before the number is fixed.
- **Only new land has them.** An operator can place one in old land with the game's own `/place structure`. Reason: the mod does not change land that exists.
- **One finds it by ear: in falling snow, by day or night, a supper bell rings far off**, seldom, from the direction of a manor within 2,048 blocks. Near it, the frozen figures do the rest: they stand up to 48 blocks out, and all face the house. Reason: it is a sign and not a marker, it needs the weather that belongs to him, and it says what happened there.
- **The story is told by things:** nine places are laid and eight figures stand outside. Every coat is on its peg. The bolt was drawn from inside. All the toys on a window sill face out. The curtains of one room are nailed shut. In the cellar is a bed for one. Reason: Levi wanted lore inside, and the house should be understood without reading.
- **The owner's six pages are read where they lie, and stay there.** Reason: each friend can read all of them, and nobody carries the story off.
- **Nothing living is in it, and no monster appears inside or in the yard.** Reason: his words; and a really good base is a better trap.
- **Figures, footprints and pages cannot be broken by anyone in survival, or by blasts or weather.** Reason: they are what makes the place what it is.

**What staying there does**

- **Attention is a hidden number for each player, 0 to 5.** A night slept within 64 blocks of the house adds 1, ten minutes awake there by night add 1, and taking the relic adds 2. A night spent elsewhere takes off a half; being taken, and his banishment, set it to 0. Reason: passing through is free, moving in is not.
- **Each point makes his visits come half as soon again**, so that someone who lives there meets him on nearly every night of snow, and a traveller on about one in two or three. From 2 on, the bell in the hall rings once at dusk with nobody near it. Reason: the trap must be noticed before it shuts.

**When he comes**

- **In a snowy biome of the Overworld, at night, in falling snow, from stage 3.** In stage 2 one hears the wind and the name, and nothing comes. Reason: the screecher is introduced in the same way. The Nether, the End, Peaceful, and nights without snow have none.
- **Forty seconds of warning:** the wind rises for 20; then for 10 your name is on it; then for 10 the snow closes to a whiteout of 24 blocks. Then he stands for 90 seconds, and goes. Reason: 40 seconds is a run of 200 blocks or a hut of snow.
- **The name is a breath to hear and the player's own name in pale letters over the hotbar**, for that player alone. Reason: no recording can say every name, and a voice made by a program is ruled out.
- **There is one Ithaqua in the world, and one visit at a time.** Reason: a name, and not a kind of monster.

**Looking**

- **Looked at means: the middle of the view within 12 degrees of his eyes, for 1.5 seconds in all.** Looking away takes it back, half as fast. The first 2 seconds after he rises do not count, he rises at the side of the view and never in its middle, and his eyes stand about 35 degrees over the horizon: whoever looks straight ahead or down is safe. As it runs, the wind falls silent and his eyes grow brighter. Reason: it can be learned, and it can be stopped in time.
- **Under any roof, also of glass or leaves, one may look.** At a window he is only a sight, which costs a little sanity. Reason: shelter has to be worth trusting, and seeing him from indoors is the best picture in this step.
- **For players who find it unfair there is `ithaquaMarkByLook`.** Off, he comes and is seen, and marks nobody.
- **The mark is lost after 60 seconds in all under a roof or by an open fire, at sunrise, by death, or by being taken.** It is not lost by waiting in the open or by logging out. Reason: it asks for something, and one always knows what.
- **Only an open fire counts** (fire, a lit campfire, within 8 blocks), not torches and lanterns. It does not keep one from being marked. Reason: otherwise a torch in the hand would be the whole answer.

**The taking**

- **Twenty seconds after the mark his hand is there, if the marked one is in the open and away from fire.** They are carried 400 to 700 blocks, to other snowy land, and let fall from 12 blocks; the fall costs two hearts at most and never the last one. Reason: "a bad night, not a death".
- **Chilled, one is slow for 60 seconds and loses up to seven hearts bit by bit, but never below three.** Fire ends it, and leather keeps it off, as in the game itself. Reason: he cannot be out-geared, but the cold can be dressed for.
- **Nobody is set down in powder snow, or on water or ice over water.** Reason: the game's powder snow kills whoever is chilled already. "Deep snow" is snow on solid ground.
- **He takes one player in a visit, and is gone with them.** Reason: two friends are not both lost in one night.
- **Where somebody was taken, and where they were set down, a fresh footprint stays until sunrise with a piece of old ice in it.** So it does after a visit that took nobody. Reason: the first material has to come from meeting him without the bane, and friends see which way he went.

**The relic, the bane and what they are made into**

- **The relic is the storm glass:** star-iron round a flask in which it always snows. It lies in the roof room, and the case holds one again after 20 days. Held in either hand it makes the mark fade twice as fast and his hand come twice as late, and the snow in it stands higher the sooner he is due. It wears only while one is marked. Reason: that shortens his interest without ending it.
- **Broken up it gives four star-iron.** Three, with two old ice and an iron spear, make **the star spike**, the bane. The fourth mends it, or goes into the **homing needle**: a compass that shows the way to one's own bed. Four make a storm glass again.
- **Old ice also makes slit goggles** (a wider view in the whiteout, and looking counts half) **and a ward scroll** (it takes the mark away). Reason: no material for one recipe only.
- **With the star spike in hand one can look at him and is not marked; he sees it, and comes down.** Only so does a fight begin: no blow reaches him before. Or one strikes the wind harp on the manor's roof with it at night: that brings the snow as well. Reason: nobody has to wait weeks for the right weather.

**The fight**

- **He treads, and his foot can be struck while it stands.** Each step is shown for 1.5 seconds by a ring in the snow in which the wind stops; the foot then stands for 3 seconds, and the spike pins it for 2 more. Reason: the footprints have told from the beginning how he moves.
- **At the end of each third he stoops, and for 8 seconds his eyes are in reach.** Between, a gale drives everyone off, from which walls shelter; in the last third his hand takes hold as well. Reason: each third asks for something new.
- **Nothing but the bane harms him. In a foot that it has pinned, and while he stoops once it has struck him, other weapons count half.** Reason: as with Dagon, friends have something to do and cannot do without it.
- **Nobody is marked or carried off in the fight, but it can kill.** Reason: whoever calls him has chosen it.
- **He mends whole when he leaves.** Reason: as Dagon does.

**Banished**

- **For 30 days of the game's time, 10 hours of play. Snow nights are calm:** no visits, no bell, the night outdoors in snowy land does not wear on the mind, and the manor draws nothing. So for that time it is the good base that it seemed. Reason: that is the prize worth wanting.
- **The frozen figures turn from the house and bow their heads, and on his return they look up at it again.** Nobody is brought back to life. Reason: the world itself shows that he is back, as the idols do for Dagon.
- **The looks of Ithaqua, the manor, the figures and the items are proposals. All sounds are placeholders from the script.**

## File Structure

```
src/main/java/io/github/thecrayonlord/eldritchhorror/
  core/settings/                ManorSettings, IthaquaSettings, IthaquaFightSettings, StarIronSettings
  core/WalkerVisit.java         the course of one visit; WalkerGaze.java looking and the mark; Attention.java
  core/WalkerFight.java         phases, thirds, wounds; WalkerStep.java one foot
  core/CarryRules.java          what a carry needs to know; GauntFlight (modify: takes these)
  core/Banishment.java          from DagonBanishment, for both great ones; AltarRules, JournalEntry, LongDarkRules (modify)
  worldgen/ModStructures.java, SettingsPlacement.java, SitedJigsawStructure.java (modify)
  world/StructureFinder.java    from TempleFinder, for both; Manors.java, SupperBell.java
  world/PlayerCarry.java        from GauntDirector: carried, grace, the limit on a fall, setting down after logging in
  world/IthaquaDirector.java, WalkerSight.java, WalkerShelter.java, Chill.java, CarryGoal.java
  world/WalkerFightDirector.java, WalkerGround.java, IthaquaEnd.java
  entity/SkyCarrier.java        from NightGauntEntity: flying with a player and letting go
  entity/WalkerGrip.java, WalkerFoot.java, WalkerFace.java, FreshPrint.java
  block/StormCaseBlock.java (and its block entity), WindHarpBlock.java, FrozenFigureBlock.java, PressedSnowBlock.java, LeftPageBlock.java, ColdPlateBlock.java
  item/StormGlassItem.java, StarSpikeItem.java, HomingNeedleItem.java, SlitGogglesItem.java and recipes
  net/WalkerPayload.java, WhiteoutPayload.java
src/client/java/.../client/     WalkerSky, WhiteoutView, WalkerFoot/Face/Grip renderers, FreshPrintRenderer
src/main/resources/             structure/ice_manor/*.nbt, worldgen, tags, loot tables, recipes, advancements, textures, sounds
tools/                          make_ice_manor.py, make_ithaqua_assets.py; the shared scripts (modify)
docs/                           dev/sky-shape-26.4.1.md, art/ice-manor/, art/ithaqua/, playtest-step-9.md, step-9-decisions.md
```

---

### Task 1: How something that large is drawn far off

A trial with a written answer. Its stand-in, a black cross with two red points, goes at the end; the document and its pictures stay.

**Files:**
- Create: `docs/dev/sky-shape-26.4.1.md`, a client test that takes its pictures
- Modify: `docs/dev/api-notes-26.4.1.md`; this plan, where the answer differs

**What reading the game has shown already** (to be confirmed by running it):
- `LevelRenderer.addSkyPass` draws the sky before the land, by `SkyRenderer.render(state, renderPass, fogColor)`: disc, sunrise, then sun, moon and stars at a made-up distance. What is drawn at its end lies behind all land, whatever the view distance, and needs no entity.
- The far plane is at four times the render distance at least. Fabric has `LevelRenderEvents` (`CollectSubmits`, `AfterOpaqueTerrain`, `EndMain` and others) for drawing in the world.
- In rain and snow the game sets the stars' brightness to 0 and greys the sky. It has no fog distance of its own for them.
- `Level.precipitationAt(pos)` is `SNOW` only under the open sky in a cold enough place. `MinecraftServer.setWeatherParameters(clear, rain, raining, thundering)` is what `/weather` calls, for the whole world.

- [ ] **Step 1:** Write the questions into the document, each with room for an answer and a picture: (a) **Drawn in the sky** by a mixin at the end of `SkyRenderer.render`, turned towards a point that the server sent: does land hide him, is he right at every field of view, at render distances 2, 8 and 32, and on a server with view distance 5? (b) **Drawn as a client-only entity** like the stranger, with an own render type without fog: what cuts him off? (c) With the fog of step 5's layers at 24 blocks the whole sky is fog-coloured: how can a faint dark shape still show through it, and how faint may it be to be seen at all by night? (d) Do eyes that are brighter than the fog stay two points on a screen 854 wide? (e) Two clients 60 blocks apart: do both see him in the place the server means? (f) Under water, in the third person, with the game's clouds off?
- [ ] **Step 2:** Answer them with a real client, at default brightness, in snow at night. Wanted is (a): no entity, and never in front of a hill. If (a) fails, take (b), and say here what Task 6 changes.
- [ ] **Step 3:** Write the recipe at the top: the class, the place, the calls, and what failed. Say that shader packs may not show him, and that he can mark all the same, or find a way to tell.
- [ ] **Step 4:** `./gradlew build` passes. Commit: "Find out how to draw something vast in the sky".

### Task 2: Settings and rules

**Files:**
- Create: the four settings groups, `core/WalkerVisit.java`, `WalkerGaze.java`, `Attention.java`, `WalkerFight.java`, `WalkerStep.java`, `src/test/resources/settings-step-8.json`
- Modify: `core/HorrorConfig.java`, `core/SettingsFile.java`, `TestConfigs.java`, `core/DagonBanishment.java` (becomes `Banishment(long until)`, taking the days and not the settings), `core/AltarRules.java` (the days as a parameter)
- Test: `WalkerVisitTest.java`, `WalkerGazeTest.java`, `AttentionTest.java`, `WalkerFightTest.java`, `WalkerStepTest.java` (new), `BanishmentTest`, `AltarRulesTest`, `HorrorConfigTest`, `SettingsFileTest`

**Interfaces:**
- `HorrorConfig` gains `manor`, `ithaqua`, `ithaquaFight` and `starIron`, in this order, at its end, with these prefixes. All settings of the step are made here (default, limits):
- **`manor`:** `manorSpacing` 48 (32..4096 chunks), `manorSeparation` 20 (0..spacing − 1), `manorShare` 1.0 (0..1; 0 means none), `manorVillageDistance` 8 (0..16 chunks; 0 means it does not matter), `manorMaxSlope` 6 (1..32 blocks over the footprint); `manorBellDistance` 2048 (0..8192; 0 means no bell), `manorBellNear` 96 (0..bell distance: nearer than this it is silent), `manorBellMinSeconds` 180, `manorBellMaxSeconds` 420 (10..7200, min no more than max); `manorRadius` 64 (8..128: who is "at the manor"), `manorRelicDays` 20 (0..1000), `manorAttentionPerNight` 1.0 (0..100), `manorAttentionPerMinute` 0.1 (0..100), `manorAttentionRelic` 2.0 (0..100), `manorAttentionFade` 0.5 (0..100 for a night elsewhere), `manorHallBellFrom` 2.0 (0..100).
- **`ithaqua`:**
  - `ithaquaFromStage` 3, `ithaquaHeardFromStage` 2 (1..8, heard no later than from), `ithaquaMinSeconds` 480, `ithaquaMaxSeconds` 1080 (10..72000, min no more than max; seconds of snowy nights in snowy land), `ithaquaAttentionMax` 5.0 (0..100), `ithaquaAttentionHaste` 0.5 (0..10: how much faster for each point)
  - `ithaquaWindSeconds` 20, `ithaquaNameSeconds` 10, `ithaquaWhiteoutSeconds` 10 (each 0..300), `ithaquaStandSeconds` 90 (5..1200), `ithaquaNearDistance` 96 (16..192: who shares a visit), `ithaquaFogDistance` 24 (8..512)
  - `ithaquaSkyDistance` 160 (64..512 blocks from whom he came for), `ithaquaSkyHeight` 112 (16..512: his eyes over the land), `ithaquaRiseAside` 60 (0..170 degrees from the middle of the view)
  - `ithaquaMarkByLook` true, `ithaquaLookAngle` 12 (1..45 degrees), `ithaquaLookSeconds` 1.5 (0.25..60), `ithaquaLookForgive` 0.5 (0..10 seconds taken back for a second), `ithaquaLookGraceSeconds` 2.0 (0..30)
  - `ithaquaMarkedSeconds` 20 (1..600), `ithaquaMarkFadeSeconds` 60 (1..3600), `ithaquaFireRadius` 8 (0..32)
  - `ithaquaCarryMinDistance` 400, `ithaquaCarryMaxDistance` 700 (32..2000, min no more than max), `ithaquaCarrySpeed` 1.5 (0.1..1.7 blocks a tick), `ithaquaCarryHeight` 40 (16..128), `ithaquaDropHeight` 12 (0..19, below the carry height), `ithaquaFallLimit` 7 (0..19 blocks that the fall counts as at most), `ithaquaFallKeeps` 2.0 (0..20 points of health that it leaves)
  - `ithaquaChillSeconds` 60 (0..600), `ithaquaChillEverySeconds` 4 (1..60), `ithaquaChillDamage` 1.0 (0..20), `ithaquaChillKeeps` 6.0 (1..20 points)
  - `ithaquaOldIce` 1 (0..16 in each print), `ithaquaPrintDistance` 24 (4..64: how far off one lies after a visit that took nobody), `ithaquaBanishDays` 30 (0..1000; 0 means he can come again at once), `ithaquaCalmDrain` 0.0 (0..1: the share of the night's drain outdoors in snowy land while he is banished), `ithaquaDarkHaste` 2.0 (1..10)
- **`ithaquaFight`:**
  - `ithaquaFightHealth` 300 (20..5000), `ithaquaFightFriendFactor` 0.5 (0..1), `ithaquaFightRadius` 40 (16..96), `ithaquaFightLeaveSeconds` 30 (5..600: nobody in the open), `ithaquaFightCallsSnow` true, `ithaquaFightNightLeft` 240 (0..600 seconds of night that the harp asks for)
  - `ithaquaFightStepPause` 2.5 (0..60), `ithaquaFightStepWarnSeconds` 1.5 (0.25..10), `ithaquaFightStepRadius` 2.5 (0.5..8), `ithaquaFightStepDamage` 10.0 (0..100), `ithaquaFightStepPush` 1.0 (0..3), `ithaquaFightStandSeconds` 3 (1..60), `ithaquaFightPinSeconds` 2 (0..60), `ithaquaFightThirdHaste` 0.8 (0.25..1)
  - `ithaquaFightStoopSeconds` 8 (1..60), `ithaquaFightEyeFactor` 1.5 (0..10), `ithaquaFightBreathDamage` 2.0 (0..100 a second), `ithaquaFightGaleSeconds` 8 (0..60), `ithaquaFightGalePush` 0.06 (0..0.5 blocks a tick)
  - `ithaquaFightGraspEvery` 12 (1..120), `ithaquaFightGraspSeconds` 5 (1..60), `ithaquaFightGraspHealth` 24 (1..1024), `ithaquaFightThrowDistance` 20 (0..64)
  - `ithaquaFightIronMin` 2, `ithaquaFightIronMax` 4 (0..16, min no more than max), `ithaquaFightExperience` 300 (0..10000)
- **`starIron`:** `starIronSpikeDurability` 60 (1..10000), `starIronSpikeDamage` 9.0 (1..100), `starIronGlassSeconds` 600 (1..100000, of being marked), `starIronGlassFactor` 2.0 (1..10), `starIronGogglesDurability` 300 (1..10000 seconds of whiteout), `starIronGogglesLook` 0.5 (0..1), `starIronGogglesSight` 1.75 (1..10), `starIronScrollSeconds` 120 (0..1800).
- `WalkerVisit.Phase { WIND, NAME, WHITEOUT, STANDING, GOING, GONE }` with `next(phase, ticks, boolean stillSnowyNight, boolean anyoneNear, boolean heardOnly, boolean markedInTheOpen, boolean took, c)`: each lasts its time, STANDING longer while somebody marked is in the open; without snowfall, night or anybody near it is GOING at once; `heardOnly` goes from NAME to GOING. `countdown(attention, dark, c)` gives the ticks that pass in one.
- `WalkerGaze(double looked, boolean marked, double sheltered, int ticksMarked)` with `after(boolean looking, boolean sheltered, boolean fire, boolean glass, boolean goggles, int ticksSinceRisen, c)`. Shelter stops looking from counting; fire does not. `mayTake(...)` is true after `ithaquaMarkedSeconds`, times the glass's factor, in the open and away from fire.
- `Attention`: `afterNight(now, boolean slept, double minutesAwake, boolean atManor, c)`, `afterRelic`, never above the maximum.
- `WalkerFight.State(Phase phase, int ticks, double health, int ticksNobody)` with `Phase { TREADING, STOOPING, GALE, LEAVING, BANISHED, GONE }` and `next(...)`; a third that is used up leads to STOOPING, whose blows may run into the next third but not past it; then GALE, then TREADING. `wound(blow, where, boolean bane, boolean baneFirst, c)`. `WalkerStep.Phase { WARNING, STANDING, LIFTING }`; the first blow of the bane pins once in a step.

- [ ] **Step 1:** Keep the settings file that the finished step 8 writes as `settings-step-8.json`. Unit tests: every default, both limits and each relationship; `SettingsFileTest` reads that file with every old value kept and the new keys last. `WalkerVisitTest`: `fortySecondsOfWarning`, `stageTwoHearsOnly`, `theEndOfTheSnowEndsIt`, `attentionAndDarknessAddUp`. `WalkerGazeTest`: `oneAndAHalfSecondsMark`, **`aGlimpseIsForgiven`** (1 second, then 2 away, then 1), `theFirstSecondsDoNotCount`, `shelterNeverMarks`, `fireDoesNotKeepOneFromBeingMarked`, `sixtySecondsOfShelterInPiecesAreEnough`, `theGlassHalvesIt`, `switchedOffNobodyIsMarked`. `AttentionTest`: a night slept, ten minutes, a night away, both ends. `WalkerFightTest`: each change of phase, `nothingButTheBaneOpensAWound`, `friendsCountHalfAfterTheBane`, `noBlowSkipsAStoop`, `heIsWholeNextTime`. `WalkerStepTest`: `aFootIsPinnedOnce`. `BanishmentTest` keeps every case of `DagonBanishmentTest`.
- [ ] **Step 2:** Run `./gradlew test`; the new tests fail to compile.
- [ ] **Step 3:** Implement. Dagon behaves as before; his tests change in names only.
- [ ] **Step 4:** `./gradlew build` passes.
- [ ] **Step 5:** Commit: "Add the settings and rules for Ithaqua and the ice manor".

### Task 3: The ice manor

**Files:**
- Create: `tools/make_ice_manor.py`, templates, pools, structure, structure set, biome tag `has_ice_manor.json`, loot tables `chests/manor_cellar.json`, `manor_desk.json`, `manor_icehouse.json`, the six blocks with states, models and textures, `docs/art/ice-manor/`
- Modify: step 7's `SettingsPlacement`, `SitedJigsawStructure` and `ModStructures` (a second user: which group, and what makes a site fit), `StructureSurvey.java`, `block/ModBlocks.java`, `item/ModItems.java`, `EldritchHorror.java`, the block tag `minecraft:cannot_support_snow_layer`, `tools/make_item_textures.py`, `en_us.json`, `CREDITS.md`
- Test: `IceManorGameTest.java`, `ManorScene.java` (new), `IceManorAssetsTest.java`

**Interfaces:**
- **The house, one piece, about 35 by 27 and 24 high:** dark spruce over a foot of rough stone, steep roofs of deepslate tiles, a round turret at one corner with **the roof room** at its top. Two floors and a cellar. Snow lies against the north side up to the sills of the upper floor; there one can walk in by a broken window.
  - **Hall:** both doors wide open, with the bolt on the inside and snow blown in over the floor. Nine pegs, nine coats (tanned leather in frames), nine pairs of boots in a row. The bell.
  - **Dining room:** one table, nine places with `cold_plate`, a cake with one slice gone, candles burnt down. Eight chairs pushed back; the ninth is not.
  - **Kitchen:** pots, a cold hearth, one more course ready. **Nursery:** two small beds, and on the sill a row of toys with their faces to the glass.
  - **Study:** books, star maps, a telescope with its cap on. The window is boarded up from the inside. **Bedrooms**, two: beds made.
  - **Roof room:** the boards overhead are broken **outwards**. Under the hole, a ladder to a platform with `wind_harp` on a mast; beside it `storm_case`.
  - **Cellar:** behind a door that can be barred: a bed, a stove, tallies on the wall, the stores, the last page. No window.
- **Round it by jigsaw:** the gate and its avenue, a sledge shed with nine empty dog leads, an ice house, a woodpile, in two or three variants each. In the yard and up to 48 blocks out **eight `frozen_figure`**, in indoor clothes, each facing the house, none nearer than 12; two of them small. And **two rows of giant footprints**: 7 by 4 each, one block deep, 9 apart, of `pressed_snow`; one row of five begins in the open field and one of three ends before the door.
- `frozen_figure`: two blocks high, one block of the mod with `facing` (16 ways), `pose` (4) and `bowed`. Cannot be broken, pushed or blown up in survival. Bowed or not is looked at on a random tick, so that none needs to tick (until Task 11 never). `pressed_snow` is as firm, and no snow settles on it. Neither drops anything.
- `left_page`: a sheet with `page` 1 to 6; using it shows the page on a screen of the journal's make, and notes it. It stays. Until Task 12 it shows its number.
- `storm_case`: the manor's anchor, a point of interest like the temple's altar, with the saved `taken_at` and `look` (`FULL`, `EMPTY`, `SHUT`) by `AltarRules`. Used while full, it gives one `storm_glass` (made here without a use) to whoever used it, first noting the time.
- `cold_plate`: four dishes, frozen to the plate. It can be broken, and gives nothing. Everything else in the house is the game's own blocks, and can be taken or built over.
- Site: the three biomes, level to `manorMaxSlope` over nine points, no water under it, no village within `manorVillageDistance`. `terrain_adaptation` as step 7's document says for a house on a surface. `spawn_overrides`: no monster and no beast in the whole box. Light: none but from the windows; say in the report what the game's own rules would otherwise let in.
- Loot, worth the trip: in the cellar coal, logs, bread, candles, leather clothing, iron, a few diamonds, a saddle; in the study a spyglass, maps, books, one enchanted; in the ice house packed and blue ice and frozen meat. Nothing that the relic or the bane is made of.

- [ ] **Step 1:** Assets test: each template parses and holds only blocks that exist; exactly one case, one harp, one bell in the house, nine plates, eight figures, six pages with each number once; every figure's facing is within 12 degrees of the door from every variant and rotation; nothing stands over the platform; every jigsaw finds a partner. Game tests: `theManorIsBuiltAsDrawn`, `everyRotationAndVariantJoins`, `everyRoomCanBeReached` (on foot, from the hall and from the drift), `figuresAndPrintsCannotBeBroken` (hand, blast, piston, fire, water, snowfall of 20,000 random ticks), `snowDoesNotFillAPrint`, `noMonsterAppearsThere` (a hundred nights of spawning attempts), `theGlassIsTakenOnceAndOnlyOnce` (two in one tick; full pockets; the server stopped after it), `theCaseFillsAfterItsDays`, `aPageStays`. Survey over 50 seeds: `onlyInTheThreeBiomes`, `noneByAVillage`, `manorsAreAsRareAsWanted`: **from a random place in snowy land half are nearer than 1,800 blocks and nine in ten within `manorBellDistance`; on average no more than one to 2 square kilometres of snowy land.** Set `manorSpacing` by it and say so here.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. The script draws the house from walls, floors, roofs and rooms as functions with a fixed seed. Look at plan, sections and views from `render_structure.py` before the game.
- [ ] **Step 4:** `./gradlew build` passes, and the mod starts on a dedicated server. Real client in a normal world: three manors by `/locate` on different seeds; take `in-game-front.png`, `in-game-drift.png`, `in-game-supper.png`, `in-game-figures.png` (at night, from a window), `in-game-prints.png`, `in-game-roof-room.png`, `in-game-cellar.png`. Look for floating corners, buried doors and figures in the ground. `README.md` calls it a proposal and has the plan beside the pictures. Report the time to make a chunk with a manor, and one without.
- [ ] **Step 5:** Commit: "Build the ice manor".

### Task 4: The bell, and what staying there does

**Files:**
- Create: `world/StructureFinder.java` (out of `TempleFinder`, which becomes a thin user), `world/Manors.java`, `world/SupperBell.java`, sounds `supper_bell`, `hall_bell`
- Modify: `EldritchHorror.java`, `world/NightTracker.java` (tells when a night ends and how it was spent), `world/PlayerHorror.java` or an attachment beside it, `block/StormCaseBlock.java`, `command/EldritchCommand.java`, `sound/ModSounds.java`, `sounds.json`, `tools/make_placeholder_sounds.py`, `en_us.json`, `CREDITS.md`, `GameTestSetup`
- Test: `SupperBellGameTest.java`, `ManorAttentionGameTest.java` (new), `TempleFinderGameTest` unchanged, `CommandGameTest`

**Interfaces:**
- `StructureFinder.ask(ServerLevel, Key structure, BlockPos from, double distance, c)`: as `TempleFinder.ask`, with the two squares a tick shared by all who ask.
- `SupperBell`: for each player in survival or adventure for whom `level.precipitationAt` at their own column's top is `SNOW`, by day or night: a countdown between the limits; then the nearest manor is asked, and one or two strokes are played to that player alone, 24 blocks off in one of the sixteen directions of `IdolBearing`, softer the farther it is. Nearer than `manorBellNear`, on Peaceful and while he is banished: silence.
- `Manors.nearest(ServerLevel, Vec3, double radius)` (points of interest, loaded land only), `isAt(ServerPlayer, c)` within `manorRadius` of a case. It works for one made by `/place`, for which no bell rings; the notes say so.
- Attention is saved for each player, optional, kept on death. It is worked out when a night ends, by where the bed was and how long the player was at a manor that night, and at once when the glass is taken. From `manorHallBellFrom` on, `hall_bell` rings once at dusk from the hall's bell for a player who is at the manor, if one of the game's bells is within 32 blocks of the case.
- Commands, operators only: `/eldritch manor <player>` (`Nearest manor to <name>: <x> <z>, <n> blocks`, or `No manor near <name>`), `/eldritch ithaqua attention <player> <value>`. `/eldritch status` gains the attention.

- [ ] **Step 1:** Game tests: `theBellComesFromTheManorsSide` (each of the sixteen), `onlyInFallingSnow` (rain in warm land and a clear night: none), `itIsSilentNearby`, `onlyTheOneWhoIsDueHears`, `onlyABearingIsSent` (the packet's place is always 24 blocks off), `asksWithoutMakingLand`, `withoutManorsNoBell`; attention: `aNightSleptThereCounts`, `tenMinutesAwakeCount`, `sleptThroughIsCountedOnce`, `aNightElsewhereTakesItBack`, **`whoSleepsElsewhereHasNone`** (two friends), `aVisitByDayIsFree`, `takingTheGlassCounts`, `itIsKeptOnDeathAndSaving`, `aPlayerFromStepEightHasNone`, `theHallBellWarns` and `notBefore`; both commands and their refusal to others.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. No sound made by a program stays for good: ask in the report for CC0 recordings of a small hand bell outdoors.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. Real client and normal world: from 1,500 blocks away follow the bell alone to a manor; report how often it rang, how long it took, and the way made against the straight line.
- [ ] **Step 5:** Commit: "Ring the supper bell".

### Task 5: One way of carrying a player

Nothing in the game changes in this task.

**Files:**
- Create: `core/CarryRules.java`, `entity/SkyCarrier.java`, `world/PlayerCarry.java`
- Modify: `core/GauntFlight.java`, `entity/GauntCarry.java` (becomes `SkyCarry`), `entity/NightGauntEntity.java`, `world/GauntDirector.java`, and whoever asks `GauntDirector.isCarried`
- Test: `NightGauntGameTest`, `GauntDirectorGameTest`, `GauntFlightTest`, `GauntDropPointGameTest` with every assertion they have; `SkyCarrierGameTest.java` (new)

**Interfaces:**
- `CarryRules(double speed, int height, int dropHeight, int turnBackFactor, double releaseDamage, int fallLimit, double fallKeeps)`; `GauntFlight.next`, `turnsBack` and `plan` take these, and the two distances, in place of the settings. `CarryRules.ofGaunt(c)` gives what holds now, with its carry height as limit and nothing kept.
- `SkyCarrier`, abstract: what `NightGauntEntity` has for carrying (from taking hold to letting go, flying round and over things, the world's border, waiting for land that loads, a rider who cannot sneak off, not being saved). Left to the class under it: the rules, the course, `isLandingWanted(x, y, z)` beside `GauntDropPoint.isSafeBelow`, and `onLetGo(player)`.
- `PlayerCarry`: `isCarried(player)` (in any `SkyCarrier`), `onTaken`, `onReleased(player, rules, graceSeconds)`, the limit on a fall, and setting down whoever left the game in a grip. It keeps the saved keys `carried_by_gaunt`, `gaunt_fall_limit` and adds `carry_fall_keeps`. `easeLanding` leaves at least that much health.
- So everything that leaves a carried player alone (the kraken, the stranger, Dagon, the web) does so for both.

- [ ] **Step 1:** Write down the names and number of all tests of night-gaunts. New tests, with a small carrier of the test's own: `landsOnlyWhereItsClassWants`, `theFallLeavesWhatItMust`, `highAboveItWaitsForLandThatLoads`, `everyoneWhoAsksKnowsACarry` (kraken, stranger, Dagon's hand, night-gaunt), `aPlayerSavedInAGripByStepEightIsSetDown`.
- [ ] **Step 2:** Run; the new ones fail to compile.
- [ ] **Step 3:** Implement by moving code, not by writing it anew.
- [ ] **Step 4:** `./gradlew build` passes, with every old test there and unchanged but for names; run `runGameTest` ten more times.
- [ ] **Step 5:** Commit: "Take carrying out of the night-gaunt".

### Task 6: Ithaqua's look

**Files:**
- Create: `tools/make_ithaqua_assets.py`, generated models, animations and textures, `net/WalkerPayload.java`, client `WalkerSky.java`, `entity/WalkerFoot.java`, `WalkerFace.java`, `WalkerGrip.java`, `FreshPrint.java` (bodies without a will) and their renderers, `docs/art/ithaqua/` with `README.md`
- Modify: `entity/ModEntities.java`, client entry point and mixin list, `tools/render_creature.py`, `en_us.json`, `CREDITS.md`
- Test: `IthaquaAssetsTest.java`, `WalkerSkyTest.java`, `WalkerBodiesGameTest.java` (new)

**Interfaces:**
- **Three proposals, drawn with the script before anything is built** (`concepts.png`: each against a snowing night sky over a manor and a wood, with a player for scale). **A, the Walker** (proposed): a man-shape drawn out far too long, thin as a mast, arms to the knees, its edges torn off by the wind, and no face but the two stars. **B, the Antlered Storm:** broad shoulders of cloud and a crown of bare branches, and below the waist only driven snow. **C, the Tall Absence:** no body at all, but a man-shaped place in which it does not snow, with two red stars in it. Build A, so that the sky shape, face, hand and foot can be changed for those of another.
- `WalkerPayload(action, Vec3 eyes, float height, float brightness, int fadeTicks)`, actions `RISE`, `MOVE`, `FADE`. `WalkerSky` draws him by Task 1's recipe: always turned to the viewer, his feet lost behind the land, swaying slowly, fading in over 3 seconds and never popping up. `brightness` is his eyes', and grows with that one player's looking. Nobody else is sent theirs.
- **Near:** `WalkerFoot`: a bare foot 7 long and 4 wide, and a shin that rises 24 blocks and fades into the snow. `WalkerFace`: 6 high, hanging on a neck out of the whiteout, with two eyes that are each 1 wide. `WalkerGrip`: a hand of driven snow round the carried player, with holes enough for them to see out. `FreshPrint`: a pressed shape on the snow with a pale rim, drawn flat, that follows the ground.
- All four: `noSummon`, never saved as `NightGauntEntity` is not, without collision, not pushed, leashed or named. A foot is hit as a box of 3.5 by 3 at the ankle, the face as one of 3 round its eyes.
- Animations: foot `press`, `stand`, `pinned`, `lift`; face `stoop`, `breathe`, `hurt`, `rise`, `banished`; grip `close`, `carry`, `open`.

- [ ] **Step 1:** Assets test: files parse; exactly these animations, each naming only bones that there are; in `stand` the sole lies on the ground to within 0.1; in `stoop` at its lowest both eyes are between 1.5 and 4 blocks over the snow; the boxes that are hit hold the ankle and both eyes; every face is painted. `WalkerSkyTest`: the direction for a viewer in any place; fading without a jump; forgotten on disconnect and in another dimension; absurd values clamped. Game tests: `theyAreNeverSaved`, `nothingCollidesWithThem`, `onlyAnkleAndEyesAreHit`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Write the script, the payload and the renderers. Draw `views.png`, `foot.png`, `face.png`, `grip.png`, `scale.png` (beside the manor, Dagon and the kraken); look at each.
- [ ] **Step 4:** `./gradlew build` passes. Real client in a snowing night: `in-game-sky.png` over a wood, `in-game-window.png` from the manor's dining room, `in-game-whiteout.png` at 24 blocks of fog, `in-game-foot.png`, `in-game-face.png`, `in-game-grip.png` from inside. He must be found within a second by somebody who looks the right way, and missed by somebody who does not. `README.md` asks which of the three.
- [ ] **Step 5:** Commit: "Draw Ithaqua".

### Task 7: The wind, the name and the mark

**Files:**
- Create: `world/IthaquaDirector.java`, `world/WalkerSight.java`, `world/WalkerShelter.java`, `net/WhiteoutPayload.java`, client `WhiteoutView.java`, sounds `walker_wind`, `walker_name`, `walker_still`, `walker_tread`
- Modify: client `LongDarkView.java` and its mixin (the nearer fog of the two holds), `world/SanityTicker.java`, `world/WorldHorror.java` (nothing yet but the place for it), `EldritchHorror.java`, `world/GauntDirector.java`, `world/StrangerDirector.java`, `command/EldritchCommand.java`, the usual lists of sounds, texts and credits, `GameTestSetup`
- Test: `IthaquaVisitGameTest.java`, `IthaquaMarkGameTest.java`, `WalkerScene.java` (new: a snowy field made with `FillBiomeCommand.fill`, a hut, night and snowfall, all put back), `WhiteoutViewTest.java`, `CommandGameTest`

**Interfaces:**
- **The countdown**, for each player, saved: runs while it is night in the Overworld and the top of their column is in falling snow, whether they are in a house or outside, but not while `NightTracker.isUnderground`. It runs faster by attention and in a dark night. Due, it waits while any visit is on, he is banished, the screecher's visit is near, the player is carried, or `SleepwalkDirector.isInGrace`. The stage is the group's.
- **The visit** is in memory only, one in the world, round the player it began with, for all players in the Overworld within `ithaquaNearDistance` of them and in snowy land. WIND: `walker_wind`, and the snow drives sideways (the client's own particles). NAME: `walker_name` from behind each, and their own name over the hotbar. WHITEOUT: `WhiteoutPayload(distance, wind, fadeTicks)`, full under the open sky and none under a roof, by step 5's rule. STANDING: his place is `ithaquaSkyDistance` from the one he came for, on loaded or unloaded land alike, at a bearing at least `ithaquaRiseAside` from the middle of that player's view, and as far as can be from others'. He moves round slowly, at most 10 degrees in the whole visit.
- **Looking** (`WalkerSight.isLookingAt`): the angle between the look direction and the eyes' point, as `StrangerDirector.isLookingAt` does it, moved to a place that both use; and a clear line (`ClipContext.Block.VISUAL`) through loaded land. What lies in land that is not loaded does not hide him, as the client does not see it either. Judged each tick.
- `WalkerShelter.isSheltered`: no open sky (`NightTracker.hasOpenSky`), or anything solid in the column above, so glass counts. `isByFire`: fire or a lit campfire within `ithaquaFireRadius`, looked for once a second in loaded land.
- **Who can be marked:** alive, survival or adventure, own stage at least `ithaquaFromStage`, in snowy land in the open, not carried or in a grace of step 6. The mark is saved for the player with its time of shelter; `walker_tread` comes nearer behind a marked one in the open, and stops in shelter. That is the whole sign of it, with one line as it takes hold, **"It has seen you look."**, and one as it goes, **"The wind has lost your name."**
- The mark is saved with the index of its night, so that one who logs in on another day has none. While a marked player is in the open, the visit does not end until he has taken somebody or they are in shelter.
- **Beds** work as ever, but not for a marked player or in the fight: **"Something has your name. You cannot sleep."** With everybody asleep the visit ends with the night.
- Seeing him wears on the mind as any horror does, through a window too. Night-gaunts begin no hunt and the stranger no sighting for anyone in a visit.
- Commands: `/eldritch ithaqua come <player>` (at night only; such a visit goes on without snow, and the weather is not changed; replies `Ithaqua comes for <name>` or `Ithaqua cannot come to <name>`), `end`, `mark <player>`, `unmark <player>`, `status` (phase, who is near, looked and marked times, countdown, attention).

- [ ] **Step 1:** Game tests, visit: `onlyInSnowAtNight` (rain, day, clear sky, warm land, Nether, Peaceful: none), `theWarningLastsItsTime`, `stageTwoHearsTheNameOnly`, `eachHearsTheirOwnName` (packets of two players), `theWhiteoutIsNotInTheHouse`, `heRisesAside` (40 directions of view), `theEndOfTheSnowEndsIt`, `oneVisitAtATime`, `heWaitsForTheScreecher`, `aHouseDoesNotKeepHimAway` (he comes, and can do nothing), `attentionBringsHimSooner`, `noEntityIsMade`. Mark: `lookingMarks`, `lookingAheadAndDownDoesNot` (walking a minute in every direction, pitch 20 up to 90 down), **`underARoofOneMayLook`** (planks, leaves, glass, a window), `notThroughAHill`, `aGlimpseIsForgiven`, `aFriendsLookingIsTheirs`, `aNewcomerIsNotMarked`, `creativeAndSpectatorsAreNot`, `onlyTheHeadTheServerKnowsCounts` (a late client: no more than one tick's worth for a jump), `switchedOffNobodyIsMarked`; losing it: `roofAndFireBothCount`, `torchesDoNot`, `sunriseEndsIt`, `deathEndsIt`, `loggingOutDoesNot`; `aMarkedPlayerCannotSleep`, `anotherMayAndEndsIt`. `WhiteoutViewTest`: the nearer of two fogs, goggles, no jump, forgotten on disconnect. The commands and their refusal to others.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` ten more times. Real client with 200 ms on the connection: one whole visit in the open with the eyes down, one from a window, one with a look. Report how the 12 degrees feel against the size of him on the screen, and change `ithaquaLookAngle` if the look starts to count where he is no longer in the middle third.
- [ ] **Step 5:** Commit: "Let the wind call names".

### Task 8: Taken, and set down in the cold

**Files:**
- Create: `world/CarryGoal.java`, `world/Chill.java`, damage type `walker_chill.json`, item `old_ice`, sounds `walker_take`, `walker_drop`
- Modify: `entity/WalkerGrip.java` (a `SkyCarrier`), `entity/FreshPrint.java`, `world/IthaquaDirector.java`, `world/PlayerCarry.java`, `item/ModItems.java`, `command/EldritchCommand.java`, the usual lists
- Test: `IthaquaCarryGameTest.java`, `ChillGameTest.java` (new), `CrossFeatureGameTest`

**Interfaces:**
- When `WalkerGaze.mayTake` holds and nothing solid is overhead: the wind stops for a second, `WalkerGrip` closes round the player, and they rise. Whoever rides is taken off their mount, which stays.
- `CarryGoal.find(ServerLevel, Vec3 from, c)`: 16 directions by 3 distances between the limits; asks only the generator's own biome source, so that no land is touched, and takes one at random where it says snowy and not sea or river, inside the border; if there is none, the nearest snowy one at half the least distance or more; else back to where they were taken. The grip flies there straight. On the way it lets go by nobody's blows (`releaseDamage` off).
- It comes down where `GauntDropPoint.isSafeBelow` holds, the biome there is snowy, and the ground is solid: no water, and no ice with water below it. It looks on in rings round the goal, up to 64 blocks, and then flies back as a night-gaunt does.
- **The chill** (`Chill.begin(player, c)`), saved: each tick the game's own frost is held just below full, so that it slows and whitens the edge of the screen and does no harm of its own; every `ithaquaChillEverySeconds` it costs `ithaquaChillDamage`, past armour, and never below `ithaquaChillKeeps`. It ends by time, by fire within reach, at once in leather (`canFreeze()`), and by death.
- After a carry the same grace as after a night-gaunt's. His attention and the mark are gone. The visit is over.
- `FreshPrint` with `ithaquaOldIce` in it: where the player was taken, pointing the way he went; where they were set down; and after a visit that reached STANDING and took nobody, one `ithaquaPrintDistance` from the player it came for, in the open on solid ground. Using or walking over the print gives the ice once, to the first who comes. It is gone at sunrise, and whenever its land unloads.
- Friends within `ithaquaNearDistance` see the grip and the player rise into the snow, hear that player's name called once from above, and keep whatever marks they have.
- Commands: `/eldritch ithaqua take <player>`, `/eldritch ithaqua chill <player>`.

- [ ] **Step 1:** Game tests: `theMarkedOneIsTakenAfterTheirTime`, `notUnderARoofNorByAFire`, `steppingOutOfTheHouseIsEnough`, `onlyOneIsTaken`, `aFriendBesideThemStays`; `theGoalIsSnowyLand` (own generator, 200 draws: no chunk made by asking), `aNarrowStripOfSnowIsFound`, `neverOnWaterOrThinIce`, `neverInPowderSnow`, `insideTheBorder`, `overUnloadedLandItWaits`; `theFallCostsTwoHeartsAtMost` and never the last; **`theColdNeverKills`** (from one heart, from twenty, with other harm beside it that is not ours), `fireEndsIt`, `leatherKeepsItOff`, `itIsSavedAndGoesOn`; **`everyUnplannedWayDown`** (logging out, a server stop, death, an operator's teleport, another dimension, a frozen game, a changed difficulty, each on the way up, across and down: on solid ground and free); `aPrintWhereTakenAndWhereDropped`, `aPrintAfterAVisitWithoutATaking`, `itsIceIsGivenOnce`, `goneAtSunrise`, `noBlockIsChanged`; `theKrakenAndTheRestLeaveThemAlone`, `nobodyIsTakenTwiceInAMinute`. Commands.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` ten more times. With a dedicated server, a real client and new land: ten takings; report for each the distance, the seconds in the air, how often it had to wait for land, the server's longest tick, and the health left ten minutes later for a player who at once digs in, and for one who walks. If it waits more than twice in a journey, lower `ithaquaCarrySpeed`.
- [ ] **Step 5:** Commit: "Let Ithaqua take whoever looked".

### Task 9: Storm glass, star-iron and old ice

**Files:**
- Create: `item/StormGlassItem.java`, `StarSpikeItem.java`, `HomingNeedleItem.java`, `SlitGogglesItem.java`, `BreakStormGlassRecipe.java`, `MendStarSpikeRecipe.java`, recipes with their advancements, models, textures, `docs/art/items/` pictures
- Modify: `item/ModItems.java`, item tag `eldritchhorror:banes`, `world/IthaquaDirector.java`, `core/SeaBane.java` only if its hurried-blow rule is shared, client `WhiteoutView.java`, step 4's `item/WardScrollItem.java`, `tools/make_item_textures.py`, `en_us.json`, `CREDITS.md`
- Test: `StarIronGameTest.java` (new), `MoreItemsGameTest`, `ItemAssetsTest`

**Interfaces:**
- `storm_glass`: works in either hand, as decided above, by `starIronGlassFactor`; each second of being marked while it is held costs one of `starIronGlassSeconds`. The snow in it has five heights, by how much of that holder's countdown is left, and stands still while he is banished. `BreakStormGlassRecipe`: an unworn one gives four `star_iron`, a worn one cannot be broken up. Four star-iron round a glass bottle make one.
- `star_spike`, shaped: `II `, `GSI`, ` G ` (I star-iron, G old ice, S iron spear), learned with the first star-iron. A plain thrusting weapon of its own, without the spear's charge; to all others it does an iron sword's harm. Takes no enchantments; no anvil or grindstone mends it. `MendStarSpikeRecipe`: a worn spike and one star-iron give it whole. In `banes`.
- With a spike in either hand one's look does not mark. What it does in place of that is Task 10's.
- `homing_needle` (a compass and one star-iron): points to the holder's own bed or anchor, by the game's own compass model and lodestone component, set anew when used. Without a bed it turns and turns, as the game's does. It is not used up.
- `slit_goggles` (a piece of leather, two old ice, a string; worn on the head, no armour): looking counts `starIronGogglesLook` of its time, the whiteout stands `starIronGogglesSight` times as far off for the wearer, and each second in a whiteout wears them by one.
- **Ward scroll row** (a torn page and old ice): read while marked, or in a visit, the mark is gone and he cannot mark the reader for `starIronScrollSeconds`. He does not leave. Kept if there is neither.
- Tooltips say in plain words what each is for, and of star-iron and old ice every use, without numbers. The spike's says: "While you hold this you may look."

- [ ] **Step 1:** Game tests: `theGlassHalvesTheMark` and `delaysHisHand`, `itsSnowStandsByHisCountdown`, `itWearsOnlyWhileMarked`, `aGlassBreaksIntoFour`, `aWornOneIsNotBrokenUp`, `fourMakeOneAgain`; `theSpikeKeepsTheMarkAway` (in each hand, and not in the pocket), `onlyStarIronMendsIt`, `nothingEnchantsIt`, `toOthersItIsPlain`; `theNeedlePointsToOnesOwnBed` (two players, one needle; another dimension; a broken bed); `gogglesHalveTheLook`, `andWidenTheView`, `andWearOut`; `theScrollTakesTheMark`, `isKeptWithoutOne`, `aLastingOneCountsItsReadings`; recipes and unlocks; all banes are in the tag; step 8's `noMaterialHasOnlyOneUse` with both new ones.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. Check that neither recipe's shape is one of the game's.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. Icons and `in-game-glass.png`; `README.md` calls them proposals.
- [ ] **Step 5:** Commit: "Make the bane from star-iron and old ice".

### Task 10: The fight

**Files:**
- Create: `world/WalkerFightDirector.java`, `world/WalkerGround.java`, damage types `walker_step.json`, `walker_breath.json`, sounds `walker_step`, `walker_stoop`, `walker_gale`, `walker_hurt`, `walker_dull`
- Modify: item tag `ithaqua_bane`, `world/IthaquaDirector.java`, `block/WindHarpBlock.java`, `entity/WalkerFoot.java`, `WalkerFace.java`, `WalkerGrip.java`, `command/EldritchCommand.java`, the usual lists
- Test: `WalkerFightGameTest.java`, `WalkerFightMultiplayerGameTest.java` (new), `CommandGameTest`

**Interfaces:**
- **Beginning.** (a) In STANDING, somebody in the open who holds a bane of his (item tag `ithaqua_bane`, holding the spike alone) looks at him for `ithaquaLookSeconds`: **"He has seen what you hold."** (b) The harp, used with the spike by night, under the open sky, with at least `ithaquaFightNightLeft` of the night left: if `ithaquaFightCallsSnow` is on, it starts to snow; then come the forty seconds of any visit, and he comes down without having to be looked at. Otherwise it gives one dull note and nothing happens: by day, on Peaceful, while banished or abroad, without falling snow if the setting is off. The stage does not matter here. By any other item the harp only sounds.
- **The storm is held:** while the fight lasts the weather is kept from ending, for the whole world, by lengthening its time and never by more than a minute. At the end it is given back with the time it had left, or a minute of snow if the harp made it. With the game rule for weather off, nothing is changed.
- **Where:** round the place where it began, `ithaquaFightRadius`. Taking part: whoever is within it. **Nobody can be marked in the fight**, and any mark of theirs is gone.
- **TREADING:** each step goes for a player in the open, holders of the bane first and newcomers (own stage below `ithaquaFromStage`) only if they struck him. `WalkerGround.footing(level, at)`: the nearest place within 6 blocks that is loaded, under the open sky, level to 2 blocks over 3 by 3; he stands on whatever is there, a player's wall too, and changes none of it. A ring for `ithaquaFightStepWarnSeconds`; then whoever is within `ithaquaFightStepRadius` and not under a roof takes `ithaquaFightStepDamage`, which armour lessens, and a push. Then the foot stands.
- **STOOPING:** `WalkerFace` comes down within 8 blocks of the holder of the bane, over a place where its eyes can be reached. Its breath, in a cone of 60 degrees and 10 long, does `ithaquaFightBreathDamage` and chills; it turns no faster than one can walk round it. Walls stop it. Looking at the eyes without a bane in hand chills too.
- **GALE:** everyone in the open is pushed from the middle by `ithaquaFightGalePush`, not if something solid stands within 2 blocks to windward. It pushes nobody over the edge of a fall of more than 8 blocks.
- **The hand**, in the last third every `ithaquaFightGraspEvery` seconds, and in any third for whoever stands where no foot finds a place for two steps: `WalkerGrip` with rules of its own lifts one player to 10 blocks over the ground. Blows by them and by friends open it at `ithaquaFightGraspHealth`; after `ithaquaFightGraspSeconds` it throws them no farther than `ithaquaFightThrowDistance`, to safe ground. Fall and limits as in Task 8.
- **Wounds** by `WalkerFight.wound`, one blow in the game's usual pause between blows; the spike's wear is one for each blow that lands. A blow that does nothing sounds `walker_dull`.
- **Ends:** health 0; sunrise; nobody alive in the open for `ithaquaFightLeaveSeconds`, or nobody at all within the radius; Peaceful; the land unloads; the server stops. In all but the first he leaves, whole again, and nobody is taken.
- Commands: `/eldritch ithaqua fight <player>`, `/eldritch ithaqua health <value>`.

- [ ] **Step 1:** Game tests: `aLookWithTheSpikeBringsHimDown`, `withoutItOneIsMarked`, `theHarpBringsSnowAndHim` and each refusal of the harp, `aFriendWithoutASpikeBesideTheHolder`; `aStepWarnsAndMissesWhoMoves`, `itHitsWhoStaysStill`, `notUnderARoof`, `aPinnedFootStandsLonger`, `aFootFindsGroundInAWood` and on a slope; `heStoopsAtEachThird`, `theEyesCanBeReached` (on a field, by the manor's wall, on a slope), `theBreathIsStoppedByAWall`, `theGaleIsStoppedByAWall`, `andThrowsNobodyOffACliff`; `aFistIsOpenedByBlows` (own, a friend's, an arrow), `aThrownPlayerLives`, `aPillarIsNoRefuge`; `nothingButTheBaneHurtsHim` (every weapon of the game and the mod, TNT, `/damage` by a player), `friendsHelpOnlyAfterIt`; **`breaksNothing`** (a house, a garden, torches, and the manor with its figures, after whole fights); `nobodyIsMarkedOrCarriedOff`; `hidingIndoorsEndsIt`; **`everyEndOfTheFight`** (each end above, and the weather, the fog, every entity and every mark after it); `theWeatherIsGivenBack`; `aDeadPlayerComesBackAndMayGoOn`, `aNewcomerIsTroddenOnOnlyAfterTheyStruck`, `twoHoldersOneFight`. Commands.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` ten more times. **The report gives these measured figures:** seconds, steps, blows, wear and health lost in each third for one player in iron, one in the best armour, two and four with one spike. They must show: nobody in plain iron wins alone without healing; one well prepared wins in two and a half to four minutes; four do not take less than 75 seconds; one new spike is enough, and two thirds of it at most are used. If not, change `ithaquaFightHealth`, `ithaquaFightFriendFactor` or `starIronSpikeDamage`, and report old and new. Report the server's time per tick, and the client's frame time with foot, face and whiteout.
- [ ] **Step 5:** Commit: "Let Ithaqua come down".

### Task 11: Banished

**Files:**
- Create: `world/IthaquaEnd.java`, `advancement/banish_ithaqua.json`
- Modify: `world/WorldHorror.java`, `IthaquaDirector.java`, `WalkerFightDirector.java`, `SupperBell.java`, `Manors.java`, `world/SanityTicker.java`, `core/SanityInputs.java`, `core/SanityModel.java`, `block/FrozenFigureBlock.java`, `command/EldritchCommand.java`, `en_us.json`, `WorldState.java`
- Test: `IthaquaBanishedGameTest.java` (new), `SanityModelTest`, `WorldHorrorGameTest`, `CommandGameTest`

**Interfaces:**
- `WorldHorror` saves the optional field `ithaqua` (`banished_until`, `last_return`, in game time), by `Banishment`, apart from Dagon's. `IthaquaDirector.isBanished(server)`, `daysLeft(server)`, `banish(server)`, `bringBack(server)`.
- At health 0 the two stars go out, the shape is blown away from below, and the snow stops within ten seconds, for the storm was his. The banishment is written first. Then `star_iron` between the limits, once for the world, and the experience lie where he stood. Whoever struck him or was struck in the fight and is in the game gets the advancement. Every player's mark and attention are gone; for one who is not there, at the next login, by comparing `last banished` with a saved note.
- While banished: no visit and no countdown, no bell; attention does not grow; out of doors by night in snowy land the night's drain is `ithaquaCalmDrain` of itself, other drains as ever; storm glasses stand still; figures turn from the house and bow, each at its next random tick. The case still fills after its days.
- When he returns, by time, by command or by a lowered setting: countdowns are drawn anew, figures look at the house again. Nobody is told.
- Commands: `/eldritch ithaqua banish` (without a fight or drops), `/eldritch ithaqua return`. `status` gains the days left.

- [ ] **Step 1:** Game tests: `hisFallIsTheSameForAll` (two strike in one tick: one banishment, drops once), `snowNightsAreCalm` (drain, visits, bell), `otherHuntersStillCome`, `theManorDrawsNothing`, `theFiguresBow` and `lookUpAgain`, `marksAndAttentionAreGone` (also for who was logged out), `heReturnsAfterHisDays`, `sleepingDoesNotShortenIt`, `aShorterSettingBringsHimBackSooner`, `dagonsIsNotTouched`, `itSurvivesSavingAndACrash`, `aWorldFromStepEightHasHimThere`. **`thereIsAlwaysAnotherWay`**: the glass burnt; the spike broken with him at one blow's health; the star-iron spent on needles; the old ice spent on goggles; the manor lost: in each, name and test the next step that leads back to a fight. Commands.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. Real client: `in-game-banished.png`, and `docs/art/ice-manor/in-game-bowed.png`.
- [ ] **Step 5:** Commit: "Banish Ithaqua for a long time".

### Task 12: What is written about it

**Files:**
- Modify: `core/JournalEntry.java`, `world/Journals.java`, `world/IthaquaDirector.java`, `block/LeftPageBlock.java`, client `JournalScreen.java` (only if its order is not read from `JournalEntry.all()`), `en_us.json`
- Test: `JournalEntryTest`, `JournalPagesTest`, `JournalGameTest`, `IceManorGameTest`

**Interfaces:**
- `ithaqua.met` (when he was really seen, through a window too, or one was taken) and `ithaqua.known` (on opening the journal with a storm glass, star-iron or old ice in hand), one spread after the other creatures; `manor.1` to `manor.6`, noted when read at the sheet, in the order of the rooms: hall, dining room, nursery, study, roof room, cellar.
- **Draft texts, for Levi's review:**

| Entry | Text |
| --- | --- |
| `ithaqua.met` | First the wind, then my name in it, then no wind at all. Something stood over the wood as a mast stands over a boat. It has two red stars where one would look. I looked at my boots until morning. |
| `ithaqua.known` | It is the looking that he follows. A roof or an open fire, and he loses the thread of you. The glass from the house wearies him sooner. Break it: three parts of that iron, old ice from his own footprint, and a spear, and you may lift your eyes. He goes on two feet like anyone. Nail one down. |
| `manor.1` | First snow. I have had the harp put up on the roof, as the wind here has a low note in it, and I should like to write it down. |
| `manor.2` | It is not the wind's note. It comes when the wind is still. Tonight I answered it, and it came nearer, to hear. |
| `manor.3` | Something has walked from the lake to the gate. Five steps, and then none. The children took their sledge down into one of them. |
| `manor.4` | Clara has seen him. She says only that he is tall, and that it is rude of us to sit with the curtains drawn. |
| `manor.5` | One looks up because one is called. That is the whole of it. I made the iron sing, and he thinks that we are singing. |
| `manor.6` | We were nine at supper. They got up one after the other, as one does for a guest, and drew the bolt. I kept my eyes on my plate. They are all still out there. They are all looking at me. |

- [ ] **Step 1:** Tests: ids are unique, each has its text and its place, and the old ones keep theirs before the new; `JournalPagesTest` at every GUI scale for the longest; `seeingHimNotesTheFirstHalf`, `hisIronOrIceTeachesTheSecond`, `aSheetIsNotedForEachWhoReads`, `theStrangerNeverLeavesTheOwnersPages` (300 draws), `aJournalFromStepEightKeepsItsEntries`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. Nothing in the texts is a number that is a setting; that nine and eight and five agree with the template is a test.
- [ ] **Step 4:** `./gradlew build` passes. Real client: `docs/art/journal/in-game-ithaqua.png` at GUI scales 2 and 4; no line is cut off.
- [ ] **Step 5:** Commit: "Write the owner's pages".

### Task 13: Together with everything else

**Files:**
- Modify: `core/LongDarkRules.java`, `world/IthaquaDirector.java`, `world/SleepwalkDirector.java`, and whichever director a test below finds wanting; `sound/ModSounds.java`, `sounds.json`, `CREDITS.md`
- Test: `CrossFeatureGameTest`, `LongDarkRulesTest`, `LongDarkCreaturesGameTest`, `SoundFilesTest`

**Interfaces:**
- **The Long Dark:** in a dark night his countdown runs `ithaquaDarkHaste` times as fast, and that is all: warning, look and mark keep their times, which are the fair part. In the calm it runs at step 5's `calmPace`. Whichever fog is nearer holds. A banishment holds through the season. In a dark night that cannot be slept away a marked player still loses the mark by shelter.
- **The rest, guarded by tests:** the steadying draught halves what seeing him costs; the gaunt cloak slows a fall from his hand as any other; ink flask, sea idol, warding lantern and the other scrolls do nothing to him; no screecher's visit begins for someone in his fight; a night-gaunt never takes whom he marked while he stands; ghouls come and go as ever, and not into the manor's cellar, whose floor is built; the player's sleepwalk does not lead anyone at the manor out of doors in a visit; sleepwalkers of a snowy village near by are neither marked nor trodden on.
- **Sounds:** look for three CC0 recordings each for `walker_wind`, `walker_name`, `walker_tread` and `supper_bell`: wind in wires, a bowed cable, a glacier, breath on a cold window, steps in deep snow slowed down. **No voice made by a program.** Leave the candidates in the scratchpad for Levi with their pages, and name the paths in the report. Until he has picked, the script's placeholders stay.

- [ ] **Step 1:** Game tests, one for each line above, among them `theDarkBringsHimSoonerButWarnsAsLong`, `theNearerFogHolds`, `theDraughtHelps`, `theCloakWorks`, `noOtherHunterStartsInHisFight`, `ghoulsStayOutOfTheCellar`, `villagersAreLeftAlone`, `dagonAndHeAtOnce` (both abroad in one world, each with its own players). `aWholeStory`: a bell, the manor, the glass, a night slept, a visit from a window, a look, a taking, old ice, the spike, the harp, a fight, a banishment and his return, with two players; at its end the world's state is as at its start.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` ten more times.
- [ ] **Step 5:** Commit: "Fit Ithaqua in with the rest".

### Task 14: Playtest notes and the full check

**Files:**
- Create: `docs/playtest-step-9.md`, `docs/step-9-decisions.md`
- Modify: `README.md`, `docs/superpowers/specs/2027-01-01-eldritch-horror-mod-design.md` (5.4, 5.6, 5.12, 5.18 and section 6: what is built), `docs/dev/api-notes-26.4.1.md`, `docs/dev/structures-26.4.1.md`, earlier decisions files where something is now answered

- [ ] **Step 1:** Write `docs/playtest-step-9.md` in the shape of `docs/playtest-step-8.md`: what is new; a walkthrough with the real commands and replies (the bell in the snow and `/eldritch manor @s`; the house room by room; `/weather rain` and `/time set night`, then `/eldritch ithaqua come @s`, once from the dining room window, once outside with the eyes down, once looking; losing a mark by a campfire and in a hut; being taken, and the way home with a needle; a fresh footprint; glass, spike and goggles; the harp; the three thirds; a calm snow night; `/eldritch ithaqua return`; two players, one marked); what to bring for a first try; a block of settings for a quick look (`manorSpacing` 32, `ithaquaMinSeconds` 30, `ithaquaMaxSeconds` 60, `ithaquaFightHealth` 90, `ithaquaBanishDays` 1); every step-9 setting with default and limits read from `core/settings/`; the measured figures of Tasks 1, 3, 4, 8 and 10; what was not verified. Say plainly that **only land that nobody has been to yet has manors**, how to place one in an old world and that no bell rings for it, that the harp changes the weather for everyone, that **`ithaquaMarkByLook` false** is there for anyone to whom the looking seems unfair, and what shader packs do to him.
- [ ] **Step 2:** Write `docs/step-9-decisions.md` in the shape of `docs/step-3-decisions.md`: questions waiting for Levi, first of all **which of the three looks he gets**; then the manor's look; how rare it is and whether the bell leads there too easily; whether the looking is fair; that one may look from a window; that the name is written and not spoken; whether 400 to 700 blocks are far enough or too far; how hard the cold is; that he comes from stage 3; how quickly living in the manor is punished; the fight's length alone and with friends; the harp and the weather; what becomes of the figures; the sounds, with candidates; the texts. Then every decision from this plan and from the work with what it costs if wrong, the answer of Task 1 in three sentences, known small things, not verified. In the earlier files and the design, mark as built what now is.
- [ ] **Step 3:** `./gradlew clean build`, then `./gradlew runGameTest` twenty times in a loop that stops on the first failure. A failure is diagnosed, not rerun past. Start the built jar once on a dedicated server with a settings file and a world from step 8: the old keys are unchanged and in order, the world loads, its explored land is as it was, a night-gaunt still carries, Dagon's banishment still runs, and a manor is found in new land. Play the whole story once on that server with two clients, by commands where a wait would be too long, and say which.
- [ ] **Step 4:** Commit: "Write the step 9 playtest notes".
