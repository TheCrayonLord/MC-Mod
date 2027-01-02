# Eldritch horror mod: design

**Status:** approved by Levi on 2027-01-01. Points marked Proposed were listed to Levi before approval.
**Date:** 2027-01-01
**Name:** Eldritch Horror. (Decided: "something simple like Eldritch Horror".)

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

**Decision: C, Fabric on Minecraft 26.4.1.** (Decided by Levi.) The cost is accepted: ArPhEx cannot be played alongside until its author releases a 26.4 version, so the tie-in in 5.8 waits for that.

**Also (Proposed):** Java mod; GeckoLib for creature animation; all tunable numbers in one settings file; server-authoritative logic so it works in multiplayer.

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

The shoggoth and the kraken are not gated by stage. They guard places (deep caves, open ocean) and exist from the start. (Decided) The shoggoth is rare.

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
- **Sleep** (Decided): if the screecher is nearby, the player cannot sleep. If it is still far off, they can rush to a bed and sleep.
- **With friends** (Decided for now, to be revisited): there is one screecher, shared by everyone in the world.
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
- **Look** (Decided): it fills the tunnel it is in, as a wall of eyes. Where the space is too big to fill, it creeps as a mound with spreading limbs. Mockups B and A.
- **Rare** (Decided), so players are not constantly running from the mines.
- **Killable only with something specific** (Decided): a weapon made from the strange materials the other creatures drop. Ordinary weapons do nothing useful, so early players cannot swat it away, and late-game players who have faced the rest of the mod are not stuck running from it forever.
- Proposed: slow and relentless; being watched by its eyes lowers sanity. Which materials the weapon needs is left to the builder, but it should require drops from several different creatures.

**The kraken** (open ocean, day and night, always present)

- Sequence: the boat slows, something huge passes underneath, tentacles rise. (Decided)
- The player can cut tentacles to escape. The body can be killed, but is tough: only its beak can be hurt, and little while it has tentacles left. (Decided by Levi on 2027-01-02. Before, it could not be killed.)
- It goes for the boat, not the player's armour. (Decided)

**The stranger** (daytime, from stage 1)

