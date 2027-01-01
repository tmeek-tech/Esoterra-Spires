"""Makes the cities' sounds from nothing: a low wind that loops without a seam, the hum of a great bronze ring, far off, and for the Deep Gardens a glass that sings behind the walls; and the voice of
the Sunback, as Esoterra: Depths makes that of its kin in the caves, only deeper and slower. Needs numpy and ffmpeg. Run with the names of what is to be made, or none for all."""
import os, subprocess, sys, wave
import numpy as np
SR = 44100
SOUNDS = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'assets', 'esoterra_spires', 'sounds')
OUT = os.path.join(SOUNDS, 'ambient', 'city')
LIZARD = os.path.join(SOUNDS, 'entity', 'sunback')

def save(name, x, q=3, out=None):
    out = out or OUT
    os.makedirs(out, exist_ok=True)
    p = f'/tmp/{name}.wav'
    with wave.open(p, 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((np.clip(x, -1, 1) * 32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', p, '-c:a', 'libvorbis', '-q:a', str(q), '-map_metadata', '-1', f'{out}/{name}.ogg'], check=True)

def band(rng, n, lo, hi, slope=0.0):
    """Noise between two pitches that joins its own end."""
    f = np.fft.rfftfreq(n, 1 / SR)
    a = np.zeros(len(f)); on = f > 0
    a[on] = np.exp(-np.maximum(0, np.log2(lo / f[on])) ** 2 * 3) * np.exp(-np.maximum(0, np.log2(f[on] / hi)) ** 2 * 3) * f[on] ** slope
    x = np.fft.irfft(a * np.exp(2j * np.pi * rng.random(len(f))), n)
    return x / x.std()

def swell(rng, n, cycles, sharp=1.0):
    """A slow rise and fall that joins its own end, 0 to 1."""
    t = np.arange(n) / n * 2 * np.pi
    x = sum(np.sin(c * t + rng.uniform(0, 6.3)) / (1 + k * .5) for k, c in enumerate(cycles))
    x = (x - x.min()) / (x.max() - x.min())
    return x ** sharp

def wind():
    rng, n = np.random.default_rng(11), SR * 28
    x = .5 * band(rng, n, 70, 190, -.3) * (.55 + .45 * swell(rng, n, (1, 3, 5)))
    x += .42 * band(rng, n, 200, 560, -.6) * (.15 + .85 * swell(rng, n, (2, 3, 7), 1.6))
    # the wind finding its way through empty windows
    for f, c in ((310, (2, 5)), (415, (1, 4, 6)), (523, (3, 4))): x += .13 * band(rng, n, f * .985, f * 1.015) * swell(rng, n, c, 3.2)
    x += .05 * band(rng, n, 900, 2600, -.5) * swell(rng, n, (3, 5, 8), 2)
    save('wind', x / np.abs(x).max() * .5, 2)

def ring(name, f0, seed):
    """A ring's own tones stand at 1, 2.83 and 5.42 to each other; each is a pair a hair apart, so it breathes."""
    rng, n = np.random.default_rng(seed), int(SR * 10)
    t = np.arange(n) / SR
    x = np.zeros(n)
    for r, a, d, up in ((1, 1, 3.4, .55), (2.828, .32, 2.1, .3), (5.423, .07, 1.1, .12), (.5, .22, 3.8, .9)):
        for s in (-1, 1): x += a * .5 * np.sin(2 * np.pi * (f0 * r + s * rng.uniform(.18, .42)) * t + rng.uniform(0, 6.3)) * np.exp(-t / d) * (1 - np.exp(-t / up)) ** 2
    # the city answers
    m = int(SR * 5); u = np.arange(m) / SR
    h = rng.standard_normal(m) * np.exp(-u * 1.35) * np.minimum(1, u / .03)
    H = np.fft.rfft(h, 2 * n); f = np.fft.rfftfreq(2 * n, 1 / SR); H *= 1 / (1 + (f / 1500) ** 2)
    wet = np.fft.irfft(np.fft.rfft(x, 2 * n) * H, 2 * n)[:n]
    x = .45 * x / np.abs(x).max() + .8 * wet / np.abs(wet).max()
    x *= np.minimum(1, (t[-1] - t) / 3) ** 1.5
    save(name, x / np.abs(x).max() * .55, 2)

def glass(name, f0, seed):
    """A glass somebody strokes: it comes up slowly, swims a little and dies away down the halls. Soft and low, no bell."""
    rng, n = np.random.default_rng(seed), int(SR * 11)
    t = np.arange(n) / SR
    up, hold = rng.uniform(1.3, 2.0), rng.uniform(.6, 1.4)
    env = np.where(t < up, np.sin(np.pi / 2 * np.minimum(1, t / up)) ** 2, np.where(t < up + hold, 1, np.exp(-np.maximum(0, t - up - hold) / 1.5)))
    swim = 1 + .0016 * np.sin(2 * np.pi * rng.uniform(.5, .8) * t + rng.uniform(0, 6.3))
    phase = 2 * np.pi * np.cumsum(f0 * swim) / SR
    x = np.zeros(n)
    for r, a, p in ((1, 1, 1), (2.32, .16, 1.6), (4.25, .035, 2.2)):
        for s in (-1, 1): x += a * .5 * np.sin(phase * r + 2 * np.pi * s * rng.uniform(.15, .4) * t + rng.uniform(0, 6.3)) * env ** p
    # the finger on the rim
    x += .03 * band(rng, n, f0 * 2, f0 * 5, -.5) * env ** 2
    m = int(SR * 6); u = np.arange(m) / SR
    h = rng.standard_normal(m) * np.exp(-u * 1.05) * np.minimum(1, u / .06)
    H = np.fft.rfft(h, 2 * n); f = np.fft.rfftfreq(2 * n, 1 / SR); H *= 1 / (1 + (f / 1100) ** 2)
    wet = np.fft.irfft(np.fft.rfft(x, 2 * n) * H, 2 * n)[:n]
    x = .3 * x / np.abs(x).max() + .8 * wet / np.abs(wet).max()
    x *= np.minimum(1, (t[-1] - t) / 3.5) ** 1.5
    save(name, x / np.abs(x).max() * .42, 2)

def tone(f, parts, n):
    """A tone whose pitch may move, with its overtones: (multiple, loudness)."""
    ph = 2 * np.pi * np.cumsum(np.broadcast_to(f, n)) / SR
    return sum(a * np.sin(k * ph) for k, a in parts)

def walls(x, rng, far=.9, wet=.25):
    """A short answer from the walls round about."""
    m = int(SR * far); u = np.arange(m) / SR
    h = rng.standard_normal(m) * np.exp(-u * 7 / far); N = len(x) + m
    H = np.fft.rfft(h, N) / (1 + (np.fft.rfftfreq(N, 1 / SR) / 1400) ** 2)
    y = np.fft.irfft(np.fft.rfft(x, N) * H, N); d = np.concatenate([x, np.zeros(m)])
    return d / np.abs(d).max() + wet * y / np.abs(y).max()

def soft(x, t, dur, up, down): return x * np.minimum(1, t / up) * np.minimum(1, (dur - t) / down)

def lowpass(x, f):
    X = np.fft.rfft(x); return np.fft.irfft(X / (1 + (np.fft.rfftfreq(len(x), 1 / SR) / f) ** 2), len(x))

def rumble(name, seed):
    """Deep in its throat, slow pulses that run together: it is content."""
    rng = np.random.default_rng(seed); dur = rng.uniform(1.7, 2.6); n = int(SR * dur); t = np.arange(n) / SR
    rate = rng.uniform(13, 16) * (1 - .3 * t / dur); ph = np.cumsum(rate) / SR
    pulse = np.exp(-((ph % 1) * 5.5)) * (1 - np.exp(-(ph % 1) * 40))
    f = rng.uniform(58, 70) * (1 + .1 * np.sin(np.pi * t / dur))
    x = tone(f, ((1, .8), (2, .9), (3, .75), (4, .55), (5, .4), (7, .22), (9, .1)), n) * (.16 + pulse)
    x += .25 * band(rng, n, 220, 520, -.4) * pulse
    x = walls(soft(lowpass(x, 620), t, dur, .25, .7), rng)
    save(name, x / np.abs(x).max() * .62, 2, LIZARD)

def sigh(name, seed):
    """A long breath out through its nose."""
    rng = np.random.default_rng(seed); dur = rng.uniform(1.3, 1.8); n = int(SR * dur); t = np.arange(n) / SR
    x = band(rng, n, 260, 700, -.3) + .35 * band(rng, n, 900, 2200, -.6) * np.exp(-t * 1.5)
    x = walls(soft(x, t, dur, .18, 1) * np.exp(-t * 1.1), rng, .7, .2)
    save(name, x / np.abs(x).max() * .4, 2, LIZARD)

def hurt(name, seed):
    """A hoarse bark that drops."""
    rng = np.random.default_rng(seed); dur = rng.uniform(.42, .55); n = int(SR * dur); t = np.arange(n) / SR
    x = tone(rng.uniform(150, 185) * (1 - .45 * t / dur), ((1, 1), (2, .8), (3, .6), (4, .35), (6, .15)), n) * (.65 + .35 * np.sin(2 * np.pi * rng.uniform(27, 34) * t))
    x += .5 * band(rng, n, 500, 1300, -.3)
    x = walls(lowpass(x * np.minimum(1, t / .015) * np.exp(-t / (dur * .5)), 1500), rng)
    save(name, x / np.abs(x).max() * .75, 2, LIZARD)

def death(name, seed):
    rng = np.random.default_rng(seed); dur = 2.2; n = int(SR * dur); t = np.arange(n) / SR
    rate = 15 * np.exp(-t / 1.3) + 3
    x = tone(95 * np.exp(-t / 1.4) + 32, ((1, 1), (2, .7), (3, .45), (5, .2)), n) * (.5 + .5 * np.tanh(3 * np.sin(2 * np.pi * np.cumsum(rate) / SR))) + .2 * band(rng, n, 300, 900, -.4)
    x = walls(lowpass(x * np.minimum(1, t / .06) * np.exp(-t / .9), 900), rng, 1.2, .3)
    save(name, x / np.abs(x).max() * .7, 2, LIZARD)

if __name__ == '__main__':
    def wanted(what): return len(sys.argv) < 2 or what in sys.argv[1:]
    if wanted('wind'): wind()
    for k, f in enumerate((220.0, 261.63, 293.66, 329.63, 196.0)):
        if wanted('ring'): ring(f'ring{k + 1}', f, 70 + k)
    for k, f in enumerate((293.66, 329.63, 246.94, 392.0)):
        if wanted('glass'): glass(f'glass{k + 1}', f, 90 + k)
    if wanted('sunback'):
        for k in range(3): rumble(f'rumble{k + 1}', 120 + k)
        for k in range(2): sigh(f'sigh{k + 1}', 130 + k)
        for k in range(3): hurt(f'hurt{k + 1}', 140 + k)
        death('death1', 150)
