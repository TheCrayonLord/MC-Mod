# Playtest notes: step 2

These notes are for trying the second playable build. The first build's notes are in
[step 1](playtest-step-1.md), and everything there still works. What was decided along the way, and the
questions waiting for you, are in [the step 2 decisions](step-2-decisions.md).

## What this build adds

- **The stranger.** Someone is watching you from behind a tree, or through your window. They slip away when
  you come near. They never attack, and never make a sound. Only you see yours.
- **Torn pages.** Now and then the stranger leaves one behind, with a single line of writing.
- **Night-gaunts.** Silent, faceless, winged things that hunt under the open night sky from stage 3. They pick
  you up, carry you off and drop you far from home. Armour does not help. A roof does.
- **Gaunt hide**, which night-gaunts sometimes drop, and the **warding lantern** you make from it.
- New `/eldritch stranger` and `/eldritch gaunt` commands, and two new lines in `/eldritch status`.

Nothing else from the design (Deep Ones, the kraken, the shoggoth and so on) is in yet.

## What you need

The same as for step 1: see [what you need](playtest-step-1.md#what-you-need). The file to install still has
the same name, `eldritchhorror-0.1.0.jar`, so replace the old one. Everyone who plays together needs the new
one, and so does the server.

## The settings file

It is `config/eldritchhorror.json` in your Minecraft folder. It is read only at startup, so **restart the game
after changing it**.

**If you have a file from an earlier build of step 2,** it may still say `"gauntGraceSeconds": 60`. The default is 30 now.

**If you have a file from step 1, you can keep it.** Your values stay, and the new settings use the defaults
below. The game never rewrites your file, so the new settings will not appear in it. To change one, add a line
for it. Or move the file away, start the game once, and it writes a complete new one.

A value outside its allowed range is ignored and the default is used, with one warning in the log.

### The stranger

| Setting | Default | Allowed | What it does |
| --- | --- | --- | --- |
| `strangerMinMinutes`, `strangerMaxMinutes` | 20, 45 | 1 to 600 | Minutes between sightings |
| `strangerRetrySeconds` | 30 | 5 to 600 | How soon it tries again if there was nowhere to stand |
| `strangerMinDistance` | 24 | 8 to 96 | The nearest it appears behind cover, in blocks |
| `strangerMaxDistance` | 48 | 10 to 128 | The farthest it appears behind cover |
| `strangerSlipDistance` | 18 | 4 to 96 | How near you can come before it slips behind its cover |
| `strangerVanishDistance` | 8 | 1 to 96 | How near you can come before it is gone at once |
| `strangerSlipTicks` | 30 | 5 to 200 | How long the slip takes (20 is one second) |
| `strangerLifetimeSeconds` | 90 | 5 to 600 | How long it stays behind cover if left alone |
| `strangerViewAngle` | 70 | 10 to 180 | How far to either side of where you look it can appear, in degrees |
| `strangerSearchTries` | 24 | 1 to 200 | How many places it tries each time |
| `strangerLowSanityTier` | 2 | 1 to 3 | How bad your sanity must be for the tall pale form by day (2 means below 40) |
| `strangerDuskTicks` | 1200 | 0 to 6000 | How long the start of the night counts as dusk (1200 is one minute) |
| `strangerVillageDistance` | 48 | 8 to 128 | How near a village you see it almost like a villager |
| `strangerWindowChance` | 0.5 | 0 to 1 | The chance that it comes to a window, if you have one |
| `strangerWindowReach` | 10 | 3 to 32 | How far from you the window can be |
| `strangerWindowVanishDistance` | 3 | 1 to 32 | How near you can come before it leaves the window |
| `strangerWindowLifetimeSeconds` | 40 | 5 to 600 | How long it stays at the window |
| `strangerSeenAngle` | 15 | 1 to 90 | How directly you must look at the window to have seen it, in degrees |
| `strangerLeaveChance` | 0.25 | 0 to 1 | The chance that it leaves a page after slipping away |

### Night-gaunts and the lantern

| Setting | Default | Allowed | What it does |
| --- | --- | --- | --- |
| `gauntFromStage` | 3 | 1 to 7 | The stage from which they hunt |
| `gauntMinSeconds`, `gauntMaxSeconds` | 240, 600 | 10 to 7200 | Time between visits, counted only while one could take you |
| `gauntPairFromStage` | 5 | 1 to 8 | The stage from which two come together (8 means never) |
| `gauntMaxNearPlayer` | 2 | 1 to 8 | How many can be near one player at once |
| `gauntCapRadius` | 96 | 16 to 256 | How near counts for that, in blocks |
| `gauntSpawnDistance` | 48 | 16 to 96 | How far off one appears |
| `gauntSpawnHeight` | 24 | 8 to 64 | How high above you one appears |
| `gauntHealth` | 30 | 1 to 1024 | Its health (a player has 20) |
| `gauntFlySpeed` | 0.5 | 0.05 to 3 | How fast it flies alone, in blocks per tick (0.5 is 10 blocks a second) |
| `gauntCarrySpeed` | 0.9 | 0.05 to 3 | How fast it flies with you (0.9 is 18 blocks a second) |
| `gauntGrabReach` | 1.5 | 0.5 to 6 | How near it must come to take you |
| `gauntApproachHeight` | 8 | 2 to 64 | How high above the ground it stays as it approaches |
| `gauntSwoopDistance` | 16 | 4 to 64 | How near it comes before it swoops |
| `gauntCircleHeight` | 12 | 4 to 64 | How high above you it circles if it cannot take you |
| `gauntCircleRadius` | 10 | 2 to 48 | How wide it circles |
| `gauntCarryHeight` | 18 | 6 to 20 | How high it carries you |
| `gauntCarryMinDistance`, `gauntCarryMaxDistance` | 120, 220 | 8 to 1000 | How far it carries you before it looks for a place to drop you |
| `gauntCarryTurnBackFactor` | 3 | 2 to 10 | After this many times the planned distance with no safe place, it turns back to where it took you |
| `gauntDropHeight` | 9 | 0 to 19 | How high up it lets go of you |
| `gauntReleaseDamage` | 10 | 1 to 1024 | How much you must hurt it to make it let go early |
| `gauntPatienceSeconds` | 30 | 1 to 600 | How long it waits for you to come out of shelter |
| `gauntLeaveDistance` | 64 | 16 to 256 | Once leaving, it is gone when nobody is this near |
| `gauntLeaveSeconds` | 10 | 1 to 120 | Once leaving, it is gone after this long in any case |
| `gauntGraceSeconds` | 30 | 0 to 3600 | How long after being let go you cannot be taken again |
| `gauntHideMin`, `gauntHideMax` | 0, 2 | 0 to 64 | How many gaunt hides one drops |
| `gauntLanternRadius` | 12 | 1 to 48 | How far a warding lantern protects |
| `gauntLandingSearch` | 8 | 1 to 32 | If you left the game while carried, how far from there it looks for a safe place to put you |

### Settings that must be changed together

Some settings only make sense beside each other. If one of a group no longer fits the others, **the whole group
goes back to its defaults**, even if the number you typed is allowed by itself.

- **The stranger's four distances.** They must go up in this order (equal is fine): `strangerVanishDistance`,
  `strangerSlipDistance`, `strangerMinDistance`, `strangerMaxDistance`. The last must be at least 2 more than
  the one before it, or there is nowhere to stand. With the other three at their defaults, each of these alone
  resets all four: a minimum distance under 18 or over 46, a slip distance under 8 or over 24, a vanish distance
  over 18, or a maximum distance under 26. To bring it closer, change them all, for example:
  ```json
  "strangerVanishDistance": 5,
  "strangerSlipDistance": 10,
  "strangerMinDistance": 14,
  "strangerMaxDistance": 30,
  ```
- **The window:** `strangerWindowVanishDistance` must not be more than `strangerWindowReach`.
- **Every minimum and maximum pair.** For example, `strangerMinMinutes` above 45 needs a higher
  `strangerMaxMinutes` too.
- **Carry and drop height:** `gauntDropHeight` must be lower than `gauntCarryHeight`. So a carry height of 9 or
  less needs a lower drop height too.

## What to expect, and when

| When | What happens |
| --- | --- |
| From the first day | The stranger, every 20 to 45 minutes that you spend above ground in the Overworld |
| Stage 3 (about night 12) | Night-gaunts, after every 4 to 10 minutes that you spend under the open sky at night |
| Stage 5 (about night 37) | Night-gaunts come two at a time |

A night lasts about nine minutes, so a night spent entirely outdoors usually brings one visit from the
night-gaunts, or two. If you stay in at night they never come: their countdown stands still unless one could
take you right then.

**The stranger** has three forms:

| Form | When |
| --- | --- |
| Hat and coat | By day |
| Almost a villager | Near a village by day, and for the first minute of the night |
| Tall and pale | The rest of the night, and at any time if your sanity is low |

It appears 24 to 48 blocks away, half hidden behind something solid: a tree trunk, a wall, a rock. If nobody
disturbs it, it goes after a minute and a half. At 18 blocks it slips behind its cover, and when you look there,
it is gone. You should **never see it standing in the open**, and never nearer than 8 blocks. At a window it can be
nearer: it goes when you come within 3 blocks.

**A night-gaunt** comes from about 48 blocks away. It carries you 120 to 220 blocks, which takes about ten
seconds, and lets go 9 blocks up. That costs about three hearts. It looks for safe ground first, so it can
fly farther than that. If it finds none by three times the distance it had planned, it turns back towards the
place where it took you, and goes on looking. Then it leaves, and nothing will take you again for half a
minute.

**What protects you from night-gaunts:** any roof that is not glass (a tree counts), a warding lantern placed
within 12 blocks, being asleep, gliding, or having your head under water. Swimming at the surface is no
protection. Sneaking does not free you once you are caught. Hitting it does.

**With friends**, the lowest stage among players within 128 blocks of each other counts, so a newcomer
protects the veterans beside them. Each player's stranger is theirs alone.

## Try it step by step

**Set up first**

Make a new **superflat** world with commands (cheats) allowed, not on Peaceful, in creative mode. The commands
below build what you need there, and the flat land makes everything easy to see. Stand on open grass. `@s` means
you. Where a line is long, copy it whole.

`/eldritch status @s` now answers with three lines, for example:

```
...: night count 0.00, stage 1, omen pending: No, sanity 100.00
...: next sighting of the stranger in 1873 seconds
...: next night-gaunt in 402 seconds
```

**1. The stranger behind a tree**

```
/time set noon
/tp @s ~ ~ ~ -90 0
/fill ~30 ~ ~ ~30 ~3 ~ minecraft:oak_log
/eldritch stranger appear @s
```

The second line turns you to face east, and the third puts up a bare trunk 30 blocks ahead. Reply:
`The stranger is watching ...`. Look beside the trunk: a figure in a hat and coat, half hidden. Hold the zoom
of a spyglass on it if you like.

Now walk straight at it. At about 18 blocks it leans and slides behind the trunk, and it is gone. Go round and
look: nothing there. One time in four there is a torn page lying where it stood. Hover over the page to read it.

If the reply is `No cover near ...`, you are not facing the trunk or are too near it (under 24 blocks) or too far
(over 48).

**Please try to catch it out.** Call it again, then run wide round the trunk, fly over it, or break the trunk. It
should slip away or vanish before you see it standing in the open. Then do it in an ordinary world, in a
forest. If you ever see it whole, or close up, please write down where you stood.

**2. The tall pale one**

Go back to where you can see the trunk from about 30 blocks, facing it.

```
/time set midnight
/eldritch stranger appear @s
```

It is nearly 3 blocks tall now, white and blank. It needs cover three blocks high. You get the same one by day when
your sanity is low:

```
/time set noon
/eldritch sanity set @s 30
/eldritch stranger appear @s
/eldritch sanity set @s 100
```

If the reply is `The stranger is already watching ...`, go up to the last one first, or wait a minute and a half.

To see **almost a villager**, type `/time set night` and call it straight away: dusk is over about half a minute
after that command.

**3. The stranger at the window, in a small room**

Move to an open spot away from the trunk. This builds a small hut round you, with one window to the east:

```
/time set midnight
/fill ~-3 ~-1 ~-3 ~3 ~3 ~3 minecraft:oak_planks hollow
/setblock ~3 ~1 ~ minecraft:glass
/tp @s ~-2 ~ ~ -90 0
/eldritch stranger window @s
```

Reply: `The stranger is at ...'s window`. You are against the far wall, and it is looking in at you. Try each of
these, calling it again each time:

- Walk towards the glass. Within 3 blocks of the stranger (about 2 from the glass), it is gone.
- Look at it, then step to where a wall hides it from you. When you look again, it is gone.
- Break the glass, or break a hole in the wall and go outside. It is gone at once.
- Leave it alone. It goes after 40 seconds.

`No window near ...` means that there is no glass at about eye height within 10 blocks, that you have no proper
roof, or that there is no clear floor outside. If you stand right at your only window, it does not come either.

Keep the hut. You need it again in step 5.

**4. Taken by a night-gaunt**

It cannot take you in creative, so you need survival here. Other monsters can bother you as well.
Go out of the hut, into the open.

```
/gamemode survival
/eldritch stage set @s 3
/time set night
/eldritch gaunt summon @s
```

Reply: `A night-gaunt is coming for ...`. It makes no sound, so look around the sky. It should take you within
about ten seconds.

- Try sneaking. It must not let go. Press F5 while you sneak: you should still hang straight, not crouch.
- Look down at its hands, and up at its head and wings.
- Press F5 to see yourself from outside. **Turn and look back the way you came**: your body should go on hanging
  from its hands by the shoulders, facing the way it flies, and only your head should turn.
- It lets go 9 blocks up. You lose about three hearts, and land somewhere you do not know.

If it only circles above you, a screecher may be visiting, which can start by itself from stage 2. Type
`/eldritch screecher dismiss`. If the reply is `There is no visit to end`, that was not the reason.

The steps from here to step 9 can take longer than a night. By day no night-gaunt comes, and the reply is
`No night-gaunt can come for ... now`. Then type `/time set night` again.

**5. The quiet half minute, a roof, and a dive**

As soon as you land, call another one. It should circle above you and not take you, because nothing can for half a
minute after you are set down. Once that time is over it may, so do not stay out for longer than that.

Go under a roof, such as your hut (or build a new one), and call one. It circles
about 12 blocks above and leaves after 30 seconds. If you step outside before that, it comes for you. Glass
is no roof: try it if you like.

Now go back into the open. This digs a pool 3 blocks deep beside you, and lets you breathe under water for two
minutes:

```
/fill ~2 ~-3 ~-2 ~6 ~-1 ~2 minecraft:water
/effect give @s minecraft:water_breathing 120
/eldritch gaunt summon @s
```

Dive to the bottom and stay there. It circles above the pool and leaves after 30 seconds. Call another one and come
up, so that your head is out of the water: now it takes you.

**6. Make it let go**

Be out in the open for this, away from any roof, and wait until half a minute has passed since you were last set down.

```
/give @s minecraft:iron_sword
/eldritch gaunt summon @s
```

Once it has you, look up and hit it. Two full swings should do it. You fall from up to 18 blocks, which costs up to
seven and a half hearts, so do this only at full health. At full health it should never kill you, **not even
over a ravine**.

To kill one (30 health), fight it from the ground or while it carries you. It drops up to two gaunt hides, and
sometimes none.

**7. The warding lantern**

It is made from one ordinary lantern with a gaunt hide above, below, left and right of it. To skip the
hunting:

```
/give @s minecraft:lantern
/give @s eldritchhorror:gaunt_hide 4
/give @s minecraft:crafting_table
```

Or take a finished one with `/give @s eldritchhorror:warding_lantern`. It is not in the creative menu.

The recipe should **appear in the recipe book** as soon as you have your first gaunt hide, with the usual message in the
corner of the screen. An ordinary lantern alone should not bring it up.

Place it in the open, stay within 12 blocks of it, and call a night-gaunt. It circles and leaves. Carrying the
lantern in your hand does nothing: it must be placed.

Now check that the protection ends when the lantern does. Only breaking it by hand and the command have
been checked, and only by automated tests. Each time, place a lantern, remove it, and call a night-gaunt: it
should take you (if your half minute of grace is over).

- Break it by hand.
- Push it with a piston. It should pop off as an item.
- Blow it up with TNT.
- Remove it with a command:
  ```
  /fill ~-12 ~ ~-12 ~12 ~3 ~12 minecraft:air replace eldritchhorror:warding_lantern
  ```

And the other way round: place one, **leave the world and come back**, and call a night-gaunt. The lantern should
still protect you. The same after walking far away and returning.

**8. Leave the game while carried**

Call a night-gaunt, and while it has you, press Esc and choose Save and Quit. Open the world again. You should be
standing safely on the ground near the place you were carried over, with no damage from a fall, and with the
night-gaunt gone. If there was no safe ground within 8 blocks, you are at your bed or the world's spawn
instead, with everything you had.

**9. The edge of the world**

Still on the flat land, in the open, with no warding lantern near and your half minute of grace over. This puts the world's border 30 blocks from you on every side:

```
/worldborder center ~ ~
/worldborder set 60
/eldritch gaunt summon @s
```

It should take you, turn round whenever it meets the border, and set you down **inside** it. It must not climb into the
sky at the border, or carry you through. Then put the border back:

```
/worldborder center 0.0 0.0
/worldborder set 59999968
```

**10. In a real landscape**

In an ordinary world at stage 3, call one at night beside each of these:

- **Water.** Being dropped in a lake or a river is allowed and should cost nothing. It should not drop you on **deep
  ocean**, where the kraken of step 3 lives, but fly on until there is land or shallower water. Only if it has found none
  and has turned back may it let go of you out there, and then the kraken leaves you alone for its usual 15 minutes.
- **A ravine, a cliff or a lava lake.** It must never drop you in lava, fire or a cactus, or on a pointed dripstone. It
  should fly on until there is safe ground, and turn back if it finds none for very long. Going down into a
  ravine and being dropped on its floor is fine.
- **Mountains and tall trees.** It should go over or round them, and never through them.

**11. With a friend**

- Stand side by side and use `/eldritch stranger appear` on one of you. **Only that player should see it.**
- Set one of you to stage 5 and the other to stage 2 (`/eldritch stage set <name> 2`). Stand together in the open
  at night and call a night-gaunt for the one at stage 5. Nobody should be taken, as the lower stage counts. Then
  move more than 128 blocks apart and call one again: now it takes the one at stage 5.
- Watch a friend being carried. The body should hang straight, with the hands on the shoulders.

**All the new commands**

| Command | Reply if it works | Reply if not |
| --- | --- | --- |
| `/eldritch stranger appear <player>` | `The stranger is watching ...` | `No cover near ...` |
| `/eldritch stranger window <player>` | `The stranger is at ...'s window` | `No window near ...` |
| `/eldritch gaunt summon <player>` | `A night-gaunt is coming for ...` | `No night-gaunt can come for ... now` |

Both stranger commands can also answer `The stranger is already watching ...`, or
`The stranger will not come to ... now` (you are dead, a spectator or outside the Overworld, a screecher visit is
near, or a night-gaunt is carrying you). No night-gaunt comes by day, in Peaceful, outside the Overworld, or if there is
no room in the sky.

## What was a proposal

Levi has since approved the stranger's three looks, chosen all three colours for the night-gaunt (only `oil-black` is
built), and of the lines on the torn pages and on the sea idols of step 3 written "The rest looks good". So those are accepted, and
still Levi's to change. What is still open is in
[the decisions](step-2-decisions.md#waiting-for-your-answer).

The icons of the torn page, the gaunt hide and the warding lantern, and the lantern's texture, are placeholders made
by a script.

## Known quirks

**The stranger**
- Long grass, flowers or snow on the ground where it would stand rule that place out. So in thick meadows and
  on snow it comes less often than you would expect. It tries again every half minute.
- Leaves do not count as cover, only solid blocks. Branches lower than three blocks also keep the tall pale one away.
- "Indoors" means any roof: a porch or a tree counts, a glass roof does not.
- Its countdown also stands still while you are underground, outside the Overworld or already being watched.
- It does not come while a night-gaunt carries you, and one that is watching you goes when you are taken.
- If you teleport close to it, you may see it slip away from nearer than 18 blocks, but not nearer than 8.
- From close by, the tall pale one has faint lines where its parts meet, and a darker band under its chin.
- It is drawn at any distance, and friends never see it, so nobody can confirm what you saw. That is meant.

**Night-gaunts**
- They are drawn a little brighter than the night around them. Otherwise they were black on a black sky.
- When one takes you, the game may say that sneaking gets you off. It does not.
- Two that come together are both after the same player. The other one cannot take you once the first has let go,
  because of the half minute of grace.
- An ender pearl, chorus fruit or teleport gets you out of its grip.
- It never drops you on a pointed dripstone by itself. If you make it let go over one, that costs up to seven and a half
  hearts, as much as its worst fall.
- A cape leans after the way your own body is turned, not the way the night-gaunt flies. So it can hang oddly when you look
  back.
- If you look straight back while carried, other players see your head turned only part of the way.
- Up close, thin pale lines show in the wings. A turned head can just touch the hands.
- Over a very wide lava lake, or in a world of islands, it can carry you for a long time. It goes out to three times
  its planned distance, comes back over the place where it took you, and goes on like that until there is safe ground.
  Hitting it is the way out. Over land that is still loading, it waits.

**The warding lantern**
- It breaks at one touch, but resists explosions as well as an ordinary lantern does.
- It holds night-gaunts back, and nothing else. The screecher does not care about it.

## Not verified

**Seen working in a real game** (a development copy, drawn in software, with no sound): all three forms of the stranger,
behind a trunk and at a window, leaning to both sides and vanishing; a night-gaunt flying, swooping, carrying a
player and leaving, with the player facing forwards, backwards and sideways; the lantern standing, hanging and in the
hand.

**Not verified:**
- How smoothly any of it moves, and how it looks or performs on a real graphics card.
- Multiplayer with real people, including how a carried friend looks to you.
- The stranger and night-gaunts on natural land: forests, hills, villages, ravines, oceans. Tests used flat or built
  ground.
- Worlds of islands or with no ground at all, and a real world border in play. Automated tests have a small island over
  nothing, and a small border on flat land.
- A carried player who sneaks. What the game is told to draw was tested, but nobody has looked at it.
- The message and the recipe book on the screen when you first get gaunt hide. That the recipe unlocks was tested.
- A real server stopping and starting again during a carry. The tests leave and rejoin instead.
- A lantern removed by a piston or an explosion, and one that is still there after the world is left and
  opened again.
- A carried player in armour, a cape or the slim player model, or holding something.
- The night-gaunt's other two colours in the game.
- How the times and distances feel over a real evening of play. Nobody has played through several nights.
- The built jar in an ordinary launcher, and a separate dedicated server. The automated tests do run on a server
  without a screen.
- The steps above, typed by hand into a real game. Every command in them was run in an automated test on flat land
  (each answered as written here), but nobody has walked through them as a player.

## Automated checks

Run on a clean copy of the build (`./gradlew clean build`, which includes both sets of tests):

```
Unit tests: 308 run, 0 failed, 0 skipped
========= 241 GAME TESTS COMPLETE IN 29.54 s ======================
All 241 required tests passed :)
BUILD SUCCESSFUL in 59s
```

The game tests were then run 10 times in a row, and passed all 241 every time.
