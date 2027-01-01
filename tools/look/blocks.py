"""What blocks look like to the ray tracer: their shape, their textures and the light they give, read from the mods' own models.

    blocks.py LIST OUT [grass r,g,b] [leaf r,g,b]

LIST is a JSON list of blocks as the game writes them (create:cut_limestone_brick_slab[type=top]); a world's voxels are numbers in it. Writes OUT.tex and
OUT.txt for render.c. The game's and the mods' textures are not kept here: LOOK_ASSETS names the folders their jars' assets are unpacked in, with
colons between them."""
import json, os, sys
import numpy as np
from PIL import Image

PACKS = [os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'assets')] + [d for d in os.environ.get('LOOK_ASSETS', '').split(':') if d]
GRASS, LEAF = (.49, .74, .35), (.42, .65, .28)
OCT, POST, CROSS, FACES, LAYER, WATER, PANE, BOX = range(8)

def find(kind, ident, ext):
    ns, path = ident.split(':') if ':' in ident else ('minecraft', ident)
    for r in PACKS:
        f = f'{r}/{ns}/{kind}/{path}{ext}'
        if os.path.exists(f): return f

def model(ident, seen=0):
    f = find('models', ident, '.json')
    if not f or seen > 9: return {}, [ident]
    d = json.load(open(f)); t, up = model(d['parent'], seen + 1) if 'parent' in d else ({}, [])
    t = dict(t); t.update({k: v if isinstance(v, str) else v.get('sprite', '') for k, v in d.get('textures', {}).items()})
    return t, [ident] + up

def first(name, p):
    """The textures of a block's model in one of its states."""
    f = find('blockstates', name, '.json')
    if not f: return {}, []
    d = json.load(open(f))
    def fits(k): return all(p.get(q.split('=')[0]) in (None, q.split('=')[1]) for q in k.split(',') if q)
    v = next((v for k, v in d['variants'].items() if fits(k)), None) if 'variants' in d else next((q['apply'] for q in d['multipart']), None)
    v = v[0] if isinstance(v, list) else v
    if not v: return {}, []
    t, up = model(v['model'])
    for _ in range(4): t = {k: t.get(x[1:], x) if x.startswith('#') else x for k, x in t.items()}
    return t, up

SIDE = {'east': 0b1010, 'south': 0b1100, 'west': 0b0101, 'north': 0b0011}
RIGHT = {'east': 'south', 'south': 'west', 'west': 'north', 'north': 'east'}
LEFT = {v: k for k, v in RIGHT.items()}

def stair(p):
    f, top, sh = p.get('facing', 'north'), p.get('half') == 'top', p.get('shape', 'straight')
    hi = SIDE[f]
    if sh != 'straight':
        o = SIDE[(LEFT if sh.endswith('left') else RIGHT)[f]]
        hi = hi & o if sh.startswith('outer') else hi | o
    return 0b11110000 | hi if top else 15 | hi << 4

TINT_GRASS = {'grass_block', 'grass', 'tall_grass', 'fern', 'large_fern', 'sugar_cane', 'clover', 'duckweed', 'sedge', 'grass_slab', 'short_grass_on_top', 'fern_on_top', 'rooted_grass_block', 'fan_palm'}
TINT_LEAF = {'vine', 'oak_leaves', 'jungle_leaves', 'acacia_leaves', 'dark_oak_leaves', 'mangrove_leaves', 'fir_leaves', 'willow_leaves', 'cypress_leaves', 'poplar_leaves', 'palm_leaves',
             'oak_leaf_pile', 'jungle_leaf_pile', 'acacia_leaf_pile', 'dark_oak_leaf_pile', 'mangrove_leaf_pile'}
