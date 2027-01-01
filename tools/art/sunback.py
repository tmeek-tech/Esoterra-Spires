"""The Sunback, the six-legged lizard that basks on the ruined cities: its shape and its skins.

    python3 tools/art/sunback.py

Writes assets/esoterra_spires/geometry/sunback.json, a tree of parts as the game's own models have them (a pivot, a turn at rest and boxes, in sixteenths
of a block, y down, the ground at 24, the head toward -z), and a texture for each kind of land it lives in, awake and asleep. It is a bigger cousin of
Esoterra: Depths' Mossback, whose shape (that mod's tools/creatures.py) this one grew from: a third pair of legs, a longer back with a crest along it, small
horns, and a skin bleached by the sun. The game draws it larger than this by lizard.body.LizardSpec.SIZE.
"""
import json, math, os, random
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'esoterra_spires')
W, H = 256, 64


# ------------------------------------------------------------------------------------------------ its shape
def P(name, parent, pivot, rot, boxes): return dict(name=name, parent=parent, pivot=list(pivot), rot=list(rot), boxes=boxes)

def B(mat, origin, size, inflate=0.0): return dict(mat=mat, origin=list(origin), size=[int(s) for s in size], inflate=inflate)

def leg(side, name, parent, pivot, upper, lower, splay):
    """A sprawling leg: the upper part out of the body, the lower one down to a broad foot."""
    s = 1 if side > 0 else -1
    return [P(f'{name}_upper', parent, pivot, (0, 0, s * splay), [B('leg', (0 if s > 0 else -upper[0], -upper[1] / 2, -upper[2] / 2), upper)]),
            P(f'{name}_lower', f'{name}_upper', (s * (upper[0] - .5), 0, 0), (0, 0, -s * splay), [B('leg', (-1.5, -1, -1.5), (3, lower, 3))]),
            P(f'{name}_foot', f'{name}_lower', (0, lower - 1, 0), (0, 0, 0), [B('foot', (-2, 0, -4), (4, 1, 5))])]

def tuft(name, parent, pivot, yaw, height, length, lean=12):
    return [P(f'{name}_{k}', parent, pivot, (-lean, yaw + a, 0), [B('fern', (0, -height, -length / 2), (0, height, length))]) for k, a in (('a', 0), ('b', 90))]

