# Eldritch Horror, step 1: night count, sanity and the screecher. Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A playable Fabric mod for Minecraft 26.4.1 in which each player has a night count, stages with omen nights, hidden sanity with private hallucinations, and a rare unkillable screecher that can be driven off.

**Architecture:** Rules live in a pure-Java `core` package with no Minecraft imports, unit-tested with JUnit. Thin adapters in `world`, `entity`, `command` and `client` connect those rules to Minecraft and are checked with Fabric game tests. All numbers come from one JSON settings file.

**Tech Stack:** Java 25, Gradle 9.9.4 wrapper, Fabric Loom 1.20.2 (plugin id `net.fabricmc.fabric-loom`, no mappings, plain `implementation`), Fabric Loader 0.20.1, Fabric API 0.170.1+26.4.1, GeckoLib `com.geckolib:geckolib-fabric-26.4.1:5.6` from `https://dl.cloudsmith.io/public/geckolib3/geckolib/maven/`, JUnit 5.

**Spec:** `docs/superpowers/specs/2027-01-01-eldritch-horror-mod-design.md` (sections 5.1, 5.2, the screecher in 5.3, 5.4, 5.9, 5.10).

## Global Constraints

- Minecraft 26.4.1, Fabric only. One loader; no multi-loader structure.
- Mod id `eldritchhorror`; display name `Eldritch Horror`; base package `io.github.thecrayonlord.eldritchhorror`.
- JDK 25 is required. Install with `apt-get install -y openjdk-25-jdk-headless`; run Gradle with `JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64`.
- Minecraft 26.x is unobfuscated. Every Minecraft, Fabric API and GeckoLib class or method named in this plan is indicative. Confirm each against the jars on the compile classpath before using it; do not rely on memory of older versions.
- `core` must not import `net.minecraft`, `net.fabricmc` or `com.geckolib`.
- Server-authoritative: the client never decides count, stage, sanity or screecher state.
- Every number below is a default in `HorrorConfig`; no gameplay number is hard-coded elsewhere.
- No sanity meter, message or HUD element ever tells the player their sanity.
- Nothing from the ArPhEx mod is copied. All art and sound in this step is original or generated placeholder, listed in `CREDITS.md`.
- The screecher never breaks or places blocks.
- Commit after each task. Commit trailers as set by the session.

## Review Focus

1. Time skips (`/time set`, sleeping, `/time add` across several days): one dusk-to-dawn period is counted at most once, and a jump of several days counts as one night, not several.
2. Player dies or changes dimension mid-night: count, stage and sanity survive; the night in progress is not lost or double-counted.
3. Server stops during a screecher visit: on restart there is no orphaned screecher, and the visit is treated as finished without a free "drive-off".
4. Settings file missing, half-written or containing nonsense values (negative, zero, text): the mod starts with defaults for the bad fields and logs one warning.
5. Two players with different counts standing together, then one logs out: the area's effective stage follows the players actually present.

---

## File Structure

```
build.gradle, settings.gradle, gradle.properties, gradlew*, gradle/wrapper/*
CREDITS.md
src/main/resources/fabric.mod.json
src/main/resources/assets/eldritchhorror/{lang/en_us.json, sounds.json, sounds/*.ogg,
    geckolib/models/entity/screecher.geo.json, geckolib/animations/entity/screecher.animation.json,
    textures/entity/screecher.png, textures/item/strange_sinew.png, items/strange_sinew.json, models/item/strange_sinew.json}
src/main/java/io/github/thecrayonlord/eldritchhorror/
  EldritchHorror.java                 entry point: registers everything
  core/HorrorConfig.java              all tunable numbers, with defaults and validation
  core/ConfigIO.java                  read/write JSON, tolerant of bad input
  core/NightTally.java                weight of one night
  core/StageRules.java                count -> stage, omen and advance rules
  core/SanityModel.java               drain, restore, tiers
  core/ScreecherSchedule.java         when the next visit is due
  core/ScreecherAdaptation.java       what it gains each return
  world/PlayerHorror.java             per-player saved state (record + codec + attachment)
  world/WorldHorror.java              world-wide saved state (screecher)
  world/NightTracker.java             server tick: dusk/dawn, sampling, counting, stage advance
  world/Omens.java                    omen-night effects
  world/SanityTicker.java             server tick: apply SanityModel, send private effects
  world/GroupStage.java               lowest stage among players within range
  entity/ModEntities.java, entity/ScreecherEntity.java
  world/ScreecherDirector.java        schedule, warning screeches, arrival, leaving, sleep rule
  item/ModItems.java                  strange_sinew
  sound/ModSounds.java
  net/PhantomPayload.java             S2C: show a hallucination to one player
  command/EldritchCommand.java        /eldritch (operators only)
src/client/java/io/github/thecrayonlord/eldritchhorror/client/
  EldritchHorrorClient.java, ScreecherRenderer.java, ScreecherModel.java, PhantomManager.java
src/test/java/.../core/*Test.java     JUnit
src/gametest/java/.../gametest/*.java Fabric game tests
docs/playtest-step-1.md
```

