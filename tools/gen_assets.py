#!/usr/bin/env python3
"""Convert NauTec (Porting Dead Mods, MIT) 1.21.1 assets to 1.12.2 formats.
Reads ~/mc-mods/_ocean-winter-ref/nautec, writes src/main/resources/assets/nautec.
Run: python3 tools/gen_assets.py"""
import json, os, re, shutil, itertools, glob

HOME = os.path.expanduser('~')
UP = HOME + '/mc-mods/_ocean-winter-ref/nautec/src'
MAIN = UP + '/main/resources/assets/nautec'
GEN = UP + '/generated/resources/assets/nautec'
OUT = os.path.dirname(os.path.abspath(__file__)) + '/../src/main/resources/assets/nautec'
OUT = os.path.normpath(OUT)

VANILLA_TEX = {'prismarine_bricks': 'prismarine_bricks', 'dark_prismarine': 'prismarine_dark', 'prismarine': 'prismarine_rough',
               'water_still': 'water_still', 'water_flow': 'water_flow', 'glass': 'glass', 'iron_block': 'iron_block',
               'stone': 'stone', 'sand': 'sand'}


def fix_tex(t):
    if t.startswith('#'):
        return t
    ns, path = (t.split(':', 1) if ':' in t else ('minecraft', t))
    if ns == 'minecraft':
        kind, name = path.split('/', 1)
        name = VANILLA_TEX.get(name, name)
        return 'minecraft:' + ('blocks/' if kind == 'block' else 'items/') + name
    return ns + ':' + path


def fix_model(m):
    m.pop('render_type', None); m.pop('credit', None); m.pop('loader', None); m.pop('groups', None)
    p = m.get('parent')
    if p:
        if p.startswith('minecraft:'):
            p = p[len('minecraft:'):]
        m['parent'] = p
    if 'textures' in m:
        m['textures'] = {k: fix_tex(v) for k, v in m['textures'].items()}
    for e in m.get('elements', []):
        e.pop('name', None); e.pop('color', None)
        r = e.get('rotation')
        if r is not None:
            if r.get('angle', 0) == 0:
                del e['rotation']
            elif abs(r['angle']) not in (22.5, 45):  # 1.12 only allows -45..45 in 22.5 steps
                r['angle'] = max(-45, min(45, round(r['angle'] / 22.5) * 22.5))
                if r['angle'] == 0:
                    del e['rotation']
        for f in e.get('faces', {}).values():
            f.pop('tintindex', None) if f.get('tintindex') is None else None
    return m


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as fh:
        json.dump(obj, fh, indent=1)


# ---- textures (all upstream art, MIT) ----
if os.path.isdir(OUT + '/textures'):
    shutil.rmtree(OUT + '/textures')
shutil.copytree(MAIN + '/textures', OUT + '/textures')
for f in glob.glob(UP + '/main/resources/assets/minecraft/textures/models/armor/*.png'):
    os.makedirs(OUT + '/textures/models/armor', exist_ok=True)
    shutil.copy(f, OUT + '/textures/models/armor/')

# ---- models ----
if os.path.isdir(OUT + '/models'):
    shutil.rmtree(OUT + '/models')
for base in (GEN + '/models', MAIN + '/models'):
    for f in glob.glob(base + '/**/*.json', recursive=True):
        rel = os.path.relpath(f, base)
        m = json.load(open(f))
        if m.get('parent') in ('neoforge:item/bucket', 'minecraft:builtin/entity'):
            continue
        write(OUT + '/models/' + rel, fix_model(m))
# blocks whose models upstream never shipped (drawn by renderers upstream / datagen gaps)
for name, tex in (('creative_energy_source', 'nautec:block/creative_power_source'),
                  ('energy_converter', 'nautec:block/laser_junction_core')):
    write(OUT + '/models/block/%s.json' % name, {'parent': 'block/cube_all', 'textures': {'all': tex}})