PARTS = [
    P('chest', 'root', (0, 16.5, -1), (0, 0, 0), [B('hide', (-7, -4, -15), (14, 8, 15))]),
    P('pad_chest', 'chest', (0, 0, 0), (0, 0, 0), [B('pad', (-6, -6, -13), (12, 2, 12), .25)]),
    P('hips', 'chest', (0, 0, 0), (0, 0, 0), [B('hide', (-6.5, -3.5, 0), (13, 7, 15))]),
    P('pad_hips', 'hips', (0, 0, 0), (0, 0, 0), [B('pad', (-5.5, -5.5, 1), (11, 2, 12), .25)]),
    P('neck', 'chest', (0, -.5, -15), (0, 0, 0), [B('hide', (-4.5, -3.5, -5), (9, 7, 6))]),
    P('head', 'neck', (0, -.5, -5), (0, 0, 0), [B('skull', (-5, -3.5, -6), (10, 5, 6)), B('snout', (-4, -2.5, -11), (8, 4, 5)),
                                                 B('brow', (2, -4.5, -5.5), (3, 1, 4)), B('brow', (-5, -4.5, -5.5), (3, 1, 4))]),
    P('horn_left', 'head', (3.5, -3, -.5), (28, 14, 0), [B('horn', (-1, -1, 0), (2, 2, 4))]),
    P('horn_right', 'head', (-3.5, -3, -.5), (28, -14, 0), [B('horn', (-1, -1, 0), (2, 2, 4))]),
    P('jaw', 'head', (0, 1.5, -1), (0, 0, 0), [B('jaw', (-4.5, 0, -10), (9, 2, 10))]),
    P('throat', 'jaw', (0, 2, -3), (0, 0, 0), [B('sac', (-3.5, 0, -5), (7, 2, 7))]),
    P('frill_left', 'head', (5, -1, -2), (0, 10, 0), [B('frill', (0, -3, 0), (0, 6, 6))]),
    P('frill_right', 'head', (-5, -1, -2), (0, -10, 0), [B('frill', (0, -3, 0), (0, 6, 6))]),
    P('tail1', 'hips', (0, -1, 15), (-6, 0, 0), [B('hide', (-4, -2.5, 0), (8, 6, 8))]),
    P('tail2', 'tail1', (0, .5, 8), (-4, 0, 0), [B('tail', (-3, -2, 0), (6, 5, 7))]),
    P('tail3', 'tail2', (0, .5, 7), (-2, 0, 0), [B('tail', (-2, -1.5, 0), (4, 4, 7))]),
    P('tail4', 'tail3', (0, .5, 7), (0, 0, 0), [B('tail', (-1.5, -1, 0), (3, 3, 7))]),
    P('tail5', 'tail4', (0, .5, 7), (0, 0, 0), [B('tail', (-1, -.5, 0), (2, 2, 6))]),
]
PARTS += leg(1, 'front_left', 'chest', (6.5, 1.5, -11.5), (8, 3, 3), 8, -15.5) + leg(-1, 'front_right', 'chest', (-6.5, 1.5, -11.5), (8, 3, 3), 8, -15.5)
PARTS += leg(1, 'middle_left', 'hips', (6.5, 1.5, 0), (9, 3, 3), 8, -15.5) + leg(-1, 'middle_right', 'hips', (-6.5, 1.5, 0), (9, 3, 3), 8, -15.5)
PARTS += leg(1, 'hind_left', 'hips', (6, 1.5, 11.5), (8, 4, 4), 8, -15.5) + leg(-1, 'hind_right', 'hips', (-6, 1.5, 11.5), (8, 4, 4), 8, -15.5)
# the crest: fins down the middle of its back, highest over the shoulders
for i, (part, y, z, h, l) in enumerate([('neck', -3, -2.5, 3, 4), ('chest', -4, -14, 5, 5), ('chest', -6, -10, 5, 5), ('chest', -6, -6, 6, 5), ('chest', -6, -2, 5, 5), ('hips', -5.5, 2, 5, 5),
                                        ('hips', -5.5, 6, 5, 5), ('hips', -5.5, 10, 4, 5), ('hips', -3.5, 14, 4, 5), ('tail1', -2.5, 4, 4, 5), ('tail2', -2, 1, 3, 4), ('tail2', -2, 5, 3, 4), ('tail3', -1.5, 2, 2, 3)]):
    PARTS.append(P(f'crest{i}', part, (0, y, z), (0, 0, 0), [B('crest', (0, -h, -l / 2), (0, h + 1, l))]))
PARTS += tuft('fern1', 'chest', (3.5, -6, -9), 30, 5, 6) + tuft('fern2', 'hips', (-3, -5.5, 7), -20, 5, 6) + tuft('fern3', 'chest', (-4, -6, -4), 70, 4, 5, 20)


def faces(b):
    u, v = b['uv']; w, h, d = b['size']
    return dict(top=(u + d, v, w, d), bottom=(u + d + w, v, w, d), west=(u, v + d, d, h), north=(u + d, v + d, w, h), east=(u + d + w, v + d, d, h), south=(u + 2 * d + w, v + d, w, h))

def pack():
    """A place on the texture for every box, the tallest strips first."""
    bs = [b for p in PARTS for b in p['boxes']]; x = y = shelf = 0
    for i in sorted(range(len(bs)), key=lambda i: (-(bs[i]['size'][2] + bs[i]['size'][1]), i)):
        w, h, d = bs[i]['size']; bw, bh = 2 * (w + d), d + h
        if x + bw > W: x, y, shelf = 0, y + shelf, 0
        assert y + bh <= H, 'the texture is too small'
        bs[i]['uv'] = [x, y]; x += bw; shelf = max(shelf, bh)


