# New art, waiting for approval

`art/` holds the pictures the app loads once they are approved: 24 places, 15 badges and 8 rank medals, 12 month animals.
The stars, black holes and progress ring are not pictures. They are shaders in `ui/components/StarShaders.kt`.

**To turn the new art on:** copy `art/` to `app/src/main/assets/art/` and set `NewArt.ON = true` in
`ui/components/NewArt.kt`.

`source/` holds the scripts that made them (Python with Blender's `bpy`, plus `numpy`, `opencv-python` and `pillow`).
Run from inside `source/`:

- `python scenes.py 1600x1000x12 1 2 3` renders places by number to `out/`; `python post.py 01 02 03` grades them to WebP.
- `python medals.py medf@<pixels>x<samples> 0 1 2` renders badges and rank medals by number (see `JOBS`) at the size and quality you give; `python mpost.py` cuts them out to WebP.
- `python beasts.py` repairs and colours the month animals from `app/src/main/res/drawable-nodpi/beast_*.png`.