---

### Task 1: Project builds and loads

**Files:** Create build files, `fabric.mod.json`, `EldritchHorror.java`, `EldritchHorrorClient.java`, `.gitignore`, `CREDITS.md`, `src/test/java/.../core/SmokeTest.java`, `src/gametest/java/.../gametest/LoadGameTest.java`. Modify `README.md`.

**Interfaces:**
- Produces: `EldritchHorror.MOD_ID = "eldritchhorror"`, `EldritchHorror.id(String path)` returning the namespaced identifier type, `EldritchHorror.LOG`.

- [ ] **Step 1:** Install JDK 25; generate the Gradle 9.9.4 wrapper; write build files with the versions in Tech Stack, split `main`/`client` source sets, a `gametest` source set using Fabric's game-test support, and JUnit 5 on `test`. `fabric.mod.json`: id, name, version `0.1.0`, `environment: "*"`, depends on `fabricloader`, `fabric-api`, `geckolib`, `minecraft: "~26.4.1"`, `java: ">=25"`, licence `All-Rights-Reserved` (placeholder until Levi chooses).
- [ ] **Step 2:** Write `SmokeTest.modIdIsStable()` asserting `"eldritchhorror".equals(EldritchHorror.MOD_ID)`, and `LoadGameTest.modIsLoaded` asserting `FabricLoader.getInstance().isModLoaded("eldritchhorror")`.
- [ ] **Step 3:** Run `./gradlew build` and the game-test task. Expected: both fail (class missing).
- [ ] **Step 4:** Implement the two entry points (log one line on init).
- [ ] **Step 5:** Run `./gradlew build` and the game-test task. Expected: BUILD SUCCESSFUL, both tests pass. If Loom 1.20.2 or Gradle 9.9.4 cannot resolve, use the newest stable Loom on `maven.fabricmc.net` and the Gradle version it requires, and record the change at the top of this plan.
- [ ] **Step 6:** README: what the mod is, how to build, how to run tests. Commit.

### Task 2: Settings file

**Files:** Create `core/HorrorConfig.java`, `core/ConfigIO.java`, `core/HorrorConfigTest.java`, `core/ConfigIOTest.java`. Modify `EldritchHorror.java`.

**Interfaces:**
- Produces: `record HorrorConfig(...)` with `static HorrorConfig defaults()` and `HorrorConfig sanitized()`; `ConfigIO.load(Path file): HorrorConfig` (never throws; writes defaults if absent); `EldritchHorror.config(): HorrorConfig`.
- Fields and defaults:
  - `stageThresholds = [5, 10, 20, 35, 50, 75]` (stages 2 to 7)
  - `undergroundWeight = 0.25`, `otherDimensionWeight = 0.25`, `groupRadius = 128`
  - `sanityMax = 100`, `tier1Below = 70`, `tier2Below = 40`, `tier3Below = 20`
  - per minute: `drainNightOutdoors = 0.6`, `drainDarkUnderground = 0.4`, `drainSeeingHorror = 6.0`, `restoreDaylight = 1.0`, `restoreFirelight = 0.5`; `restoreSleep = 35`
  - `darkLightLevel = 4`, `fireLightLevel = 12`
  - `screecherMinNights = 8`, `screecherMaxNights = 15`, `screecherDodgedFactor = 0.5`, `screecherMinNightsFloor = 3`
  - `screecherFirstScreechSeconds = 0`, `screecherSecondScreechSeconds = 75`, `screecherArrivalSeconds = 150`
  - `screecherSpawnDistance = 48`, `screecherSleepBlockRadius = 64`
  - `screecherDriveOffDamage = 150`, `screecherAdaptResist = 0.5`, `screecherMaxAdaptations = 4`, `screecherSpeedPerReturn = 0.05`, `screecherMaxSpeedBonus = 0.3`
  - `screecherSightRange = 48`

