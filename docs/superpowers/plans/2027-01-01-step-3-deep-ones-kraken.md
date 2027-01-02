# Step 3: Deep Ones and the Kraken Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add Deep Ones (fish-people who come ashore in groups at night from stage 2, in larger raids from stage 4) and the kraken (in the open ocean at any hour: the boat slows, something huge passes underneath, tentacles rise and crush the boat unless they are cut) to the Eldritch Horror mod.

**Architecture:** As in steps 1 and 2: decisions live in pure Java under `core`, and thin adapters in `world`, `entity`, `net`, `item`, `command` and `client` apply them to the game. Deep Ones are real monsters spawned by a director that follows the lowest stage among players close together, as night-gaunts do. One encounter with the kraken per boat is run by a director as a small state machine, with tentacle entities that can be cut and a shadow entity, of which only the beak can be struck (changed by Levi on 2027-01-02: at first its body was never to be fought). A ridden boat is moved by its rider's client, so slowing and holding a boat has a client part and a server check.

**Tech Stack:** Minecraft 26.4.1 (Java 25), Fabric Loader 0.20.1, Fabric API 0.170.1+26.4.1, GeckoLib 5.6, JUnit 5, Fabric game tests. Python 3 with numpy and Pillow for generated models, textures, pictures and placeholder sounds.

**Spec:** `docs/superpowers/specs/2027-01-01-eldritch-horror-mod-design.md` (Deep Ones and the kraken in 5.3; stages in 5.1; 5.4; 5.6; 5.9; 5.10). Earlier decisions: `docs/step-1-decisions.md`, `docs/step-2-decisions.md`. API names found so far: `docs/dev/api-notes-26.4.1.md`.

## Global Constraints

