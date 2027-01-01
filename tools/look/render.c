/*
 * Offline look at a city: draws a block of voxels as the game would, much sooner than the game can.
 *   render world.vox materials.txt out.ppm  w h  cx cy cz  tx ty tz  fov  sunAz sunEl  spp  [haze] [exposure]
 * world.vox: int32 magic 'VOX2', sx, sy, sz, ybase, then sx*sz*sy uint16 (y fastest, then z, then x): a number in the list of blocks materials.txt was
 * made from. An octant mask says which eighths of a block are filled: bit x | z << 1 | y << 2.
 */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <math.h>
#include <stdint.h>
#include <omp.h>

typedef struct { float x, y, z; } V;
static inline V v3(float x, float y, float z) { V r = {x, y, z}; return r; }
static inline V add(V a, V b) { return v3(a.x + b.x, a.y + b.y, a.z + b.z); }
static inline V sub(V a, V b) { return v3(a.x - b.x, a.y - b.y, a.z - b.z); }
static inline V mul(V a, float s) { return v3(a.x * s, a.y * s, a.z * s); }
static inline V had(V a, V b) { return v3(a.x * b.x, a.y * b.y, a.z * b.z); }
static inline float dot(V a, V b) { return a.x * b.x + a.y * b.y + a.z * b.z; }
static inline V norm(V a) { return mul(a, 1.0f / sqrtf(dot(a, a))); }
static inline V cross(V a, V b) { return v3(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x); }

enum { S_OCT = 0, S_POST = 1, S_CROSS = 2, S_FACES = 3, S_LAYER = 4, S_WATER = 5, S_PANE = 6, S_BOX = 7 };
typedef struct { int used, shape, tex[3]; V tint; float emit; int cut; } Mat;
static Mat M[4096];
typedef struct { uint16_t mat; uint8_t arg; } Form;  /* a block of the list: its material, and its eighths, faces or height */
static Form *F; static int nf = 0;
typedef struct { int n; float *px; } Tex;  /* rgba, 16 x 16 */
static Tex T[1024];
static int nt = 0;
static int sx, sy, sz, ybase;
static uint16_t *W;
static uint8_t *B; /* 8^3 bricks: any block */
static int bx, by, bz;

/* cave light (LOOK_CAVE): what every block of the list gives (0-15) and whether it stops light, and the light in every place */
static uint8_t *G = NULL, *Lt = NULL;
static float cave[8] = {1, 1, 1, 0, 0, 0, 0, 0}, fogc[4] = {.02f, .025f, .035f, 160};

static inline uint16_t at(int x, int y, int z) {
    if ((unsigned) x >= (unsigned) sx || (unsigned) y >= (unsigned) sy || (unsigned) z >= (unsigned) sz) return 0;
    return W[((size_t) x * sz + z) * sy + y];
}

typedef struct { float t; V n; V alb; float emit; int mat; } Hit;

static inline void texel(int id, float u, float v, float *c) {
    if (id < 0 || id >= nt) { c[0] = c[1] = c[2] = 0.5f; c[3] = 1; return; }
    int iu = (int) (u * 16) & 15, iv = (int) (v * 16) & 15;
    memcpy(c, T[id].px + 4 * (iv * 16 + iu), 16);
}

static int box(V o, V id, float x0, float yy0, float z0, float x1, float y1, float z1, float *tn, int *ax) {
    float a0 = (x0 - o.x) * id.x, a1 = (x1 - o.x) * id.x; if (a0 > a1) { float q = a0; a0 = a1; a1 = q; }
    float b0 = (yy0 - o.y) * id.y, b1 = (y1 - o.y) * id.y; if (b0 > b1) { float q = b0; b0 = b1; b1 = q; }
    float c0 = (z0 - o.z) * id.z, c1 = (z1 - o.z) * id.z; if (c0 > c1) { float q = c0; c0 = c1; c1 = q; }
    float lo = a0; int k = 0;
    if (b0 > lo) { lo = b0; k = 1; }
    if (c0 > lo) { lo = c0; k = 2; }
    float hi = fminf(a1, fminf(b1, c1));
    if (lo > hi || hi < 1e-4f) return 0;
    if (lo < 1e-4f) return 0;
    *tn = lo; *ax = k;
    return 1;
}

