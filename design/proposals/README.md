# New art

`art/` holds the pictures: 24 places, 15 badges and 8 rank medals, 12 month animals. The stars, black holes and progress ring
are not pictures. They are shaders in `ui/components/StarShaders.kt`.

**Approved and in the app** (copied to `app/src/main/assets/art/`): places 00 01 03 04 05 06 09 16 17 18 19 20 22 23 and all animals.

**Redone, waiting for a second look:** places 02 07 08 10 11 12 13 14 15 21, all badges, all rank medals, the stars and the ring.
To turn them on, copy `art/` to `app/src/main/assets/art/` and set `NewArt.STARS = true` in `ui/components/NewArt.kt`.

`source/` holds the scripts that made them (Python with Blender's `bpy`, plus `numpy`, `opencv-python` and `pillow`).
Run from inside `source/`:

- `python scenes.py 1600x1000x12 1 2 3` renders places by number to `out/`; `python post.py 01 02 03` grades them to WebP. The ten redone places are in `scenes2.py` (same commands, `python scenes2.py`).
- `badge.sksl` draws the badges and rank medals. It goes after `COMMON` and `SURFACE` of `StarShaders.kt` (one runtime shader). Inputs: `uSize`, `uKind` (0 streak, 1 steps, 2 vigil, 3 feat, 10 to 17 the ranks), `uRim` (0 bronze, 1 silver, 2 gold, 3 prismatic) and `uLock` (0 or 1). Each was drawn at 768 px with a clear background and saved as WebP at 384 px.
- `python beasts.py` repairs and colours the month animals from `app/src/main/res/drawable-nodpi/beast_*.png`.
