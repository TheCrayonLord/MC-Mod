# The Deep One's look

**A proposal, waiting for Levi's approval.** Three colours are in use, and each Deep One has one of them for good:
`grey-green`, `pale-belly` and `dark-brine`.

It is hunched and heavy in the shoulders, with no neck, long arms and short legs. Its eyes are large, round and pale,
and sit at the sides of its head, so it never looks at you with both. It has gills, teeth, webbed hands and feet, and
fins on its back, arms and legs.

To change it, edit `tools/make_deep_one_assets.py` and run it, then `python3 tools/render_creature.py deep_one`.
The first script writes the files that the game loads, and the second draws the pictures below. The written model and
animations are ordinary GeckoLib files and the textures are ordinary pictures. All can be edited by hand, but running
the script again overwrites what was changed by hand.

`DeepOneAssetsTest` checks how far the body stands out from its hitbox, which is 0.7 blocks wide and 1.9 high:

| While it | Head and body | Arms, legs and fins |
| --- | --- | --- |
| stands or walks | inside | up to 0.2 blocks |
| attacks | up to 0.05 | arms up to 0.75, the rest up to 0.2 |
| swims | up to 0.5 | up to 0.95 |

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
| `night-beach.png` | Six of them at the water's edge by night. The light is set by eye to be about the game's. |
| `night-far.png` | 20 blocks away by night, zoomed in. The light is set by eye as well. |

## Taken in the game

These are from Minecraft 26.4.1, from a client with no graphics card, drawing in software, at midnight and the default
brightness, beside a lake dug for the purpose in a flat world.

| Picture | Shows |
| --- | --- |
| `in-game-group.png` | Three coming ashore in a raid sent by `/eldritch deepone raid`: one swimming, one leaping over the bank and one on the beach. Zoomed in. |
| `in-game.png` | The same three a few seconds later, walking at the player. The third is behind the other two. Zoomed in. |
| `in-game-attack.png` | One of another raid, attacking the player |
| `in-game-swim.png` | Two under water, put there by command and unable to move from the spot, **with night vision** |

Seen in the game: `swim` in the water, `walk` on land, `idle` when one stood still, and `attack`. All three colours
were seen, and the client no longer crashes with a Deep One in view. The pictures are stills, so how smoothly it moves
was not verified, nor were its sounds, which this client could not play, or any real graphics card.