/* the first thing a ray meets in one block; p in world, cell corner c */
static int cell(uint16_t code, int cx, int cy, int cz, V o, V d, V id, float tmin, Hit *h, int shadow) {
    int mat = F[code].mat; Mat *m = &M[mat];
    if (!m->used) return 0;
    int mask = F[code].arg;
    float best = h->t; int got = 0;
    V oo = v3(o.x - cx, o.y - cy, o.z - cz);
    if (m->shape == S_OCT || m->shape == S_POST || m->shape == S_LAYER || m->shape == S_WATER || m->shape == S_BOX) {
        float bb[8][6]; int n = 0;
        if (m->shape == S_POST) { float q[6] = {.25f, 0, .25f, .75f, 1, .75f}; memcpy(bb[n++], q, 24); }
        else if (m->shape == S_BOX) { float r = (mask & 15) / 16.0f; float q[6] = {.5f - r, 0, .5f - r, .5f + r, mask >> 4 ? (mask >> 4) / 16.0f : 1, .5f + r}; memcpy(bb[n++], q, 24); } /* small things: half their width, their height */
        else if (m->shape == S_LAYER) { float q[6] = {0, 0, 0, 1, mask / 16.0f, 1}; memcpy(bb[n++], q, 24); }
        else if (m->shape == S_WATER) { if (shadow) return 0; float q[6] = {0, 0, 0, 1, F[at(cx, cy + 1, cz)].mat == mat ? 1 : .89f, 1}; memcpy(bb[n++], q, 24); }
        else if (mask == 255) { float q[6] = {0, 0, 0, 1, 1, 1}; memcpy(bb[n++], q, 24); }
        else if (mask == 15) { float q[6] = {0, 0, 0, 1, .5f, 1}; memcpy(bb[n++], q, 24); }
        else if (mask == 240) { float q[6] = {0, .5f, 0, 1, 1, 1}; memcpy(bb[n++], q, 24); }
        else for (int i = 0; i < 8; i++) if (mask >> i & 1) {
            float x = (i & 1) * .5f, z = (i >> 1 & 1) * .5f, y = (i >> 2 & 1) * .5f;
            float q[6] = {x, y, z, x + .5f, y + .5f, z + .5f}; memcpy(bb[n++], q, 24);
        }
        for (int i = 0; i < n; i++) {
            float t; int ax;
            if (!box(oo, id, bb[i][0], bb[i][1], bb[i][2], bb[i][3], bb[i][4], bb[i][5], &t, &ax)) continue;
            if (t >= best || t < tmin) continue;
            V p = add(oo, mul(d, t));
            float u, v; int side = ax == 1 ? (d.y < 0 ? 0 : 2) : 1;
            if (ax == 0) { u = d.x > 0 ? p.z : 1 - p.z; v = 1 - p.y; }
            else if (ax == 2) { u = d.z > 0 ? 1 - p.x : p.x; v = 1 - p.y; }
            else { u = p.x; v = p.z; }
            float c[4]; texel(m->tex[side], u - floorf(u), v - floorf(v), c);
            if (m->cut && c[3] < .5f) continue;
            best = t; got = 1;
            h->t = t; h->n = ax == 0 ? v3(d.x > 0 ? -1 : 1, 0, 0) : ax == 1 ? v3(0, d.y > 0 ? -1 : 1, 0) : v3(0, 0, d.z > 0 ? -1 : 1);
            h->alb = v3(c[0] * m->tint.x, c[1] * m->tint.y, c[2] * m->tint.z); h->emit = m->emit; h->mat = mat;
        }
        return got;
    }
    /* thin things: planes with holes */
    float pl[8][4]; int np = 0; /* nx nz off, kind */
    if (m->shape == S_CROSS) { pl[np][0] = .7071f; pl[np][1] = .7071f; pl[np][2] = .7071f; pl[np++][3] = 0; pl[np][0] = .7071f; pl[np][1] = -.7071f; pl[np][2] = 0; pl[np++][3] = 0; }
    else if (m->shape == S_PANE) { pl[np][0] = 1; pl[np][1] = 0; pl[np][2] = .5f; pl[np++][3] = 0; pl[np][0] = 0; pl[np][1] = 1; pl[np][2] = .5f; pl[np++][3] = 0; }
    else { /* faces: bit 0 east 1 south 2 west 3 north: hung on that side of the block */
        if (mask & 1) { pl[np][0] = 1; pl[np][1] = 0; pl[np][2] = .95f; pl[np++][3] = 0; }
        if (mask & 2) { pl[np][0] = 0; pl[np][1] = 1; pl[np][2] = .95f; pl[np++][3] = 0; }
        if (mask & 4) { pl[np][0] = 1; pl[np][1] = 0; pl[np][2] = .05f; pl[np++][3] = 0; }
        if (mask & 8) { pl[np][0] = 0; pl[np][1] = 1; pl[np][2] = .05f; pl[np++][3] = 0; }
    }
    for (int i = 0; i < np; i++) {
        float dn = d.x * pl[i][0] + d.z * pl[i][1];
        if (fabsf(dn) < 1e-5f) continue;
        float t = (pl[i][2] - (oo.x * pl[i][0] + oo.z * pl[i][1])) / dn;
        if (t < tmin || t < 1e-4f || t >= best) continue;
        V p = add(oo, mul(d, t));
        if (p.x < 0 || p.x > 1 || p.y < 0 || p.y > 1 || p.z < 0 || p.z > 1) continue;
        float u = m->shape == S_CROSS ? p.x : (pl[i][0] > .9f ? p.z : p.x);
        float c[4]; texel(m->tex[1], u, 1 - p.y - 1e-4f, c);
        if (c[3] < .5f) continue;
        best = t; got = 1;
        h->t = t; h->n = v3(-copysignf(pl[i][0], dn * pl[i][0]), 0, -copysignf(pl[i][1], dn * pl[i][1]));
        if (m->shape == S_CROSS) h->n = v3(0, 1, 0);
        h->alb = v3(c[0] * m->tint.x, c[1] * m->tint.y, c[2] * m->tint.z); h->emit = m->emit; h->mat = mat;
    }
    if (m->shape == S_FACES) for (int k = 4; k < 6; k++) if (mask >> k & 1) { /* on the ceiling, on the floor */
        float y = k == 4 ? .95f : .05f; if (fabsf(d.y) < 1e-5f) continue;
        float t = (y - oo.y) / d.y; if (t < tmin || t < 1e-4f || t >= best) continue;
        V p = add(oo, mul(d, t)); if (p.x < 0 || p.x > 1 || p.z < 0 || p.z > 1) continue;
        float c[4]; texel(m->tex[1], p.x, p.z, c); if (c[3] < .5f) continue;
        best = t; got = 1; h->t = t; h->n = v3(0, d.y > 0 ? -1 : 1, 0); h->alb = v3(c[0] * m->tint.x, c[1] * m->tint.y, c[2] * m->tint.z); h->emit = m->emit; h->mat = mat;
    }
    return got;
}

