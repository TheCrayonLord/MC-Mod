# The Deep One's look

**Approved by Levi on 2027-01-01, with all three colours.** Each Deep One has one of the colours for good:
`grey-green`, `pale-belly` and `dark-brine`.

It is hunched, with heavy shoulders and a hump higher than its head, which hangs forwards with no neck. Its arms are
long and its legs short. Its eyes are large, round and pale with a small pupil, and sit at the sides of its head, so
it never looks at you with both. It has gills, teeth, webbed hands and feet, and fins on its back, arms and legs.

To change it, edit `tools/make_deep_one_assets.py` and run it, then `python3 tools/render_creature.py deep_one`.
The first script writes the files that the game loads, and the second draws the pictures below. The written model and
animations are ordinary GeckoLib files and the textures are ordinary pictures. All can be edited by hand, but running
the script again overwrites what was changed by hand.

`DeepOneAssetsTest` checks how far the body stands out from its hitbox, which is 0.7 blocks wide and 1.9 high:

| While it | Trunk | Head and jaw | Arms and their fins | Legs and other fins |
| --- | --- | --- | --- | --- |
| stands or walks | inside | 0.25 | 0.2 | 0.2 |
| attacks on land | 0.05 | 0.3 | 0.75 | 0.2 |
| swims | 0.35 | 0.6 | 0.4 | 0.95 |
| attacks while it swims | 0.35 | 0.6 | 0.9 | 0.95 |

These are the most that the test lets each part stand out on any side, in blocks.

It swims leaning far forward and is longer that way than its hitbox is wide. So its head and feet can go into a wall,
and a blow at its feet can miss.

Its two sounds are placeholders made by `tools/make_placeholder_sounds.py`. Nobody has listened to them yet.

## Drawn from the game's files

`tools/render_creature.py` draws these from the same model, animation and texture files that the game loads. They are
not screenshots. The blocky figure is as tall as the game draws a player.

| Picture | Shows |
| --- | --- |
| `views-grey-green.png`, `views-pale-belly.png`, `views-dark-brine.png` | Standing, from the front, the side, the back and three-quarter |
| `variants.png` | The three colours side by side, next to a player's height |
| `head.png` | The head, close |
| `pose-swim.png` | Swimming |
| `pose-attack.png` | Attacking: the arms come up and rake down |
| `night-beach.png` | Seven of them at the water's edge by night. The light is set by eye to be about the game's. |
| `night-far.png` | 20 blocks away by night, zoomed in. The light is set by eye as well. |

## Taken in the game

These are from Minecraft 26.4.1, from a client with no graphics card, drawing in software, at midnight and the default
brightness, beside a lake dug for the purpose in a flat world. They were taken before the fin on its back was set deeper
into the hump and the pupils were made rounder. The drawn ones above show both.

| Picture | Shows |
| --- | --- |
| `in-game-group.png` | The three of a raid sent by `/eldritch deepone raid @s`: two on the beach and one leaping over the bank behind them. Zoomed in. |
| `in-game.png` | The same three a moment later, one of them close. Zoomed in. |
| `in-game-attack.png` | Two of them attacking the player, seen from so near that little but a head and an arm is in view |
| `in-game-swim.png` | Two under water, put there by command and unable to move from the spot, **with night vision** |

Seen in the game: `swim` in the water, `walk` on land, `idle` when one stood still, and `attack`. All three colours
were seen, and the client no longer crashes with a Deep One in view. The pictures are stills, so how smoothly it moves
was not verified, nor were its sounds, which this client could not play, or any real graphics card.
