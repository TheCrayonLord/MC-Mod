# Eldritch horror mod: design

**Status:** draft, not yet approved. Nothing is to be built from this until Levi approves it.
**Date:** 2027-01-01
**Working title:** none yet (see Open questions).

Throughout this document, **Decided** marks something Levi chose in conversation.
**Proposed** marks a call made while writing this up that Levi has not yet seen or confirmed.
Every number is a proposed default and must be adjustable in the settings file.

## 1. Intent

A Minecraft mod that turns the familiar Overworld into an eldritch horror setting.
The horror is in the player's own world, not behind a portal, and it gets worse the longer they play.

The feeling to protect above all: **a player 20 hours in is still afraid and still cannot take on everything.**
Minecraft normally lets players out-gear every threat. This mod must not.

Inspirations named by Levi: the "Arthropod Phobia Expansions + Horror Bosses" mod (ArPhEx) for its rare stalker bosses and creature detail, and Lovecraft for eeriness and the unknowable.

## 2. Goals, non-goals, anti-goals

**Goals**

- Fear that lasts into the late game.
- Days are playable and mostly safe; dusk and night are very dangerous. (Decided)
- A very rare stalker that screeches from far away, arriving rarely enough to stay special. (Decided)
- Players keep meeting new things the longer they play. (Decided)
- Eerie, Lovecraft-style atmosphere, not only bugs and not only jump scares. (Decided)
- Lore that is discovered in fragments and gives the mod depth. (Decided)
- Works alone and with friends; built for friends from the start. (Decided)

**Non-goals for the first version**

- Cthulhu as a creature. He is only hinted at (dreams, carvings) and arrives in a later update. (Decided)
- A portal dimension the player chooses to enter. (Decided: dropped)
- Copying any ArPhEx creature, model, texture, sound or code into this mod (see Constraints).
- Permanent night.

**Anti-goals (would make the mod a failure even if it works)**

- A player can become immune to the horror through gear.
- Monsters that are just zombies with more health.
- The whole story explained outright.
- A sanity meter on screen.
- A player returns from a long caving trip to a world that jumped several stages without them.
- Losing items to a random event the player did not choose.
- A new friend joining and immediately facing late-stage horrors.

## 3. Constraints

- **ArPhEx is "All Rights Reserved"** (stated on its Modrinth page, checked 2027-01-01). Nothing from it may be copied without its author's permission. Its source repository linked from Modrinth was not accessible.
- **ArPhEx availability** (Modrinth, version 6.0.5e, 2026-12-18): NeoForge for Minecraft 26.3, 26.1.2, 1.21.1, 1.20.4; Fabric for 26.1.2 and 1.20.1; Forge for 1.20.1, 1.19.4, 1.19.2. It has no release for Minecraft 26.4.x.
- **Newest Minecraft** at time of writing is 26.4.1 (2026-12-17). Fabric is reported stable on it; NeoForge builds were reported as beta.
- **Art and sound:** Levi approves every creature's look before it goes into the game. Audio comes from royalty-free sources, preferring CC0, with a credits file for anything needing attribution.
- **Build environment:** the cloud environment used so far blocks the Minecraft, Fabric and NeoForge download sites. They must be allowed before anything can be built or tested there.
- **Repository:** empty apart from a README. Development branch `claude/amazing-keller-uizj29`.

## 4. Approaches

Four ways to build it were considered.

| | Approach | For | Against |
|---|---|---|---|
| A | Forge, Minecraft 1.20.1 | ArPhEx's most-downloaded version; huge mod ecosystem | Old Minecraft. Levi asked for a newer version |
| B | NeoForge, Minecraft 26.3 | Newest version on which ArPhEx runs, so both mods can be played together | One release behind the newest; misses the 26.4 "Deep Freeze" ice caves |
| C | Fabric, Minecraft 26.4.1 | Newest Minecraft; Fabric stable there | ArPhEx cannot run alongside until its author updates |
| D | Datapack, no loader | Friends install almost nothing | Cannot do tentacles, gap-squeezing, per-player hallucinations. Rejected |

