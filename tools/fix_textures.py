#!/usr/bin/env python3
"""1.12 only accepts square block sprites (or animation strips with .mcmeta). Upstream Blockbench textures like 16x10
are scaled by whole-number factors to an lcm x lcm square, which keeps every pixel and the model UVs unchanged."""
import glob, math, os
from PIL import Image
os.chdir(os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/assets/nautec/textures'))
for f in glob.glob('block/**/*.png', recursive=True) + glob.glob('fluid/**/*.png', recursive=True):
    if os.path.exists(f + '.mcmeta'): continue
    im = Image.open(f); w, h = im.size
    if w == h: continue
    s = w * h // math.gcd(w, h)
    if s > 512: print('too big, skipped', f, w, h); continue
    im.convert('RGBA').resize((s, s), Image.NEAREST).save(f)
    print(f, (w, h), '->', s)