CROSSED = {'dune_grass', 'weeds', 'frosty_grass', 'frosty_fern'}
FLAT = {'lily_pad', 'pink_petals', 'duckweed', 'clover', 'leaf_litter'}
# pictures that hold several: the piece that covers the block's face
PART = {'immersive_weathering:block/ivy': (16, 16, 32, 32), 'minecraft:block/soul_lantern': (0, 3, 6, 9), 'minecraft:block/lantern': (0, 3, 6, 9)}
CREEPS = {'vine', 'ivy', 'glow_lichen', 'moss', 'frost', 'blue_lichen'}

# the light blocks give (0-15): the game's and, in Depths' caves, that mod's
LIGHT = {'soul_lantern': 10, 'lantern': 15, 'soul_fire': 10, 'fire': 15, 'soul_torch': 10, 'soul_wall_torch': 10, 'torch': 14, 'sea_lantern': 15, 'glowstone': 15, 'shroomlight': 15, 'ochre_froglight': 15, 'verdant_froglight': 15, 'pearlescent_froglight': 15,
         'crying_obsidian': 10, 'magma_block': 3, 'end_rod': 14, 'sculk_sensor': 1, 'calibrated_sculk_sensor': 1, 'sculk_catalyst': 6, 'glow_lichen': 7, 'amethyst_cluster': 5, 'large_amethyst_bud': 4, 'medium_amethyst_bud': 2, 'small_amethyst_bud': 1, 'lava': 15,
         'soul_campfire': 10, 'conduit': 15, 'beacon': 15, 'sapphire_cluster': 10, 'large_sapphire_bud': 8, 'medium_sapphire_bud': 6, 'small_sapphire_bud': 4, 'blue_glow_mushroom': 10, 'blue_glow_vines': 10, 'blue_glow_vines_plant': 6, 'glowbell': 9, 'pagoda_fungus': 7,
         'blue_lichen': 4, 'thick_blue_lichen': 5, 'glow_mat': 9, 'thin_glow_mat': 6, 'glow_cap': 12, 'vent_crown': 15, 'vent_beads': 11, 'seep_crust': 5, 'glowworms': 6, 'pool_pearls': 15, 'selenite_cluster': 12, 'large_selenite_bud': 10, 'giant_glowcap': 12}
# those that shine by themselves, whatever light falls on them, and how much of them does
SHINE = {'soul_lantern': .9, 'lantern': .9, 'candle': .5, 'soul_fire': 1, 'fire': 1, 'sea_lantern': .8, 'glowstone': .8, 'vent_crown': .75, 'vent_beads': .6, 'glow_cap': .75, 'glow_mat': .6, 'thin_glow_mat': .4, 'tall_filament_grass': .5, 'filament_grass': .5, 'filament_tuft': .4, 'glowworm_threads': .6,
         'glowworm_threads_plant': .6, 'glowworms': .9, 'neon_mushrooms': .7, 'tube_worms': .5, 'sculk_catalyst': .15, 'pearlescent_froglight': .8, 'sapphire_cluster': .4, 'blue_glow_vines': .5, 'blue_glow_mushroom': .4, 'lava': 1}

def light(state):
    """What a block gives, and whether it lets light through: in one byte."""
    name, _, props = state.partition('['); n = name.split(':')[-1]; p = dict(q.split('=') for q in props.rstrip(']').split(',') if q)
    g = 0 if n in ('soul_lantern', 'lantern') and os.environ.get('LOOK_UNLIT') else LIGHT.get(n, 0)
    if n == 'candle' or n.endswith('_candle'): g = 3 * int(p.get('candles', 1)) if p.get('lit') == 'true' else 0
    if n in ('redstone_lamp',) and p.get('lit') == 'true': g = 15
    if n in ('campfire', 'soul_campfire') and p.get('lit') == 'false': g = 0
    return g