- A figure who appears by day, watches, and is gone when approached. Never attacks and never speaks. (Decided)
- **How it is seen** (Decided, Levi's idea): from a distance it is half hidden behind a tree or a building. As the player gets closer it slips fully behind the cover, and when the player looks behind, nothing is there.
- **Look** (Decided): all three mockup forms are used: hat and coat, tall and pale, almost a villager. Which one appears depends on sanity and time of day (Levi's idea). Mapping (Decided): hat and coat by day at normal sanity; almost a villager near villages and at dusk; tall and pale at night or at low sanity.
- **At the window** (Decided, Levi's idea): if the player's house has glass, the stranger can come and look in at them through it, and is gone when the player goes to investigate. Mockup: `stranger-at-the-window`.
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
- **With friends:** players sleeping close together share one dream (Decided). Otherwise only the dreamer goes, and others see them asleep a little longer (Proposed).

### 5.8 Playing alongside ArPhEx (optional)

This mod must work fully without ArPhEx. Nothing of ArPhEx is bundled.

If ArPhEx is installed, this mod would:

- hold its monsters back until a player's stage is high enough;
- mention them in the settlers' journals;
- possibly summon some for this mod's own events.

What is known: ArPhEx's settings offer spawn-rate adjustments and modes that bring its dimension's creatures into the Overworld.
What is untested: whether its bosses, which use their own stalking logic, and its biome-sized Tormentor behave when another mod blocks or summons them.
So this step begins with a test in a real world. If the bosses do not cooperate, only the ordinary monsters are tied in.

**Deferred.** With Fabric 26.4.1 chosen, this waits until ArPhEx supports that version. Levi does not have ArPhEx installed, so its settings file is not available to check.

### 5.9 Art and sound

- Every creature's look is approved by Levi from rendered pictures before it enters the game, with two or three variants for the important ones.
- Models stay in a format that opens in Blockbench so they can be adjusted by hand.
- Sounds and textures must be easy to swap without code changes.
- Audio: royalty-free, CC0 preferred, altered (slowed, layered, pitch-shifted) so sources are not recognisable. A credits file lists every source and licence.

### 5.10 Rules added after a reviewer's read

A reviewer read this document as a builder would and found gaps. Levi has since settled the main ones; what remains Proposed is marked.

- **Sleeping through danger.** Settled by Levi, see the screecher in 5.3. Proposed detail: "nearby" is a set distance in the settings file, and a visit dodged by sleeping comes back sooner.
- **Whose screecher.** Settled by Levi for now: one, shared. Proposed detail: each visit picks one player to hunt, and anyone nearby sees it and can fight it.
- **What the "lowest count" group rule covers.** Ordinary creature spawns only. Stage starts, omens, sanity and the screecher's schedule stay personal.
- **The dreamer's body.** It stays in bed and cannot be harmed or targeted while they dream. The night passes normally for everyone else. A dream lasts a few minutes of real time.
- **The dream place's structure.** One shared dimension, with each dream placed in its own area. Minor; builder's call.
- **Death** (Decided): dying only loses items, as in normal Minecraft. The night count and sanity survive it. This applies everywhere in the Overworld, including after a night-gaunt drop. The anti-goal about losing items applies to the dream place, which the player does not choose to enter.
- **Project structure.** One loader only. A project that supports two loaders at once adds real overhead and is not planned. Steps cannot be planned in detail until the version question is answered.
- **GeckoLib.** Search results indicate releases for both 26.3 and 26.4.1. This has not been checked at the source and must be confirmed before committing to a version.

## 6. Build order

Each step ends with something playable. Steps 1 to 3 were agreed early; the order from step 4 on is Proposed, to fit the content added since.

1. Night count, stages, omens, hidden sanity, the screecher.
2. The stranger (all three forms, hiding behind cover, at the window) and night-gaunts.
3. Deep Ones and the kraken.
4. Ghouls and sleepwalkers, so inland players have a stage 2 threat.
5. The shoggoth, its weapon, and the strange materials it is made from. Then balancing everything so far.
6. The dream place.
7. The tree that is not a tree, and the blight.
8. The hounds, and the sleeper stirring.
9. The ArPhEx tie-in, once that mod supports this Minecraft version.

Each step gets its own plan when it is reached. Only step 1 is planned in detail first.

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

### 5.11 More content (Decided: Levi wants all of these)

Levi asked for more content and said yes to all four of the following. Details beyond the one-line idea are Proposed.

- **Ghouls** (stage 2, inland, night). Pale, dog-faced packs that come up from below. **They must not destroy players' builds** (Decided). Rule (Decided): ghouls tunnel only through natural ground such as dirt, grass, sand, gravel and stone, and the earth closes behind them exactly as it was. They never break or pass through anything a player crafted, such as planks, bricks, cobblestone or glass. So a properly floored house is safe from below, a dirt-floored hovel is not, and ghouls surface in the garden and prowl round the walls.
- **The blight** (stage 5, around night 35). Something falls near the player's home. Around it the land turns ashen, trees die, crops wither and animals change. It spreads slowly. It never alters blocks the player placed, only natural land (Decided). Proposed: it can be stopped at a cost. Mockup: `blight`.
- **The hounds** (stage 6, around night 50). They hunt players who have read too much of the lore, and arrive through the corners of rooms.
- **The sleeper stirs** (stage 7, around night 75). Tremors, cracks of light in the ground, the stars rearranged, and a shape on the horizon. Leads into the later Cthulhu update. Mockup: `the-sleeper-stirring`.

Also in (Decided: Levi wants both), as extra inland eeriness:

- **Sleepwalkers.** At night villagers leave their beds and walk silently in one direction, towards the sleeper. Follow or wake one and it turns on you. Mockup: `sleepwalkers`.
- **The tree that is not a tree.** One tree in a forest stands still by day and walks at night.

These additions extend the build order; see section 6.

The four first-round mockups (screecher, night-gaunt, Deep Ones, kraken) are confirmed as heading the right way (Decided). They need more detail later.

## 8. Open questions for Levi

All earlier questions are answered and folded in above. One remains:

1. **Approval of this design as a whole.** Points marked Proposed are calls made while writing it up; Levi should check those while reading.