# anchor: TESR draws it; block model = particle only
write(OUT + '/models/block/anchor_particle.json', {'textures': {'particle': 'nautec:entity/anchor'}})
write(OUT + '/models/block/crystal_particle.json', {'textures': {'particle': 'nautec:block/prism_glass'}})
write(OUT + '/models/item/anchor.json', {'parent': 'item/generated', 'textures': {'layer0': 'nautec:item/fishing_net'}})
for it in ('prismarine_crystal', 'decorative_prismarine_crystal'):
    write(OUT + '/models/item/%s.json' % it, {'parent': 'item/generated', 'textures': {'layer0': 'nautec:item/prismarine_crystal_shard'}})
write(OUT + '/models/item/neptunes_trident.json', {'parent': 'item/handheld', 'textures': {'layer0': 'nautec:item/neptunes_trident_gui'}})
write(OUT + '/models/item/nautec_guide.json', {'parent': 'item/generated', 'textures': {'layer0': 'nautec:item/nautec_guide'}})
write(OUT + '/models/item/petri_dish_bacteria.json', {'parent': 'item/generated', 'textures': {'layer0': 'nautec:item/petri_dish', 'layer1': 'nautec:item/petri_dish_overlay'}})
for v in ('valve', 'ancient_valve'):
    pass  # upstream item json (3D) kept

# ---- blockstates: (kept props {name: values}, fixed props for picking upstream variant) ----
F6 = ['down', 'up', 'north', 'south', 'west', 'east']
F4 = ['north', 'south', 'west', 'east']
B = ['false', 'true']
SPEC = {
    'aquatic_catalyst': ({'facing': F6, 'stage': [str(i) for i in range(9)]}, {}),
    'augmentation_station': ({'formed': B}, {}),
    'augmentation_station_extension': ({'facing': F4, 'formed': B}, {}),
    'augmentation_station_part': ({'as_part': [str(i) for i in range(9)]}, {'formed': 'true'}),
    'bacterial_analyzer': ({'facing': F4}, {'waterlogged': 'false'}),
    'bacterial_analyzer_top': ({'facing': F4}, {}),
    'bio_reactor': ({'formed': B}, {'bio_reactor_part': '4', 'facing': 'north'}),
    'bio_reactor_part': ({'bio_reactor_part': [str(i) for i in range(9)], 'hatch': B, 'top': B}, {'formed': 'true'}),
    'crate': ({'open': B}, {}), 'rusty_crate': ({'open': B}, {}),
    'dark_prismarine_pillar': ({'axis': ['x', 'y', 'z']}, {}),
    'deep_sea_drain': ({'formed': B}, {}),
    'deep_sea_drain_part': ({'drain_part': [str(i) for i in range(9)], 'laser_port': B}, {'formed': 'true'}),
    'long_distance_laser': ({'facing': F6}, {}),
    'prismarine_laser_relay': ({'facing': F6}, {}),
    'oil_barrel': ({'facing': F6, 'open': B}, {}),
    'decorative_prismarine_crystal_part': ({'index': [str(i) for i in range(6)]}, {'waterlogged': 'false'}),
}


def parse_key(k):
    return dict(kv.split('=') for kv in k.split(',') if kv)


def convert_bs(name, d):
    if 'multipart' in d:
        for part in d['multipart']:
            a = part['apply']
            for x in (a if isinstance(a, list) else [a]):
                x['model'] = x['model'].replace('nautec:block/', 'nautec:')
        return d
    keep, fixed = SPEC.get(name, ({}, {}))
    ups = [(parse_key(k), v) for k, v in d['variants'].items()]
    out = {}
    names = sorted(keep)
    for combo in itertools.product(*[keep[n] for n in names]):
        want = dict(zip(names, combo))
        best = None
        for props, v in ups:
            if all(props.get(n) == want[n] for n in names if n in props):
                score = sum(1 for n, val in fixed.items() if props.get(n) == val)
                if best is None or score > best[0]:
                    best = (score, v)
        v = dict(best[1] if not isinstance(best[1], list) else best[1][0])
        v['model'] = v['model'].replace('nautec:block/', 'nautec:')
        out[','.join('%s=%s' % (n, want[n]) for n in names) or 'normal'] = v
    return {'variants': out}


