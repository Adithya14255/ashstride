# New art

`art/` holds the pictures: 24 places, badges, rank medals, 12 month animals. The stars, black holes and progress ring
are not pictures. They are shaders in `ui/components/StarShaders.kt`.

**Approved and in the app** (copied to `app/src/main/assets/art/`): every place except 10 and 13, all animals, the feat badges, rank medals 0 to 6, the stars and the ring.

**Waiting for the owner:** places 10 and 13 (third version, `source/scenes3.py`), and the choice of a design in `art/options/`. Files there end in `_1` to `_4`:

- streak: 1 flame, 2 laurel, 3 sunburst, 4 ring of days
- steps: 1 road, 2 footprints, 3 compass, 4 summit
- vigil: 1 lantern, 2 crescent, 3 moon and star, 4 seven nights
- rank_7 (Immortal): 1 eclipse, 2 winged crown, 3 endless

To turn a choice on, copy its files to `app/src/main/assets/art/badges/` without the number at the end. Streak 4 has no ribbon: its number goes in the middle, so `Medal` in `BadgeArt.kt` needs another place and size for it. The winged crown needs its level a little below the middle, the endless medal a little above.

`source/` holds the scripts that made them (Python with Blender's `bpy`, plus `numpy`, `opencv-python` and `pillow`).
Run from inside `source/`:

- `python scenes.py 1600x1000x12 1 2 3` renders places by number to `out/`; `python post.py 01 02 03` grades them to WebP. The ten redone places are in `scenes2.py` (same commands, `python scenes2.py`).
- `badge.sksl` draws the badges and rank medals. It goes after `COMMON` and `SURFACE` of `StarShaders.kt` (one runtime shader). Inputs: `uSize`, `uKind` (0 streak, 1 steps, 2 vigil, 3 feat, 10 to 17 the ranks), `uRim` (0 bronze, 1 silver, 2 gold, 3 prismatic) `uLock` (0 or 1) and `uStyle` (0 the approved design, 1 to 4 the options). Each was drawn at 768 px with a clear background and saved as WebP at 384 px.
- `python beasts.py` repairs and colours the month animals from `app/src/main/res/drawable-nodpi/beast_*.png`.