static int trace(V o, V d, float tmax, Hit *h, int shadow) {
    V id = v3(1 / (fabsf(d.x) < 1e-7f ? 1e-7f : d.x), 1 / (fabsf(d.y) < 1e-7f ? 1e-7f : d.y), 1 / (fabsf(d.z) < 1e-7f ? 1e-7f : d.z));
    /* into the volume */
    float t0 = 0, t1 = tmax; float lo[3] = {0, 0, 0}, hi[3] = {sx, sy, sz}, oa[3] = {o.x, o.y, o.z}, ia[3] = {id.x, id.y, id.z};
    for (int k = 0; k < 3; k++) { float a = (lo[k] - oa[k]) * ia[k], b = (hi[k] - oa[k]) * ia[k]; if (a > b) { float q = a; a = b; b = q; } if (a > t0) t0 = a; if (b < t1) t1 = b; }
    if (t0 >= t1) return 0;
    h->t = tmax;
    float t = t0 + 1e-4f;
    int stepx = d.x > 0 ? 1 : -1, stepy = d.y > 0 ? 1 : -1, stepz = d.z > 0 ? 1 : -1;
    /* the cell the ray is in is kept in whole numbers: across a side it steps by one, so a ray along a side is never stuck on it */
    V p = add(o, mul(d, t));
    int x = (int) floorf(p.x), y = (int) floorf(p.y), z = (int) floorf(p.z);
    x = x < 0 ? 0 : x >= sx ? sx - 1 : x; y = y < 0 ? 0 : y >= sy ? sy - 1 : y; z = z < 0 ? 0 : z >= sz ? sz - 1 : z;
    for (int guard = 0; guard < 6000; guard++) {
        int s = 1, x0 = x, y0 = y, z0 = z;
        if (!B[((x >> 3) * bz + (z >> 3)) * by + (y >> 3)]) { s = 8; x0 = x & ~7; y0 = y & ~7; z0 = z & ~7; }
        else {
            uint16_t c = W[((size_t) x * sz + z) * sy + y];
            if (F[c].mat && cell(c, x, y, z, o, d, id, 1e-3f, h, shadow)) return h->t < tmax;
        }
        float ex = (x0 + (stepx > 0 ? s : 0) - o.x) * id.x, ey = (y0 + (stepy > 0 ? s : 0) - o.y) * id.y, ez = (z0 + (stepz > 0 ? s : 0) - o.z) * id.z;
        float te = fminf(ex, fminf(ey, ez));
        if (te >= t1) return 0;
        p = add(o, mul(d, te));
        int nx = (int) floorf(p.x), ny = (int) floorf(p.y), nz = (int) floorf(p.z);
        nx = nx < x0 ? x0 : nx >= x0 + s ? x0 + s - 1 : nx; ny = ny < y0 ? y0 : ny >= y0 + s ? y0 + s - 1 : ny; nz = nz < z0 ? z0 : nz >= z0 + s ? z0 + s - 1 : nz;
        if (te == ex) nx = stepx > 0 ? x0 + s : x0 - 1; else if (te == ey) ny = stepy > 0 ? y0 + s : y0 - 1; else nz = stepz > 0 ? z0 + s : z0 - 1;
        x = nx; y = ny; z = nz;
        if (x < 0 || y < 0 || z < 0 || x >= sx || y >= sy || z >= sz) return 0;
    }
    return 0;
}

