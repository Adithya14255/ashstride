# New art

`art/` holds the pictures: 24 places, badges, rank medals, 12 month animals. The stars, black holes and progress ring
are not pictures. They are shaders in `ui/components/StarShaders.kt`.

**Everything here is approved and in the app** (copied to `app/src/main/assets/art/`; the shaders are on with `NewArt.STARS`).

No flames: the owner dropped that motif.

`source/` holds the scripts that made them (Python with Blender's `bpy`, plus `numpy`, `opencv-python` and `pillow`).
Run from inside `source/`:

- `python scenes.py 1600x1000x12 1 2 3` renders places by number to `out/`; `python post.py 01 02 03` grades them to WebP. Later versions are in `scenes2.py` (2, 7, 8, 11, 12, 14, 15, 21) and `scenes3.py` (10, 13), with the same commands. The pictures in the app were made at `2560x1600x18` from `scenes3.py`, which holds the latest version of every place.
- `badge.sksl` draws the badges and rank medals. It goes after `COMMON` and `SURFACE` of `StarShaders.kt` (one runtime shader). Inputs: `uSize`, `uKind` (0 streak, 1 steps, 2 vigil, 3 feat, 10 to 17 the ranks), `uRim` (0 bronze, 1 silver, 2 gold, 3 prismatic) `uLock` (0 or 1) and `uStyle` (streak 5, steps 1, vigil 4, Immortal 5, everything else 0; the other numbers are designs that were not chosen). Each was drawn at 768 px with a clear background and saved as WebP at that size.

`beasts_v3/` holds the twelve month animals, drawn by hand as curves: `python vec.py` draws them to `beast_v3/` (1600 px, white with a faint glow), and `python snap.py` lays the star paths and zoom boxes of `StarChart.kt` on the new outlines. It replaces the traced and coloured animals of `source/outlines.py` and `source/beasts.py`.

`quiet/letters.js` holds the drafts of the moving lettering (chosen: Comet, Rising light, one motif for each title). `stars_v2/` holds the shader sources of the new Red Dwarf, Yellow Dwarf and Blue Giant, which are not approved yet and not in the app.
