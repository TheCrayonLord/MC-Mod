# Playtest notes: step 1

These notes are for trying the first playable build. The wider plan for the mod is in
[the design](superpowers/specs/2027-01-01-eldritch-horror-mod-design.md).

## What this build adds

- A hidden-from-view **night count** for each player, with **stages** that unlock as it grows.
- An **omen night** before each new stage.
- **Hidden sanity**. There is no meter. As it falls you hear things, then see things, that nobody
  else does.
- The **screecher**: a tall creature that visits now and then. It cannot be killed, only driven
  off, and it comes back changed.
- A `/eldritch` command for operators, to jump to any of these moments.

Nothing else from the design (the stranger, night-gaunts, Deep Ones and so on) is in yet.

## What you need

| Thing | Version |
| --- | --- |
| Minecraft (Java Edition) | 26.4.1 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.170.1+26.4.1 |
| GeckoLib | 5.6, the Fabric build for 26.4.1 |
| Java | 25 |

The Minecraft launcher normally brings its own Java. You need to install Java 25 yourself to build
the mod or to run a server.

To build the mod, open a terminal in its folder and run `./gradlew build` with Java 25 (on Windows,
`gradlew.bat build`). The [README](../README.md) shows how to install Java 25 on Debian or Ubuntu.

The mod is built into `build/libs/`. The one to use is **`eldritchhorror-0.1.0.jar`**.
(`eldritchhorror-0.1.0-sources.jar` is only the source code. Do not install it.)

To install: install Fabric Loader for 26.4.1, then put the three jars (this mod, Fabric API,
GeckoLib) in your `mods` folder. A server needs the same three, and so does everyone who joins it.

## The settings file

It appears at `config/eldritchhorror.json` in your Minecraft folder the first time the game starts
with the mod. It is read only at startup, so **restart the game after changing it**. A value that
makes no sense is ignored, the default is used, and one warning is written to the log. Your file is
never rewritten.

**If you have played an earlier build, delete this file** (or move it away) before you start. It still
holds the old numbers, and they would be used instead of the new defaults below.

| Setting | Default | What it does |
| --- | --- | --- |
| `stageThresholds` | `[5,10,20,35,50,75]` | Night counts at which stages 2 to 7 begin |
| `screecherFirstVisitMinNights`, `screecherFirstVisitMaxNights` | 1, 3 | Nights until the first visit in a new world, once someone is at stage 2 |
| `screecherMinNights`, `screecherMaxNights` | 8, 15 | Nights between screecher visits after that |
| `screecherDriveOffDamage` | 150 | Damage needed to drive it off |
| `screecherAttackDamage` | 9 | How hard it hits |
| `screecherArmourPiercingShare` | 0.5 | The share of each hit that armour and its enchantments do nothing against (0 to 1) |
| `screecherShieldDisableSeconds` | 5 | How long your shield is out of use after stopping one hit |
| `screecherSleepBlockRadius` | 64 | How near it must be to stop you sleeping |
| `drainNightOutdoors` | 1.5 | Sanity lost per minute under the open sky at night |
| `drainDarkUnderground` | 1.0 | Sanity lost per minute in the dark below sea level |
| `darkLightLevel` | 7 | The brightest light that still counts as dark there |
| `restoreDaylight` | 0.6 | Sanity gained per minute under the open sky by day |
| `restoreSleep` | 35 | Sanity given back by a night's sleep (out of 100) |
| `falseSoundMinSeconds`, `falseSoundMaxSeconds` | 60, 180 | Time between false whispers and footsteps |
| `phantomMinSeconds`, `phantomMaxSeconds` | 180, 480 | Time between things that are not there |
| `groupRadius` | 128 | How far away another player still hears the screeches |

Some settings go in pairs or sets. If you set a minimum above its maximum, both go back to their
defaults. To make visits closer than 3 nights apart, lower `screecherMinNightsFloor` too (the first
visit does not need that).

Distances and times also have an upper limit, so that a slip of the finger cannot freeze the game. A
number above it counts as one that makes no sense. Times can be up to a day (86400 seconds). These are
the limits for distances, in blocks:

| Setting | Most |
| --- | --- |
| `groupRadius`, `screecherSleepBlockRadius`, `falseSoundDistance`, `falseScreechDistance` | 1024 |
| `omenRadius`, `screecherSightRange`, `screecherSpawnDistance` | 128 |
| `phantomMaxDistance` | 64 |
| `screecherSpawnSearchRadius` | 32 |
| `screecherReach` | 16 |

## What to expect on nights 1 to 12

With the default settings, if you spend every night above ground or asleep. A night underground
counts as only a quarter, so time in caves pushes all of this back.