- [ ] **Step 1:** Tests: `defaultsMatchSpec` (assert the values above); `sanitizedReplacesBadValues` (negative radius, zero max sanity, thresholds not ascending, min nights > max nights each fall back to the default for that field); `loadMissingFileWritesDefaults`; `loadGarbageReturnsDefaults` (file containing `{"groupRadius": "cat"`); `loadIgnoresUnknownKeys`; `loadPartialFileKeepsOtherDefaults`.
- [ ] **Step 2:** Run `./gradlew test --tests '*Config*'`. Expected: FAIL.
- [ ] **Step 3:** Implement. JSON via Gson (already on Minecraft's classpath; add as a `test`/`main` dependency at the version Minecraft ships). File is `config/eldritchhorror.json` under the Fabric config directory.
- [ ] **Step 4:** Run the tests. Expected: PASS. Commit.

### Task 3: Night weight and stage rules

**Files:** Create `core/NightTally.java`, `core/StageRules.java` and their tests.

**Interfaces:**
- Produces:
  - `NightTally.weight(long surfaceTicks, long undergroundTicks, long otherDimTicks, boolean slept, HorrorConfig c): double`
  - `StageRules.stageFor(double count, HorrorConfig c): int` (1-based)
  - `record Advance(int stage, boolean omenPending)` and `StageRules.atDusk(int currentStage, boolean omenPending, double count, boolean onSurface, HorrorConfig c): Advance`
  - `atDusk` logic, in order: not on surface: unchanged. `omenPending`: `(currentStage + 1, false)`. `stageFor(count) > currentStage`: `(currentStage, true)`. Otherwise unchanged.

- [ ] **Step 1:** Tests for `weight`: all surface = 1.0; all underground = 0.25; other dimension = 0.25; half surface and half underground = 0.625; `slept == true` = 1.0 whatever the ticks; zero ticks and not slept = 0.0 (player offline all night).
- [ ] **Step 2:** Tests for stages: counts 0, 4.99 = stage 1; 5 = 2; 10 = 3; 20 = 4; 35 = 5; 50 = 6; 75 and 1000 = 7.
- [ ] **Step 3:** Tests for `atDusk(stage, omenPending, count, onSurface)`: `(1, false, 5, true)` gives `(1, true)`; `(1, true, 5, true)` gives `(2, false)`; `(1, false, 5, false)` gives `(1, false)`; `(1, true, 5, false)` gives `(1, true)` (the advance waits for the surface); `(1, false, 25, true)` gives `(1, true)` and the following call `(1, true, 25, true)` gives `(2, false)`, never a skip; `(7, false, 1000, true)` gives `(7, false)`.
- [ ] **Step 4:** Run, expect FAIL; implement; run, expect PASS. Commit.

### Task 4: Per-player state, night tracking and omens

**Files:** Create `world/PlayerHorror.java`, `world/NightTracker.java`, `world/Omens.java`, `world/GroupStage.java`, `gametest/NightTrackerGameTest.java`. Modify `EldritchHorror.java`.

**Interfaces:**
- Consumes: Task 2 config, Task 3 rules.
- Produces:
  - `record PlayerHorror(double nightCount, int stage, boolean omenPending, double sanity, long lastCountedNight, long surfaceTicks, long undergroundTicks, long otherDimTicks, boolean sleptThisNight)` with `static PlayerHorror fresh(HorrorConfig c)`, a codec, and `static PlayerHorror get(ServerPlayer p)` / `static void set(ServerPlayer p, PlayerHorror v)`.
  - Stored with Fabric's data attachment API: persistent, copied on death and on return from the End.
  - `NightTracker.register()`; `NightTracker.isNight(ServerLevel)`; `NightTracker.nightIndex(ServerLevel): long` (day number of the current or most recent dusk).
  - `GroupStage.effectiveStage(ServerLevel level, Vec3 pos, HorrorConfig c): int` = lowest `stage` among players within `groupRadius`; if none, `Integer.MAX_VALUE`.
  - `Omens.begin(ServerPlayer p, int upcomingStage)`.
- Rules:
  - Sample every 20 ticks during night: Overworld with open sky above and at or above sea level counts as surface; Overworld otherwise counts as underground; any other dimension counts as other.
  - At dawn, or the first tick it is no longer night: if `nightIndex != lastCountedNight`, add `NightTally.weight(...)` once, set `lastCountedNight`, zero the tick counters. A time jump across several days still adds one night.
  - Sleeping through sets `sleptThisNight` and restores `restoreSleep` sanity.
  - At each dusk: apply `StageRules.atDusk` and store the result. When `omenPending` turns from false to true, call `Omens.begin`.
  - Omen effects (step 1 set): nearby passive animals stop and face the player for the night; a low drone plays to that player at dusk; ambient mob sounds near that player are suppressed. Nothing hostile is added.

- [ ] **Step 1:** Game tests, each with a mock player:
  - `countsOneSurfaceNight`: set time to dusk, advance to dawn, assert `nightCount == 1.0`.
  - `timeJumpCountsOnce`: at dusk, add 5 days of time, assert `nightCount == 1.0`.
  - `sameNightNotCountedTwice`: toggle time dusk, dawn, back to the same night's dusk, dawn; assert `1.0`.
  - `deathKeepsState`: set count 7 and sanity 30, kill and respawn, assert both unchanged.
  - `omenThenAdvance`: count 5 at dusk on surface gives `omenPending` and stage 1; next dusk gives stage 2.
  - `noAdvanceUnderground`: count 5 at dusk with a solid roof and below sea level leaves stage 1 and no omen.
  - `groupUsesLowestStage`: two players at stages 4 and 1 within 10 blocks give 1; remove the stage-1 player and the result is 4.
- [ ] **Step 2:** Run the game tests. Expected: FAIL.
- [ ] **Step 3:** Implement. Register tick and sleep hooks through Fabric API events.
- [ ] **Step 4:** Run the game tests. Expected: PASS. Commit.

### Task 5: Hidden sanity

**Files:** Create `core/SanityModel.java`, `core/SanityModelTest.java`, `world/SanityTicker.java`, `sound/ModSounds.java`, `sounds.json`, placeholder `.ogg` files, `gametest/SanityGameTest.java`. Modify `CREDITS.md`, `EldritchHorror.java`.

**Interfaces:**
- Produces:
  - `record SanityInputs(boolean night, boolean outdoors, boolean underground, int lightLevel, boolean seeingHorror)`
  - `SanityModel.step(double sanity, SanityInputs in, double minutes, HorrorConfig c): double` (clamped to `0..sanityMax`)
  - `SanityModel.tier(double sanity, HorrorConfig c): int` (0 to 3)
  - `SanityTicker.register()`; `SanityTicker.markSeeingHorror(ServerPlayer p)` (called by horrors each tick the player has line of sight within `screecherSightRange`)
  - Sound events: `whisper`, `false_footsteps`, `screech_far`, `screech_near`, `omen_drone`.
- Rules: apply every 20 ticks. Drains and restores stack. Firelight restore applies at night when light is at or above `fireLightLevel`. Daylight restore applies outdoors by day. Dark-underground drain applies when light is at or below `darkLightLevel`. Private effects are sent to that player only, as a sound packet to one connection: tier 1 plays `whisper` or `false_footsteps` at a random offset every 60 to 180 seconds; tier 2 adds a false `screech_far` every 4 to 10 minutes at night. Tier 3 is Task 11. Sanity never causes damage.
- Placeholder sounds are generated with a script kept in `tools/make_placeholder_sounds.py` and listed in `CREDITS.md` as generated, to be replaced by CC0 audio Levi chooses.

- [ ] **Step 1:** JUnit: one minute of night outdoors from 100 gives 99.4; day outdoors from 50 gives 51.0; dark underground from 50 gives 49.6; firelight at night outdoors from 50 gives 49.9 (−0.6 + 0.5); seeing a horror at night outdoors from 50 gives 43.4; never below 0 or above 100; tiers at 100, 69.9, 39.9, 19.9 are 0, 1, 2, 3.
- [ ] **Step 2:** Game tests: `sleepRestores` (sanity 40, sleep, assert 75); `effectsArePrivate` (two mock players, one at sanity 10; assert only that player's connection received a mod sound packet after forcing an effect roll).
- [ ] **Step 3:** Run, expect FAIL; implement; run, expect PASS. Commit.

### Task 6: Operator command

**Files:** Create `command/EldritchCommand.java`, `gametest/CommandGameTest.java`. Modify `EldritchHorror.java`, `en_us.json`.

**Interfaces:**
- Produces, permission level 2 only: `/eldritch status [player]`, `/eldritch count set <player> <value>`, `/eldritch stage set <player> <1-7>`, `/eldritch sanity set <player> <0-100>`, `/eldritch omen <player>`, `/eldritch screecher summon <player>`, `/eldritch screecher visit <player>` (full warning sequence), `/eldritch screecher dismiss`. The two screecher subcommands are wired in Task 9.
- `status` is the only place sanity is ever shown, and only to operators.

- [ ] **Step 1:** Game tests: `setCountUpdatesStage` (set 12, assert count 12 and stage unchanged until dusk rules run); `nonOperatorRefused`.
- [ ] **Step 2:** Run, expect FAIL; implement; run, expect PASS. Commit.

### Task 7: Screecher schedule and adaptation rules

**Files:** Create `core/ScreecherSchedule.java`, `core/ScreecherAdaptation.java`, tests, `world/WorldHorror.java`, `gametest/WorldHorrorGameTest.java`.

**Interfaces:**
- Produces:
  - `enum DamageKind { MELEE, PROJECTILE, FIRE, EXPLOSION, MAGIC, OTHER }`
  - `ScreecherSchedule.nextInterval(RandomGenerator rng, boolean lastVisitDodged, HorrorConfig c): int`: uniform in `[screecherMinNights, screecherMaxNights]`; if dodged, multiplied by `screecherDodgedFactor`, rounded up, never below `screecherMinNightsFloor`.
  - `record Adaptations(Map<DamageKind,Integer> resistStacks, int returns)` with `double damageMultiplier(DamageKind k, HorrorConfig c)` (each stack multiplies by `1 - screecherAdaptResist`) and `double speedBonus(HorrorConfig c)` (`returns * screecherSpeedPerReturn`, capped at `screecherMaxSpeedBonus`).
  - `ScreecherAdaptation.afterDriveOff(Adaptations a, Map<DamageKind,Double> damageThisVisit, HorrorConfig c): Adaptations`: adds one stack to the kind that dealt most damage (ties: enum order), total stacks capped at `screecherMaxAdaptations`, `returns + 1`.
  - `WorldHorror` (saved with the Overworld): `int nightsUntilVisit`, `Adaptations adaptations`, `boolean visitActive`, `boolean lastVisitDodged`, `long lastTickedNight`; `static WorldHorror get(MinecraftServer)`.
- Rule: the schedule is world-wide (one shared screecher). `nightsUntilVisit` drops by one on each night in which at least one online player is at stage 2 or higher.

- [ ] **Step 1:** JUnit: interval stays within 8 to 15 over 10,000 draws and hits both ends; dodged interval is within 4 to 8; floor holds when configured max is 4; one drive-off with 100 melee and 50 fire adds a melee stack and `returns == 1`; melee multiplier after two stacks is 0.25; stacks stop at 4; speed bonus after 10 returns is 0.3.
- [ ] **Step 2:** Game test `worldStateSurvivesReload`: set values, save, reload the saved data, assert equal.
- [ ] **Step 3:** Run, expect FAIL; implement; run, expect PASS. Commit.

### Task 8: The screecher itself

**Files:** Create `entity/ModEntities.java`, `entity/ScreecherEntity.java`, `item/ModItems.java`, item model and texture files, `gametest/ScreecherEntityGameTest.java`. Modify `EldritchHorror.java`, `en_us.json`.

**Interfaces:**
- Consumes: `Adaptations`, `DamageKind`, `SanityTicker.markSeeingHorror`.
- Produces:
  - `ModEntities.SCREECHER`; `ModItems.STRANGE_SINEW` (name "Strange Sinew", no use yet).
  - `ScreecherEntity`: `void beginVisit(ServerPlayer target, Adaptations a)`, `boolean isDrivenOff()`, `Map<DamageKind,Double> damageThisVisit()`, `void leave(boolean drivenOff)`.
- Rules:
  - About 5 blocks tall, 1.2 wide; fast walker; step height 1; no swimming penalty.
  - Cannot die: health never drops below 1 from any source, including `/kill` being refused except for the void. Damage taken is multiplied by the adaptation multiplier for its kind and summed into `damageThisVisit`.
  - When the sum reaches `screecherDriveOffDamage`: plays `screech_near`, drops 1 to 2 Strange Sinew, and leaves (runs from players and is removed once unseen or after 10 seconds).
  - Hunts its target by sight and by sound; attacks with a long reach (4.5 blocks) that works through any opening it has line of sight through, so a one-block gap is not safety. It never breaks blocks. If it cannot reach the target it waits close by.
  - Leaves at dawn, when its target dies, or when its target logs out.
  - Not saved to disk (so a server stop cannot leave one behind).
  - Calls `markSeeingHorror` for each player with line of sight within `screecherSightRange`.

- [ ] **Step 1:** Game tests: `cannotBeKilled` (deal 10,000 melee damage in 50-point hits; entity is alive or has left, never dead, and no death loot beyond sinew); `driveOffAt150` (149 total: still hunting; 1 more: `isDrivenOff()` and 1 to 2 sinew on the ground); `adaptationHalvesDamage` (one melee stack; 100 melee counts as 50); `leavesAtDawn`; `leavesWhenTargetDies`; `neverBreaksBlocks` (target sealed in a 3×3 stone box for 600 ticks; every block of the box still present); `reachesThroughGap` (one-block gap at head height; target takes damage within 400 ticks); `notPersisted` (save and reload the chunk; no screecher present).
- [ ] **Step 2:** Run, expect FAIL; implement; run, expect PASS. Commit.

### Task 9: Screecher visits

**Files:** Create `world/ScreecherDirector.java`, `gametest/ScreecherDirectorGameTest.java`. Modify `EldritchCommand.java`, `EldritchHorror.java`.

**Interfaces:**
- Consumes: Tasks 4, 7, 8.
- Produces: `ScreecherDirector.register()`, `startVisit(MinecraftServer, ServerPlayer target)`, `dismiss(MinecraftServer)`, `boolean blocksSleep(ServerPlayer p)`.
- Rules:
  - On each dusk, tick the world schedule (Task 7 rule). When it reaches zero, pick a target at random among online Overworld players at stage 2 or higher.
  - Target at stage 2: play `screech_far` to players within `groupRadius` of the target, twice, 75 seconds apart. Nothing arrives. Not a dodge.
  - Target at stage 3 or higher: `screech_far` at `screecherFirstScreechSeconds`, `screech_near` at `screecherSecondScreechSeconds`, and at `screecherArrivalSeconds` the screecher spawns `screecherSpawnDistance` blocks from the target, out of the target's view where a valid spot exists, and hunts.
  - Sounds come from the direction it will arrive from.
  - Sleep: a bed refuses sleep with the vanilla "not safe" message while a screecher is within `screecherSleepBlockRadius` of the player. Before that, sleeping works. If the night is skipped by sleep during the warning phase, the visit ends, `lastVisitDodged = true`.
  - When the visit ends: if driven off, apply `ScreecherAdaptation.afterDriveOff`. Draw `nextInterval`. Clear `visitActive`.
  - On server start with `visitActive == true`: clear it, mark not dodged and not driven off, draw the next interval.
  - Changed after the final review: any escape from a real visit other than a drive-off, the target's death, or the screecher hunting until dawn counts as dodged, including a restart. A restart never grants an adaptation. See `docs/step-1-decisions.md`.

- [ ] **Step 1:** Game tests: `stageTwoOnlyHears` (no screecher entity after 200 seconds); `stageThreeArrives` (entity present within 170 seconds and within 64 blocks of the target, never spawning inside a block); `sleepRefusedWhenNear`; `sleepAllowedWhenFarAndCountsAsDodge` (next interval is 4 to 8); `driveOffAddsAdaptation`; `restartClearsActiveVisit`; `scheduleIgnoresNightsWithNoEligiblePlayer`; `targetLogsOutEndsVisit`.
- [ ] **Step 2:** Run, expect FAIL; implement; run, expect PASS. Commit.

### Task 10: How the screecher looks and sounds

**Files:** Create `ScreecherRenderer.java`, `ScreecherModel.java`, `screecher.geo.json`, `screecher.animation.json`, `screecher.png`, `tools/make_screecher_assets.py`, `docs/art/screecher/*.png`. Modify `EldritchHorrorClient.java`, `CREDITS.md`.

**Interfaces:**
- Consumes: `ModEntities.SCREECHER`.
- Produces: a GeckoLib-rendered screecher with animations `idle`, `walk`, `run`, `attack`, `screech`, `flee`.
- Shape, from the approved-direction mockup `docs/superpowers/specs/mockups/1-screecher.jpg`: starved torso with visible ribs, digitigrade legs, arms long enough to touch the ground, four long claws per hand, long neck, eyeless skull split vertically into a mouth. Bone names: `root, hips, leg_l/r_upper, leg_l/r_lower, foot_l/r, torso, ribs, shoulders, arm_l/r_upper, arm_l/r_lower, hand_l/r, neck, head, jaw_l, jaw_r`.
- Texture 128×128, bone-grey with darker joints and dark red inside the mouth, more detailed than the mockup.

- [ ] **Step 1:** Generate model, animation and texture files from `tools/make_screecher_assets.py` so they can be regenerated and adjusted. Validate both JSON files parse and that every bone named in an animation exists in the model (a unit test `ScreecherAssetsTest` reading the resource files).
- [ ] **Step 2:** Register the renderer. Run `./gradlew build`. Expected: success.
- [ ] **Step 3:** Render the model to `docs/art/screecher/` from front, side and three-quarter views, in two or three texture variants, for Levi's approval. Mark the one in use.
- [ ] **Step 4:** Try a client run under a virtual display to confirm the entity renders in the game; save a screenshot to `docs/art/screecher/in-game.png`. If a client cannot run in this environment, record that in `docs/playtest-step-1.md` as not verified. Commit.

### Task 11: Seeing things that are not there

**Files:** Create `net/PhantomPayload.java`, `client/PhantomManager.java`, `gametest/PhantomGameTest.java`. Modify `SanityTicker.java`, `EldritchHorror.java`, `EldritchHorrorClient.java`.

**Interfaces:**
- Produces: `record PhantomPayload(Vec3 pos, float yaw, int lifetimeTicks)` sent server to one client; `PhantomManager` draws a screecher at that spot on that client only.
- Rules: at tier 3, every 3 to 8 minutes at night, the server picks a spot 16 to 32 blocks from the player, on the ground, at the edge of or outside their view, and sends the payload to that player only. The phantom has no server entity, no collision and deals no damage. It vanishes when the player comes within 6 blocks, hits it, looks straight at it for 2 seconds, or after `lifetimeTicks` (default 400).

- [ ] **Step 1:** Game tests: `tierThreeSendsPhantomOnlyToThatPlayer`; `noPhantomAboveTierThree`; `phantomNeverCreatesServerEntity`.
- [ ] **Step 2:** Run, expect FAIL; implement; run, expect PASS. Commit.

### Task 12: Playtest notes and full check

**Files:** Create `docs/playtest-step-1.md`. Modify `README.md`.

- [ ] **Step 1:** Run `./gradlew clean build` and the full game-test task. Expected: all pass. Paste the summary lines into the playtest notes.
- [ ] **Step 2:** Add game tests for any Review Focus line not already covered by Tasks 2, 4, 7 and 9, and make them pass.
- [ ] **Step 3:** Write `docs/playtest-step-1.md` for Levi: how to install (Fabric Loader 0.20.1, Fabric API, GeckoLib 5.6, the built jar from `build/libs/`), what to expect on nights 1 to 12, the `/eldritch` commands that jump to each moment, what is placeholder (sounds, texture detail), and what could not be verified here.
- [ ] **Step 4:** Commit and push.