class Mats:
    def __init__(s, grass=GRASS, leaf=LEAF): s.tex, s.tid, s.rows, s.ids, s.grass, s.leaf, s.missing = [], {}, [], {}, grass, leaf, set()

    def texture(s, ident):
        if ident not in s.tid:
            f = ident and find('textures', ident, '.png')
            # crystals that Depths draws from the game's amethyst when it starts
            blue = ident and not f and '_esoterra_depths_sapphire' in ident
            if blue: f = find('textures', ident.split('_esoterra_depths_sapphire')[0], '.png')
            if not f: s.tid[ident] = -1; return -1
            im = Image.open(f).convert('RGBA'); w = im.size[0]; im = im.crop(PART.get(ident, (0, 0, w, w))); w = im.size[0]
            if w != 16: im = im.resize((16, 16), Image.BOX)
            a = np.asarray(im).astype(np.float32) / 255; a = a.copy(); a[..., :3] = np.where(a[..., :3] <= .04045, a[..., :3] / 12.92, ((a[..., :3] + .055) / 1.055) ** 2.4)
            if blue: a[..., 0] *= .3; a[..., 1] = a[..., 1] * 1.1 + a[..., 0] * .3; a[..., 2] *= 1.1
            s.tid[ident] = len(s.tex); s.tex.append(np.clip(a, 0, 1))
        return s.tid[ident]

    def of(s, state):
        """A block's material, and the eighths, faces or height of it."""
        name, _, props = state.partition('['); p = dict(q.split('=') for q in props.rstrip(']').split(',') if q)
        if ':' not in name: name = 'minecraft:' + name
        n = name.split(':')[1]
        if n in ('air', 'cave_air', 'void_air', 'light', 'barrier', 'structure_void'): return 0, 0
        arg, shape, cut, tint, emit = 255, OCT, 0, (1, 1, 1), 0
        if n.endswith('_stairs'): arg = stair(p)
        elif n.endswith('_slab') or n.endswith('_on_top') and False: arg = {'top': 240, 'bottom': 15}.get(p.get('type'), 255)
        elif n.endswith('_wall') and 'fern' not in n and 'roots' not in n or n.endswith('_post') or n.endswith('_fence') or n == 'lightning_rod' or n == 'end_rod': shape = POST
        elif n in ('water', 'bubble_column'): shape, tint = WATER, (.25, .45, .85)
        elif n in CREEPS: shape, cut, arg = FACES, 1, sum(1 << i for i, d in enumerate(('east', 'south', 'west', 'north', 'up', 'down')) if p.get(d) == 'true')
        elif 'layers' in p:
            k = int(p['layers']); full = 2 * k if 'pile' not in n else (1, 2, 4, 6, 8, 10, 12, 14, 16)[min(k, 8)]
            shape, arg, cut = (OCT, 255, 0) if full >= 16 else (LAYER, full, 0); cut = int('pile' in n)
        elif n.endswith('_carpet') or n.endswith('_litter') or n in FLAT: shape, arg, cut = LAYER, 1, 1
        elif n.endswith('_pane') or n.endswith('_bars'): shape, cut = PANE, 1
        elif 'leaves' in n or n in ('mangrove_roots',): cut = 1
        # small things that stand in the middle of their block: half their width, their height, in sixteenths
        small = {'soul_lantern': (3, 9), 'lantern': (3, 9), 'chain': (1, 0), 'flower_pot': (3, 6), 'decorated_pot': (7, 0), 'soul_campfire': (7, 6), 'campfire': (7, 6), 'pointed_dripstone': (3, 0), 'pointed_black_dripstone': (3, 0), 'end_rod': (1, 0),
                 'skeleton_skull': (4, 8)}.get(n)
        if n == 'candle' or n.endswith('_candle'): small = (min(4, 1 + int(p.get('candles', 1))), 5)
        if small: shape, arg, cut = BOX, small[0] | small[1] << 4, 0
        elif n in ('sculk_sensor', 'sculk_shrieker', 'calibrated_sculk_sensor', 'stonecutter'): shape, arg = LAYER, 8
        elif n in ('soul_fire', 'fire', 'cobweb', 'soul_torch', 'torch', 'neon_mushrooms', 'tube_worms', 'glowworms'): shape, cut = CROSS, 1
        if n in TINT_GRASS or 'tufts' in n: tint = s.grass
        if n in TINT_LEAF: tint = s.leaf
        if n in ('birch_leaves', 'birch_leaf_pile'): tint = (.5, .65, .33)
        if n in ('spruce_leaves', 'spruce_leaf_pile'): tint = (.38, .6, .38)
        if n == 'lily_pad': tint = (.13, .5, .19)
        if n.endswith('froglight') or n in ('sea_lantern', 'glowstone', 'lantern', 'shroomlight', 'lava', 'rune_light'): emit = 2.5
        if n in ('soul_lantern', 'lantern') and os.environ.get('LOOK_UNLIT'): emit = 0
        elif n in SHINE and os.environ.get('LOOK_CAVE'): emit = SHINE[n]
        elif os.environ.get('LOOK_CAVE'): emit = 0
        elif n in SHINE: emit = 1.5
        k = (name, p.get('color'), p.get('neon'), p.get('axis'), p.get('half') if shape == OCT and not n.endswith('_stairs') else None, p.get('snowy'), p.get('sandiness'), p.get('age'), shape == OCT and 'layers' in p)
        if k not in s.ids:
            t, up = first(name, p)
            pick = lambda *q: next((t[x] for x in q if x in t and not t[x].startswith('#')), None)
            if shape == OCT and (n in CROSSED or any(w in u for u in up for w in ('cross', 'flower', 'crop', 'hanging_fern', 'hanging_moss', 'tree_fern', 'ontop'))): shape, cut = CROSS, 1
            top, side, bottom = pick('top', 'end', 'up', 'all', 'texture', 'particle', 'cross'), pick('side', 'north', 'wall', 'all', 'pane', 'vine', 'cross', 'plant', 'texture', 'moss', 'flowers', 'frond0', 'hang', 'front', 'particle'), pick('bottom', 'down', 'end', 'all', 'particle', 'cross')
            if n == 'water': top = side = bottom = 'block/water_still'
            if n == 'grass_slab': top, side, bottom = 'block/grass_block_top', 'block/grass_block_side', 'block/dirt'
            if p.get('axis') in ('x', 'z'): top = side if side else top
            lin = lambda c: tuple(((x + .055) / 1.055) ** 2.4 if x > .04045 else x / 12.92 for x in c)
            ids = [s.texture(x) if x else -1 for x in (top, side, bottom)]
            if ids[1] < 0: s.missing.add(name)
            s.rows.append([len(s.rows) + 1, shape, *ids, *lin(tint), emit, cut])
            s.ids[k] = (len(s.rows), shape)
        m, sh = s.ids[k]
        return m, 255 if sh in (CROSS, PANE, POST, WATER) else arg

    def write(s, out, forms, names=None):
        """forms: the material and argument of every block of the list."""
        np.concatenate([x.reshape(-1) for x in s.tex]).tofile(out + '.tex')
        with open(out + '.txt', 'w') as f:
            f.write(f'{out}.tex {len(s.tex)}\n')
            for r in s.rows: f.write(' '.join(str(x) for x in r) + '\n')
            f.write(f'forms {len(forms)}\n')
            for m, a in forms: f.write(f'{m} {a}\n')
        if names:
            # stops light: a whole block that is not cut out
            row = {r[0]: r for r in s.rows}
            open(out + '.light', 'wb').write(bytes(light(q) | (128 if m and row[m][1] == OCT and a == 255 and not row[m][9] and 'glass' not in q and 'leaves' not in q else 0) for q, (m, a) in zip(names, forms)))

def colour(a, i, d): return tuple(map(float, a[i].split(','))) if len(a) > i else d

if __name__ == '__main__':
    a = sys.argv[1:]
    M = Mats(colour(a, 2, GRASS), colour(a, 3, LEAF))
    L = json.load(open(a[0]))
    M.write(a[1], [M.of(q) for q in L], L)
    if M.missing: print('no texture:', *sorted(M.missing)[:20])
