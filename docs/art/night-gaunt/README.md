# The night-gaunt's look

**A proposal, waiting for Levi's approval.** In use: `oil-black`. The others are `deep-blue` and `ash-grey`.

It has no face: the front of its head is one blank block. It is thin and wet-looking, with horns, bat's wings
about 4 blocks across, a long barbed tail and long hands, which hold a player by the shoulders.

To change it, edit `tools/make_night_gaunt_assets.py` and run it, then `python3 tools/render_creature.py night_gaunt`.
`VARIANT` in that script chooses the texture that the game loads. The first script writes the files that the game
loads and `textures/`, and the second draws the pictures below. The written model and animations are ordinary
GeckoLib files and can be edited by hand, but running the script again overwrites what was changed in them by hand.
The hands must stay where the game hangs the player. `NightGauntAssetsTest` checks that, and how far the body may
stand out from its hitbox.

## Drawn from the game's files

`tools/render_creature.py` draws these from the same model and animation files that the game loads. They are not
screenshots. The blocky figure is as tall as the game draws a player.

| Picture | Shows |
| --- | --- |
| `views-oil-black.png`, `views-deep-blue.png`, `views-ash-grey.png` | Flying, from the front, the side and three-quarter |
| `variants.png` | The three textures side by side |
| `head.png` | The head, close |
| `pose-carry.png` | Carrying a player, who hangs below it |
| `carry-hands.png` | The hands on the player's shoulders, close |
| `pose-swoop.png` | Coming down, with its arms stretched out |
| `night.png` | 20 blocks away against a night sky, zoomed in. The light is set by eye to be about the game's. |

`textures/` holds the texture of each version.

## Taken in the game

These are from Minecraft 26.4.1, from a client with no graphics card, drawing in software, at midnight and the
default brightness. They came from one `/eldritch gaunt summon @s` at stage 3.

| Picture | Shows |
| --- | --- |
| `in-game.png` | Flying at the player, about 18 blocks away. Zoomed in, and the edges are cut off. |
| `in-game-swoop.png` | About 4 blocks away, a moment before it takes them. The edges are cut off. |
| `in-game-carried.png` | The player being carried |
| `in-game-carried-side.png` | The same from behind and to one side, **with night vision**, so that it can be seen better |
| `in-game-carried-first-person.png` | What the carried player sees when looking a little down: its claws on their shoulders |

Seen in the game: `fly`, `swoop` and `carry`, and the client no longer crashes with one in view.
The game draws it a little brighter than its surroundings by night. Without that it was black on a black sky.
Not verified on a client: how smoothly it moves, the other two textures, and any real graphics card.