if os.path.isdir(OUT + '/blockstates'):
    shutil.rmtree(OUT + '/blockstates')
for base in (GEN + '/blockstates', MAIN + '/blockstates'):
    for f in glob.glob(base + '/*.json'):
        n = os.path.basename(f)[:-5]
        write(OUT + '/blockstates/' + n + '.json', convert_bs(n, json.load(open(f))))
# our extra/simple blockstates
SIMPLE = {'creative_energy_source': 'nautec:creative_energy_source', 'energy_converter': 'nautec:energy_converter',
          'prismarine_crystal': 'nautec:crystal_particle', 'decorative_prismarine_crystal': 'nautec:crystal_particle',
          'bacterial_containment_shield': 'nautec:bacterial_containment_shield'}
for n, m in SIMPLE.items():
    write(OUT + '/blockstates/%s.json' % n, {'variants': {'normal': {'model': m}}})
write(OUT + '/blockstates/prismarine_crystal_part.json', {'variants': {'index=%d' % i: {'model': 'nautec:crystal_particle'} for i in range(6)}})
write(OUT + '/blockstates/decorative_prismarine_crystal_part.json', {'variants': {'index=%d' % i: {'model': 'nautec:crystal_particle'} for i in range(6)}})
write(OUT + '/blockstates/anchor.json', {'variants': {'facing=%s' % f: {'model': 'nautec:anchor_particle'} for f in F4}})
for fl in ('saltwater', 'eas', 'etching_acid', 'oil'):
    write(OUT + '/blockstates/%s.json' % fl, {'forge_marker': 1, 'variants': {'fluid': [{'model': 'forge:fluid', 'custom': {'fluid': fl}}], 'normal': [{'model': 'forge:fluid', 'custom': {'fluid': fl}}]}})

# ---- lang ----
lang = json.load(open(GEN + '/lang/en_us.json'))
lines = []
for k, v in sorted(lang.items()):
    v = v.replace('\n', '\\n')
    if k.startswith('block.nautec.'):
        lines.append('tile.nautec.%s.name=%s' % (k[13:], v))
    elif k.startswith('item.nautec.'):
        lines.append('item.nautec.%s.name=%s' % (k[12:], v))
    elif k.startswith('fluid_type.nautec.'):
        lines.append('fluid.nautec.%s=%s' % (k[18:].replace('_fluid_type', '').replace('salt_water', 'saltwater'), v))
    else:
        lines.append('%s=%s' % (k, v))
extra = open(os.path.dirname(os.path.abspath(__file__)) + '/lang_extra.lang').read()
os.makedirs(OUT + '/lang', exist_ok=True)
open(OUT + '/lang/en_us.lang', 'w').write('# NauTec Legacy - converted from NauTec (Porting Dead Mods, MIT)\n' + '\n'.join(lines) + '\n' + extra)
print('assets ->', OUT)

# ---------------- recipes ----------------
DATA = UP + '/generated/resources/data/nautec'


def alt(any_, fb):
    return {'type': 'nautec:alt', 'any': any_, 'fallback': fb}


