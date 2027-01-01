# The stranger's look

**A proposal, waiting for Levi's approval.** There are three forms: `hat_and_coat`, `almost_villager` and
`tall_pale`. None of them has a face: the first is in the hat's shadow, the second has only a villager's brow,
and the third is a
person drawn too tall and rubbed blank.

To change a form, edit `tools/make_stranger_assets.py` and run it, then `python3 tools/render_creature.py stranger`.
The first writes the models, textures and animations that the game loads, and the second draws the pictures below.
Don't edit the written files by hand. The heights must stay within `StrangerForm.height()`, and the script stops
if they don't. The widths must stay within `StrangerForm.halfWidth()`, which the unit tests check.

## Drawn from the game's files

`tools/render_creature.py` draws these from the same model, animation and texture files that the game loads.
They are not screenshots.

| Picture | Shows |
| --- | --- |
| `forms.png` | The three forms beside a figure as tall as the game draws a player |
| `views-hat-and-coat.png`, `views-almost-villager.png`, `views-tall-pale.png` | Each form from the front, side, back and three-quarter |
| `heads.png` | The heads, close |
| `peeking.png` | Each form half behind a trunk, 30 blocks away and zoomed in |
| `slip.png` | Each form leaning as it slips away to its left. It leans the other way when its cover is on its right. |
| `at-the-window.png` | Each form outside a window at night |

## Taken in the game

These are cut from screenshots of Minecraft 26.4.1, from a client with no graphics card, drawing in software.
The trees and the house were placed for the pictures.

| Picture | Shows |
| --- | --- |
| `in-game-peeking.png` | After `/eldritch stranger appear`, about 35 blocks away. The view is zoomed in and enlarged twice. |
| `in-game-window.png` | After `/eldritch stranger window`, at midnight |
| `in-game-window-by-day.png` | The same at noon, with another form |
| `in-game-forms.png` | The three forms in the open, where the game itself never puts them |

Seen in the game: all three forms, at rest and leaning to both sides.
Not verified on a client: how smoothly the slip looks in motion, and any real graphics card.