**Decision: on hold.** Levi asked to postpone the choice between B and C. The recommendation on the table is B, because running ArPhEx alongside was the reason for leaving A, and moving up one Minecraft release later is manageable.

Everything below is written to hold for either B or C. Where the choice matters, it says so.

**Common to B and C (Proposed):** Java mod; GeckoLib for creature animation; all tunable numbers in one settings file; server-authoritative logic so it works in multiplayer.

## 5. The design

### 5.1 The night count

Each player has their own count of nights experienced. (Decided: per player.)

| How the night was spent | Counts as |
|---|---|
| On the surface | 1 |
| Slept through | 1 (Decided: otherwise sleeping would switch the horror off) |
| Underground | 0.25 (Decided) |
| In the Nether or End | 0.25 (Proposed: same reasoning as caving) |

Proposed detail: a night split between surface and underground is weighted by time spent in each. "Underground" means below sea level with no open sky above.

**Stages** unlock at counts 5, 10 and 20 (Decided: timeline approved).

| Stage | Count | What is new |
|---|---|---|
| 1 | 0 to 4 | Mostly normal Minecraft. Small wrong details by day. The stranger seen once, far away |
| 2 | 5 to 9 | Deep Ones on coasts. First distant screech; nothing comes |
| 3 | 10 to 19 | Night-gaunts. The screecher's first real visit |
| 4 | 20+ | Larger Deep One raids. The screecher returns changed each time |

Rules (Decided):

- A new stage only begins while the player is on the surface. If it comes due underground, it waits.
- Every stage begins with an omen night: warning signs, and nothing new appears until the night after.
- Stages never skip. A player always meets them in order.

The shoggoth and the kraken are not gated by stage. They guard places (deep caves, open ocean) and exist from the start. (Decided)

**Groups** (Decided): where players are together, that area uses the lowest count among them. Proposed detail: "together" means within 128 blocks.
Known trade-off, accepted: bringing a newcomer along makes things easier for veterans.

### 5.2 Hidden sanity

Each player has a hidden sanity value. There is no meter and no message telling them its level. (Decided)

- **Lowered by:** seeing horrors, being outdoors at night, long stretches in darkness underground, being caught in the dream place.
- **Restored by:** sleep, firelight, daylight. (Decided: sleep and firelight. Proposed: daylight.)
- **Effects, in order as it falls (Proposed tiers):** faint false sounds (footsteps, whispers); false screeches and figures at the edge of vision; creatures that are not there and vanish when struck.
- Effects are shown only to the affected player. A friend standing beside them sees and hears nothing. (Decided in spirit: "a screech your friend swears never happened".)
- Low sanity never kills by itself. (Proposed)
- Low sanity lets the player read carvings (see Lore), so knowledge has a cost. (Decided)

### 5.3 The six creatures

Rough shape and scale mockups are in `mockups/`. They are throwaway sketches awaiting Levi's reaction, not approved art.

**The screecher** (stalker; our own name and design, so it cannot be looked up)

- Arrives roughly every 8 to 15 counted nights, on an uneven schedule so players cannot plan around it. (Decided)
- The screech is heard long before anything is seen, giving a short time to decide what to do. (Decided)
- In stage 2 the player only hears it. From stage 3 it comes.
- **It cannot be killed.** A hard, costly fight drives it off and it drops something strange. It always returns, and returns changed. (Decided)
- Proposed: each return adds one adaptation drawn from how it was last driven off (for example, resisting the kind of damage used most). It leaves at dawn. It does not break blocks, but it reaches through openings and waits.
- With ArPhEx installed, that mod's Spider Moth may sometimes come in its place, so players cannot be sure which is out there. (Proposed, depends on 5.8)

**Night-gaunts** (the night sky, from stage 3)

- Silent, faceless, winged. They snatch the player, carry them off and drop them somewhere else. (Decided)
- They work whatever armour the player wears. (Decided)
- Proposed: a roof overhead is protection. The drop hurts but is survivable; the real cost is being lost at night.
- Killable, at a price. (Decided for ordinary night monsters)

**Deep Ones** (coasts and riverbanks at night, from stage 2)