# ------------------------------------------------------------------------------------------------ its skins
SKINS = {
    # where it is green: a bleached olive hide, moss and ferns on its back
    'green': dict(hide='#45432f #54513a #646046 #757052 #878160 #999370', belly='#9a9170 #aea583 #c1b896 #d2caa8', pad='#35501b #42621f #527527 #64882f #779b38 #8cae44', fern='#2f5220 #40692a #538334 #6a9c42 #84b452',
                  crest='#6b4a24 #8c632b #ae7f35 #cb9b45 #e2b95e', dark='#38362a', tuft=1),
    # where it is dry: the sandstone's own colors, with sand on its back
    'sand': dict(hide='#b7a368 #c9b87c #d4c692 #dbcfa0 #e1d8ab #e9e2ba', belly='#e3dbb0 #e9e4be #efedcf #f6f5e1', pad='#cbb988 #d4c598 #dcd1a5 #e4dbb1 #ebe5c0 #f3efd3', fern='#8e8149 #a19457 #b4a869 #c7bc7e #d8cf97',
                 crest='#a0713f #b4834b #c6965c #d6aa72 #e4bf8c', dark='#97804d', tuft=.55),
    # among red rocks
    'red': dict(hide='#6e3726 #7f422d #914f36 #a35d41 #b56d4f #c67f60', belly='#bf8f6c #cfa17d #ddb390 #e8c5a4', pad='#a14e29 #b05a31 #bf683b #cc7746 #d88753 #e39863', fern='#7a5a34 #8f6c3e #a47f4a #b89358 #caa769',
                crest='#b98a3e #cfa04b #e2b75b #f0cc72 #f9df92', dark='#592b1e', tuft=.4),
    # in the cold: pale stone, snow lying on its back
    'pale': dict(hide='#596167 #687177 #788187 #899297 #9aa3a7 #abb4b7', belly='#a7afb2 #b8bfc1 #c8cecf #d8dddd', pad='#ccd9e1 #d8e3e9 #e3ecf1 #ecf3f7 #f4f9fb #fbfdfe', fern='#5d7a78 #759390 #90aca8 #adc5c1 #cbdedb',
                 crest='#33546b #42687f #547f95 #6b98ab #88b2c1', dark='#4a5258', tuft=.25),
}
MOUTH, TOOTH, CLAW = '#4a2224 #6a3032 #86423f #9d5550', '#cdc6a8 #e6dfc6', '#2a241c #4b4234'
IRIS, PUPIL = '#c7801c #f2b134 #ffd77a', '#150e06'

def rgb(h): return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)
def ramp(s, t):
    c = s.split(); return rgb(c[int(max(0, min(.999, t)) * len(c))])

def noise(rng, w, h, cell=3.):
    gw, gh = int(w / cell) + 2, int(h / cell) + 2; g = [[rng.random() for _ in range(gw)] for _ in range(gh)]; o = [[0.] * w for _ in range(h)]
    for y in range(h):
        for x in range(w):
            fx, fy = x / cell, y / cell; a, b = int(fx), int(fy); s, t = fx - a, fy - b; s, t = s * s * (3 - 2 * s), t * t * (3 - 2 * t)
            o[y][x] = (g[b][a] * (1 - s) + g[b][a + 1] * s) * (1 - t) + (g[b + 1][a] * (1 - s) + g[b + 1][a + 1] * s) * t
    return o

