# The stranger's look

There are five forms. `StrangerForm.choose` picks one by the time of day, the watched player's sanity, and the place.

| Form | When | State |
| --- | --- | --- |
| `hat_and_coat` | By day | Approved by Levi on 2027-01-01 |
| `almost_villager` | At dusk, and by day near a village | Approved by Levi on 2027-01-01 |
| `mourner` | At night or at low sanity, near water, in a swamp or in the rain | Proposal |
| `branch_crown` | The same, in a forest or taiga that is not near water or in the rain | Proposal |
| `stitched_hide` | The same, everywhere else | Proposal |

The last three are skins of one tall form, 2.9 blocks high, and take the place of `tall_pale`. Levi chose them, and that
the place decides between them, from concept pictures on 2027-01-02. How they look in the game is a proposal until Levi
approves it.

The Mourner is veiled in hanging cloth with torn edges, with two faint points in the dark under the veil. The Branch
Crown is pale wood with bark climbing its limbs and a crown of twigs. The Stitched Hide is sewn together from hides that
don't match. None of them glows.

To change a form, edit `tools/make_stranger_assets.py` and run it, then `python3 tools/render_creature.py stranger`.
The first writes the models, textures and animations that the game loads, and the second draws the pictures below.
Don't edit the written files by hand. The heights must stay within `StrangerForm.height()`, and the script stops
if they don't. The widths must stay within `StrangerForm.halfWidth()`, which the unit tests check.

## Drawn from the game's files

`tools/render_creature.py` draws these from the same model, animation and texture files that the game loads.
They are not screenshots.

| Picture | Shows |
| --- | --- |
| `forms.png` | The five forms beside a figure as tall as the game draws a player |
| `views-hat-and-coat.png`, `views-almost-villager.png`, `views-mourner.png`, `views-branch-crown.png`, `views-stitched-hide.png` | Each form from the front, side, back and three-quarter |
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
| `in-game-window-by-day.png` | After `/eldritch stranger window`, at noon |
| `in-game-forms.jpg` | The forms of day and dusk in the open, where the game itself never puts them |
| `in-game-skins.jpg` | The three skins in the open |
| `in-game-skins-at-a-tree.jpg` | Each skin as the game puts it, 30 blocks away and zoomed in, and slipping away |
| `in-game-skins-at-the-window.jpg` | Each skin at a window |
| `in-game-mourner-edges.jpg` | The Mourner's torn cloth in front of sky, water, leaves and glass, and drawn half faded, which the game does not do with it |

Seen in the game: all five forms, at rest and leaning as they slip away.
Not verified on a client: how smoothly the slip looks in motion, and any real graphics card.