- Mod id `eldritchhorror`; base package `io.github.thecrayonlord.eldritchhorror`.
- `core` imports nothing from `net.minecraft`, `net.fabricmc` or `com.geckolib`.
- Every gameplay number is a `HorrorConfig` setting with validation in `sanitized()` (lower and upper limits; a bad value falls back to its default; a broken relationship between settings resets that group) and a test. No gameplay number is a literal in an adapter. Steering and smoothing constants may be named constants.
- New fields in saved data use optional codec fields, so worlds saved by steps 1 and 2 load. A settings file written by an earlier step gains the new settings at their defaults and keeps its existing values.
- Server-authoritative. Nothing ever tells a player their sanity, their stage, their night count or their grudge, except the operator-only `/eldritch status`. A modified client gains nothing: whatever the client is asked to do (slow a boat), the server also enforces.
- The common source set references no client-only class. The mod must start on a dedicated server.
- No creature added here breaks, places or changes a block, opens a door, or picks up items. A boat is an entity, not a block: the kraken may destroy the boat it has gripped, and whatever the boat carried (a chest boat's contents, leashed or riding animals) is released unharmed, never deleted.
- A world query never loads or generates land; unloaded land counts as unsuitable.
- The kraken can be hurt only at its beak, and only once the warning is over. In a boat the kraken never damages a player directly. It goes for the boat. Swimmers it drags to its beak and bites, and it bites whoever comes near its beak while it has tentacles left (changed by Levi on 2027-01-02; at first it could not be hurt at all).
- Deep Ones follow the lowest stage among players close together (`GroupStage.effectiveStage`). The kraken is not gated by stage.
- On Peaceful, Deep Ones do not exist and the kraken does not come.
- Dying only loses items. Night count, sanity and grudge survive death.
- Nothing from any other mod is copied: no code, model, texture or sound. Vanilla textures and sound files are not copied into this mod either. Sounds are generated placeholders written by `tools/make_placeholder_sounds.py`, listed in `CREDITS.md`, until CC0 recordings replace them.
- Models stay as GeckoLib/Blockbench JSON written by a script in `tools/`, so they can be regenerated and adjusted by hand. Each creature's pictures go in `docs/art/<creature>/` for Levi's approval; what is in the game before that approval is a proposal and says so in the notes.
- No model name or identifier of any AI system in code, comments, commit subjects or docs.
- `export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64` before Gradle. `./gradlew test` runs unit tests, `./gradlew runGameTest` the game tests, `./gradlew build` both. A new game-test class must be listed in `src/gametest/resources/fabric.mod.json`. Only one Gradle build runs in the tree at a time.
- Game tests must not depend on the natural schedule: `GameTestSetup` holds every natural countdown (screecher, stranger, night-gaunt, Deep One, kraken) off for the test world, and each test that changes shared state (time, difficulty, world border) restores it.

## Review Focus

1. **Leaving a kraken encounter the unplanned way.** The rider logs out, dies, changes dimension, is carried off by a night-gaunt, or the boat is broken or pushed onto land: every tentacle and the shadow go, the boat is not left frozen, and the client stops slowing boats. A person expects to log back in to an ordinary sea. Test in Task 6.
2. **Water that is not a coast.** A garden pond, a fountain, a well, a flooded mine or a moat must not send Deep Ones; and Deep Ones never appear inside a walled room that happens to hold water. Test in Task 2.
3. **Friends.** A newcomer beside a veteran on the shore is not raided before stage 2; a raid's size follows the grudge of the player it comes for, not a bystander's; two boats near each other get one encounter between them, and a passenger is treated as the rider is. Tests in Tasks 3 and 6.
4. **What the boat carried.** A chest boat's contents float up; an animal in the second seat or on a lead swims free; nothing is deleted. Test in Task 6.
5. **The warning is honest.** While the boat is only slowed, turning back to shallow water always ends the encounter, and after an escape or a crushing the same player is left alone for the grace time, so the sea is dangerous and not a wall. Test in Task 5 (rules) and Task 6.
6. **Worlds and settings from step 2.** A step 2 save loads with no grudge and no encounter state, and a step 2 settings file keeps its values and gains the new ones. Tests in Tasks 1 and 3.

## Decisions made for this plan

Each is a call made on Levi's behalf and goes into `docs/step-3-decisions.md` in Task 8, with what it costs if wrong.

- **The price of killing Deep Ones is a grudge.** Each Deep One a player kills adds to that player's grudge; the next raid that comes for them is larger by the grudge (up to a limit) and comes sooner; a night with no kills lowers it by one. So they can be fought, and fighting them off every night makes the sea send more.
- **Deep Ones are most dangerous at the waterline.** A hit drags the player a little toward the Deep One's water and takes away some of their air; under water that drowns even an armoured player quickly. On dry land they are ordinary, beatable monsters.
- **Inland is safe from them.** A Deep One goes no farther than a set distance from the water it came out of, then turns back. (Ghouls are the inland threat, in step 4.)
- **Doors stop them.** They do not open or break doors; they gather outside and wait. They return to the water at dawn and are gone once under it.
- **Larger raids from stage 4** means more of them; no new kind of Deep One yet.
- **The kraken needs deep, open water**: an ocean biome and at least a set depth under the boat. Rivers, lakes and the shallows are safe.
- **The slowing is a warning that can be heeded.** Reaching shallow water before the tentacles rise ends the encounter.
- **Cutting tentacles or losing the boat ends it.** If every tentacle is cut, or the boat gets a set distance away with none gripping, the kraken withdraws. If the boat is crushed, the riders are left swimming and unharmed; the boat is gone (no boat item), and its cargo floats.
- **Swimmers are eaten** (Levi's decisions; at first they were to be safe). On the same waters as for boats, after 20 to 60 seconds of swimming and the same warning, one tentacle drags the swimmer to the beak, 14 blocks down, where they are bitten every second until it is cut or they are dead. It never lets go by itself. Divers are fair game, but found the more slowly the deeper they are, down to a tenth of the speed from 24 blocks down, as the kraken sees a swimmer against the sky. Whoever jumps out of a held boat is taken at once. A boat is the safer way across.
- **The tentacles grow out of the crown of arms** (Levi's decision), which lies right below the prey with the beak in its middle.
- **A warding float keeps the kraken away** (Levi's decision: an item, for a small radius round the boat). It hangs on a boat and guards whoever is in it or within 6 blocks. It is used up only while it guards someone on the kraken's waters, and lasts 20 minutes of that. It does not end an encounter that has begun.
- **The kraken can be killed, but is tough** (Levi's decision). It has 350 health, new in each encounter. Only its beak can be hurt, only by players, and at a quarter of the damage while it has a tentacle left. When all are cut it lies exposed for 15 seconds, and then sinks away. Dead, it leaves its beak, ink and tendons, and for 5 days none comes for those who were within 64 blocks.
- **Seeing either creature wears on the mind**: both count as seeing a horror for sanity, as the screecher does.
- **Drops:** Deep Ones drop `deep_scale`; a cut tentacle drops `kraken_tendon`. Both are strange materials for the weapon in step 5. Deep Ones rarely drop a `sea_idol`, a small carving with one line of lore (draft lines for Levi's review). No new tool is made from them in this step.
- **Sounds:** Deep Ones croak; the kraken has a low rumble when it passes and a rush of water when the tentacles rise. All placeholders.

## File Structure

```
src/main/java/io/github/thecrayonlord/eldritchhorror/
  core/DeepOneRules.java        who may be raided, how many come, the grudge, when one turns back
  core/KrakenRules.java         when the kraken may come for a boat
  core/KrakenEncounter.java     the course of one encounter: stirring, rising, gripping, ended
  core/HorrorConfig.java        (modify) new settings
  world/Shoreline.java          world queries: is this water a coast or riverbank; where they come out
  world/DeepWater.java          world queries: ocean biome, depth under a boat
  world/DeepOneDirector.java    per-player countdown and grudge, spawning raids by group stage, caps
  world/KrakenDirector.java     per-player countdown, one encounter per boat, holding and crushing
  entity/DeepOneEntity.java     amphibious monster: comes ashore, drags and drowns, turns back
  entity/KrakenTentacleEntity.java  rises, grips the boat, can be cut
  entity/KrakenShadowEntity.java    the shape underneath; cannot be touched
  entity/ModEntities.java       (modify)
  net/BoatHoldPayload.java      tells a rider's client how much its boat is slowed or held
  item/ModItems.java            (modify) deep_scale, kraken_tendon, sea_idol
  item/SeaIdolItem.java         carries one of the lore lines
  sound/ModSounds.java          (modify)
  command/EldritchCommand.java  (modify) deepone and kraken subcommands, status lines
src/client/java/.../client/
  DeepOneRenderer.java, DeepOneModel.java
  KrakenTentacleRenderer.java, KrakenShadowRenderer.java and their models
  BoatHold.java                 client state for the payload
  mixin/BoatControlMixin.java   applies the slowing to the boat the local player steers
tools/
  make_deep_one_assets.py, make_kraken_assets.py, (modify) render_creature.py, make_placeholder_sounds.py, make_item_textures.py
docs/
  art/deep-one/, art/kraken/, playtest-step-3.md, step-3-decisions.md
```

---

### Task 1: Settings and rules for Deep Ones

**Files:**
- Modify: `core/HorrorConfig.java`, `HorrorConfigTest.java`, `ConfigIO` tests if they list settings
- Create: `core/DeepOneRules.java`
- Test: `src/test/.../core/DeepOneRulesTest.java`

**Interfaces:**
- Produces settings (default, limits):
  - `deepOneFromStage` 2 (1..7), `deepOneRaidFromStage` 4 (1..8; 8 means never)
  - `deepOneMinSeconds` 300 (10..7200), `deepOneMaxSeconds` 900 (min..7200): time between raids on one player, counted only while a raid could come
  - `deepOneGroupMin` 3 (1..12), `deepOneGroupMax` 4 (min..12); `deepOneRaidMin` 6 (1..16), `deepOneRaidMax` 8 (min..16)
  - `deepOneMaxNearPlayer` 12 (1..32), `deepOneCapRadius` 64 (16..256)
  - `deepOneShoreDistance` 20 (8..96, not above `deepOneLandRange`): how near suitable water a player must be to be raided
  - `deepOneSpawnMinDistance` 20 (8..64), `deepOneSpawnMaxDistance` 40 (min+4..96)
  - `deepOneMinWaterSize` 200 (16..1024): surface blocks a body of water needs to count as a coast or river; `deepOneMinWaterWidth` 5 (1..16): the place they come out sits in a square of open water this wide
  - `deepOneLandRange` 24 (8..96): how far one goes from the water it last left; `deepOnePatienceSeconds` 30: how long one with no target stays
  - `deepOneHealth` 24.0 (1..1024), `deepOneDamage` 5.0 (0..100), `deepOneLandSpeed` 0.23 (0.05..1), `deepOneSwimSpeed` 1.6 (0.1..5), `deepOneFollowRange` 32 (8..96)
  - `deepOnePull` 0.5 (0..2): speed given to a struck player toward the water, blocks per tick
  - `deepOneAirDrainSeconds` 4 (0..15): air taken by one hit
  - `deepOneScaleMin` 0 (0..8), `deepOneScaleMax` 2 (min..8), `deepOneIdolChance` 0.05 (0..1)
  - `deepOneGrudgePerKill` 1 (0..8), `deepOneGrudgeMax` 4 (0..16), `deepOneGrudgeHaste` 0.15 (0..0.2): share of the wait removed per point of grudge
  - `deepOneHorrorDistance` 16 (0..64): within this distance and in view, one counts as seeing a horror
- `static boolean DeepOneRules.mayRaid(int groupStage, boolean night, boolean overworld, boolean nearShore, boolean creativeOrSpectator, boolean asleep, boolean carried, boolean screecherVisitNear, boolean peaceful, HorrorConfig c)`
- `static int DeepOneRules.groupSize(int groupStage, int grudge, double random01, HorrorConfig c)`: between the group limits below `deepOneRaidFromStage` and between the raid limits from it, plus the grudge (itself capped at `deepOneGrudgeMax`), never above `deepOneMaxNearPlayer`.
- `static int DeepOneRules.wait(int baseTicks, int grudge, HorrorConfig c)`: the base shortened by `deepOneGrudgeHaste` per point, never below a fifth of the base.
- `static int DeepOneRules.grudgeAfterKill(int grudge, HorrorConfig c)` and `static int grudgeAfterNight(int grudge, boolean killedThisNight)` (minus one, not below zero, only when nothing was killed).
- `static boolean DeepOneRules.turnsBack(double distanceFromWater, boolean dawn, boolean hasTarget, HorrorConfig c)`: at dawn always; beyond `deepOneLandRange` always; with no target, yes.

- [ ] **Step 1:** Unit tests: `mayRaid` true for the plain case and false for each flag alone (parameterised), stage 1 false; `groupSize` at stage 2 and stage 4 at both ends of the random, with grudge 0, 2 and above the limit, and never above the cap; `wait` at grudge 0, 2 and large; grudge after a kill up to the limit, after a quiet night down to zero, unchanged after a night with kills; `turnsBack` for each reason. Settings tests: each default, each limit, each relationship (`Max` below `Min`, spawn distances nearer than 4 apart).
- [ ] **Step 2:** Run `./gradlew test`; the new tests fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes.
- [ ] **Step 5:** Commit: "Add the Deep Ones' settings and rules".

### Task 2: The shore and the Deep One

**Files:**
- Create: `world/Shoreline.java`, `entity/DeepOneEntity.java`
- Modify: `entity/ModEntities.java`, `item/ModItems.java` (`deep_scale`), language file, `tools/make_item_textures.py`
- Test: `src/gametest/.../ShorelineGameTest.java`, `DeepOneGameTest.java`

**Interfaces:**
- Consumes: Task 1's settings and `DeepOneRules.turnsBack`; `SanityTicker.markSeeingHorror`; `NightTracker.isNight`.
- Produces:
  - `static boolean Shoreline.isShoreWater(ServerLevel, BlockPos surfaceWater, HorrorConfig c)`: the position is water with air above and at least two blocks of water deep, open to the sky, and belongs to one body of at least `deepOneMinWaterSize` connected surface-water blocks (a flood fill that stops as soon as the size is reached, stays within loaded land, and never loads any).
  - `static Optional<BlockPos> Shoreline.findEntry(ServerLevel, Vec3 near, HorrorConfig c, RandomSource)`: a shore-water position between the spawn distances from `near`, with a walkable way out of the water toward `near` within a few blocks; empty if none.
  - `static boolean Shoreline.isNear(ServerLevel, Vec3 pos, HorrorConfig c)`: shore water within `deepOneShoreDistance`. Cheap enough to call once a second per player, not every tick.
  - `DeepOneEntity`: a `Monster` with GeckoLib hooks left for Task 4 (no renderer yet; say so in the report). It remembers its home water. It swims fast and walks on land; it hunts players within the follow range; a hit does `deepOneDamage`, pushes the victim toward the home water with `deepOnePull` and lowers their air by `deepOneAirDrainSeconds`; it goes back to its water when `turnsBack` says so and is removed once under water at dawn or with no target for a while; it does not burn in daylight, does not open or break doors, does not pick up items, changes no block; it drops `deep_scale` between the settings. Within `deepOneHorrorDistance` and in view of a player it marks that player as seeing a horror. It is saved with the world like an ordinary monster and despawns like one.
  - `static EntityType<DeepOneEntity> ModEntities.DEEP_ONE`; `ModItems.DEEP_SCALE`.

- [ ] **Step 1:** Game tests for `Shoreline` (build the water in the test structure): a wide pool deeper than two counts; a 3×3 pond, a one-deep puddle, a well shaft, water under a roof and a pool smaller than the minimum size do not; `findEntry` returns a place in the water at the right distance with a way out, and nothing when the only water is walled in; a query at the edge of unloaded land loads nothing.
- [ ] **Step 2:** Game tests for the entity: it comes out of the water toward a player and attacks; a hit moves the player toward the water and lowers their air by the setting; an armoured player under water with a Deep One on them loses air as fast as an unarmoured one; it stops at `deepOneLandRange` and goes back; a closed door between it and the player stays closed and unbroken for a full minute; at dawn it returns to the water and is removed; it drops scales within the limits over many kills; it marks a watching player as seeing a horror and not a player behind a wall; on Peaceful it is removed.
- [ ] **Step 3:** Run; the new tests fail.
- [ ] **Step 4:** Implement. Look at how the game's own amphibious mobs find their way in and out of water and reuse that navigation.
- [ ] **Step 5:** `./gradlew build` passes; run `runGameTest` three more times.
- [ ] **Step 6:** Commit: "Add the Deep One".

### Task 3: Raids and the grudge

**Files:**
- Create: `world/DeepOneDirector.java`, `item/SeaIdolItem.java`
- Modify: `world/PlayerHorror.java` or a new attachment (grudge, kills this night), `command/EldritchCommand.java`, `item/ModItems.java` (`sea_idol`), language file, `GameTestSetup`, `entity/DeepOneEntity.java` (idol drop, kill credit)
- Test: `src/gametest/.../DeepOneDirectorGameTest.java`

**Interfaces:**
- Consumes: `DeepOneRules`, `Shoreline`, `GroupStage.effectiveStage`, `GauntDirector.isCarried`, the screecher director's "visit near" query.
- Produces:
  - `DeepOneDirector.register()`, `tick(ServerPlayer)`, `ticksUntilNext` / `setTicksUntilNext`, `grudge(ServerPlayer)` / `setGrudge`, `static int raid(ServerPlayer target)` (spawns a group now and returns how many came, 0 if there is nowhere to come from).
  - A per-player countdown, saved, that runs only while `mayRaid` holds, drawn between the min and max seconds and shortened by `DeepOneRules.wait`. When it ends, a group of `groupSize` comes out of the water at `Shoreline.findEntry`, all with the same home water, hunting that player. Fewer come if the cap near the player would be passed.
  - The grudge is saved per player, rises when that player kills a Deep One, and falls at the end of each night in which they killed none.
  - Commands (operator only): `/eldritch deepone raid <player>` replies `<n> Deep Ones come for <name>` or `No shore near <name>`; `/eldritch deepone grudge <player> <0..max>`; `/eldritch status` gains a line with the grudge and the time to the next raid.
  - `sea_idol`: dropped with `deepOneIdolChance`; holds one of these draft lines, shown as its tooltip:
    1. "It is older than the harbour. The harbour was built to face it."
    2. "They do not pray for the sleeper to wake. They pray to be near when it does."
    3. "Carved under water, by hands that did not need to come up."
    4. "The tide goes out farther each year. Something is breathing in."

- [ ] **Step 1:** Game tests: a raid on a stage 2 player by a shore brings a group of the right size out of the water; no raid by day, at stage 1, far from water, while asleep, while carried, on Peaceful; at stage 4 the group is raid-sized; a newcomer (stage 1) standing beside a veteran is not raided and the veteran beside them is not either (lowest stage); the size follows the target's grudge and not a bystander's; killing one raises the killer's grudge by the setting up to the limit; a night with no kills lowers it; the grudge survives death and a relog; the cap near a player holds; the countdown does not run while no raid could come; a step 2 player loads with grudge 0; both commands and the status line reply as written.
- [ ] **Step 2:** Run; fails.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` three more times.
- [ ] **Step 5:** Commit: "Send Deep Ones ashore in raids".

### Task 4: The Deep One's look and voice

**Files:**
- Create: `tools/make_deep_one_assets.py`, generated model, animation and texture files, `src/client/.../DeepOneRenderer.java`, `DeepOneModel.java`, `docs/art/deep-one/` with `README.md`
- Modify: `tools/render_creature.py`, `tools/make_placeholder_sounds.py`, `sound/ModSounds.java`, `sounds.json`, `CREDITS.md`, client entry point, `entity/DeepOneEntity.java` (animation state, sounds)
- Test: `src/test/.../client/DeepOneAssetsTest.java`; a game test that the swimming/walking/attacking state reaches the client field

**Interfaces:**
- Produces: a renderer registered for `ModEntities.DEEP_ONE`; animations `idle`, `walk`, `swim`, `attack`; three texture variants chosen per entity (`grey-green`, `pale-belly`, `dark-brine`), saved with it; sounds `deep_one_croak` (ambient, on land only, seldom) and `deep_one_hurt`.
- Look: a hunched fish-person about a player's height, wide mouth, large unblinking eyes set to the sides, a dorsal fin down the head and back, webbed hands and feet, gills at the neck. It must read as neither a drowned zombie nor a guardian. Blocky, with enough small parts to read from 20 blocks at night on a beach.

- [ ] **Step 1:** Assets test: the files the game loads exist and parse; every animation names only bones the model has; the body stays inside the hitbox from Task 2 in every animation; three textures of the right size.
- [ ] **Step 2:** Run; fails.
- [ ] **Step 3:** Write the generator, the renderer and the sounds. Render `views-<variant>.png`, `variants.png`, `pose-swim.png`, `pose-attack.png`, `night-beach.png` (several coming out of the water, dark background), each at least 1600 px wide; look at each before committing.
- [ ] **Step 4:** `./gradlew build` passes. Run the real client once (method in `docs/dev/api-notes-26.4.1.md`): `/eldritch deepone raid @s` by a shore at night; take `in-game.png` and `in-game-group.png`; confirm no crash and say what was seen.
- [ ] **Step 5:** Commit: "Give the Deep One its look and voice".

### Task 5: Settings and rules for the kraken

**Files:**
- Modify: `core/HorrorConfig.java`, `HorrorConfigTest.java`
- Create: `core/KrakenRules.java`, `core/KrakenEncounter.java`, `world/DeepWater.java`
- Test: `src/test/.../core/KrakenRulesTest.java`, `KrakenEncounterTest.java`; `src/gametest/.../DeepWaterGameTest.java`

**Interfaces:**
- Produces settings (default, limits):
  - `krakenMinSeconds` 240 (10..7200), `krakenMaxSeconds` 900 (min..7200): time afloat on deep water between encounters
  - `krakenMinDepth` 20 (6..64): water under the boat
  - `krakenStirSeconds` 8 (1..60): the boat is slowed, the shadow passes; `krakenSlowFactor` 0.4 (0.05..1)
  - `krakenTentacles` 4 (1..8), `krakenRingRadius` 4.0 (2..8), `krakenRiseSeconds` 2 (1..20), `krakenGripSeconds` 3 (1..30): how long a risen tentacle takes to take hold
  - `krakenReach` 6.0 (ring radius..16): how far from its place a tentacle can grip
  - `krakenTentacleHealth` 16.0 (1..1024)
  - `krakenCrushSeconds` 14 (1..120; 12 at first, which Levi found slightly too harsh): gripping time, counted per gripping tentacle, before the boat breaks
  - `krakenEscapeDistance` 24 (reach+2..96)
  - `krakenGraceSeconds` 900 (0..7200)
  - `krakenShadowDepth` 8 (3..32)
  - `krakenTendonMin` 0 (0..4), `krakenTendonMax` 1 (min..4)
  - `krakenHorrorDistance` 24 (0..64)
  - `krakenSwimMinSeconds` 20 (5..600), `krakenSwimMaxSeconds` 60 (min..600): time swimming on deep ocean before it comes for the swimmer
  - `krakenPullSpeed` 0.25 (0.05..1.0) blocks a tick, (Task 9 replaced `krakenPullDepth` and `krakenHoldSeconds`) `krakenBeakDepth` 14 (4..48), `krakenBiteReach` 1.5 (0.5..4), `krakenBiteSeconds` 1 (0.25..10), `krakenBiteDamage` 6 (1..40), `krakenSwimTentacleHealth` 28 (1..200), `krakenDeepSwimRate` 0.1 (0..1), `krakenSilhouetteDepth` 24 (2..128)
- `static boolean KrakenRules.mayCome(boolean inBoat, boolean overworld, boolean oceanBiome, int depthBelow, boolean inGrace, boolean encounterNear, boolean creativeOrSpectator, boolean peaceful, HorrorConfig c)`
- `enum KrakenEncounter.Phase { STIRRING, RISING, GRIPPING, ENDED }`, `enum KrakenEncounter.End { NONE, SHALLOWS, ALL_CUT, ESCAPED, CRUSHED, BOAT_GONE }`
- `record KrakenEncounter.State(Phase phase, int ticksInPhase, double crush, End end)` and `static State KrakenEncounter.next(State s, boolean boatExists, boolean hasRider, int depthBelow, int tentaclesAlive, int tentaclesGripping, double distanceFromCentre, HorrorConfig c)`:
  - any phase → ENDED/BOAT_GONE when the boat no longer exists;
  - STIRRING → ENDED/SHALLOWS when the depth is below `krakenMinDepth`; → RISING after `krakenStirSeconds`;
  - RISING → GRIPPING after `krakenRiseSeconds`;
  - GRIPPING: `crush` grows by `tentaclesGripping / 20.0` each tick; → ENDED/CRUSHED at `krakenCrushSeconds`; → ENDED/ALL_CUT when none are alive; → ENDED/ESCAPED when none grip and the distance is at least `krakenEscapeDistance`;
  - a boat with no rider is still gripped and crushed (leaving the boat gives it up).
- `static double KrakenEncounter.boatSpeedFactor(Phase p, int tentaclesGripping, HorrorConfig c)`: `krakenSlowFactor` while STIRRING and RISING, 0 while any tentacle grips, 1 otherwise.
- `static boolean DeepWater.isOcean(ServerLevel, BlockPos)` (the ocean biome tag) and `static int DeepWater.depthBelow(ServerLevel, double x, double y, double z, int limit)` (blocks of water straight down, up to the limit; 0 on unloaded land; loads nothing).

- [ ] **Step 1:** Unit tests: `mayCome` true for the plain case and false for each flag alone, and for a depth one short; one test per `next` rule, including the shallows escape not applying once RISING; crush with one and with three gripping; `boatSpeedFactor` for each phase. Game tests: depth over a deep pool, over a shallow one, over ice, over unloaded land; ocean and non-ocean biomes (set the biome in the test or place the test where one is known).
- [ ] **Step 2:** Run; fails.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes.
- [ ] **Step 5:** Commit: "Add the kraken's settings and rules".

### Task 6: The kraken

**Files:**
- Create: `world/KrakenDirector.java`, `entity/KrakenTentacleEntity.java`, `entity/KrakenShadowEntity.java`, `net/BoatHoldPayload.java`, `src/client/.../BoatHold.java`, `src/client/.../mixin/BoatControlMixin.java`
- Modify: `entity/ModEntities.java`, `item/ModItems.java` (`kraken_tendon`), `command/EldritchCommand.java`, `GameTestSetup`, mod entry points, client mixin config, language file, `world/StrangerDirector.java` and `world/GauntDirector.java` only if a rule below needs a query from them
- Test: `src/gametest/.../KrakenGameTest.java`; `src/test/.../net/BoatHoldTest.java` for the client-state logic

**Interfaces:**
- Consumes: Task 5; `SanityTicker.markSeeingHorror`; `GauntDirector.isCarried`.
- Produces:
  - A per-player countdown, saved, that runs only while `mayCome` holds for that player. When it ends, an encounter begins for the boat they are in, centred on the boat. One encounter per boat, and none begins within 64 blocks of another. The encounter itself is not saved: a server stop ends it.
  - STIRRING: every rider's client is sent the speed factor; the server pulls the boat back if it moves farther in a tick than the factor allows; a `KrakenShadowEntity` passes under the boat at `krakenShadowDepth`; the rumble plays. RISING: `krakenTentacles` tentacles come up in a ring of `krakenRingRadius` round the boat. GRIPPING: each tentacle within `krakenReach` of the boat takes hold after `krakenGripSeconds`; while any holds, the boat does not move; a tentacle out of reach sinks and rises again nearer the boat if the encounter goes on.
  - A tentacle can be hit like a mob, has `krakenTentacleHealth`, and when cut sinks, drops `kraken_tendon` between the settings and does not come back in this encounter. Tentacles and the shadow do no damage to anyone, are never saved, and cannot be ridden, leashed, pushed or named. The shadow cannot be targeted or hit at all.
  - CRUSHED: the boat is destroyed without dropping a boat item; its riders are set afloat unharmed; a chest boat's contents and any animal aboard or on a lead are released. Then, and on every other end, all tentacles and the shadow sink and are removed, every rider's client is told the boat is free, and each rider's grace time starts.
  - Every player within `krakenHorrorDistance` who can see a risen tentacle is marked as seeing a horror.
  - The encounter also ends, as BOAT_GONE, when its last rider logs out, dies, changes dimension or is carried off, or the boat is removed for any reason; a rider who only steps out leaves the boat to be crushed.
  - Commands (operator only): `/eldritch kraken rise <player>` replies `The kraken rises under <name>` or `<name> is not on deep water` (it also comes for one who swims there); `/eldritch kraken end <player>` replies `The kraken sinks away` or `There is no kraken near <name>`; `/eldritch status` gains a line with the time afloat until the next encounter and any grace left.
  - `BoatHoldPayload(int boatId, float factor)` to the riders; the client scales the local player's boat movement by the factor, and forgets it when the boat is gone, on leaving the world and on a factor of 1.

- [ ] **Step 1:** Game tests (a deep pool built in the test, ocean biome set for it): the whole course with nobody acting ends in a crushed boat at the crush time with the rider afloat at full health; the boat is slowed in STIRRING (a boat pushed by the test each tick ends nearer than an unhindered one) and held while gripped; reaching shallow water during STIRRING ends it and no tentacle ever rises; cutting every tentacle ends it with the boat whole and tendons dropped within the limits; cutting the gripping ones and moving the escape distance ends it; after any end the same player's countdown does not start for the grace time; a rider who logs out, dies or is teleported to another dimension mid-encounter leaves no tentacle, no shadow and a free boat; a chest boat's contents and a pig in the second seat survive a crushing; two boats 10 blocks apart get one encounter; a passenger is marked and graced as the rider is; the shadow and tentacles cannot be saved, ridden or leashed, and a hit on the shadow does nothing; no block within the pool changes; on Peaceful nothing comes; in a river (not an ocean) and over shallow ocean nothing comes; a swimmer there is taken by rules of their own (see "Swimmers are taken" above). Unit tests for `BoatHold` (set, replace, clear on factor 1, clear on leaving).
- [ ] **Step 2:** Run; fails.
- [ ] **Step 3:** Implement. The tentacles need GeckoLib hooks for Task 7 but no renderer yet; say in the report that a client must not see them before Task 7.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times.
- [ ] **Step 5:** Commit: "Add the kraken".

### Task 7: The kraken's look and sound

**Files:**
- Create: `tools/make_kraken_assets.py`, generated files, `KrakenTentacleRenderer.java`, `KrakenShadowRenderer.java` and models, `docs/art/kraken/` with `README.md`
- Modify: `tools/render_creature.py`, `tools/make_placeholder_sounds.py`, `sound/ModSounds.java`, `sounds.json`, `CREDITS.md`, client entry point, the two entities (animation state)
- Test: `src/test/.../client/KrakenAssetsTest.java`; a game test that the rising/gripping/sinking state reaches the client field

**Interfaces:**
- Produces: renderers for both entities; tentacle animations `rise`, `sway`, `grip` (it bends over and lies across the boat at the boat's real position), `sink`; shadow animation `pass`; sounds `kraken_rumble` and `kraken_rise`.
- Look: a tentacle is a thick, tapering arm about six blocks out of the water with a paler underside lined with suckers and a curled tip; dark, wet, deep red-brown to black. The shadow is a vast dark mass many times the boat's size, seen only through the water: a mantle and the hint of one great eye, nothing that can be made out clearly. It must not look like the game's squid scaled up.

- [ ] **Step 1:** Assets test: files exist and parse; animations name only real bones; the tentacle's part above the water stays within its hitbox column except while gripping; in `grip` the tip reaches the boat's position for boats at the ring radius and at the reach.
- [ ] **Step 2:** Run; fails.
- [ ] **Step 3:** Write the generator, renderers and sounds. Render `views-tentacle.png`, `pose-grip.png` (with a boat and a player for scale), `ring.png` (four round a boat), `shadow.png` (from above, through water), each at least 1600 px wide; look at each.
- [ ] **Step 4:** `./gradlew build` passes. Run the real client once: `/eldritch kraken rise @s` in a boat on deep ocean; take `in-game-stirring.png`, `in-game-risen.png`, `in-game-gripped.png`; confirm no crash, that the boat really slows and is held on the client, and that it is free again afterwards.
- [ ] **Step 5:** Commit: "Give the kraken its look and sound".

### Task 8: Playtest notes and the full check

**Files:**
- Create: `docs/playtest-step-3.md`, `docs/step-3-decisions.md`
- Modify: `README.md`, `docs/dev/api-notes-26.4.1.md`

- [ ] **Step 1:** Write `docs/playtest-step-3.md` in the shape of `docs/playtest-step-2.md`: what is new, a walkthrough with the real commands and replies (a raid on a beach; fighting at the waterline and inland; a door; dawn; the grudge growing and fading; the kraken from warning to crushing; heeding the warning; cutting free; a chest boat; two players), every step-3 setting with default and limits read from `HorrorConfig.java`, and what was not verified.
- [ ] **Step 2:** Write `docs/step-3-decisions.md` in the shape of `docs/step-2-decisions.md`: questions waiting for Levi (both looks, the idol lines, the grudge as the price, whether a crushed boat should be lost, whether swimmers should stay safe, whether a tool against either creature is wanted), every decision from this plan and from the work, known small things, not verified.
- [ ] **Step 3:** `./gradlew clean build`, then `./gradlew runGameTest` twenty times in a loop that stops on the first failure. A failure is diagnosed, not rerun past.
- [ ] **Step 4:** Commit: "Write the step 3 playtest notes".