| Night | What happens |
| --- | --- |
| 1 to 5 | Stage 1. Ordinary Minecraft. |
| 6 | Omen night: a low drone, animals near you stand still and stare, creatures go quiet. |
| 7 to 10 | Stage 2. On night 7, 8 or 9 you hear the screecher for the first time: two distant screeches, a little over a minute apart. Nothing comes. |
| 11 | Omen night again. |
| 12 | Stage 3 begins. From now on, when it visits, it comes for you. |

The next visit is 8 to 15 nights after the first, so between night 15 and night 24, and this time it
arrives. After that it keeps coming every 8 to 15 nights. Stage 4 starts around night 22, with its omen
the night before. Stages 4 to 7 bring omen nights but nothing new yet.

If you are underground when night falls, an omen or a new stage waits for you. It begins when you come
up, if that is before dawn. If you stay down all night, it waits for the next night.

**Getting away from it brings it back sooner.** The next visit then comes after 4 to 8 nights instead.
That goes for sleeping the night away, leaving the game or restarting the server, going to the Nether
or End, outrunning it, switching to Peaceful, and being somewhere it cannot get to. It does not count as
getting away if you drive it off, if it kills you, or if you last until dawn with it hunting you. Nor
does a visit that you would only have heard.

**Sanity now matters if you stay out of bed.** If you spend every night and day outdoors and never
sleep, you start to hear things after 4 or 5 nights, and to see things after 11 or 12. Dark caves and
the sight of the screecher are quicker. If you sleep every night, you should notice nothing.

**Worlds you have already played** keep the countdown they had, so the first visit there can still be
up to 15 nights away.

## Try it in ten minutes

**Set up first**

1. So you don't wait minutes for each effect, open `config/eldritchhorror.json` and set:
   ```json
   "falseSoundMinSeconds": 5,   "falseSoundMaxSeconds": 15,
   "falseScreechMinSeconds": 20, "falseScreechMaxSeconds": 30,
   "phantomMinSeconds": 15,     "phantomMaxSeconds": 30,
   ```
   Change the existing lines; don't add a second copy. Restart the game. **Put them back afterwards.**
2. Make a new world with commands (cheats) allowed, not on Peaceful, in creative mode. A flat world
   is the easiest place to see everything. On a server, make yourself an operator with `op`.
3. Turn your volume up and, if you like, turn subtitles on.

`@s` means you. `/eldritch status @s` shows your night count, stage, omen and sanity at any time,
for example `... night count 0.00, stage 1, omen pending: No, sanity 100.00`.

A night lasts about nine minutes. If it turns to day, type `/time set night` again. The omen and
both screecher commands only work at night.

**1. An omen night**

```
/summon minecraft:cow
/time set night
/eldritch omen @s
```
Reply: `... now has the omen of stage 2`. You should hear a low drone, and within a second or so
the animals near you stop and stare. It lasts until dawn. At the next dusk you are at stage 2.

**2. Low sanity: false sounds**

```
/eldritch sanity set @s 10
```
Reply: `Set the sanity of ... to 10.00`. At night you should hear whispers or footsteps every few
seconds, and a distant screech every half minute or so. A friend beside you hears none of it.

**3. The thing that is not there**

Keep sanity at 10, stay outside at night and wait about half a minute. A screecher appears behind
you or to one side, 16 to 32 blocks away: turn round and look. It does not move. It vanishes when
you come within 6 blocks, stare at it for 2 seconds, click on it (from any distance), or after 20
seconds. Restore yourself with `/eldritch sanity set @s 100`.

**4. A visit you only hear**

```
/time set night
/eldritch stage set @s 2
/eldritch screecher visit @s
```
Reply: `A visit to ... has begun`. A distant screech at once, another 75 seconds later from the
same direction, and then nothing.

In a new world the first visit is due within one to three nights of the second stage, so it may
start without you as soon as you set the stage. The reply is then `A visit is already under way`:
that is the same visit, so just listen.

**5. A real visit**

```
/time set night
/eldritch stage set @s 3
/eldritch screecher visit @s
```
A distant screech, a near one at 75 seconds, and at two and a half minutes it arrives from that
direction, about 48 blocks away. To skip the warning, use `/eldritch screecher summon @s` instead:
`The screecher has come for ...`.

**6. Drive it off**

In creative it follows you but does not strike. For a proper fight, without dying:

```
/gamemode survival
/effect give @s minecraft:resistance infinite 4
/effect give @s minecraft:strength infinite 2
/give @s minecraft:netherite_sword
```
Armour alone will not save you: half of each hit goes straight through it, and a shield stops one hit
and is then out of use for 5 seconds. (The resistance effect above is what keeps you alive here.)

Hit its body (not the head or claws) with full swings, about nine of them. At 150 damage it
screeches, drops one or two Strange Sinew and flees. It has no health bar and cannot die.

