# Step 1: decisions made while building, and what is left open

Levi was away while step 1 was built, and answered the open questions on 2027-01-01. These are the calls made on Levi's behalf, in the order they were made, each with what it costs if it is wrong, followed by the smaller findings that were put off. Everything here can be changed.

## Decisions

- Both mention sleep restore. Ruling: Task 4 owns the sleep hook including restoreSleep; Task 5's sleepRestores test only verifies it — avoids two hooks — cost if wrong: none
- test name setCountUpdatesStage contradicts its assertion. Ruling: name it setCountDoesNotSkipOmen — cost: none
- Ruling: Task 6 registers them returning "not available yet" failure; Task 9 wires — cost: none
- Entity needs GeckoLib interface on the common side; Ruling: Task 8 implements GeoEntity with animation controllers stubbed enough to compile; Task 10 supplies assets/renderer. Until Task 10 a client would lack a renderer — server game tests unaffected — cost: none
- Ruling: commits made by helper builders keep the attribution trailer their own session gives them — accurate authorship — cost if wrong: trailer edits later.
- Ruling: surface rule follows spec 5.1 — underground = below sea level AND no open sky; roofed house counts as surface — plan text was looser than spec — cost if wrong: one-line change.
- Ruling: `omen` refused by day stands — a daytime omen would skip the omen night — cost if wrong: operators cannot queue an omen by day.
- Ruling: stage gates 2 (heard) / 3 (comes) stay as named constants — they are the design's meaning of the stages (spec 5.3), not tunables — cost if wrong: move two ints to config. SUMMON_DIRECTIONS likewise (operator-only).
- Ruling: the first screecher visit must fall inside stage 2 — at defaults the 8–15 night countdown starts at stage 2 (night ~7) so the first visit lands after stage 3 and the "heard only" visit the spec intends never happens — fix in the final wave: when the first player reaches stage 2 and no visit has happened yet, the countdown is set to a short first interval (new settings screecherFirstVisitMinNights=1, screecherFirstVisitMaxNights=3) — cost if wrong: two settings to change.
- Ruling: F1 half of each strike ignores armour and a shield is disabled for 5 s — spec anti-goal "no immunity through gear" — cost if wrong: two settings.
- Ruling: F2 sanity defaults retuned (night outdoors 1.5, daylight 0.6, dark underground 1.0, dark light level 7) — hallucinations were unreachable — cost if wrong: four settings.
- Ruling: F3 any escape from a real visit other than drive-off, death or hunted-until-dawn counts as a dodge (replaces plan's "restart is not dodged") — spec 5.10 "dodged comes back sooner" — cost if wrong: a crash mid-visit shortens the next wait.
- Ruling: F4 a due omen/stage applies at the first surface moment of the night, not only at dusk — spec says a stage "waits" underground — cost if wrong: small logic revert.
- Ruling: F5 if the forest test fails, the screecher passes through leaves without changing them — cost if wrong: looks odd clipping through canopies.
- Ruling: F7 first visit 1–3 nights after stage 2 via the fresh world's first interval (supersedes the earlier event-based form).
- Accepted: omenRadius=32 added to HorrorConfig; dusk on arrival once per night; day-to-later-day jump adds 0 nights.
- Accepted: `omen` refused by day; running omen effects continue until dawn after a manual set.

## Decisions the fix round made

- Strikes ignore the cooldown from other hits for the piercing share, so being hit by a zombie first does not protect from it.
- On Easy, the game's own scaling is applied to each part, so a bare player takes about 6.5 per strike, not 5.5.
- Sleeping the night away after it has arrived (already in bed) counts as a dodge: it did not hunt until dawn.
- Dawn during the warning counts as a dodge, as the ruling's list of exceptions leaves it out.
- A restart while it flees from a drive-off, or after killing its target, is not a dodge. It still grants no adaptation.
- `/eldritch omen` uses up a dusk still to come, or surfacing would start the next stage in the same night.
- It can arrive under leaves. Otherwise dense woods would give "no room", which now counts as a dodge.
- Strikes pass through leaves, or a hut of leaves would be a safe room.
- The notes tell players of earlier builds to delete their settings file, as it holds the old defaults.

## Waiting for your answer

- **New sounds for the screecher, the whisper and the footsteps.** Candidates were sent to you, all CC0. You have picked none of these yet.

## Answered by Levi (2027-01-01)

Nothing in this list has been built, except where it says so. It comes as one piece of work after step 3.

- **The screecher's colour.** Use all three (bone-grey, ash-black, grave-pale), a different one for each area. **Partly built**: it goes by the land where it appears (grave-pale in snow and cold, ash-black in swamps, dark forest, jungle, desert and badlands, bone-grey elsewhere), but all three still look bone-grey until their textures are in the game.
- **Its head and claws reach outside the area that registers hits, so swings at them miss.** Your answer was: "Is it slight? If its not much then lets leave it". You also asked whether it can crawl. It is about 1.6 blocks at the head, which was judged not to be slight. So the call made for you is to make the head and claws hittable, without widening the body, and to let it crawl into low spaces. Cost if wrong: that work, where you might have left it as it is. One word from you stops it. **Not built yet.**
- **Going to bed at dusk dodges every visit.** Fine as it is. Nothing to change.
- **A pillar 10 blocks high is out of its reach.** It should climb when it cannot reach you on foot. **Not built yet.**
- **Fire does not count toward driving it off; only damage traced to a player does.** Fire should help, but it should take many more hits, and the screecher then adapts to fire. **Built**: fire, lava, magma and burning count for a quarter, whoever lit them (`screecherFireFactor`).
- **It adapts at most four times in total.** It should have five adaptations. Once it is full, the oldest drops out to make room for a new one. **Built.** A settings file that already exists keeps `"screecherMaxAdaptations": 4` until you change it to 5 by hand.
- **In the Nether and the End, "night" follows the Overworld clock.** The effects of night should be felt there, at a slower rate. **Built**: the drain on sanity, false screeches and hallucinations come at a quarter of the rate there (`otherDimensionNightRate`).
- **Its feet slide when it walks.** Its legs should step as it walks. **Not built yet.**
- **Its head does not turn toward the player.** It should look at you. **Not built yet.**
- **The five sounds.** You have listened to them:
  - The screech sounds robotic, and the whisper is bad: both are to be replaced. **Not built yet.**
  - The footsteps sound like knocking. Keep that sound as a knock, and add real footsteps. **Not built yet.**
  - You like the omen drone. It stays.

## Smaller findings put off

- Task 1: minor (deferred): no distributionSha256Sum; noisy game-test log (refused discovery host, missing eula/server.properties, client resources warning).
- Task 3: minor (deferred): atDusk with omenPending can pass stage 7 if state is inconsistent — Task 4 must clamp stage to thresholds.size()+1 when applying, Task 6 must clear omenPending on manual set; tests only use default config values (add one non-default test).
- Task 2: minor (deferred): 1e-999 underflows to 0.0 silently; setting only screecherMinNights below the floor resets it (mention in player docs).
- Task 4: minor (deferred): clock moved back then forward can recount a night (operator only); PlayerHorror codec fields all required (use optionalFieldOf for future fields); some game tests clean up players only on success (put in finally — fold into fix round).
- Task 5: minor (deferred): forceEffects leaves stale countdowns; no dead/spectator skip in SanityTicker (sanity + false sounds continue on death screen); 0.5 distance ratio and RANGE_PER_DISTANCE literals; MINUTES_PER_TICK naming; no live firelight test; Nether/End use Overworld night for sanity (confirm wanted); markSeeingHorror has no caller until Task 8 (check LOS + screecherSightRange there); sounds unheard (playtest list).
- Task 6: minor (deferred): manual stage/count set leaves a running omen night until dawn (Omens.end); no test guarding the tick-before-omen; possible double drone in one tick.
- Task 4: minor (deferred): slab/stair test checks in the placement tick, not settled light; lily pad / glass over water = roof for a diver.
- Task 7: minor (deferred): WorldHorrorGameTest leaves shared world state modified (visitActive=true etc.)
- Task 8: minor (deferred): ScreecherEntity.java is 533 lines (reach geometry/HuntGoal separable); FIRE adaptation nearly unreachable (owner decision); sight/hearing range equals spawn distance, so a target beyond 48 blocks is lost until back in range (check with director).
- Task 10: minor (deferred): walk foot-sliding (owner decision: slower search speed or scale walk playback); model wider/longer than hitbox (head 1.6 blocks ahead; hits on head/claws outside box miss) — owner decision; player scale figure cut off in views picture; culling margin 3 -> 4; path test does not exercise ScreecherModel; generator is one 875-line file; head does not track player.
- Task 11: minor (deferred): isVisitNear ignores a fleeing screecher once target changed dimension (small fix, worth making); ScreecherSpawnPoint.moveTo can search twice; no upper caps on phantomMaxDistance/phantomStareSeconds/screecherSpawnSearchRadius (overflow); PhantomManager hit/stare geometry has no automated test (playtest list).
- Task 12: minor (deferred): playtest notes lack a build command (./gradlew build with Java 25); walkthrough step 5 needs `/time set night` first. Both go in the final fix wave.

The final review sorted these: the ones it said to fix were fixed in the fix round (settings limits, the phantom beside a fleeing screecher, sanity on the death screen, test isolation, a non-default settings test, the notes). The rest can wait.

## Not verified

- Nobody has played with the new damage, shield and sanity numbers.
- Walking through leaves was tested with oaks on flat ground only and not watched in a game.
- A real server stop and restart during a visit (the restart rule is tested by calling the start-up step directly).
- Multiplayer with real players, a real graphics card, and any sound in a game client.
- The built jar in an ordinary launcher.