static uint32_t rs(uint32_t *s) { uint32_t x = *s; x ^= x << 13; x ^= x >> 17; x ^= x << 5; return *s = x; }
static float rf(uint32_t *s) { return (rs(s) >> 8) * (1.0f / 16777216.0f); }

static V sunDir; static V sunCol, skyTop, skyHor; static float hazeK = 1; static int gameLight = 0;
static V sky(V d) {
    float y = d.y < 0 ? 0 : d.y;
    float k = powf(1 - y, 5.0f);
    V c = add(mul(skyTop, 1 - k), mul(skyHor, k));
    float s = dot(d, sunDir);
    if (s > 0) { c = add(c, mul(sunCol, 0.10f * powf(s, 24))); c = add(c, mul(sunCol, 0.05f * powf(s, 4) * k)); }
    return c;
}
static float vn(float x, float z) { int xi = (int) floorf(x), zi = (int) floorf(z); float fx = x - xi, fz = z - zi; fx = fx * fx * (3 - 2 * fx); fz = fz * fz * (3 - 2 * fz);
#define HH(a, b) ({ uint32_t q = (uint32_t) (a) * 374761393u + (uint32_t) (b) * 668265263u; q = (q ^ (q >> 13)) * 1274126177u; ((q ^ (q >> 16)) & 0xffff) / 65535.0f; })
    float a = HH(xi, zi), b = HH(xi + 1, zi), c = HH(xi, zi + 1), e = HH(xi + 1, zi + 1); return (a * (1 - fx) + b * fx) * (1 - fz) + (c * (1 - fx) + e * fx) * fz; }