class Skin:
    def __init__(s, pal, seed, asleep):
        s.im = Image.new('RGBA', (W, H), (0, 0, 0, 0)); s.px = s.im.load(); s.pal, s.rng, s.asleep = pal, random.Random(seed), asleep

    def put(s, x, y, c): s.px[x, y] = c

    def hide(s, r, light, fade=0, bands=None, spots=0.):
        """Small set-off scales, darker saddles over the back where {bands} gives their places along it; the lowest rows fade into the belly."""
        x0, y0, w, h = r; n = noise(s.rng, w, h, 3.5)
        for y in range(h):
            for x in range(w):
                edge = y % 2 == 1 and (x + (y // 2) % 2) % 2 == 0
                t = light + .28 * (n[y][x] - .5) - (.15 if edge else 0) + .05 * s.rng.random()
                if bands: t -= bands(x, y, n[y][x])
                c = ramp(s.pal['hide'], t)
                if t < .04: c = rgb(s.pal['dark'])
                if h - y <= fade: c = ramp(s.pal['belly'], .25 + .5 * n[y][x] - (.12 if edge else 0))
                elif spots and n[y][x] > 1 - spots and not edge: c = ramp(s.pal['hide'], light + .3)
                s.put(x0 + x, y0 + y, c)

    def belly(s, r):
        x0, y0, w, h = r
        for y in range(h):
            for x in range(w): s.put(x0 + x, y0 + y, ramp(s.pal['belly'], .6 + .25 * s.rng.random() - (.25 if y % 2 else 0) - .2 * abs((x + .5) / max(w, 1) - .5)))

    def flat(s, r, line, lo, hi):
        x0, y0, w, h = r
        for y in range(h):
            for x in range(w): s.put(x0 + x, y0 + y, ramp(line, lo + (hi - lo) * s.rng.random()))

    def pad(s, r, side=False):
        """What lies or grows on its back: cushions lit from above, ragged at the lower edge."""
        x0, y0, w, h = r; s.flat(r, s.pal['pad'], .1, .4)
        for _ in range(max(1, w * h // 3)):
            cx, cy, q = s.rng.randrange(w), s.rng.randrange(h), s.rng.choice((0, 1, 1))
            for dy in range(-q, q + 1):
                for dx in range(-q, q + 1):
                    if abs(dx) + abs(dy) <= q and 0 <= cx + dx < w and 0 <= cy + dy < h: s.put(x0 + cx + dx, y0 + cy + dy, ramp(s.pal['pad'], .55 + .2 * s.rng.random() - .18 * (dx + dy)))
        if side:
            for x in range(w):
                if s.rng.random() < .45: s.put(x0 + x, y0 + h - 1, (0, 0, 0, 0))

    def frond(s, r):
        x0, y0, w, h = r
        if s.rng.random() > s.pal['tuft'] + .001: return
        mid = (w - 1) / 2
        for y in range(h):
            t = y / max(h - 1, 1); sx = int(round(mid + .8 * math.sin(t * 2.4 + s.rng.random() * .3))); s.put(x0 + sx, y0 + y, ramp(s.pal['fern'], .25)); reach = int(round((.3 + .7 * t) * w / 2))
            for side in (-1, 1):
                if (y + (side > 0)) % 2: continue
                for k in range(1, reach + 1):
                    if 0 <= sx + side * k < w: s.put(x0 + sx + side * k, y0 + y - (1 if k == reach and y > 0 else 0), ramp(s.pal['fern'], .5 + .12 * k - .2 * t + .1 * s.rng.random()))

    def fin(s, r, east):
        """A fin of the crest: it leans back to a point, darker at its root, a rib down it."""
        x0, y0, w, h = r
        for y in range(h):
            t = (y + .5) / h
            for x in range(w):
                a = (x + .5) / w if east else 1 - (x + .5) / w          # 0 at its front edge, 1 at the back
                if a < .72 - .85 * t or a > .86 + .3 * t: continue
                s.put(x0 + x, y0 + y, ramp(s.pal['crest'], .95 - .75 * t + .08 * s.rng.random() - (.12 if (x + y) % 3 == 0 else 0)))

    def box(s, part, b):
        f, m, (w, h, d) = faces(b), b['mat'], b['size']
        saddle = None
        if part in ('chest', 'hips', 'tail1'):
            at = {'chest': 0, 'hips': 15, 'tail1': 30}[part]; saddle = lambda x, z, n: .26 if math.sin((z + at) * 2 * math.pi / 7 + 1.5 * n) > .45 else 0.
        if m in ('hide', 'tail', 'leg', 'skull', 'snout', 'brow', 'foot'):
            dark = m == 'brow'
            # on the top row 0 is the back edge, on the flanks the columns run along the body
            s.hide(f['top'], .15 if dark else .4, bands=saddle and (lambda x, y, n: saddle(x, d - 1 - y, n)), spots=.12 if m == 'tail' else 0)
            s.belly(f['bottom'])
            for side in ('west', 'east'): s.hide(f[side], .2 if dark else .55, 2 if m == 'hide' and h >= 6 else 1 if h >= 4 and m not in ('leg', 'foot') else 0,
                                                 saddle and (lambda x, y, n, side=side: saddle(0, d - 1 - x if side == 'west' else x, n) * (1 - y / h)), .1 if m in ('hide', 'tail') else 0)
            for side in ('north', 'south'): s.hide(f[side], .2 if dark else .46, 1 if h >= 4 and m != 'leg' else 0)
            if m == 'skull':
                for side in ('west', 'east'):
                    x0, y0, sw, sh = f[side]; c = list(range(sw))[::-1] if side == 'west' else list(range(sw))
                    if s.asleep:
                        for k in (1, 2): s.put(x0 + c[k], y0 + 1, ramp(s.pal['hide'], .75)); s.put(x0 + c[k], y0 + 2, rgb(s.pal['dark']))
                    else:
                        for k, y, i in ((1, 1, 2), (2, 1, 1), (1, 2, 1), (2, 2, 0)): s.put(x0 + c[k], y0 + y, rgb(IRIS.split()[i]))
                        s.put(x0 + c[2], y0 + 1, rgb(PUPIL))
            if m == 'snout':
                x0, y0, sw, sh = f['north']; s.put(x0 + 2, y0 + 1, rgb(s.pal['dark'])); s.put(x0 + sw - 3, y0 + 1, rgb(s.pal['dark'])); s.flat(f['bottom'], MOUTH, .3, .8)
        if m == 'foot':
            for name in ('north', 'top'):
                x0, y0, sw, sh = f[name]
                for x in range(0, sw, 2): s.put(x0 + x, y0 + sh - 1, ramp(CLAW, .9 if name == 'north' else .1))
        elif m == 'jaw':
            s.flat(f['top'], MOUTH, .35, .95); x0, y0, tw, th = f['top']
            for y in range(0, th, 2):
                for x in (0, tw - 1): s.put(x0 + x, y0 + y, ramp(TOOTH, .9))
            s.belly(f['bottom'])
            for side in ('west', 'east', 'north', 'south'): s.hide(f[side], .5, 1)
        elif m == 'sac':
            for r in f.values(): s.belly(r)
        elif m == 'horn':
            for name, r in f.items():
                x0, y0, sw, sh = r
                for y in range(sh):
                    for x in range(sw): s.put(x0 + x, y0 + y, ramp('#6b5b45 #87755a #a39070 #bfad8b #d8c9a8', .75 - .3 * s.rng.random() - (.3 if name == 'bottom' else 0)))
        elif m == 'frill':
            for side in ('west', 'east'):
                x0, y0, sw, sh = f[side]
                for y in range(sh):
                    for x in range(sw):
                        a = (x if side == 'east' else sw - 1 - x) + .5; q = abs(y + .5 - sh / 2) / (sh / 2)
                        if (a / sw) ** 2 + q ** 2 * (.35 + .65 * a / sw) > 1: continue
                        s.put(x0 + x, y0 + y, ramp(s.pal['crest'], .25 + .2 * s.rng.random()) if y % 2 == 0 else ramp(s.pal['crest'], .5 + .4 * a / sw))
        elif m == 'pad':
            s.pad(f['top']); s.flat(f['bottom'], s.pal['pad'], 0, .2)
            for side in ('west', 'east', 'north', 'south'): s.pad(f[side], True)
        elif m == 'fern':
            k = s.rng.random(); s.frond(f['west']); s.frond(f['east'])
        elif m == 'crest':
            s.fin(f['west'], False); s.fin(f['east'], True)


def main():
    pack()
    g = dict(texture_width=W, texture_height=H, parts=[dict(name=p['name'], parent=p['parent'], pivot=p['pivot'], rotation=p['rot'],
             boxes=[dict(origin=b['origin'], size=b['size'], uv=b['uv'], inflate=b['inflate']) for b in p['boxes']]) for p in PARTS])
    os.makedirs(f'{OUT}/geometry', exist_ok=True); os.makedirs(f'{OUT}/textures/entity/sunback', exist_ok=True)
    json.dump(g, open(f'{OUT}/geometry/sunback.json', 'w'), indent=1)
    for i, (name, pal) in enumerate(SKINS.items()):
        for asleep in (False, True):
            s = Skin(pal, 77 + i, asleep)
            for p in PARTS:
                for b in p['boxes']: s.box(p['name'], b)
            s.im.save(f"{OUT}/textures/entity/sunback/{name}{'_asleep' if asleep else ''}.png")

if __name__ == '__main__': main()