- Fish-people who come ashore in groups. Larger raids from stage 4. (Decided)
- In the lore they worship the sleeper. (Decided)
- Killable, at a price.

**The shoggoth** (deepest caves, always present)

- A huge black mass covered in eyes. It squeezes through gaps the player thought were safe. (Decided)
- Proposed: slow and relentless; being watched by its eyes lowers sanity.
- Whether it can be killed is open (see Open questions).

**The kraken** (open ocean, day and night, always present)

- Sequence: the boat slows, something huge passes underneath, tentacles rise. (Decided)
- The player can cut tentacles to escape. The body stays below and cannot be killed. (Decided)
- It goes for the boat, not the player's armour. (Decided)

**The stranger** (daytime, from stage 1)

- A figure who appears by day, watches, and is gone when approached. Never attacks and never speaks. (Decided)
- Sometimes leaves something where they stood. (Decided)
- Inspired by Nyarlathotep, but not named in the game. (Proposed)

### 5.4 Keeping late-game players afraid

Threats get around good gear instead of out-scaling it. (Decided)

Strange materials dropped by the creatures make tools that help the player survive them, never tools that make them immune. Example agreed: a lantern that holds night-gaunts back. (Decided)
The full list of such items is left to the builder, within that rule.

### 5.5 Daytime

Days are safe but not comforting. (Decided)
Small wrong details appear: odd tracks, animals all staring the same way. The full list is left to the builder; each should be cheap to notice and impossible to be sure about.

### 5.6 Lore

**The story** (Decided)

Something vast sleeps beneath the world and is slowly waking. Each night a player lives through, it stirs a little more. The creatures are symptoms, not an invasion: things drawn towards it or shaken loose by it.
A settlement here saw the same signs, tried to stop it, and vanished. The player pieces together what happened from what the settlers left behind.
This is why the world worsens with the night count, why the screecher returns changed, and what the later Cthulhu update pays off.

**How it is found** (Decided). Nothing is explained outright.

- Journal pages in ruins, shipwrecks and abandoned camps, written by a few different settlers who contradict each other.
- Carvings on old stones, readable only at low sanity.
- Dreams on sleeping: short, strange messages that grow clearer with the night count.
- The stranger's leavings.
- A journal item that collects what the player has found and shows gaps for what they have not.

Later pages only turn up at later stages. With friends, each player finds different pieces.
The settlers' last pages describe the first screech.

The actual text of pages, carvings and dreams is left to the builder, to be reviewed by Levi.

### 5.7 The dream place

Sometimes, on sleeping, the player wakes somewhere else. They do not choose it. (Decided)

- **Chance:** never in the first few nights; then small; higher at later stages and at low sanity; never two sleeps in a row. (Decided. Proposed numbers: none before stage 2, about 3% rising to about 10%.)
- **The place:** a grey shore under the wrong stars. Inland, the vanished settlement as it was before it fell. On the horizon, something enormous half-seen in fog. In the lore, the player has slipped into the sleeper's dream. (Decided)
- **What happens there:** exploring. The clearest lore is here.
- **The danger:** after a while something notices the player and draws closer the longer they stay.
- **Stakes** (Decided): the player arrives empty-handed. Their real belongings are never at risk. If caught, they wake with a heavy sanity loss and nothing to show. If they find the way out, they keep one thing they found.
- **With friends:** only the dreamer goes; others see them asleep a little longer. Players sleeping close together can share one dream. (Proposed, not yet confirmed by Levi)

### 5.8 Playing alongside ArPhEx (optional)

This mod must work fully without ArPhEx. Nothing of ArPhEx is bundled.

If ArPhEx is installed, this mod would:

- hold its monsters back until a player's stage is high enough;
- mention them in the settlers' journals;
- possibly summon some for this mod's own events.

What is known: ArPhEx's settings offer spawn-rate adjustments and modes that bring its dimension's creatures into the Overworld.
What is untested: whether its bosses, which use their own stalking logic, and its biome-sized Tormentor behave when another mod blocks or summons them.
So this step begins with a test in a real world. If the bosses do not cooperate, only the ordinary monsters are tied in.

This section only applies if the version decision lands on one ArPhEx supports.