/* The light of glowing blocks as the game spreads it: a step less for every block it goes through. */
static void flood(void) {
    size_t n = (size_t) sx * sy * sz; Lt = calloc(n, 1);
    size_t cap = 1 << 20, *q[16]; size_t len[16] = {0}, caps[16];
    for (int i = 0; i < 16; i++) { caps[i] = cap; q[i] = malloc(cap * sizeof(size_t)); }
#define PUSH(l, p) do { if (len[l] == caps[l]) { caps[l] *= 2; q[l] = realloc(q[l], caps[l] * sizeof(size_t)); } q[l][len[l]++] = (p); } while (0)
    for (size_t i = 0; i < n; i++) { int g = G[W[i]] & 15; if (g) { Lt[i] = g; PUSH(g, i); } }
    size_t step[3] = {(size_t) sz * sy, (size_t) sy, 1};
    for (int l = 15; l > 1; l--) for (size_t k = 0; k < len[l]; k++) {
        size_t i = q[l][k]; if (Lt[i] != l) continue;
        int y = i % sy, z = i / sy % sz, x = i / step[0];
        for (int d = 0; d < 6; d++) {
            if (d == 0 && x == 0 || d == 1 && x == sx - 1 || d == 2 && z == 0 || d == 3 && z == sz - 1 || d == 4 && y == 0 || d == 5 && y == sy - 1) continue;
            size_t j = d & 1 ? i + step[d >> 1] : i - step[d >> 1];
            if (G[W[j]] & 128 || Lt[j] >= l - 1) continue;
            Lt[j] = l - 1; PUSH(l - 1, j);
        }
    }
    for (int i = 0; i < 16; i++) free(q[i]);
}
/* The light before a face, smoothed over the open places round the point as the game does; *ao: how many of them are open. */
static float lightAt(V p, V n, float *ao) {
    V q = add(p, mul(n, .5f)); float fx = q.x - .5f, fy = q.y - .5f, fz = q.z - .5f; int x = (int) floorf(fx), y = (int) floorf(fy), z = (int) floorf(fz);
    if (fabsf(n.x) > .5f) { x = (int) floorf(q.x); fx = x; } if (fabsf(n.y) > .5f) { y = (int) floorf(q.y); fy = y; } if (fabsf(n.z) > .5f) { z = (int) floorf(q.z); fz = z; }
    float sum = 0, all = 0, open = 0, w8 = 0;
    for (int i = 0; i < 8; i++) {
        int X = x + (i & 1), Y = y + (i >> 1 & 1), Z = z + (i >> 2); float w = (i & 1 ? fx - x : 1 - fx + x) * (i >> 1 & 1 ? fy - y : 1 - fy + y) * (i >> 2 ? fz - z : 1 - fz + z);
        if (w <= 1e-4f) continue; w8 += w;
        if ((unsigned) X >= (unsigned) sx || (unsigned) Y >= (unsigned) sy || (unsigned) Z >= (unsigned) sz) continue;
        size_t k = ((size_t) X * sz + Z) * sy + Y; if (G[W[k]] & 128) continue;
        sum += w * Lt[k]; all += w; open += w;
    }
    *ao = w8 > 0 ? open / w8 : 1; return all > 1e-3f ? sum / all : 0;
}
/* The game's light map without daylight, with Depths' tint of the biome laid on (cave: r g b strength dim lift, then the player's brightness setting). */
static V lamp(float l) {
    float f = l / 15, b = f / (4 - 3 * f) * 1.4f, r = b, g = b * ((b * .6f + .4f) * .6f + .4f), bl = b * (b * b * .6f + .4f);
    V c = v3(r * .96f + .03f, g * .96f + .03f, bl * .96f + .03f);
    float *q = &c.x; for (int i = 0; i < 3; i++) { float v = fminf(1, q[i]), u = 1 - (1 - v) * (1 - v) * (1 - v) * (1 - v); q[i] = v + (u - v) * cave[6]; q[i] = q[i] * .96f + .03f; }
    float dim = l <= 7 ? 1 : 1 - .85f * (l - 7) / 8, share = cave[3] * ((1 - cave[4]) * f + cave[4] * dim);
    float lum = .299f * c.x + .587f * c.y + .114f * c.z, tl = .299f * cave[0] + .587f * cave[1] + .114f * cave[2], sc = lum / tl * (1 + cave[5] * (1 - f) * (1 - f));
    return v3(fminf(1, c.x + share * (cave[0] * sc - c.x)), fminf(1, c.y + share * (cave[1] * sc - c.y)), fminf(1, c.z + share * (cave[2] * sc - c.z)));
}
static float toS(float v) { return v <= .0031308f ? v * 12.92f : 1.055f * powf(v, 1 / 2.4f) - .055f; }

