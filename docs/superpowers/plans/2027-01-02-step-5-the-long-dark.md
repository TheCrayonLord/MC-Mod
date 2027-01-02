# Step 5: The Long Dark Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build the Long Dark: a season of horror that comes back again and again, with signs that warn of it, longer and darker nights in fog, a mind that frays faster, bolder creatures, a flower that blooms only then, and calmer days after.

**Architecture:** As in steps 1 to 4: decisions live in pure Java under `core`, and thin adapters in `world`, `entity`, `net`, `item`, `block`, `command` and `client` apply them to the game. The season is one small state for the whole world, saved in `WorldHorror`. What it changes about the creatures and sanity is not spread over their code: one rule makes a second set of settings out of the first, and everything that now asks for the settings asks for those that hold here and now. Longer nights use the game's own clock rate. Fog and darkness are layers in the game's own environment attributes on the client, which follow what the server sent.

**Tech Stack:** Minecraft 26.4.1 (Java 25), Fabric Loader 0.20.1, Fabric API 0.170.1+26.4.1, GeckoLib 5.6, JUnit 5, Fabric game tests. Python 3 with numpy and Pillow for generated models, textures and pictures; ffmpeg for cutting recordings.

**Spec:** `docs/superpowers/specs/2027-01-01-eldritch-horror-mod-design.md` (the Long Dark in 5.14; the night count in 5.1; sanity in 5.2; creatures in 5.3; the rule on banes and tools in 5.4; daytime in 5.5; journal in 5.12; standing rules in 3.1; step 5 in section 6). Levi's words for it, as noted: a recurring horror season, with longer, darker nights with fog, faster sanity drain and bolder creatures, warned by signs, something only found then, calmer days after; "test lengthened nights first, fall back to darker/foggier". Earlier decisions: `docs/step-1-decisions.md` to `docs/step-4-decisions.md`. API names found so far: `docs/dev/api-notes-26.4.1.md`.

**Starts from:** step 4 finished and merged. This plan was written while step 4 was being built, so what it says about step 4's classes comes from that plan. Where a name turned out differently, use the real one and say so in the report.

## Global Constraints

- Mod id `eldritchhorror`; base package `io.github.thecrayonlord.eldritchhorror`.
- `core` imports nothing from `net.minecraft`, `net.fabricmc` or `com.geckolib`.
- Every gameplay number is a setting with validation in `sanitized()` (lower and upper limits; a bad value falls back to its default; a broken relationship between settings resets that group) and a test. No gameplay number is a literal in an adapter. Steering and smoothing constants may be named constants.
- New fields in saved data use optional codec fields, so worlds saved by steps 1 to 4 load. A settings file written by an earlier step gains the new settings at their defaults and keeps its existing values. A new setting goes at the end of its group, and the new group goes after the last one, so the old keys keep their order.
- Server-authoritative. Nothing ever tells a player their sanity, their stage, their night count or their grudge, except the operator-only `/eldritch status`. **Nothing tells a player that it is the Long Dark, how far it has got or when it comes, but signs in the world.** A client is sent how the sky looks now, and never a phase or a number of nights. A modified client can take the fog away, as it can the game's own, and gains nothing else.
- The common source set references no client-only class. The mod must start on a dedicated server.
- No creature breaks, places or changes a block, opens a door, or picks up items. The one block that the mod itself puts into the world in this step is the darkbloom: only in empty air on natural ground, replacing nothing, and gone by itself.
- A world query never loads or generates land; unloaded land counts as unsuitable.
- The stranger's sightings stay private: only the player who is watched is sent anything.
- On Peaceful, no creature of this mod comes.
- Dying only loses items. Night count, sanity, grudge and the journal's contents survive death.
- Nothing from any other mod is copied: no code, model, texture or sound. Vanilla textures and sound files are not copied into this mod either. A recording is added only if its source page was opened and says CC0, and `CREDITS.md` names the page and the author.
- Models stay as GeckoLib/Blockbench JSON written by a script in `tools/`, so they can be regenerated and adjusted by hand. Pictures go in `docs/art/` for Levi's approval; what is in the game before that approval is a proposal and says so in the notes.
- No model name or identifier of any AI system in code, comments, commit subjects or docs.
- `export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64` before Gradle. `./gradlew test` runs unit tests, `./gradlew runGameTest` the game tests, `./gradlew build` both. A new game-test class must be listed in `src/gametest/resources/fabric.mod.json`. **Only one Gradle build runs in a tree at a time**, and a real client counts as one.
- Game tests must not depend on the natural schedule: `GameTestSetup` holds every natural countdown off for the test world, the season's among them, and each test that changes shared state (time, **clock rate**, weather, difficulty, world border, **the season**) restores it.
- Tasks 1 and 2 come first, one after the other. After them two builders may work in two trees: Tasks 3, 6 and 7 in one, Tasks 4 and 5 in the other. Both lanes touch `EldritchHorror.java`, `LongDark.java` and `en_us.json`, so keep each change there small and merge after every task. Tasks 8 and 9 come last, in the merged tree. Alone, do them in the order of their numbers.

## Review Focus

1. **The clock that never comes back.** The server crashes in a long night, a single player quits in it, an operator changes the rate in it, or the mod is taken out afterwards. Days must never stay slow, and a rate that someone else set must never be undone. Tests in Tasks 1 and 3.
2. **The friend who does not go to bed.** Two sleep and one is away from the keyboard, in the Nether, or logs out: nobody is stuck in bed, the night ends for all at the same moment, and it is counted once for each. Alone, a bed works as it always did. Test in Task 3.
3. **A newcomer's first night is a dark one.** A player at stage 1 joins, alone or beside a veteran, in the worst night of a season. They get the dark and the fog, and no creature that their group's stage does not allow. Test in Task 6.
4. **Fog that stays, or blinds where it should not.** In a house, a cave or under water, after dawn, after logging in again, on coming back from the Nether, and on a server without the mod. Tests in Task 4.
5. **The flower as a farm or a nuisance.** Waiting in one place, logging in and out, two accounts, or `/time set` must not yield more; none may appear in, on or in place of anything that a player built; none may be left standing by day. Tests in Task 7.