IDS = {
    'minecraft:raw_iron': {'type': 'forge:ore_dict', 'ore': 'oreIron'},
    'minecraft:dried_kelp': alt(['updateaquaticbackport:dried_kelp', 'oe:dried_kelp', 'subaquatic:dried_kelp'], ['minecraft:reeds']),
    'minecraft:kelp': alt(['updateaquaticbackport:kelp', 'oe:kelp', 'subaquatic:kelp'], ['minecraft:reeds']),
    'minecraft:seagrass': alt(['updateaquaticbackport:seagrass', 'oe:seagrass', 'subaquatic:seagrass'], ['minecraft:tallgrass:1']),
    'minecraft:heart_of_the_sea': alt(['oe:heart_of_the_sea', 'updateaquaticbackport:heart_of_the_sea', 'futuremc:heart_of_the_sea'], ['nautec:prismarine_crystal_shard']),
    'minecraft:copper_ingot': alt(['ore:ingotCopper'], ['nautec:cast_iron_ingot']),
    '#c:ingots/copper': alt(['ore:ingotCopper'], ['nautec:cast_iron_ingot']),
    'minecraft:blue_ice': alt(['futuremc:blue_ice', 'updateaquaticbackport:blue_ice', 'oe:blue_ice'], ['minecraft:packed_ice']),
    'minecraft:bamboo': alt(['futuremc:bamboo'], ['minecraft:reeds']),
    'minecraft:crimson_stem': alt(['futuremc:crimson_stem'], ['minecraft:nether_wart_block']),
    'minecraft:warped_stem': alt(['futuremc:warped_stem'], ['minecraft:nether_wart_block']),
    'minecraft:crimson_fungus': alt(['futuremc:crimson_fungus'], ['minecraft:red_mushroom']),
    'minecraft:warped_fungus': alt(['futuremc:warped_fungus'], ['minecraft:brown_mushroom']),
    'minecraft:crimson_nylium': alt(['futuremc:crimson_nylium'], ['minecraft:netherrack']),
    'minecraft:warped_nylium': alt(['futuremc:warped_nylium'], ['minecraft:netherrack']),
    'minecraft:moss_block': alt(['futuremc:moss_block'], ['minecraft:mossy_cobblestone']),
    'minecraft:cherry_log': alt(['futuremc:cherry_log'], ['minecraft:log:0']),
    'minecraft:mangrove_log': alt(['futuremc:mangrove_log'], ['minecraft:log:3']),
    '#minecraft:coals': {'item': 'minecraft:coal', 'data': 32767},
    '#minecraft:planks': {'type': 'forge:ore_dict', 'ore': 'plankWood'},
    '#c:dyes/blue': {'type': 'forge:ore_dict', 'ore': 'dyeBlue'},
    '#c:glass_blocks': {'type': 'forge:ore_dict', 'ore': 'blockGlass'},
    '#c:glass_panes/colorless': {'type': 'forge:ore_dict', 'ore': 'paneGlassColorless'},
    '#c:ingots/iron': {'type': 'forge:ore_dict', 'ore': 'ingotIron'},
    '#c:rods/wooden': {'type': 'forge:ore_dict', 'ore': 'stickWood'},
}
META = {'pufferfish': ('fish', 3), 'bone_meal': ('dye', 15), 'brown_dye': ('dye', 3), 'cocoa_beans': ('dye', 3),
        'lapis_lazuli': ('dye', 4), 'dark_prismarine': ('prismarine', 2), 'prismarine': ('prismarine', 0),
        'snow_block': ('snow', 0), 'melon_slice': ('melon', 0), 'sugar_cane': ('reeds', 0),
        'oak_log': ('log', 0), 'spruce_log': ('log', 1), 'birch_log': ('log', 2), 'jungle_log': ('log', 3),
        'acacia_log': ('log2', 0), 'dark_oak_log': ('log2', 1), 'brown_banner': ('banner', 3), 'brown_bed': ('bed', 12),
        'poisonous_potato': ('poisonous_potato', 0)}


def ing(x):
    if isinstance(x, list):
        return [ing(i) for i in x]
    key = x.get('item') or ('#' + x['tag'])
    if key in IDS:
        return dict(IDS[key])
    if key.startswith('#c:ores/'):
        o = key[8:]
        return {'type': 'forge:ore_dict', 'ore': 'ore' + o[0].upper() + o[1:]}
    if key.startswith('#'):
        raise SystemExit('unmapped tag ' + key)
    ns, p = key.split(':')
    if ns == 'minecraft' and p in META:
        return {'item': 'minecraft:' + META[p][0], 'data': META[p][1]}
    return {'item': key}