static V shade(V o, V d, uint32_t *s, int depth) {
    Hit h;
    if (Lt) { /* a picture of a cave: colours as the game writes them to the screen */
        V fog = v3(fogc[0], fogc[1], fogc[2]);
        if (!trace(o, d, 6000, &h, 0)) return fog;
        V p = add(o, mul(d, h.t)), n = h.n; if (dot(n, d) > 0 && M[h.mat].shape != S_CROSS) n = mul(n, -1);
        float side = n.y > .5f ? 1 : n.y < -.5f ? .5f : fabsf(n.z) > .5f ? .8f : .6f, ao, l; int thin = M[h.mat].shape == S_CROSS || M[h.mat].shape == S_FACES || M[h.mat].shape == S_PANE;
        if (thin) { V c = v3(floorf(p.x - n.x * .01f), floorf(p.y - (M[h.mat].shape == S_CROSS ? 0 : n.y * .01f)), floorf(p.z - n.z * .01f)); size_t k = ((size_t) c.x * sz + (size_t) c.z) * sy + (size_t) c.y; l = c.x >= 0 && c.z >= 0 && c.y >= 0 && c.x < sx && c.z < sz && c.y < sy ? Lt[k] : 0; ao = 1; side = M[h.mat].shape == S_CROSS ? 1 : side; }
        else l = lightAt(p, n, &ao);
        V lm = lamp(l); float k = side * (.35f + .65f * ao); V a = v3(toS(h.alb.x), toS(h.alb.y), toS(h.alb.z)), col = v3(a.x * lm.x * k, a.y * lm.y * k, a.z * lm.z * k);
        if (h.emit > 0) { float e = fminf(1, h.emit); col = add(mul(col, 1 - e), mul(a, e)); }
        if (M[h.mat].shape == S_WATER) {
            V r = norm(v3(d.x, -d.y, d.z)); float f = .08f + .92f * powf(1 - fabsf(d.y), 4); V refl = depth < 1 ? shade(add(p, v3(0, .01f, 0)), r, s, depth + 1) : fog;
            col = add(mul(col, .55f * (1 - f)), mul(refl, f * .85f));
        }
        float f = fmaxf(0, fminf(1, (h.t - fogc[3] * .25f) / (fogc[3] * .75f)));
        return add(mul(col, 1 - f), mul(fog, f));
    }
    if (!trace(o, d, 6000, &h, 0)) {
        V c = sky(d);
        if (d.y > 0.02f) { /* a few soft clouds */
            float t = 900 / d.y; float x = (o.x + d.x * t) / 420, z = (o.z + d.z * t) / 420;
            float n = .5f * vn(x, z) + .25f * vn(x * 2.1f, z * 2.1f) + .15f * vn(x * 4.3f, z * 4.3f) + .1f * vn(x * 9, z * 9);
            float a = fmaxf(0, fminf(1, (n - .52f) * 5)) * fminf(1, d.y * 6) * .75f;
            c = add(mul(c, 1 - a), mul(v3(1.0f, .98f, .96f), a * 1.05f));
        }
        return c;
    }
    V p = add(o, mul(d, h.t));
    V n = h.n; if (dot(n, d) > 0 && M[h.mat].shape != S_CROSS) n = mul(n, -1);
    V col;
    if (gameLight && M[h.mat].shape != S_WATER) {
        /* as the game lights it: every side of a block its own shade, darker in corners and under roofs, no shadow of the sun */
        float side = n.y > .5f ? 1 : n.y < -.5f ? .5f : fabsf(n.z) > .5f ? .8f : .6f, lit = 0;
        if (M[h.mat].shape == S_CROSS || M[h.mat].shape == S_FACES) side = .95f;
        V q = add(p, mul(n, 2e-3f)), a = fabsf(n.x) > .5f ? v3(0, 1, 0) : v3(1, 0, 0), tu = norm(cross(a, n)), tv = cross(n, tu);
        for (int i = 0; i < 2; i++) {
            float r1 = rf(s) * 6.2831853f, r2 = rf(s), rr = sqrtf(r2); Hit k;
            V hd = norm(add(add(mul(tu, rr * cosf(r1)), mul(tv, rr * sinf(r1))), mul(n, sqrtf(1 - r2))));
            lit += trace(q, hd, i ? 1.6f : 14, &k, 1) ? .45f : 1;
        }
        side *= .5f * lit; side = side * side * 1.15f; if (h.emit > 0) side = 1.6f;
        col = mul(h.alb, side * 1.25f);
    } else if (M[h.mat].shape == S_WATER) {
        V r = v3(d.x, -d.y, d.z);
        r = norm(add(r, v3((vn(p.x * 1.7f, p.z * 1.7f) - .5f) * .05f, 0, (vn(p.x * 1.7f + 91, p.z * 1.7f) - .5f) * .05f)));
        float f = .06f + .94f * powf(1 - fabsf(d.y), 5);
        V refl = depth < 1 ? shade(add(p, v3(0, .01f, 0)), r, s, depth + 1) : sky(r);
        V deep = v3(.05f, .16f, .19f);
        col = add(mul(refl, f), mul(deep, (1 - f) * .8f));
    } else {
        V light = v3(0, 0, 0);
        float nl = M[h.mat].shape == S_CROSS || M[h.mat].shape == S_FACES ? .7f : dot(n, sunDir);
        V q = add(p, mul(n, 2e-3f));
        if (nl > 0) {
            Hit k; V sd = norm(add(sunDir, v3((rf(s) - .5f) * .018f, (rf(s) - .5f) * .018f, (rf(s) - .5f) * .018f)));
            if (!trace(q, sd, 900, &k, 1)) light = add(light, mul(sunCol, nl));
        }
        /* the sky, and one bounce, as rays over the hemisphere */
        V a = fabsf(n.x) > .5f ? v3(0, 1, 0) : v3(1, 0, 0), tu = norm(cross(a, n)), tv = cross(n, tu);
        float r1 = rf(s) * 6.2831853f, r2 = rf(s), rr = sqrtf(r2);
        V hd = norm(add(add(mul(tu, rr * cosf(r1)), mul(tv, rr * sinf(r1))), mul(n, sqrtf(1 - r2))));
        Hit k;
        if (trace(q, hd, 160, &k, 1)) {
            V bp = add(add(q, mul(hd, k.t)), mul(k.n, 2e-3f)); Hit kk; float bn = fmaxf(0, dot(k.n, sunDir));
            V bl = mul(skyTop, .35f);
            if (bn > 0 && !trace(bp, sunDir, 400, &kk, 1)) bl = add(bl, mul(sunCol, bn));
            light = add(light, had(k.alb, bl));
        } else light = add(light, mul(sky(v3(hd.x, fabsf(hd.y), hd.z)), 1.15f));
        light = add(light, mul(skyTop, .07f));
        if (h.emit > 0) light = add(light, v3(h.emit, h.emit, h.emit));
        col = had(h.alb, light);
    }
    /* air between: thicker low down */
    float dist = h.t; float y = fmaxf(0, (p.y + o.y) * .5f - 40);
    float f = 1 - expf(-dist * .00055f * hazeK * expf(-y / 220));
    V hz = sky(norm(v3(d.x, fmaxf(.02f, d.y), d.z)));
    return add(mul(col, 1 - f), mul(hz, f));
}