**7. See it come back changed**

Wait until it has vanished (about ten seconds), then `/eldritch screecher summon @s` again. It now
shrugs off half the damage of whatever hurt it most (here, the sword), so it takes about twice as
long, and it is a little faster. It looks the same. A bow does full damage until it adapts to that
too. This is remembered by the world.

`/eldritch screecher dismiss` ends any visit (`The visit is over`). It counts neither as driving it off
nor as getting away.

**Other commands:** `/eldritch count set @s 10` sets your night count, and
`/eldritch stage set @s <1 to 7>` your stage. `status` also takes another player's name.

## What is placeholder

- **All five sounds** (whisper, footsteps, far screech, near screech, omen drone) are tones made by
  a script. **Nobody has listened to them.** Expect to want to replace every one.
- The **screecher's texture** and the Strange Sinew icon are generated by scripts. The shape and
  animations are original but still waiting for your approval. Pictures are in `docs/art/screecher/`.
- Strange Sinew has no use yet.

## Known quirks

**Where you count as being**
- A cave inside a mountain, above sea level, counts as the surface. Underground means both below
  sea level and roofed over.
- A glass roof counts as open sky, so sanity drains under it at night as if you were outside.
- In the Nether and End, sanity still follows the Overworld's day and night, but the night is only a quarter
  as strong there.

**The screecher**
- It walks through leaves, as it is too tall for most woods. It never changes them. You cannot see each
  other through them, but it can hit you through them.
- On top of a pillar 10 blocks high you are out of its reach.
- It holds at most 5 adaptations. After that, each new one pushes out the oldest, so what you have not
  used for a while hurts it again. `/eldritch status` lists them, the oldest first.
- **A settings file from an earlier build keeps `"screecherMaxAdaptations": 4`.** Change it to 5 by hand in
  `config/eldritchhorror.json` and restart, or it goes on holding four. If you lower the number, only the newest count
  from its next visit on.
- Someone who always goes to bed at dusk will dodge every visit.
- A player already in bed when it arrives can still sleep the night away. That counts as getting away.
- A player high above the land (a tall tower or sky base) gets no visit: it finds nowhere to stand.
  That counts as getting away too, so it tries again sooner.
- A player in a mine above sea level counts as on the surface, so it appears on top of the land.
- Damage that a player (or their pet) causes counts toward driving it off. So do fire, lava, magma and
  burning, whoever lit them, but only for a quarter: lava alone takes over a minute, and burning alone ten.
  If fire did it the most harm, it comes back resistant to fire. Nothing else hurts it. Its sinew does not burn.
- Its head and claws stick out beyond the area that registers hits.
- Its feet slide when it walks, and its head does not turn to follow you.
- Sneaking or keeping still out of its sight hides you from it.
- If you get very far away, it gives up and the visit ends. That counts as getting away.
- If a visit starts so close to dawn that it has no time to arrive (say you join the world late in the
  night), that counts as getting away as well.
- If the server stops in the few seconds while it is fleeing, it does not adapt to that fight.

**Other**
- The thing that is not there can be hidden behind a hill or a wall, so you may miss some. Arrows
  do not make it vanish.
- `/eldritch omen` is refused by day. Setting a stage or count during an omen night leaves the omen
  running until dawn.
- Animals staring on an omen night stay put even if hurt.

## Not verified

**Seen working in a real game** (a development copy, drawn in software, with no sound): the
screecher renders and plays its idle, screech, attack, run and flee animations; the thing that is
not there appears, and vanishes under each of its rules.

**Not verified:**
- The walking animation in the game.
- Any sound in a game client.
- How it looks or performs on a real graphics card.
- Multiplayer with real people.
- Stopping and restarting a real server during a visit.
- Where it appears on natural terrain (hills, forests, caves), and how it hunts there. Tests used flat
  or built ground, and one grove of oaks planted on flat ground.
- The newest changes by hand: how the armour, shield and sanity numbers feel, and how it looks walking
  through leaves. They are only checked by automated tests.
- The built jar installed in an ordinary launcher. It has only been run from the build tool.
- Nobody has played through several nights by hand; the night rules are checked by automated tests.
- The walkthrough above has not been typed into a real game from start to finish.

## Automated checks

Run on a clean copy of the build (`./gradlew clean build`, which includes both sets of tests):

```
Unit tests: 99 run, 0 failed, 0 skipped
========= 116 GAME TESTS COMPLETE IN 10.05 s ======================
All 116 required tests passed :)
BUILD SUCCESSFUL in 25s
```

The game tests were also run 20 times in a row, and passed all 116 every time. An earlier build was also
started with a settings file full of nonsense: it logged one warning and used the defaults.
