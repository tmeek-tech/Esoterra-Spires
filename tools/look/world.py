"""Turns a stretch of a real world's region files into the ray tracer's voxels, with the blocks' own textures (blocks.py).

    world.py WORLD x0 z0 x1 z1 y0 y1 OUT [grass r,g,b] [leaf r,g,b]

Writes OUT.vox, OUT.tex and OUT.txt for render.c, and OUT.forms, the blocks that OUT.vox's numbers stand for (places are counted from x0, y as in the
world, z0)."""
import json, math, os, struct, sys, zlib
import numpy as np
from blocks import Mats, GRASS, LEAF, colour


# ---------------------------------------------------------------------------------------------------- the files
def nbt(b):
    p = 0
    U = struct.unpack_from
    def tag(t):
        nonlocal p
        if t == 1: p += 1; return b[p - 1]
        if t == 2: p += 2; return U('>h', b, p - 2)[0]
        if t == 3: p += 4; return U('>i', b, p - 4)[0]
        if t == 4: p += 8; return U('>q', b, p - 8)[0]
        if t == 5: p += 4; return 0
        if t == 6: p += 8; return U(">d", b, p - 8)[0]
        if t == 7: n = U('>i', b, p)[0]; p += 4 + n; return None
        if t == 8: n = U('>H', b, p)[0]; p += 2 + n; return b[p - n:p].decode('utf8', 'replace')
        if t == 9:
            q, n = b[p], U('>i', b, p + 1)[0]; p += 5
            return [tag(q) for _ in range(n)]
        if t == 10:
            d = {}
            while True:
                q = b[p]; p += 1
                if q == 0: return d
                n = U('>H', b, p)[0]; k = b[p + 2:p + 2 + n].decode(); p += 2 + n
                d[k] = tag(q)
        if t == 11: n = U('>i', b, p)[0]; p += 4 + 4 * n; return None
        if t == 12: n = U('>i', b, p)[0]; p += 4 + 8 * n; return b[p - 8 * n:p]
        raise ValueError(t)
    p = 1; n = U('>H', b, p)[0]; p += 2 + n
    return tag(10)

def chunk(world, cx, cz, cache={}):
    k = (cx >> 5, cz >> 5)
    if k not in cache:
        f = f'{world}/region/r.{k[0]}.{k[1]}.mca'
        if len(cache) > 6: cache.clear()
        cache[k] = open(f, 'rb').read() if os.path.exists(f) else b''
    d = cache[k]
    if len(d) < 8192: return None
    e = 4 * ((cx & 31) + (cz & 31) * 32)
    o = int.from_bytes(d[e:e + 3], 'big') * 4096
    if o == 0: return None
    n = int.from_bytes(d[o:o + 4], 'big')
    return nbt(zlib.decompress(d[o + 5:o + 4 + n]))

def main():
    a = sys.argv[1:]
    world, (x0, z0, x1, z1, y0, y1), out = a[0], map(int, a[1:7]), a[7]
    M, forms = Mats(colour(a, 8, GRASS), colour(a, 9, LEAF)), ['minecraft:air']
    x0, z0, x1, z1, y0, y1 = x0 >> 4 << 4, z0 >> 4 << 4, (x1 + 15) >> 4 << 4, (z1 + 15) >> 4 << 4, y0 >> 4 << 4, (y1 + 15) >> 4 << 4
    V = np.zeros((x1 - x0, z1 - z0, y1 - y0), np.uint16)
    miss, codes = 0, {}
    for cx in range(x0 >> 4, x1 >> 4):
        for cz in range(z0 >> 4, z1 >> 4):
            c = chunk(world, cx, cz)
            if not c or 'full' not in c.get('Status', ''): miss += 1; continue
            for s in c['sections']:
                y = s['Y'] * 16 if s['Y'] < 128 else (s['Y'] - 256) * 16
                if y < y0 or y >= y1 or 'block_states' not in s: continue
                P = s['block_states']['palette']
                lut = np.zeros(len(P), np.uint16)
                for i, e in enumerate(P):
                    p = e.get('Properties', {}); k = (e['Name'], tuple(sorted(p.items())))
                    if k not in codes:
                        s0 = e['Name'] + ('[' + ','.join(f'{q}={v}' for q, v in k[1]) + ']' if p else '')
                        codes[k] = 0 if M.of(s0)[0] == 0 else len(forms)
                        if codes[k]: forms.append(s0)
                    lut[i] = codes[k]
                if len(P) == 1:
                    if lut[0]: V[cx * 16 - x0:cx * 16 - x0 + 16, cz * 16 - z0:cz * 16 - z0 + 16, y - y0:y - y0 + 16] = lut[0]
                    continue
                bits = max(4, (len(P) - 1).bit_length()); per = 64 // bits
                L = np.frombuffer(s['block_states']['data'], '>u8').astype(np.uint64)
                idx = ((L[:, None] >> (np.arange(per, dtype=np.uint64) * np.uint64(bits))) & np.uint64((1 << bits) - 1)).reshape(-1)[:4096].astype(int)
                V[cx * 16 - x0:cx * 16 - x0 + 16, cz * 16 - z0:cz * 16 - z0 + 16, y - y0:y - y0 + 16] = lut[idx].reshape(16, 16, 16).transpose(2, 1, 0)
    with open(out + '.vox', 'wb') as f:
        f.write(struct.pack('<5i', 0x32584F56, V.shape[0], V.shape[2], V.shape[1], y0)); V.tofile(f)
    M.write(out, [M.of(q) for q in forms], forms)
    json.dump(forms, open(out + '.forms', 'w'))
    open(out + '.org', 'w').write(f'{x0} {z0} {y0}')
    print(f'{V.shape}, from {x0} {y0} {z0}; {len(M.rows)} kinds of block, {miss} chunks missing; no texture:', sorted(M.missing)[:12])

if __name__ == '__main__': main()