int main(int c, char **a) {
    gameLight = getenv("LOOK_GAME") != NULL;
    char *cl = getenv("LOOK_CAVE");
    if (c < 16) { fprintf(stderr, "usage\n"); return 1; }
    FILE *f = fopen(a[1], "rb"); int hd[5]; if (!f || fread(hd, 4, 5, f) != 5) { fprintf(stderr, "no world\n"); return 1; }
    sx = hd[1]; sy = hd[2]; sz = hd[3]; ybase = hd[4];
    size_t n = (size_t) sx * sy * sz; W = malloc(n * 2); if (fread(W, 2, n, f) != n) { fprintf(stderr, "short\n"); return 1; } fclose(f);
    /* materials: id shape top side bottom r g b emit cut ; textures: raw file named on the first line */
    f = fopen(a[2], "r"); char tf[512]; int cnt; if (fscanf(f, "%511s %d", tf, &cnt) != 2) return 1;
    FILE *g = fopen(tf, "rb"); nt = cnt; for (int i = 0; i < cnt; i++) { T[i].px = malloc(16 * 16 * 16); if (fread(T[i].px, 16, 256, g) != 256) return 1; } fclose(g);
    int id, sh, t0, t1, t2, cut; float r, gg, b, e;
    while (fscanf(f, "%d %d %d %d %d %f %f %f %f %d", &id, &sh, &t0, &t1, &t2, &r, &gg, &b, &e, &cut) == 10) { Mat m = {1, sh, {t0, t1, t2}, {r, gg, b}, e, cut}; M[id] = m; }
    if (fscanf(f, " forms %d", &nf) != 1) return 1;
    F = calloc(65536, sizeof(Form)); for (int i = 0; i < nf; i++) { int q, k; if (fscanf(f, "%d %d", &q, &k) != 2) return 1; F[i].mat = q; F[i].arg = k; }
    fclose(f);
    if (cl) { /* LOOK_CAVE="r g b strength dim lift brightness  fogr fogg fogb fogdistance"; what the blocks give is in the file beside the materials, .light for .txt */
        char lf[512]; snprintf(lf, 512, "%s", a[2]); strcpy(strrchr(lf, '.'), ".light"); G = calloc(65536, 1); f = fopen(lf, "rb"); if (!f || fread(G, 1, nf, f) != (size_t) nf) { fprintf(stderr, "no light file\n"); return 1; } fclose(f);
        sscanf(cl, "%f %f %f %f %f %f %f %f %f %f %f", cave, cave + 1, cave + 2, cave + 3, cave + 4, cave + 5, cave + 6, fogc, fogc + 1, fogc + 2, fogc + 3); flood();
    }
    bx = (sx + 7) >> 3; by = (sy + 7) >> 3; bz = (sz + 7) >> 3; B = calloc((size_t) bx * by * bz, 1);
#pragma omp parallel for
    for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) { uint16_t *q = W + ((size_t) x * sz + z) * sy; for (int y = 0; y < sy; y++) if (F[q[y]].mat) B[((x >> 3) * bz + (z >> 3)) * by + (y >> 3)] = 1; }
    int w = atoi(a[4]), h = atoi(a[5]); V o = v3(atof(a[6]), atof(a[7]) - ybase, atof(a[8])), t = v3(atof(a[9]), atof(a[10]) - ybase, atof(a[11]));
    float fov = atof(a[12]) * M_PI / 180, az = atof(a[13]) * M_PI / 180, el = atof(a[14]) * M_PI / 180; int spp = atoi(a[15]);
    hazeK = c > 16 ? atof(a[16]) : 1; float ex = c > 17 ? atof(a[17]) : 1;
    sunDir = norm(v3(cosf(el) * sinf(az), sinf(el), -cosf(el) * cosf(az)));
    float lowk = powf(fmaxf(0, 1 - sinf(el) * 1.6f), 1.5f);
    sunCol = mul(v3(1.0f, .93f - .25f * lowk, .82f - .5f * lowk), 2.5f - .5f * lowk);
    skyTop = v3(.30f + .02f * lowk, .50f - .06f * lowk, .92f - .18f * lowk); skyHor = v3(.76f + .22f * lowk, .85f - .08f * lowk, .97f - .28f * lowk);
    V fw = norm(sub(t, o)), rt = norm(cross(fw, v3(0, 1, 0))), up = cross(rt, fw); float k = tanf(fov / 2);
    float *im = malloc(sizeof(float) * 3 * w * h);
