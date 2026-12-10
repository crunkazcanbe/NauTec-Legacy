#!/usr/bin/env python3
"""Post-process converted block models: drop faces bound to '#missing' (Blockbench leftovers; 1.12 renders them purple)."""
import glob, json, os
os.chdir(os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/assets/nautec'))
n = 0
for f in glob.glob('models/block/**/*.json', recursive=True):
    d = json.load(open(f)); ch = False
    for e in d.get('elements', []):
        for k in [k for k, fc in e.get('faces', {}).items() if fc.get('texture') == '#missing']:
            del e['faces'][k]; ch = True; n += 1
    if ch:
        d['elements'] = [e for e in d['elements'] if e.get('faces')]
        json.dump(d, open(f, 'w'), indent=1)
print('removed', n, 'faces')
