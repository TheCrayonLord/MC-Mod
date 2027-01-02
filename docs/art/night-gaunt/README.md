# The night-gaunt's look

**Levi chose all three colours on 2027-01-01, by location or type. That is not built yet.** In use: `oil-black`. The others are `deep-blue` and `ash-grey`.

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
default brightness. They are all of one night-gaunt, called at stage 3 by `/eldritch gaunt summon @p` from the server.

| Picture | Shows |
| --- | --- |
| `in-game.png` | Flying at the player, about 18 blocks away. Zoomed in, and the edges are cut off. |
| `in-game-swoop.png` | About 4 blocks away, a moment before it takes them. The edges are cut off. |
| `in-game-carried.png` | The player being carried |
| `in-game-carried-side.png` | The same from behind and to one side, **with night vision**, so that it can be seen better |
| `in-game-carried-facing-back.png` | The player looking straight back, against the way it flies, **with night vision** |
| `in-game-carried-first-person.png` | What the carried player sees when looking down: its claws in front of their shoulders |

The carried player hangs with straight legs and arms, and their body always faces the way the night-gaunt flies, so
that its hands stay on their shoulders. Only their head turns, by up to 68 degrees: a player who looks straight
back is drawn with the head turned as far as it goes. What they see themselves does not change. A turned head
can touch the hands, by up to half a pixel of the model.

Up close, thin pale lines can show in the wings, where two pieces of the skin meet. `in-game-carried-side.png` has one.

Seen in the game: `fly`, `swoop` and `carry`, and the client no longer crashes with one in view.
The game draws it a little brighter than its surroundings by night. Without that it was black on a black sky.
Not verified on a client: how smoothly it moves, the other two textures, and any real graphics card.