#pragma omp parallel for schedule(dynamic, 4)
    for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) {
        uint32_t s = (uint32_t) (j * 7919 + i * 104729 + 12345) | 1; rs(&s); rs(&s); V acc = v3(0, 0, 0);
        for (int q = 0; q < spp; q++) { float u = ((i + rf(&s)) / w * 2 - 1) * k * w / h, v = (1 - (j + rf(&s)) / h * 2) * k; V cc = shade(o, norm(add(fw, add(mul(rt, u), mul(up, v)))), &s, 0); acc = add(acc, v3(fminf(cc.x, 6), fminf(cc.y, 6), fminf(cc.z, 6))); }
        acc = mul(acc, ex / spp); im[3 * (j * w + i)] = acc.x; im[3 * (j * w + i) + 1] = acc.y; im[3 * (j * w + i) + 2] = acc.z;
    }
    f = fopen(a[3], "wb"); fprintf(f, "P6\n%d %d\n255\n", w, h);
    if (Lt) for (int i = 0; i < w * h * 3; i++) fputc((int) (fmaxf(0, fminf(1, im[i])) * 255 + .5f), f);
    else for (int i = 0; i < w * h * 3; i++) { float x = im[i] * .72f; x = x * (2.51f * x + .03f) / (x * (2.43f * x + .59f) + .14f); x = powf(fmaxf(0, fminf(1, x)), 1 / 2.2f); fputc((int) (x * 255 + .5f), f); }
    fclose(f); return 0;
}