### 5.9 Art and sound

- Every creature's look is approved by Levi from rendered pictures before it enters the game, with two or three variants for the important ones.
- Models stay in a format that opens in Blockbench so they can be adjusted by hand.
- Sounds and textures must be easy to swap without code changes.
- Audio: royalty-free, CC0 preferred, altered (slowed, layered, pitch-shifted) so sources are not recognisable. A credits file lists every source and licence.

### 5.10 Rules added after a reviewer's read (all Proposed, none yet seen by Levi)

A reviewer read this document as a builder would and found gaps. These are the proposed answers. The ones that change what gets built are repeated under Open questions.

- **Sleeping through danger.** Sleep must not be a way to skip every threat. Proposed: once the screecher's first screech has sounded that night, beds refuse sleep until it has gone. On other nights sleep works as normal, as it does in Minecraft when no monster is near.
- **Whose screecher.** Each player has their own schedule and their own screecher history. When it comes, it comes for that player, but it is a real creature: anyone nearby sees it and can fight it.
- **What the "lowest count" group rule covers.** Ordinary creature spawns only. Stage starts, omens, sanity and the screecher's schedule stay personal.
- **The dreamer's body.** It stays in bed and cannot be harmed or targeted while they dream. The night passes normally for everyone else. A dream lasts a few minutes of real time.
- **The dream place's structure.** One shared dimension, with each dream placed in its own area. Minor; builder's call.
- **Death.** The night count survives death. Sanity survives death too, so dying is not a way to clear it. Ordinary Minecraft death rules apply everywhere in the Overworld, including after a night-gaunt drop. The anti-goal about losing items applies to the dream place, which the player does not choose to enter.
- **Project structure.** One loader only. A project that supports two loaders at once adds real overhead and is not planned. Steps cannot be planned in detail until the version question is answered.
- **GeckoLib.** Search results indicate releases for both 26.3 and 26.4.1. This has not been checked at the source and must be confirmed before committing to a version.

## 6. Build order

Each step ends with something playable. (Decided for steps 1 to 4; 5 and 6 agreed in conversation.)

1. Night count, stages, omens, hidden sanity, the screecher.
2. The stranger and night-gaunts.
3. Deep Ones and the kraken.
4. The shoggoth, then balancing everything together.
5. The dream place.
6. The ArPhEx tie-in, if applicable.

Lore delivery (journal item, pages, carvings, dream messages) grows with each step rather than being its own step. (Proposed)

Later update, out of scope here: Cthulhu.

## 7. Left to the builder

- All exact numbers, within the defaults above, exposed in the settings file.
- Creature stats, attack patterns and drops, within the behaviour described.
- The list of daytime "wrong details" and of omen signs.
- The list of strange-material tools, under the no-immunity rule.
- Where ruins, camps and carved stones generate.
- How saved data is stored per player and per world.
- Lore text, for Levi's review.

## 8. Open questions for Levi

1. **Minecraft version and loader:** NeoForge 26.3 (runs with ArPhEx) or Fabric 26.4.1 (newest)? On hold at Levi's request.
2. **Mockups:** which of the six are heading the right way, and which should be redone?
3. **The shoggoth:** can it ever be killed, or only escaped, like the kraken's body?
4. **The mod's name.**
5. **Sharing a dream:** should friends sleeping near each other enter the same dream?
6. **ArPhEx settings file:** if Levi has the mod installed, its settings file would show exactly what it lets us control.
7. **Sleeping through danger:** is "beds refuse sleep once the screecher has screeched" the right rule, or should sleep be restricted more, or less?
8. **The screecher with friends:** one screecher per player (proposed), or one shared by everyone in the world?
9. **Enough content?** Two gaps the reviewer spotted:
   - a player who lives inland meets nothing new in stage 2 except a distant sound, because Deep Ones only appear near water;
   - after night 20 the only new things are bigger raids and screecher changes, yet the goal is fear that lasts 20 hours and more.
   Should the first version add an inland night threat and further stages, or is this accepted for now?
10. **Death:** do the proposed rules in 5.10 feel right, especially ordinary item loss after a night-gaunt carries a player off?