## Decisions made for this plan

Each is a call made on Levi's behalf and goes into `docs/step-5-decisions.md` in Task 9, with what it costs if wrong.

**When it comes**

- **Every 12 to 20 nights, for 3 nights or 4, with 2 nights of warning before and 3 calm days after.** One round is then 19 to 28 nights, or 6 to 10 hours of play without sleeping. Reason: often enough to be a season, rare enough to be dreaded, and uneven, as the screecher's visits are, so that only the signs tell.
- **The first wait is 8 to 12 nights, and runs only in nights when somebody of stage 2 or more is there.** So a new world has its first dark night between about nights 15 and 19. Reason: by then a player knows what an ordinary night is like.
- **It is counted in nights that somebody saw, by the night index the mod already uses**, once each, slept or not. A server with nobody on waits, and a jump of the clock counts as one. Reason: nobody should log in to find that it came and went, and it is how the screecher is counted.
- **The whole world shares it.** Reason: a sky that is dark for one and clear for the friend beside them would be a hallucination, and those exist already.

**The nights**

- **A dark night lasts half as long again:** 13.6 minutes for 9.1. The game can do this by itself (Task 1), by running its clock slower from dusk to dawn. Days keep their length. Reason: long enough to feel wrong, and not so long that whoever sits it out is bored.
- **If Task 1 finds that it cannot be done safely, nights keep their length**, and are darker (a quarter of the light of night for 0.4 of it), foggier (28 blocks for 40), harder on the mind (2.25 times for 1.5, which takes as much in a night) and one more in number.
- **Fog closes in at about 40 blocks under the open sky, and lifts under a roof.** Reason: most creatures appear 30 to 50 blocks away, so they come out of it. In a cave or a house it would only be a nuisance.
- **A bed skips a dark night only if everyone in the Overworld sleeps, whatever the game rule says, and gives the mind half the rest.** Alone, that is one person. Reason: Levi decided that one may rush to a bed to dodge the screecher, so beds stay a refuge; but no one friend may end for all what the others went out for. A setting can forbid skipping altogether.
- **Omens, stages and the night count are untouched.** A dark night counts as one, as any other.

**The creatures**, each bolder in one way, and only in a dark night

- **The stranger** watches from 0.6 of its distance, and lets a player come nearer before it slips away. It still never touches anyone.
- **The screecher** comes on more of these nights (a chance of 0.35 in each, at most one visit in a season), and screeches and appears 32 blocks away for 48. The time between warning and arrival stays the same. Reason: that time is the fair part.
- **Night-gaunts** hunt one stage earlier, from stage 2. **Deep Ones** go 16 blocks farther from their water, so a house 30 blocks inland is no longer out of reach, though its door still holds. **The kraken** comes twice as soon, by both of its countdowns; its warning stays.
- Lanterns, floats, idols and scrolls work as ever. Reason: they are what one prepares in the days of warning.

**The signs**, so that they can be learned

- **Sky:** the stars go out. On the first night of warning half of them are gone and on the second all, and the colour drains from sunset and sunrise. **Animals:** by day they stop now and then and all face west, where it will get dark, and not the player, as on an omen night. **Villagers** go home two hours of the clock early. **Sound:** one long, low call from the west, ten seconds after dusk, on each night of warning and on the first dark one. Everyone in the Overworld hears it, also underground. Reason: whoever misses one meets another, and none is like the signs of a new stage.

**What is found only then**

- **The darkbloom**, a pale flower that glows faintly. It opens in dark nights alone, on open natural ground 16 to 40 blocks from a player who is out under the sky, two a night for each, and is gone by dawn. Reason: it can only be had by going out into the fog, and only then.
- **It has two uses.** With a ward scroll (step 4) it makes one that can be read three times. With honey it makes a steadying draught, under which the mind suffers half as much for ten minutes. Reason: a stock for the next season, made with an item of step 4, and neither makes anyone immune. Banes and dreams can use it later.

**After**

- **For three days and nights the mind suffers half as much at night and daylight mends it twice as fast; creatures' waits run at half speed, and no visit of the screecher begins.** What is already there stays as dangerous as it is. Reason: gentler, not safe.

**On Peaceful** the sky, the signs and the long nights come, and neither creatures nor darkblooms do.

## File Structure

```
src/main/java/io/github/thecrayonlord/eldritchhorror/
  core/HorrorConfig.java                 (modify) one more group, longDark
  core/settings/LongDarkSettings.java    every setting of this step
  core/LongDarkSeason.java               the phases and how nights move them
  core/LongDarkRules.java                the settings that hold in a dark or a calm night; clock rate; pace; who must sleep
  core/LongDarkSky.java                  how the sky looks in each phase
  core/Mood.java                         USUAL, DARK, CALM
  world/LongDark.java                    the season in the world: counting, asking, settings that hold now
  world/LongDarkClock.java               the clock's rate
  world/LongDarkSigns.java               animals and the call
  world/Darkblooms.java                  where and when one grows
  world/WorldHorror.java, NightTracker.java, SanityTicker.java, Omens.java, Journals.java and the five directors (modify)
  net/LongDarkPayload.java
  mixin/ServerLevelMixin.java            villagers' hours
  block/DarkbloomBlock.java, ModBlocks.java (modify)
  item/SteadyingDraughtItem.java, the ward scroll's item, ModItems.java (modify)
  command/EldritchCommand.java (modify)
src/client/java/.../client/              LongDarkView, mixin/ClientLevelMixin
src/main/resources/                      block tag, recipes, block state, textures, the call, en_us.json
tools/                                   make_item_textures.py, make_placeholder_sounds.py (modify)
docs/                                    dev/long-dark-clock.md, art/long-dark/, art/darkbloom/, playtest-step-5.md, step-5-decisions.md
```