def res_stack(r):
    rid = r['id']
    ns, p = rid.split(':')
    out = {'item': rid}
    if ns == 'minecraft' and p in META:
        out = {'item': 'minecraft:' + META[p][0], 'data': META[p][1]}
    if r.get('count', 1) != 1:
        out['count'] = r['count']
    comps = r.get('components', {})
    if 'nautec:oxygen' in comps:
        out['nbt'] = {'oxygen': comps['nautec:oxygen']}
    return out


FLUID_BUCKETS = {'nautec:etching_acid_bucket': 'etching_acid', 'nautec:eas_bucket': 'eas', 'nautec:saltwater_bucket': 'saltwater', 'nautec:oil_bucket': 'oil'}
RDIR = OUT + '/recipes'
if os.path.isdir(RDIR):
    shutil.rmtree(RDIR)
os.makedirs(RDIR)
CUSTOM = OUT + '/nautec_recipes'
if os.path.isdir(CUSTOM):
    shutil.rmtree(CUSTOM)
os.makedirs(CUSTOM)
smelting = []
for f in sorted(glob.glob(DATA + '/recipe/*.json')):
    n = os.path.basename(f)[:-5]
    d = json.load(open(f))
    t = d['type']
    if t == 'minecraft:crafting_shaped':
        o = {'type': 'minecraft:crafting_shaped', 'pattern': d['pattern'], 'key': {k: ing(v) for k, v in d['key'].items()}, 'result': res_stack(d['result'])}
    elif t == 'minecraft:crafting_shapeless':
        o = {'type': 'minecraft:crafting_shapeless', 'ingredients': [ing(i) for i in d['ingredients']], 'result': res_stack(d['result'])}
    elif t in ('minecraft:smelting', 'minecraft:blasting'):
        smelting.append({'input': ing(d['ingredient']), 'result': res_stack(d['result']), 'xp': d.get('experience', 0)})
        continue
    else:
        d['type'] = t
        for k in ('ingredient', 'nutrient', 'catalyst'):
            if k in d:
                d[k] = ing(d[k])
        if 'ingredients' in d:
            d['ingredients'] = [dict(ing(i), count=i.get('count', 1)) for i in d['ingredients']]
        if 'result' in d and d['result']:
            d['result'] = res_stack(d['result'])
        write(CUSTOM + '/%s.json' % n, d)
        continue
    rid = o['result']['item']
    if rid in FLUID_BUCKETS:
        o['result'] = {'item': 'forge:bucketfilled', 'nbt': {'FluidName': FLUID_BUCKETS[rid], 'Amount': 1000}}
    write(RDIR + '/%s.json' % n, o)
for sub in ('bacteria_incubation', 'bacteria_mutation'):
    for f in glob.glob(DATA + '/recipe/%s/*.json' % sub):
        d = json.load(open(f))
        for k in ('nutrient', 'catalyst'):
            if k in d:
                d[k] = ing(d[k])
        write(CUSTOM + '/%s/%s' % (sub, os.path.basename(f)), d)
write(CUSTOM + '/smelting.json', smelting)
# bacteria definitions (resource item -> 1.12 item/alt)
for f in glob.glob(DATA + '/nautec/bacteria/*.json'):
    d = json.load(open(f))
    r = d.get('bacteria')
    if r and r != 'minecraft:air':
        d['bacteria'] = ing({'item': r})
    else:
        d.pop('bacteria', None)
    write(CUSTOM + '/bacteria/' + os.path.basename(f), d)
write(CUSTOM + '/bacteria_obtaining.json', json.load(open(DATA + '/data_maps/block/bacteria_obtaining.json'))['values'])
print('recipes ->', RDIR)
# index of custom data files (the jar can't be listed at runtime)
idx = sorted(os.path.relpath(p, CUSTOM) for p in glob.glob(CUSTOM + '/**/*.json', recursive=True) if not p.endswith('_index.json'))
write(CUSTOM + '/_index.json', idx)
