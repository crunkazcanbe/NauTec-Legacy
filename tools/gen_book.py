#!/usr/bin/env python3
"""Upstream Modonomicon guide (datagen JSON + en_us lang) -> Patchouli 1.0 (1.12) book in assets/nautec/patchouli_books/nautec_guide."""
import json, os, re, shutil
UP = os.path.expanduser('~/mc-mods/_ocean-winter-ref/nautec/src')
SRC = UP + '/generated/resources/data/nautec/modonomicon/books/nautec_guide'
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../src/main/resources/assets/nautec')
OUT = ROOT + '/patchouli_books/nautec_guide'
LANG = json.load(open(UP + '/generated/resources/assets/nautec/lang/en_us.json'))
RECIPES = {f[:-5] for f in os.listdir(ROOT + '/recipes')}
shutil.rmtree(OUT, ignore_errors=True)

def tr(k):
    return LANG.get(k, k) if k else ''

def md(s):
    s = tr(s)
    s = s.replace('\\n', '\n')
    s = re.sub(r'\[([^\]]+)\]\(entry://([a-z_/]+)\)', r'$(l:\2)\1$(/l)', s)
    s = re.sub(r'\[([^\]]+)\]\([^)]*\)', r'\1', s)
    s = re.sub(r'\*\*([^*]+)\*\*', r'$(l)\1$()', s)
    s = re.sub(r'\*([^*\n]+)\*', r'$(o)\1$()', s)
    s = re.sub(r'\n?\\\n', '\n\n', s).replace('\\', '')
    s = re.sub(r'\n{2,}', '$(br2)', s).replace('\n', '$(br)')
    s = re.sub(r'(\$\(br2?\))+$', '', s.strip())
    return s.strip()

def item(o):
    if isinstance(o, dict): o = o.get('item') or o.get('id') or ''
    return o

def recipe(rid):
    path = rid.split(':', 1)[-1]
    return 'nautec:' + path if path in RECIPES else None

def fit(src, dst):
    from PIL import Image
    im = Image.open(src).convert('RGBA'); im.thumbnail((200, 200), Image.LANCZOS)
    c = Image.new('RGBA', (256, 256), (0, 0, 0, 0)); c.paste(im, ((200 - im.width) // 2, (200 - im.height) // 2)); c.save(dst)

def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(obj, open(path, 'w'), indent=1, ensure_ascii=False)

write(OUT + '/book.json', {
    'name': "Nautec's Guide", 'landing_text': 'Welcome to $(l)NauTec Legacy$(), a 1.12.2 port of NauTec by Porting Dead Mods.$(br2)'
    'Dive into the oceans, harvest prismarine, power machines with lasers and augment your body.',
    'version': 1, 'dont_generate_book': True, 'custom_book_item': 'nautec:nautec_guide', 'show_progress': False,
    'creative_tab': 'nautec', 'book_texture': 'patchouli:textures/gui/book_cyan.png', 'model': 'patchouli:book_cyan'})
IMG = ROOT + '/textures/gui/book'
for cf in sorted(os.listdir(SRC + '/categories')):
    c = json.load(open(SRC + '/categories/' + cf)); cid = cf[:-5]
    write(OUT + '/en_us/categories/%s.json' % cid, {'name': tr(c['name']), 'description': md(c.get('description')) or tr(c['name']),
                                                     'icon': item(c['icon']), 'sortnum': c.get('sort_number', 0)})
n_pages = 0
for cid in sorted(os.listdir(SRC + '/entries')):
    for ef in sorted(os.listdir(SRC + '/entries/' + cid)):
        e = json.load(open(SRC + '/entries/%s/%s' % (cid, ef)))
        pages = []
        for p in e['pages']:
            t = p['type'].split(':')[1]
            if t in ('text', 'dense'):
                pg = {'type': 'text', 'text': md(p.get('text'))}
                if pages and p.get('title'): pg['title'] = tr(p['title'])
            elif t == 'spotlight':
                pg = {'type': 'spotlight', 'item': item(p['item']), 'text': md(p.get('text'))}
                if p.get('title'): pg['title'] = tr(p['title'])
            elif t == 'crafting_recipe':
                rs = [r for r in (recipe(p.get('recipe_id_1', '')), recipe(p.get('recipe_id_2', ''))) if r]
                if not rs: continue
                pg = {'type': 'crafting', 'recipe': rs[0]}
                if len(rs) > 1: pg['recipe2'] = rs[1]
                if p.get('text'): pg['text'] = md(p['text'])
            elif t == 'multiblock':
                pg = {'type': 'text', 'title': 'Multiblock', 'text': md(p.get('text')) + '$(br2)Build it as shown in the overview, then right click the controller with an $(l)Aquarine Steel Wrench$() to form it.'}
            elif t == 'image':
                os.makedirs(IMG, exist_ok=True)
                imgs = []
                for im in p['images']:
                    src = UP + '/main/resources/assets/' + im.replace(':', '/', 1)
                    if os.path.exists(src):
                        fit(src, IMG + '/' + os.path.basename(src)); imgs.append('nautec:textures/gui/book/' + os.path.basename(src))
                if not imgs: continue
                pg = {'type': 'image', 'images': imgs, 'border': True}
                if p.get('title'): pg['title'] = tr(p['title'])
            else:
                continue
            if not pg.get('text') and pg['type'] == 'text': continue
            if 'text' in pg and not pg['text']: del pg['text']
            pages.append(pg)
        n_pages += len(pages)
        write(OUT + '/en_us/entries/%s/%s' % (cid, ef), {'name': tr(e['name']), 'icon': item(e['icon']), 'category': 'nautec:' + cid,
                                                          'sortnum': e.get('sort_number', 0), 'pages': pages})
print('entries written, pages', n_pages)