---

### Task 1: Can a night be made longer?

A trial with a written answer. Its code is thrown away; the answer stays, and so do its tests if the answer is yes.

**Files:**
- Create: `docs/dev/long-dark-clock.md`
- Modify: `docs/dev/api-notes-26.4.1.md`; this plan, if the answer is no
- Test: `ClockRateGameTest.java` with its own test environment (kept if the answer is yes)

**What reading the game has shown already** (to be confirmed by running it):
- Each world clock has a rate. `level.clockManager().setRate(clock, rate)` sets it, saves it with the world (`ClockState`, field `rate`) and sends it to everyone; clients move sun and moon by it (`ClientClockManager.tick`), and a player who joins gets it. `/time rate` is the command for it. Day number and time of day come from the same count of ticks, which still passes through every tick, only slower.
- Sleep moves the clock to `WAKE_UP_FROM_SLEEP` and leaves the rate alone. Game time, and with it crops, furnaces and the kraken's quiet days, is another count and does not change.
- **The danger:** the rate is saved by the game. After a crash in a long night, and then without the mod, every day would be slow until someone typed `/time rate 1`.
- At a slower rate the clock can stand on one tick for two of the server's. `VillageSiege` rolls at one exact tick, so it may roll twice. Nothing in the mod waits for an exact tick but `NightTracker.sleepJustEnded`, which is asked at the moment of waking.

- [ ] **Step 1:** Write the questions into `docs/dev/long-dark-clock.md`, each with room for an answer and its proof: (a) Does a night at rate 1/1.5 take 16,377 ticks of the server for 10,918, to within 20, and the day after it its usual length? (b) Does the night count, `NightTally.weight`, `nightIndex`, an omen, a stage and the screecher's schedule come out the same as in a usual night? (c) Does sleep skip the rest, alone and for two, count the night once, and leave the day number right? (d) Do sun and moon move evenly in a real client, without a jump at dusk, at dawn, on joining in mid-night, or with two clients? (e) What is in the save after quitting in mid-night, after killing the server, and after a start without the mod? (f) What do `/time set`, `/time add`, `/time pause`, `/time rate`, `/tick rate`, `/tick freeze` and the game rule `advance_time` do with it? (g) Do phantoms (time since rest), a village siege, the dimension of the End and a data pack's own clock show anything odd? (h) If another mod sets the rate, or moves the clock by itself each tick, what happens?
- [ ] **Step 2:** Answer them: game tests `aSlowNightCountsAsOne`, `sleepEndsASlowNight`, `theRateOutlivesASave` for what one server can show; a dedicated server and two real clients for the rest. Look also at the two other ways and say in one line each why not: pausing the clock every other tick (a packet to everyone each time), and setting the clock back (the day number goes wrong).
- [ ] **Step 3:** Write the answer at the top of the document, as **yes** or **no** with the reason. It is yes if (a) to (d) hold, (e) can be made good at every start and stop of the server, and (h) ends in an ordinary night and not in a fight over the clock.
- [ ] **Step 4:** If it is no: set the defaults in Task 2 to `nightLength` 1.0, `skyLight` 0.25, `fogDistance` 28, `drainFactor` 2.25, `lengthMinNights` 4, `lengthMaxNights` 5; leave the clock out of Task 3, and keep its beds; and change this plan to say so before going on. Nothing else depends on the length of the night.
- [ ] **Step 5:** Run `./gradlew build`; it passes. Commit: "Find out whether nights can be made longer".

### Task 2: The season

**Files:**
- Create: `core/LongDarkSeason.java`, `core/Mood.java`, `core/settings/LongDarkSettings.java`, `world/LongDark.java`, `src/test/resources/settings-step-4.json`
- Modify: `core/HorrorConfig.java`, `world/WorldHorror.java`, `command/EldritchCommand.java`, `EldritchHorror.java`, `en_us.json`, `GameTestSetup.java`, `WorldState.java`
- Test: `LongDarkSeasonTest.java`, `LongDarkGameTest.java` (new), `HorrorConfigTest`, `SettingsFileTest`, `WorldHorrorGameTest`, `CommandGameTest`

**Interfaces:**
- Group `longDark`, last in `HorrorConfig`, prefix `longDark`. All of its settings are made here; the later tasks use them. Key without its prefix, default, limits:

