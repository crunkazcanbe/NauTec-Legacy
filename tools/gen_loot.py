#!/usr/bin/env python3
"""Upstream 1.21 loot tables (chests/entities) -> 1.12 format; drops entries for items that do not exist in 1.12."""
import json, os
SRC = os.path.expanduser('~/mc-mods/_ocean-winter-ref/nautec/src/main/resources/data/nautec/loot_table')
OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/nautec/loot_tables')
MAP = {'minecraft:prismarine_crystals': 'minecraft:prismarine_crystals', 'minecraft:prismarine_shard': 'minecraft:prismarine_shard'}
MISSING = ('kelp', 'sea_pickle', 'coral', 'nautilus', 'heart_of_the_sea', 'trident', 'scute', 'turtle', 'phantom', 'amethyst', 'copper',
           'netherite', 'honey', 'glow', 'suspicious', 'sniffer', 'echo_shard', 'disc_fragment', 'tide_armor', 'pottery_sherd', 'dried_kelp')
# nautec item ids that changed in the port
REN = {'nautec:salt_water_bucket': 'nautec:saltwater_bucket', 'nautec:laser_relay': 'nautec:prismarine_laser_relay'}
def rng(c):
    if isinstance(c, (int, float)): return int(c)
    return {'min': int(c.get('min', 1)), 'max': int(c.get('max', 1))}
for sub in ('chests', 'entities'):
    os.makedirs(os.path.join(OUT, sub), exist_ok=True)
    for fn in os.listdir(os.path.join(SRC, sub)):
        d = json.load(open(os.path.join(SRC, sub, fn)))
        pools = []
        for pi, p in enumerate(d.get('pools', [])):
            ents = []
            for e in p['entries']:
                if e.get('type') != 'minecraft:item': continue
                n = REN.get(e['name'], e['name'])
                if any(m in n for m in MISSING): continue
                o = {'type': 'item', 'name': n, 'weight': e.get('weight', 1)}
                fs = []
                for f in e.get('functions', []):
                    if f['function'] == 'minecraft:set_count':
                        c = rng(f['count'])
                        if isinstance(c, dict) and c['min'] == 0: c['min'] = 1
                        fs.append({'function': 'set_count', 'count': c})
                if fs: o['functions'] = fs
                ents.append(o)
            if ents: pools.append({'name': 'nautec_%d' % pi, 'rolls': rng(p.get('rolls', 1)), 'entries': ents})
        json.dump({'pools': pools}, open(os.path.join(OUT, sub, fn), 'w'), indent=1)
        print(sub, fn, sum(len(p['entries']) for p in pools))
