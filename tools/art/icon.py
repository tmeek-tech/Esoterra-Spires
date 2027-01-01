"""Draws the mod's icon, sixty-four by sixty-four: a city against the evening, the light still burning in its rings.

    python3 tools/art/icon.py
"""
import math, os
from PIL import Image

N = 64
SKY = [(58, 66, 104), (76, 82, 122), (104, 98, 136), (142, 116, 144), (186, 138, 142), (222, 164, 138), (242, 194, 146), (250, 216, 164)]
im = Image.new('RGBA', (N, N))
P = im.load()

def box(x0, y0, x1, y1, c):
    for x in range(max(0, x0), min(N, x1 + 1)):
        for y in range(max(0, y0), min(N, y1 + 1)): P[x, y] = (*c, 255)

for y in range(N): box(0, y, N - 1, y, SKY[min(7, int(y / 48 * 8))])
for x, y in ((6, 5), (17, 9), (11, 16), (50, 4), (58, 12), (44, 10), (25, 3)): P[x, y] = (214, 214, 226, 255)
# hills
for x in range(N):
    box(x, int(44 + 3 * math.sin(x / 9 + 1) + 2 * math.sin(x / 4.3)), x, N - 1, (128, 118, 150))
    box(x, int(49 + 2 * math.sin(x / 7 + 4)), x, N - 1, (96, 98, 128))

def tower(x, w, top, light, dark, cap=None):
    """A shaft lit from the left, with a course round it here and there."""
    box(x, top, x + w - 1, N - 1, light)
    box(x + (w + 1) // 2, top, x + w - 1, N - 1, dark)
    box(x - 1, top, x + w, top, light); P[x + w, top] = (*dark, 255)
    if cap == 'spire':
        for k in range(w + 2): box(x + (k + 1) // 2, top - 1 - k, x + w - 1 - (k + 1) // 2, top - 1 - k, (74, 142, 124))
    if cap == 'dome':
        for k, i in enumerate((0, 0, 1, 2)[:max(2, w // 2)]): box(x + i, top - 1 - k, x + w - 1 - i, top - 1 - k, (74, 142, 124))
    if cap == 'broken':
        for k in range(w): box(x + k, top - 1 - (w - k) // 2 - k % 2, x + k, top, light if k < w // 2 else dark)

far, fard = (150, 134, 156), (120, 110, 140)
for a in ((4, 4, 41, 'broken'), (13, 3, 38, 'spire'), (46, 4, 39, 'dome'), (57, 4, 43, 'broken')): tower(a[0], a[1], a[2], far, fard, a[3])
near, neard = (206, 188, 166), (142, 128, 138)
for a in ((9, 5, 46, 'dome'), (19, 6, 37, 'broken'), (39, 5, 33, 'spire'), (51, 6, 45, 'broken')): tower(a[0], a[1], a[2], near, neard, a[3])
# the Spire
lit, shade = (240, 224, 194), (168, 150, 150)
for x, w, top in ((26, 12, 44), (27, 10, 34), (28, 8, 26), (29, 6, 21)): tower(x, w, top, lit, shade)
for y in (29, 38, 48): box(31, y, 32, y + 3, (96, 84, 104))
# its rings, and what burns in them
ring, ringd = (104, 190, 160), (58, 128, 114)
for x in range(N):
    for y in range(N):
        d = math.hypot(x - 31.5, y - 12.5)
        if 7 <= d < 8.6: P[x, y] = (*(ring if x + y < 46 else ringd), 255)
        e = math.hypot((x - 31.5) / 8, (y - 12.5) / 2.4)
        if .8 < e < 1.16 and y > 12: P[x, y] = (*(ring if x < 32 else ringd), 255)
box(31, 5, 32, 20, ringd)
box(30, 11, 33, 14, (255, 232, 170)); box(31, 10, 32, 15, (255, 246, 214))
# grass at its foot
for x in range(N): box(x, int(58 + 1.6 * math.sin(x / 5) + (x * 7 % 3 == 0)), x, N - 1, (86, 112, 82))
for x in range(N): box(x, int(61 + 1.2 * math.sin(x / 6 + 2)), x, N - 1, (66, 92, 72))
im.save(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'icon.png'))
