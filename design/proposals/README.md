# New art

`art/` holds the pictures: 24 places, 15 badges and 8 rank medals, 12 month animals. The stars, black holes and progress ring
are not pictures. They are shaders in `ui/components/StarShaders.kt`.

**Approved and in the app** (copied to `app/src/main/assets/art/`): places 00 01 03 04 05 06 09 16 17 18 19 20 22 23 and all animals.

**Redone, waiting for a second look:** places 02 07 08 10 11 12 13 14 15 21, all badges, all rank medals, the stars and the ring.
To turn them on, copy `art/` to `app/src/main/assets/art/` and set `NewArt.STARS = true` in `ui/components/NewArt.kt`.

`source/` holds the scripts that made them (Python with Blender's `bpy`, plus `numpy`, `opencv-python` and `pillow`).
Run from inside `source/`:

- `python scenes.py 1600x1000x12 1 2 3` renders places by number to `out/`; `python post.py 01 02 03` grades them to WebP. The ten redone places are in `scenes2.py` (same commands, `python scenes2.py`).
- `python medals2.py med2f@<pixels>x<samples> 0 1 2` renders badges and rank medals by number (see `JOBS`) at the size and quality you give; `python mpost2.py` cuts them out to WebP.
- `python beasts.py` repairs and colours the month animals from `app/src/main/res/drawable-nodpi/beast_*.png`.
