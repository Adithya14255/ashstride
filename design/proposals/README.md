# New art

`art/` holds the pictures: 24 places, badges, rank medals, 12 month animals. The stars, black holes and progress ring
are not pictures. They are shaders in `ui/components/StarShaders.kt`.

**Approved and in the app** (copied to `app/src/main/assets/art/`): every place except 10, all animals, the feat, steps and vigil badges, rank medals 0 to 6, the stars and the ring.

**Waiting for the owner:** place 10 (`source/scenes3.py`), and the choice of a design in `art/options/`:

- streak: 5 constellation, 6 orbit, 7 shooting star, 8 sunrise
- rank_7 (Immortal): 4 galaxy, 5 diamond, 6 star crown, 7 ringed world

To turn a choice on, copy its files to `app/src/main/assets/art/badges/` without the number at the end. The star crown needs its level a little below the middle (0.095 of the size), the ringed world a little above (0.045). No flames: the owner dropped that motif.

`source/` holds the scripts that made them (Python with Blender's `bpy`, plus `numpy`, `opencv-python` and `pillow`).
Run from inside `source/`:

- `python scenes.py 1600x1000x12 1 2 3` renders places by number to `out/`; `python post.py 01 02 03` grades them to WebP. The ten redone places are in `scenes2.py` (same commands, `python scenes2.py`).
- `badge.sksl` draws the badges and rank medals. It goes after `COMMON` and `SURFACE` of `StarShaders.kt` (one runtime shader). Inputs: `uSize`, `uKind` (0 streak, 1 steps, 2 vigil, 3 feat, 10 to 17 the ranks), `uRim` (0 bronze, 1 silver, 2 gold, 3 prismatic) `uLock` (0 or 1) and `uStyle` (0 feats and rank medals 0 to 6, 1 the steps badge, 4 the vigil badge, others options). Each was drawn at 768 px with a clear background and saved as WebP at 384 px.
- `python beasts.py` repairs and colours the month animals from `app/src/main/res/drawable-nodpi/beast_*.png`.