| Setting | Default | Limits | What it is |
| --- | --- | --- | --- |
| `firstMinNights`, `firstMaxNights` | 8, 12 | 1..1000 | the first wait, in nights |
| `minNights`, `maxNights` | 12, 20 | 1..1000 | each later wait |
| `fromStage` | 2 | 1..7 | someone this far on must be there for a wait to run |
| `warningNights` | 2 | 0..10 | nights with signs before it |
| `lengthMinNights`, `lengthMaxNights` | 3, 4 | 0..30 | its dark nights; 0 for both, and it never comes |
| `calmNights` | 3 | 0..30 | the calm after |
| `nightLength` | 1.5 | 1..4 | a dark night's length, against a usual one |
| `fadeSeconds` | 60 | 1..600 | how long dark and fog take to come and go |
| `fogDistance` | 40 | 16..512 | where the fog closes, in blocks; 512 is as good as none |
| `skyLight` | 0.4 | 0..1 | the share of a night's light that is left |
| `sleepersPercent` | 100 | 0..101 | who must sleep to skip one; the game rule holds if it asks for more, and at 101 nobody can |
| `restFactor` | 0.5 | 0..1 | the share of its rest that sleep in one gives |
| `drainFactor` | 1.5 | 1..10 | how much faster the mind suffers |
| `signRadius` | 32 | 4..128 | how near a player animals give the sign, in blocks |
| `villagersEarly` | 2000 | 0..6000 | how much sooner villagers go home, in ticks of the clock |
| `callSeconds` | 10 | 0..300 | from dusk to the call |
| `strangerNearness` | 0.6 | 0.25..1 | the share of its distances that the stranger keeps |
| `visitChance` | 0.35 | 0..1 | that the screecher comes on a dark night when it is not due |
| `screecherDistance` | 32 | 17..128 | how far off it screeches and appears, in blocks |
| `gauntStagesEarlier` | 1 | 0..6 | how many stages sooner night-gaunts hunt |
| `deepOneFarther` | 16 | 0..64 | how many blocks farther inland Deep Ones go |
| `krakenHaste` | 2.0 | 1..10 | how much faster the time until the kraken runs |
| `calmDrainFactor` | 0.5 | 0..1 | the share of its suffering the mind has in the calm |
| `calmRestoreFactor` | 2.0 | 1..10 | how much faster daylight mends it then |
| `calmPace` | 0.5 | 0..1 | how fast creatures' waits run then; 0 stops them |
| `bloomsPerNight` | 2 | 0..16 | darkblooms for one player in one night |
| `bloomSeconds` | 120 | 5..3600 | time under the open sky from one to the next |
| `bloomMinDistance`, `bloomMaxDistance` | 16, 40 | 4..96 | how far from the player one opens, in blocks |
| `scrollReadings` | 3 | 1..16 | how often a lasting ward scroll can be read |
| `draughtMinutes` | 10 | 1..60 | how long the draught holds |
| `draughtDrainFactor` | 0.5 | 0..1 | the share of its suffering the mind has under it |

  A minimum above its maximum resets the group.
