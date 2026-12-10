#!/usr/bin/env python3
"""Convert upstream 1.21 structure NBTs (ruins + crystal geodes) to a 1.12 block list JSON (NTWorldGen places them)."""
import gzip, io, json, os, struct, sys
SRC = os.path.expanduser('~/mc-mods/_ocean-winter-ref/nautec/src/main/resources/data/nautec/structure')
OUT = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/nautec/structures')

def pl(f, t):
    r = lambda fmt, n: struct.unpack(fmt, f.read(n))[0]
    if t == 1: return r('>b', 1)
    if t == 2: return r('>h', 2)
    if t == 3: return r('>i', 4)
    if t == 4: return r('>q', 8)
    if t == 5: return r('>f', 4)
    if t == 6: return r('>d', 8)
    if t == 7: return f.read(r('>i', 4))
    if t == 8: return f.read(r('>H', 2)).decode()
    if t == 9:
        et = f.read(1)[0]; n = r('>i', 4); return [pl(f, et) for _ in range(n)]
    if t == 10:
        d = {}
        while True:
            tt = f.read(1)[0]
            if tt == 0: return d
            nm = f.read(r('>H', 2)).decode(); d[nm] = pl(f, tt)
    if t == 11: n = r('>i', 4); return list(struct.unpack('>%di' % n, f.read(4 * n)))
    if t == 12: n = r('>i', 4); return list(struct.unpack('>%dq' % n, f.read(8 * n)))

def read(fn):
    f = io.BytesIO(gzip.open(fn).read()); t = f.read(1)[0]; f.read(struct.unpack('>H', f.read(2))[0]); return pl(f, t)

STAIR_FACING = {'east': 0, 'west': 1, 'south': 2, 'north': 3}
FACE4 = {'south': 0, 'west': 1, 'north': 2, 'east': 3}  # fence gate meta
SIMPLE = {
    'minecraft:stone': 'minecraft:stone:0', 'minecraft:andesite': 'minecraft:stone:5', 'minecraft:tuff': 'minecraft:stone:5',
    'minecraft:smooth_basalt': 'minecraft:stone:6', 'minecraft:deepslate': 'minecraft:stone:0', 'minecraft:cobbled_deepslate': 'minecraft:cobblestone:0',
    'minecraft:gravel': 'minecraft:gravel:0', 'minecraft:water': 'minecraft:water:0', 'minecraft:air': 'minecraft:air:0',
    'minecraft:dark_prismarine': 'minecraft:prismarine:2', 'minecraft:crafting_table': 'minecraft:crafting_table:0', 'minecraft:lectern': 'minecraft:bookshelf:0',
    'minecraft:bamboo_fence': 'minecraft:fence:0', 'minecraft:scaffolding': 'minecraft:air:0', 'minecraft:sculk': 'minecraft:stone:0',
    'minecraft:sculk_vein': 'minecraft:air:0', 'minecraft:candle': 'minecraft:torch:5', 'minecraft:soul_lantern': 'minecraft:torch:5',
    'minecraft:campfire': 'minecraft:torch:5', 'minecraft:soul_campfire': 'minecraft:torch:5', 'minecraft:decorated_pot': 'minecraft:flower_pot:0', 'nautec:salt_water_block': 'nautec:saltwater:0', 'nautec:chiseled_dark_prismarine': 'nautec:chiseled_dark_prismarine:0',
    'nautec:dark_prismarine_pillar': 'nautec:dark_prismarine_pillar:0', 'nautec:aquatic_catalyst': 'nautec:aquatic_catalyst:1',
}
STAIRS = {'minecraft:dark_prismarine_stairs': 'minecraft:stone_brick_stairs', 'minecraft:cobbled_deepslate_stairs': 'minecraft:stone_stairs',
          'minecraft:stone_stairs': 'minecraft:stone_stairs', 'minecraft:tuff_stairs': 'minecraft:stone_stairs', 'minecraft:bamboo_stairs': 'minecraft:oak_stairs'}
SLABS = {'minecraft:dark_prismarine_slab': ('minecraft:stone_slab', 5), 'minecraft:tuff_slab': ('minecraft:stone_slab', 3),
         'minecraft:cobbled_deepslate_slab': ('minecraft:stone_slab', 3), 'minecraft:stone_slab': ('minecraft:stone_slab', 0)}

def conv(st):
    n, p = st['Name'], st.get('Properties', {})
    if n in SIMPLE: return SIMPLE[n]
    if n in STAIRS: return '%s:%d' % (STAIRS[n], STAIR_FACING[p.get('facing', 'north')] + (4 if p.get('half') == 'top' else 0))
    if n in SLABS:
        b, m = SLABS[n]
        if p.get('type') == 'double': return 'minecraft:double_stone_slab:%d' % m
        return '%s:%d' % (b, m + (8 if p.get('type') == 'top' else 0))
    if n == 'minecraft:bamboo_fence_gate': return 'minecraft:fence_gate:%d' % FACE4[p.get('facing', 'south')]
    if n == 'minecraft:barrel': return 'minecraft:chest:2'
    if n in ('nautec:crate', 'nautec:rusty_crate'): return n + ':0'
    if n == 'nautec:prismarine_crystal': return 'nautec:prismarine_crystal:0'
    if n == 'nautec:prismarine_crystal_part': return 'skip'
    print('unmapped', n, file=sys.stderr); return 'minecraft:stone:0'

for name in ('ruins_1', 'stone_crystal_geode', 'deepslate_crystal_geode'):
    d = read(os.path.join(SRC, name + '.nbt'))
    pal, idx, blocks = [], {}, []
    for b in d['blocks']:
        st = d['palette'][b['state']]
        c = conv(st)
        if c == 'skip': continue
        if c not in idx: idx[c] = len(pal); pal.append(c)
        e = list(b['pos']) + [idx[c]]
        nbt = b.get('nbt') or {}
        if 'LootTable' in nbt: e.append(nbt['LootTable'].replace('nautec:chests/', 'nautec:chests/'))
        blocks.append(e)
    json.dump({'size': d['size'], 'palette': pal, 'blocks': blocks}, open(os.path.join(OUT, name + '.json'), 'w'), separators=(',', ':'))
    print(name, d['size'], len(blocks), 'blocks', len(pal), 'states')