- `LongDarkSeason(Phase phase, int nightsLeft, long lastNight, boolean visitHad)`, `Phase` `QUIET`, `WARNING`, `DARK`, `CALM`. `atDusk(season, night, someoneFarEnough, rng, c)` and `atDawn(season, rng, c)` give the next. `QUIET` and `WARNING` end at a dusk, `DARK` and `CALM` at a dawn: a wait of n ends at the nth dusk, which opens the first warning night; two warning nights, and the dusk after them is the first dark one; the dawn after the last dark night opens the calm, and the dawn after the last calm night the next wait. A phase of 0 nights is passed over. A dusk with the same night index as the last does nothing. `first(rng, c)` draws the first wait.
- `WorldHorror` saves it as the optional field `long_dark`. Without one, `first` is drawn; so an old world, however late, has a full first wait before it.
- `LongDark`: registered after `NightTracker` and before every director, so that dusk has settled the season before the others ask. It counts a dusk when `NightTracker.isNight`, the index is new and at least one player is on (in `QUIET`, one of `fromStage`). `phase(server)`, `isDarkNight(ServerLevel)` (phase `DARK`, and the night that was counted), `mood(ServerLevel)` (`CALM` by day and night in the calm), `season`, `setSeason`.
- Commands, operators only: `/eldritch longdark status` (phase, nights left, whether its visit is had, the clock's rate), `warn`, `start`, `calm`, `end`. By day `warn` and `start` take hold at the coming dusk; by night at once, and that night counts as the first. `calm` begins the calm now, and `end` draws the next wait. `/eldritch status` does not change.

- [ ] **Step 1:** Keep the settings file that the finished step 4 writes as `settings-step-4.json`. Unit tests: every setting's default and limits; `SettingsFileTest` reads that file with every old value kept and the new keys last; a whole round with a fixed random number, dusk by dusk, naming the phase of each day and night; `phasesOfNoNightsArePassedOver` (each alone, and warning and calm both); `noLengthMeansNever`; `theSameNightIsCountedOnce`; `aClockSetBackCountsOneNight`; `aWaitNeedsSomeoneFarEnough` and `anythingElseNeedsOnlySomeone`. Game tests: `aWorldFromStepFourWaitsForItsFirst` (the old saved shape loads with all it held and draws 8 to 12); `theSeasonSurvivesSaving` in each phase; `nobodyOnCountsNothing`; `aJumpOfFiveNightsCountsOne`; `itsPhasesFollowTheClock` (two whole dark nights and the dawns between); the five commands by day and by night, and that nobody else may use them; `nothingTellsPlayersOfIt` (no chat, title or overlay message in a whole round).
- [ ] **Step 2:** Run `./gradlew test`; the new tests fail to compile.
- [ ] **Step 3:** Implement. `GameTestSetup` puts the season on `QUIET` with the longest wait. `WorldState` keeps it and the clock's rate for tests.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times.
- [ ] **Step 5:** Commit: "Count the nights to the Long Dark".

### Task 3: Long nights and beds

**Files:**
- Create: `core/LongDarkRules.java`, `world/LongDarkClock.java`
- Modify: `world/LongDark.java`, `world/NightTracker.java`, `world/WorldHorror.java`
- Test: `LongDarkRulesTest.java`, `LongDarkClockGameTest.java`, `LongDarkSleepGameTest.java` (new, each with a test environment of its own), `NightTrackerGameTest`

**Interfaces:**
- `LongDarkRules.clockRate(float before, c)`: that rate divided by `nightLength`. `LongDarkClock.tick(server)`: as a dark night begins it notes the rate it found and the one it set (saved as the optional field `long_dark_clock`), and as the night ends, by dawn, sleep, `/time set` or a command, puts the first back. If the rate is no longer the one it set, somebody else changed it: it leaves it, forgets its note, and does not touch the clock again that night. With a length of 1 it does nothing at all.
- On `SERVER_STOPPING` the rate is put back before the world is saved, and a dark night that goes on is slowed again after the start. On `SERVER_STARTED` a note left by a crash is made good first.
- Beds: `EntitySleepEvents.ALLOW_RESETTING_TIME` refuses in a dark night until `LongDarkRules.maySkip(asleep, present, percentOfTheGame, c)` holds for the Overworld's players, without spectators. Those in other dimensions do not count, as in the game. Whoever lies there when day comes by itself has slept, as now.
- `NightTracker.sleptThrough` gives `restoreSleep` times `restFactor` if the night that was slept through was a dark one.

- [ ] **Step 1:** Unit tests: the rate at lengths 1, 1.5 and 4 and from a rate that was not 1; `maySkip` for 1 of 1, 1 of 2, 2 of 2, at 50, 100 and 101, and with a game rule above and below. Game tests: `aDarkNightIsLongerAndTheDayIsNot` (at a rate of the test's own, so that it takes seconds); `aUsualNightIsUntouched`; `theClockComesBackAtDawn`, `…AfterSleep`, `…AfterTimeSet`, `…AfterEnd`; `stoppingTheServerPutsItBack` and `aCrashIsMadeGoodAtTheStart` (the note as a crash leaves it); `aRateThatSomeoneElseSetStays` (in the night, and one from before it); `theNightCountsOnceWithItsWeight` (half outside and half below, as in a usual night); `aloneABedSkipsIt`; `aFriendOutsideKeepsTheNight` (and it is skipped when they lie down, log out or go to the Nether); `nobodyIsStuckInBed` (dawn comes by itself); `sleepGivesHalfTheRest`; `atOneHundredAndOneNobodySkips`; `aGameRuleOfOneHelpsNobodyInTheDark`; `theScreecherStillKeepsPlayersUp`; `aUsualNightKeepsTheGameRule`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. If the game rule is lower than the setting, the game may still write "Sleeping through this night" while it does not; leave it, and list it among the known small things.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` ten more times, as this is time shared between tests. With a dedicated server and two real clients: one whole dark night, one joining in the middle of it, one sleeping alone and both; then kill the server in a dark night, and start it with and without the mod. Report what the clock did each time, and add it to `docs/dev/long-dark-clock.md`.
- [ ] **Step 5:** Commit: "Make the nights of the Long Dark longer".

### Task 4: Darkness and fog

**Files:**
- Create: `core/LongDarkSky.java`, `net/LongDarkPayload.java`, client `LongDarkView.java`, client `mixin/ClientLevelMixin.java`
- Modify: `world/LongDark.java`, both entry points, `eldritchhorror.client.mixins.json`
- Test: `LongDarkSkyTest.java`, `LongDarkViewTest.java` (client), `LongDarkSkyGameTest.java` (new), `docs/art/long-dark/`

**Interfaces:**
- `LongDarkSky(double light, double fogDistance, double stars, double twilight)`: shares from 0 to 1 and a distance; `USUAL` is 1, 512, 1, 1. `LongDarkSky.of(season, night, c)`: in the warning, stars and twilight are `(nightsLeft - 1) / warningNights`, with this night counted in `nightsLeft`, and so 0 on the last, and they hold through the day that follows; in a dark night light and fog by the settings and no stars; from its dawn, and in the calm, as usual.
- `LongDarkPayload(float light, float fogDistance, float stars, float twilight, int fadeTicks)`, sent to everyone when what it says changes, and with no fade to a player who joins, respawns or changes dimension. Values out of range are clamped on the client. `LongDark` sends nothing to a client that does not know it.
- `LongDarkView` holds what was sent, moves evenly from the old to the new over the fade, and forgets all on disconnect. `ClientLevelMixin` adds its layers at the end of `ClientLevel.addEnvironmentAttributeLayers`, in the Overworld alone: `SKY_LIGHT_FACTOR`, `STAR_BRIGHTNESS`, `SUNRISE_SUNSET_COLOR` and `FOG_COLOR` as time-based ones, and `FOG_START_DISTANCE`, `FOG_END_DISTANCE`, `SKY_FOG_END_DISTANCE` and `CLOUD_FOG_END_DISTANCE` as positional ones. The fog's strength at a place goes by the light of the sky there, as the game's rain fog does: full at 15, none at 8 and below. It only ever brings fog nearer.
- The server's own light levels do not change, so monsters appear where they would on any night.

- [ ] **Step 1:** Unit tests: the sky of every night and day of a round, at 0, 1, 2 and 5 nights of warning; `twoWarningNightsTakeHalfTheStarsAndThenAll`; the view at the start, middle and end of a fade, a change in the middle of one without a jump, and after a disconnect; fog at sky light 15, 12, 8 and 0; a biome or rain whose fog is nearer already keeps it; absurd values clamped. Game tests: `everyoneIsSentTheSameSky`; `whoJoinsIsSentItAtOnce`, `…RespawnsToo`, `…ComesBackFromTheNetherToo`; `theSkyIsUsualAgainAtDawn`, `…AfterSleep`, `…AfterEnd`; `onlyAChangeIsSent` (one packet a dusk, not one a tick); `thePacketHoldsNoNights`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes, and the mod starts on a dedicated server. Real client at default brightness: pairs of a usual and a dark midnight on a plain, in a forest, at the sea and at a village (`docs/art/long-dark/in-game-*.png`); from inside a lit house through its window; in a cave; under water; at full moon and in rain; with night vision; the two nights of warning and an ashen sunset; 30 seconds into the fade. Say for each whether one can still walk without falling into holes, how far off a torch, a screecher and a Deep One can be made out, and whether any edge or jump shows at a doorway. `README.md` calls the look a proposal.
- [ ] **Step 5:** Commit: "Bring darkness and fog with the Long Dark".

### Task 5: The signs

**Files:**
- Create: `world/LongDarkSigns.java`, `mixin/ServerLevelMixin.java`, `sounds/long_dark_call.ogg`
- Modify: `world/Omens.java`, `sound/ModSounds.java`, `sounds.json`, `tools/make_placeholder_sounds.py`, `eldritchhorror.mixins.json`, `EldritchHorror.java`, `en_us.json`, `CREDITS.md`
- Test: `LongDarkSignsGameTest.java` (new), `SoundFilesTest`, `NightTrackerGameTest` (omens)

**Interfaces:**
- **Animals:** on each day of warning, and on the day before the first dark night, every animal within `signRadius` of a player in the Overworld stops for 5 seconds in each 30, all in the same seconds, and faces west. `Omens.StareGoal` is given a direction as well as a player to look at. An animal that flees, is ridden, led, in love or sitting is left alone.
- **Villagers:** `ServerLevelMixin` adds a layer for `VILLAGER_ACTIVITY` and `BABY_VILLAGER_ACTIVITY` to the Overworld's environment attributes: on the same days the activity is `REST` from `villagersEarly` ticks before it would be. Nothing about the villagers is saved.
- **Sky:** Task 4's stars and twilight.
- **The call:** `ModSounds.LONG_DARK_CALL`, played with `playTo` from the west to everyone in the Overworld, `callSeconds` after the dusk of each warning night and of the first dark one, which is nearer and louder. Not to a player who is not there at that moment. An omen's drone at the same dusk plays as it did, and so comes first.

- [ ] **Step 1:** Game tests: `animalsAllFaceWest` (cow, sheep, pig, chicken and goat, all within 20 degrees; two players far apart have the same direction) and `notAtThePlayer`; `onlyInTheDaysOfWarning` (not in a quiet, dark or calm day, and not by night); `ridingAndFleeingGoOn`; `villagersGoHomeEarly` (the activity asked of the level at 9999 and 10000; a baby's too; as usual from 12000) and `onlyInTheDaysOfWarning`; `theCallComesOnceADusk` (each of the warning's two and the first dark one; none after) `andFromTheWest`, `alsoUndergroundAndNotInTheNether`; `anOmenKeepsItsOwnSigns` (omen and warning in one night: the animals look at the player). `SoundFilesTest` covers the new sound.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. For the call look for three CC0 recordings of something living or old: a whale, a ship's horn, a conch, wind over a hollow. **No voice made by a program**, as Levi has turned down every sound that seemed robotic. Open each source page and check licence and author on it. Put the best in the game, one channel, 6 to 10 seconds, faded at its end; if none can be had, the script writes a placeholder, and the report says so. Leave all candidates in the scratchpad for Levi and name their paths in the report.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. Real client: `in-game-animals.png` of a meadow at noon in the warning, and a village at 10500.
- [ ] **Step 5:** Commit: "Let the world give warning of the Long Dark".

### Task 6: Frayed minds and bolder creatures

**Files:**
- Modify: `core/LongDarkRules.java`, `world/LongDark.java`, `world/SanityTicker.java`, `world/ScreecherDirector.java`, `world/ScreecherSpawnPoint.java`, `world/StrangerDirector.java`, `world/GauntDirector.java`, `world/DeepOneDirector.java`, `world/KrakenDirector.java`, `entity/DeepOneEntity.java`, `entity/NightGauntEntity.java`
- Test: `LongDarkRulesTest`, `LongDarkCreaturesGameTest.java` (new), `SanityGameTest`, `ScreecherDirectorGameTest`, `CrossFeatureGameTest`

**Interfaces:**
- `LongDarkRules.settings(HorrorConfig base, Mood mood)`, and `LongDark.config(ServerLevel)`, which gives the one of three, made once, that holds there now. `USUAL` is the base itself. What it changes and nothing else:

| | In a dark night | In the calm |
| --- | --- | --- |
| Sanity | the three drains × `drainFactor` | the three drains × `calmDrainFactor`, `restoreDaylight` × `calmRestoreFactor` |
| Stranger | `minDistance`, `maxDistance`, `slipDistance`, `vanishDistance` × `strangerNearness` | |
| Screecher | `spawnDistance` at most `screecherDistance`, but always beyond its search radius | |
| Night-gaunts | `fromStage` less `gauntStagesEarlier`, at least 1 | |
| Deep Ones | `landRange` and `shoreDistance` + `deepOneFarther` | |

  Each result lies within its own group's limits, so `sanitized()` changes nothing in it.
- `LongDarkRules.ticks(double pace, long gameTime)`: how many ticks of a countdown pass in this one, without keeping anything: on average the pace. `LongDark.pace(level, creature)`: for the kraken `krakenHaste` in a dark night; for the kraken, night-gaunts and Deep Ones `calmPace` in the calm; else 1. Times of grace and quiet, warnings and fights always run at 1.
- Where the directors, `SanityTicker` and the two entities ask `EldritchHorror.config()` about something in the Overworld, they ask `LongDark.config(level)`. A visit and a sighting keep the settings they began with. Other dimensions have `USUAL`.
- `ScreecherDirector.tickSchedule`: on a dark night when none is due, none is on, `visitHad` is false and someone hears it who is a good target, one begins by `visitChance`. Any visit in a dark night sets `visitHad`, also one that was due. In the calm the wait stands still and none begins, also not one that is overdue; an operator's command still works.
- A gentler or bolder night never changes what is already hunting, except that it ends at dawn as ever.

- [ ] **Step 1:** Unit tests: `theDerivedSettingsAreLegal` (base at its defaults, and with each changed setting at both limits); `nothingElseChanges` (compare every other key); `ticks` at 0, 0.5, 1, 2 and 2.5 adds up to the pace over 1000 ticks, from any start. Game tests: `theMindSuffersFasterInADarkNight`, `…LessInTheCalm`, `daylightMendsMoreInTheCalm`, `theNetherIsNoWorse`; `theStrangerStandsNearer` (and still slips away and is gone; at its nearest it is never within 4 blocks); `theScreecherComesMoreOften` (chance 1: on the first dark night; chance 0: not), `onlyOneVisitASeason`, `aStageOneWorldHasNoVisit`, `itAppearsNearerWithTheSameWarning` (150 seconds), `noVisitBeginsInTheCalm`; `nightGauntsHuntAtStageTwoOnlyInTheDark`; `deepOnesComeToAHouseThirtyBlocksInland`, `aDoorAndAnIdolStillStopThem`, `theyGoHomeAtDawnFromFartherOut`; `theKrakenComesTwiceAsSoon` (boat, swimmer and diver) and `itsWarningIsAsLong`; `waitsRunSlowerInTheCalm` (three creatures); `aNewcomerIsSpared` (stage 1 beside stage 5, each creature: none comes, and night and fog are theirs all the same); `wardsHoldInTheDark` (lantern, float, idol, scroll); `onPeacefulNothingComes`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. `/eldritch status` shows countdowns as they stand, not what the pace makes of them.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` ten more times. **The report gives these worked-out figures:** sanity at each dawn of a season of four nights for a player who starts at 100 and is out all night, who stays by a fire indoors, and who sleeps, next to four usual nights; and the chance of a screecher's visit in a season. Whoever stays by the fire must not fall below 70 by the dark alone, and whoever is out all night should be below 50 at the second dawn and below 30 at the third. If not, change `drainFactor` and report the old and new figures.
- [ ] **Step 5:** Commit: "Make the creatures bolder in the Long Dark".

### Task 7: The darkbloom

**Files:**
- Create: `block/DarkbloomBlock.java`, `world/Darkblooms.java`, `item/SteadyingDraughtItem.java`, block state, model, textures, `loot_table/blocks/darkbloom.json`, block tag `darkbloom_soil.json`, recipes `lasting_ward_scroll.json` and `steadying_draught.json` with their advancements
- Modify: `block/ModBlocks.java`, `item/ModItems.java`, step 4's `item/WardScrollItem.java`, `world/SanityTicker.java`, `EldritchHorror.java`, client entry point (the cut-out layer), `tools/make_item_textures.py`, `en_us.json`, `CREDITS.md`, `docs/art/darkbloom/`
- Test: `DarkbloomGameTest.java` (new), `LongDarkRulesTest`, `SanityGameTest`, `MoreItemsGameTest`, `ItemAssetsTest`

**Interfaces:**
- `Darkblooms`: in a dark night, for each player who is alive, in survival or adventure, in the Overworld and under the open sky, and not on Peaceful, counts seconds; after each `bloomSeconds` one opens, up to `bloomsPerNight`. How many a player has had in which night is saved with them and survives death. The place is random between the two distances: the top of the land (`MOTION_BLOCKING_NO_LEAVES`), loaded, in empty air, under the open sky, on a block of `darkbloom_soil` (the game's dirt and grass, sand, mud, moss, snow blocks), with no block within 2 to a side that is not natural, and out of the player's view if there is such a place. Without one it tries again after 5 seconds, and it does not count.
- `darkbloom` (block): a low pale flower, with no collision, a light of 4 and a slow grey mote. It breaks at a touch and gives one `darkbloom`. It looks every 5 seconds, by a scheduled tick that is saved with the land, and if it is not a dark night, is gone in a puff and leaves nothing; so also one that was unloaded, or placed by a command. Water, pistons and losing its soil destroy it without a drop.
- `darkbloom` (item): cannot be planted, and its tooltip says so in plain words.
- **Lasting ward scroll:** a ward scroll of any of the three kinds and a darkbloom give the same scroll with `scrollReadings` readings. New component `readings` (absent means one), shown in the tooltip; a reading that does nothing uses none. It cannot be renewed once begun.
- **Steadying draught:** a darkbloom and a honey bottle. Drunk as honey is, it gives back the glass bottle, and for `draughtMinutes` of the player's time in the game the three drains are times `draughtDrainFactor`, on top of what the night does. A second one starts the time again and does not add to it. It restores nothing, ends at death and shows no icon: its tooltip says "It keeps the mind still for a while." Stacks to 16.

- [ ] **Step 1:** Unit tests: draught and night together, and both limits. Game tests: `opensOnlyInADarkNight`, `onlyForWhoIsOutside`, `noMoreThanItsNumberANight` (also after logging out and in, after death, and with the clock set back), `aFriendHasTheirOwn`; `neverOnWhatIsBuilt` (a plank floor, a path, farmland, a garden between two fences, a roof of earth over a house, a carpet or a flower in the way: nothing is replaced and nothing opens there), `looksUpNoUnloadedLand`; `isGoneAtDawn`, `…AfterItsLandWasUnloaded`, `…WhenPlacedByDay`, and leaves no item; `pickingGivesOne`, `pistonsAndWaterGiveNone`; `theScrollIsReadThreeTimes` (each of the three kinds), `aReadingInVainIsNotUsed`, `aBegunScrollCannotBeRenewed`; `theDraughtHalvesTheSuffering`, `aSecondStartsItAgain`, `itDoesNotHealTheMind`; `noneOnPeaceful`; recipes, and that each is learned with the first darkbloom. `ItemAssetsTest` for the new textures.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. The flower must not look like a flower of the game, and must be found by its glow at about 12 blocks in the fog.
- [ ] **Step 4:** `./gradlew build` passes; run `runGameTest` five more times. Real client: `docs/art/darkbloom/in-game-fog.png` from 6, 12 and 20 blocks, `in-game-near.png`, and the icons; `README.md` calls the look a proposal. Report how long a player needs to find both of a night's blooms on a plain and in a forest, in five tries each; if most take longer than half the night, change `bloomMaxDistance`.
- [ ] **Step 5:** Commit: "Add the darkbloom".

### Task 8: The journal's page

**Files:**
- Modify: `core/JournalEntry.java`, `world/Journals.java`, `world/LongDark.java`, `world/StrangerDirector.java`, `item/ModItems.java`, client `JournalScreen.java`, `en_us.json`
- Test: `JournalEntryTest`, `JournalGameTest`, `JournalPagesTest`, `StrangerGameTest`

**Interfaces:**
- Entries `long_dark.met` and `long_dark.known`, one spread after the creatures. `met` is noted at the dawn that ends a dark night, for whoever had been under the open Overworld sky in it; `known` when the journal is opened with a darkbloom in hand. Two torn pages more, `page.7` and `page.8` (`TORN_PAGES` is 8), which the stranger leaves only in a warning or a dark night; otherwise it leaves the six, as now.
- **Draft texts, for Levi's review:**

| Entry | Text |
| --- | --- |
| `long_dark.met` | The stars went first. Then the cattle stood and looked west, and the neighbours barred their doors before the sun was down. After that came the nights, longer than nights are. We counted three. It passes. |
| `long_dark.known` | It flowers only then, and only out there. By morning there is nothing to show for it. Laid between the leaves of a warding it makes the words last. Steeped in honey it lets you sit through the dark without listening to it. |
| `page.7` | Count the stars before you count the candles. |
| `page.8` | They say it is only weather. Then why do the animals all know the way it will come from? |

- [ ] **Step 1:** Unit and client tests: the new ids have texts and a place in the order; the spread for none, one and both halves. Game tests: `aNightOutsideNotesTheFirstHalf`, `aNightIndoorsOrAsleepDoesNot`, `aBloomInHandTeachesTheSecond` (and is kept); `thePagesOfTheDarkComeOnlyThen` (the stranger's pages in 300 draws in a quiet, a warning and a dark night); `aJournalFromStepFourKeepsItsEntries`.
- [ ] **Step 2:** Run; they fail.
- [ ] **Step 3:** Implement. The text names signs and no numbers that are settings: "three" is what one settler counted.
- [ ] **Step 4:** `./gradlew build` passes. Real client: `docs/art/journal/in-game-long-dark.png` at GUI scales 2 and 4; no line is cut off.
- [ ] **Step 5:** Commit: "Write the Long Dark into the journal".

### Task 9: Playtest notes and the full check

**Files:**
- Create: `docs/playtest-step-5.md`, `docs/step-5-decisions.md`
- Modify: `README.md`, `docs/step-3-decisions.md`, `docs/step-4-decisions.md`, `docs/superpowers/specs/2027-01-01-eldritch-horror-mod-design.md` (what is built), `docs/dev/api-notes-26.4.1.md`
- Test: `LongDarkGameTest`

- [ ] **Step 1:** Add `aWholeRound` to `LongDarkGameTest`: two players, from the last night of a wait through warning, dark and calm to the next wait, with the clock moved by the test. At each dusk and dawn it checks sky, clock, mood, signs and night count, and at the end that the clock's rate, the settings that hold, the sky and the land (no bloom) are as they were at the start.
- [ ] **Step 2:** Write `docs/playtest-step-5.md` in the shape of `docs/playtest-step-4.md`: what is new; a walkthrough with the real commands and replies (`warn`, and the signs of two days; `start`, and one whole dark night outside, with what can be met at which stage; a house 30 blocks from the shore; a bed alone and with a friend; a darkbloom, the scroll and the draught; `calm`); settings for a quick look (every wait at 1 night); every step-5 setting with default and limits read from `LongDarkSettings`; the figures of Tasks 4, 6 and 7; what was not verified. Say plainly that **after a crash in a dark night, and only if the mod is then taken out, `/time rate 1` puts the days right**; that shader packs and mods that draw distant land may show less of the fog or none; and that seasons mods are not catered for.
- [ ] **Step 3:** Write `docs/step-5-decisions.md` in the shape of `docs/step-4-decisions.md`: questions waiting for Levi (how often and how long; the length of a dark night; how dark and foggy it may be before it is only annoying; the bed rule with friends; the call's sound, with the candidates; whether each creature's boldness is right; the darkbloom's look, number and uses; the calm; the texts), every decision from this plan and from the work with what it costs if wrong, the answer of Task 1 in three sentences, known small things, not verified. In the earlier files mark as built what now is. In the design, mark the same in 5.2, 5.14 and section 6.
- [ ] **Step 4:** `./gradlew clean build`, then `./gradlew runGameTest` twenty times in a loop that stops on the first failure. A failure is diagnosed, not rerun past. Start the built jar once on a dedicated server with a settings file and a world from step 4: the file is unchanged, the world has a first wait, and everything it held is there. Play one whole dark night at its real length, in real time, with two clients on that server.
- [ ] **Step 5:** Commit: "Write the step 5 playtest notes".
