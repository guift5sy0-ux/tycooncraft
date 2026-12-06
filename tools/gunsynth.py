"""TycoonCraft 총소리 합성기 (v0.43.35)
실제 총성의 층을 따로 만들어 섞음:
  1) 초음속 탄의 '딱' (N파, 0.3~1ms)            — 소총·저격·기관총
  2) 총구 폭풍: 아주 빠른 시작 + 대역별로 다르게 사라지는 잡음 (고음은 빨리, 저음은 늦게)
  3) 가슴을 치는 저음 펀치 (주파수가 내려가는 사인)
  4) 기계음: 노리쇠·슬라이드가 왕복하는 금속성 '철컥' (감쇠 사인 묶음)
  5) 주변 반사: 가까운 반사 몇 개 + 멀리 숲·언덕에서 돌아오는 메아리 + 긴 잔향
먼 소리(far)는 공기가 고음을 먹어서 저음 우르릉 + 초음속 '딱'만 남음.
python3 tools/gunsynth.py <출력 폴더>
"""
import os, subprocess, sys
import numpy as np
from scipy import signal

SR = 44100
rng = np.random.default_rng(20261206)


def t(n):
    return np.arange(n) / SR


def lp(x, hz, order=2):
    b, a = signal.butter(order, min(hz, SR * 0.45) / (SR / 2), 'low')
    return signal.lfilter(b, a, x)


def hp(x, hz, order=2):
    b, a = signal.butter(order, hz / (SR / 2), 'high')
    return signal.lfilter(b, a, x)


def bp(x, lo, hi, order=2):
    b, a = signal.butter(order, [lo / (SR / 2), min(hi, SR * 0.45) / (SR / 2)], 'band')
    return signal.lfilter(b, a, x)


def env(n, attack, tau, hold=0.0):
    tt = t(n)
    e = np.where(tt < attack, tt / max(attack, 1e-6), np.exp(-np.maximum(tt - attack - hold, 0) / tau))
    return e


def place(buf, x, at):
    i = int(at * SR)
    if i >= len(buf):
        return
    m = min(len(x), len(buf) - i)
    buf[i:i + m] += x[:m]


def nwave(ms, amp=1.0):
    n = max(8, int(ms / 1000 * SR))
    w = np.linspace(1, -1, n) * amp
    w[0] = 0
    return hp(np.concatenate([w, np.zeros(64)]), 400, 1)


def blast(dur, taus, gains, bands, attack=0.0002):
    n = int(dur * SR)
    out = np.zeros(n)
    for tau, g, (lo, hi) in zip(taus, gains, bands):
        nz = rng.standard_normal(n)
        out += bp(nz, lo, hi, 2) * env(n, attack, tau) * g
    return out


def thump(f0, f1, tau, amp, dur=0.4):
    n = int(dur * SR)
    tt = t(n)
    f = f1 + (f0 - f1) * np.exp(-tt / (tau * 0.6))
    ph = 2 * np.pi * np.cumsum(f) / SR
    return np.sin(ph) * env(n, 0.0015, tau) * amp


def clank(at_freqs, tau=0.008, amp=0.25, noise=0.9):
    n = int(0.12 * SR)
    tt = t(n)
    x = np.zeros(n)
    for f in at_freqs:
        x += np.sin(2 * np.pi * f * tt + rng.uniform(0, 6)) * np.exp(-tt / (tau * rng.uniform(0.6, 1.4)))
    x += bp(rng.standard_normal(n), 1500, 9000) * env(n, 0.0003, 0.004) * noise * 3
    return x * amp / max(1, len(at_freqs) ** 0.5)


def tail(dur, tau, cutoff, amp, delay=0.0):
    n = int(dur * SR)
    nz = lp(rng.standard_normal(n), cutoff, 4)
    e = env(n, 0.03, tau)
    x = np.zeros(int(delay * SR) + n)
    x[int(delay * SR):] = nz * e * amp
    return x


def reflections(src, dur, taps):
    out = np.zeros(int(dur * SR))
    for d, g, cut in taps:
        place(out, lp(src, cut, 2) * g, d)
    return out


def finish(x, rms_target, sat=1.6, fade=0.05):
    x = np.tanh(x * sat) / np.tanh(sat)
    x = hp(x, 28, 2)
    n = len(x)
    fn = int(fade * SR)
    x[-fn:] *= np.linspace(1, 0, fn)
    head = x[:int(0.1 * SR)]
    r = np.sqrt((head ** 2).mean()) + 1e-9
    x *= rms_target / r
    pk = np.abs(x).max()
    if pk > 0.97:
        x *= 0.97 / pk
    return x.astype(np.float32)


# ── 총 종류별 설정 ──
GUNS = {
    #           crack  blast(dur, taus(hi,mid,lo), gains)            thump(f0,f1,tau,amp)       clank freqs / at     tail(dur,tau,cut,amp)   echo   rms
    'pistol':  dict(crack=0, blast=(0.25, (0.004, 0.011, 0.03), (0.6, 1.0, 0.7)), thump=(150, 60, 0.05, 0.55), mech=([2900, 4300, 6100], 0.035, 0.22), tl=(1.1, 0.28, 1800, 0.10), echo=0.33, rms=0.24, dur=1.2),
    'smg':     dict(crack=0, blast=(0.2, (0.003, 0.009, 0.025), (0.7, 1.0, 0.6)), thump=(160, 70, 0.04, 0.45), mech=([3300, 5100], 0.03, 0.15), tl=(0.9, 0.22, 1700, 0.09), echo=0.3, rms=0.23, dur=1.0),
    'rifle':   dict(crack=0.5, blast=(0.3, (0.004, 0.013, 0.04), (0.8, 1.0, 0.85)), thump=(140, 50, 0.07, 0.7), mech=([2500, 3800, 5600], 0.03, 0.18), tl=(1.4, 0.38, 1500, 0.13), echo=0.36, rms=0.26, dur=1.5),
    'lmg':     dict(crack=0.5, blast=(0.3, (0.004, 0.012, 0.04), (0.8, 1.0, 0.9)), thump=(130, 48, 0.07, 0.75), mech=([2200, 3400], 0.028, 0.2), tl=(1.3, 0.35, 1400, 0.13), echo=0.36, rms=0.25, dur=1.4),
    'dmr':     dict(crack=0.7, blast=(0.35, (0.005, 0.016, 0.05), (0.8, 1.0, 1.0)), thump=(120, 45, 0.09, 0.85), mech=([2300, 3600, 5200], 0.04, 0.2), tl=(1.8, 0.5, 1400, 0.15), echo=0.4, rms=0.32, dur=1.9),
    'sniper':  dict(crack=1.0, blast=(0.45, (0.006, 0.02, 0.07), (0.9, 1.0, 1.1)), thump=(110, 38, 0.12, 1.0), mech=None, tl=(2.3, 0.7, 1200, 0.2), echo=0.45, rms=0.48, dur=2.4),
    'rt20':    dict(crack=1.3, blast=(0.6, (0.008, 0.03, 0.1), (1.0, 1.1, 1.3)), thump=(80, 28, 0.18, 1.3), mech=([1400, 2100], 0.06, 0.25), tl=(3.0, 0.9, 900, 0.26), echo=0.55, rms=0.52, dur=3.2),
    'shotgun': dict(crack=0, blast=(0.4, (0.006, 0.02, 0.06), (0.7, 1.1, 1.2)), thump=(100, 40, 0.1, 1.0), mech=None, tl=(1.7, 0.5, 1300, 0.18), echo=0.38, rms=0.44, dur=1.7),
    'judge':   dict(crack=0, blast=(0.35, (0.005, 0.016, 0.05), (0.7, 1.0, 1.0)), thump=(115, 45, 0.08, 0.85), mech=None, tl=(1.4, 0.4, 1500, 0.15), echo=0.35, rms=0.34, dur=1.4),
    'minigun': dict(crack=0.3, blast=(0.12, (0.003, 0.008, 0.02), (0.7, 1.0, 0.7)), thump=(150, 60, 0.03, 0.4), mech=([3000], 0.012, 0.08), tl=(0.3, 0.1, 1600, 0.05), echo=0, rms=0.12, dur=0.32),
}


def fire(g, var):
    p = GUNS[g]
    out = np.zeros(int(p['dur'] * SR))
    jit = 1 + rng.uniform(-0.08, 0.08)
    if p['crack']:
        place(out, nwave(0.35 + 0.5 * p['crack'], 1.4 * p['crack']), 0.0)
    d, taus, gains = p['blast']
    bl = blast(d, [x * jit for x in taus], gains, [(2500, 16000), (500, 4000), (60, 700)])
    place(out, bl, 0.0004)
    f0, f1, tau, amp = p['thump']
    place(out, thump(f0 * jit, f1, tau * 0.45, amp * 0.55), 0.0)
    if p['mech']:
        freqs, at, amp2 = p['mech']
        place(out, clank([f * rng.uniform(0.94, 1.06) for f in freqs], amp=amp2), at * jit)
        place(out, clank([f * 0.8 for f in freqs], tau=0.006, amp=amp2 * 0.6), at * jit + 0.03)
    dur, tt, cut, am = p['tl']
    early = reflections(bl[:int(0.08 * SR)], p['dur'], [(0.011 * jit, 0.3, 3500), (0.023, 0.2, 2500), (0.047, 0.14, 1800), (0.071, 0.1, 1400)])
    out += early
    if p['echo']:
        place(out, tail(dur, tt * jit, cut, am), 0.006)
        place(out, lp(bl[:int(0.12 * SR)], 900, 2) * 0.16, p['echo'] * rng.uniform(0.85, 1.2))   # 멀리서 돌아오는 메아리
        place(out, lp(bl[:int(0.12 * SR)], 600, 2) * 0.08, p['echo'] * 1.9 * rng.uniform(0.85, 1.15))
    return finish(out, p['rms'] * rng.uniform(0.95, 1.05))


def far(g, var, supersonic):
    dur = 2.8 if g in ('sniper', 'rt20') else 2.4
    out = np.zeros(int(dur * SR))
    if supersonic:
        place(out, hp(nwave(0.5, 0.9), 1500, 1), 0.0)   # 탄이 먼저 지나가며 '딱'
    n = int(0.6 * SR)
    boom = lp(rng.standard_normal(n), 420 if g != 'pistol' else 650, 3) * env(n, 0.012, 0.12 if g not in ('sniper', 'rt20', 'shotgun') else 0.2)
    place(out, boom * 2.2, 0.06 if supersonic else 0.0)
    place(out, thump(70, 32, 0.25, 0.5, 0.8), 0.06 if supersonic else 0.0)
    for i, (dl, gn) in enumerate([(0.35, 0.45), (0.8, 0.3), (1.3, 0.18)]):   # 골짜기를 굴러가는 우르릉
        place(out, lp(boom, 300, 2) * gn * rng.uniform(0.8, 1.2), dl * rng.uniform(0.85, 1.15))
    out += tail(dur, 0.8, 350, 0.25)
    return finish(out, 0.3 * (1.3 if g in ('sniper', 'rt20', 'shotgun') else 1.0), sat=1.2, fade=0.3)


def silenced(var):
    out = np.zeros(int(0.55 * SR))
    n = int(0.15 * SR)
    puff = lp(bp(rng.standard_normal(n), 200, 3500), 2200, 2) * env(n, 0.001, 0.018)
    place(out, puff * 1.4, 0)
    place(out, thump(180, 90, 0.02, 0.35, 0.15), 0)
    place(out, clank([3100 * rng.uniform(0.95, 1.05), 4700, 6900], tau=0.007, amp=0.45), 0.012)   # 슬라이드 철컥이 더 크게 들림
    place(out, clank([2600, 3900], tau=0.006, amp=0.3), 0.05)
    out += tail(0.55, 0.08, 1400, 0.04)
    return finish(out, 0.2, sat=1.3)


def whiz(var):
    dur = 0.2
    out = np.zeros(int(dur * SR))
    place(out, hp(nwave(0.25, 1.2), 2000, 1), 0.0)   # 초음속 '딱' (머리 옆을 지나감)
    n = int(0.15 * SR)
    tt = t(n)
    f = 2600 * np.exp(-tt / 0.05) + 700   # 도플러로 내려가는 '슉'
    ph = 2 * np.pi * np.cumsum(f) / SR
    hiss = bp(rng.standard_normal(n), 1200, 5000) * 0.35 + np.sin(ph) * 0.12
    place(out, hiss * env(n, 0.003, 0.025), 0.001)
    return finish(out, 0.3, sat=1.3, fade=0.03)


def impact(kind, var):
    dur = 0.6
    out = np.zeros(int(dur * SR))
    n = int(0.3 * SR)
    if kind == 'stone':
        place(out, hp(rng.standard_normal(n), 1800, 2) * env(n, 0.0002, 0.006) * 1.2, 0)   # 돌 깨지는 '딱'
        place(out, bp(rng.standard_normal(n), 300, 3000) * env(n, 0.001, 0.03) * 0.6, 0.002)
        for i in range(int(rng.integers(4, 9))):   # 부스러기 후드득
            m = int(0.01 * SR)
            place(out, bp(rng.standard_normal(m), 2000, 8000) * env(m, 0.0002, 0.002) * rng.uniform(0.1, 0.3), rng.uniform(0.04, 0.4))
        if var % 2 == 0:   # 도탄 '피융'
            m = int(0.35 * SR)
            tt = t(m)
            f = 3800 * np.exp(-tt / 0.25) + 1200
            place(out, np.sin(2 * np.pi * np.cumsum(f) / SR) * env(m, 0.005, 0.12) * 0.22, 0.01)
    elif kind == 'dirt':
        place(out, lp(rng.standard_normal(n), 900, 2) * env(n, 0.0008, 0.025) * 1.3, 0)   # 흙 '퍽'
        place(out, thump(140, 60, 0.03, 0.4, 0.2), 0)
        for i in range(int(rng.integers(6, 12))):   # 흙 알갱이 쏟아짐
            m = int(0.015 * SR)
            place(out, bp(rng.standard_normal(m), 800, 5000) * env(m, 0.001, 0.004) * rng.uniform(0.05, 0.18), rng.uniform(0.05, 0.45))
    else:   # metal
        place(out, hp(rng.standard_normal(n), 2500, 2) * env(n, 0.0002, 0.004) * 1.0, 0)
        m = int(0.6 * SR)
        place(out, clank([1900 * rng.uniform(0.9, 1.1), 3150, 4870, 7020], tau=0.12, amp=1.0, noise=0.2)[:m] if False else
              sum(np.sin(2 * np.pi * f * t(m) + rng.uniform(0, 6)) * np.exp(-t(m) / (0.09 * rng.uniform(0.7, 1.4))) for f in [1900 * rng.uniform(0.9, 1.1), 3150, 4870, 7020]) * 0.18, 0.001)
    return finish(out, 0.25, sat=1.3, fade=0.08)


def write(path, x):
    tmp = path + '.wav'
    from scipy.io import wavfile
    wavfile.write(tmp, SR, (x * 32767).astype(np.int16))
    subprocess.run(['ffmpeg', '-v', 'quiet', '-y', '-i', tmp, '-c:a', 'libvorbis', '-q:a', '6', path], check=True)
    os.remove(tmp)


# ── v0.43.36 묵직한 총성: 시간-주파수 틀(대역 세기표)대로 잡음을 빚어 만듦 ──
# 실제 근거리 총성을 분석한 대역별 세기(dB): 저음(20~200Hz)이 가장 세고, 중음(500~1500)이 0.1초 넘게 우르릉 버티며,
# 고음은 생각보다 약하고 빨리 사라짐. 0.5초쯤 중음 메아리.
BANDS = [20, 80, 200, 500, 1500, 4000, 9000, 16000]          # 대역 경계 (세기는 각 대역 가운데 값)
SEGS = [0.0, 0.03, 0.08, 0.15, 0.30, 0.50, 0.60, 0.9]          # 시간 구간 시작점
LEVELS = np.array([                                              # [구간][대역] dB
    [-21, -22, -28, -36, -44, -46, -50],
    [-23, -24, -26, -31, -40, -42, -48],
    [-27, -28, -29, -30, -40, -44, -53],
    [-35, -36, -38, -40, -48, -57, -69],
    [-44, -45, -50, -51, -62, -80, -98],
    [-49, -51, -52, -45, -59, -79, -97],
    [-60, -62, -64, -62, -75, -95, -110],
    [-80, -80, -80, -80, -90, -110, -120]], dtype=float)


def heavy(stretch, bass_db, mid_db, hi_db, dur, seed_shift=0.0):
    """시간을 stretch 배로 늘리고 저·중·고음을 더하고 뺀 묵직한 총성 몸통"""
    n = int(dur * SR)
    nper, hop = 1024, 256
    nz = rng.standard_normal(n + nper)
    f, tt, Z = signal.stft(nz, SR, nperseg=nper, noverlap=nper - hop)
    centers = np.sqrt(np.array(BANDS[:-1]) * np.array(BANDS[1:]))
    lf = np.log10(np.maximum(f, 15))
    lvl = LEVELS.copy()
    lvl[:, 0:2] += bass_db
    lvl[:, 2:4] += mid_db
    lvl[:, 4:7] += hi_db
    seg_t = np.array(SEGS) * stretch
    gain = np.zeros((len(f), len(tt)))
    for j, tm in enumerate(tt):
        k = np.interp(tm, seg_t, np.arange(len(SEGS)))
        k0 = int(min(np.floor(k), len(SEGS) - 2)); w = k - k0
        row = lvl[k0] * (1 - w) + lvl[k0 + 1] * w
        gain[:, j] = np.interp(lf, np.log10(centers), row, left=row[0] - 6, right=row[-1] - 20)
    g = 10 ** (gain / 20)
    # 시작 순간(첫 몇 ms)이 뭉개지지 않게: 첫 프레임 직전은 0
    _, y = signal.istft(Z * g, SR, nperseg=nper, noverlap=nper - hop)
    y = y[:n]
    att = np.clip(t(n) / 0.0008, 0, 1)
    return y * att


def pressure(f0=38, amp=1.0, at=0.0):
    """폭풍이 몸을 치는 큰 저음 압력파: 한두 번 크게 출렁"""
    n = int(0.12 * SR)
    tt = t(n)
    w = np.sin(2 * np.pi * f0 * tt) * np.exp(-tt / (1.4 / f0))
    return w * amp


HEAVY = {   # stretch, bass, mid, hi, 길이, 압력파(Hz, 세기), 초음속 딱, 기계음(주파수들, 시각, 세기), 메아리 시각, 목표 크기
    'pistol':  (0.75, -3, 0, -1, 1.0, (48, 0.6), 0.0, ([3000, 4500], 0.04, 0.10), 0.42, 0.30),
    'smg':     (0.65, -4, 0, 0, 0.8, (52, 0.5), 0.0, ([3400], 0.03, 0.08), 0.38, 0.28),
    'rifle':   (1.0, 0, 0, 1, 1.3, (40, 0.8), 0.7, ([2600, 3800], 0.05, 0.08), 0.50, 0.33),
    'lmg':     (0.95, 1, 0, 0, 1.2, (40, 0.8), 0.6, ([2300], 0.045, 0.07), 0.48, 0.32),
    'dmr':     (1.2, 2, 0, 1, 1.6, (36, 0.9), 0.9, ([2400, 3600], 0.06, 0.08), 0.55, 0.36),
    'sniper':  (1.5, 4, 1, 1, 2.2, (32, 1.1), 1.2, None, 0.62, 0.40),
    'rt20':    (1.9, 6, 2, 0, 2.8, (26, 1.4), 1.4, ([1400], 0.08, 0.1), 0.72, 0.42),
    'shotgun': (1.3, 5, 1, -2, 1.7, (34, 1.2), 0.0, None, 0.55, 0.40),
    'judge':   (1.05, 3, 0, -1, 1.3, (40, 0.9), 0.0, None, 0.48, 0.36),
    'minigun': (0.35, -1, 0, 0, 0.32, (50, 0.5), 0.4, None, 0, 0.30),
}


def loud(x, rms_target, drive=2.6):
    """묵직하고 크게: 세게 몰아붙여(포화) 빽빽하게 만든 뒤 꼭대기를 맞춤"""
    x = hp(x, 22, 2)
    x = x / (np.abs(x).max() + 1e-9)
    x = np.tanh(x * drive) / np.tanh(drive)
    head = x[:int(0.15 * SR)]
    x *= rms_target / (np.sqrt((head ** 2).mean()) + 1e-9)
    # 간단한 리미터: 0.98 넘는 곳만 부드럽게 눌러 줌
    x = np.where(np.abs(x) > 0.85, np.sign(x) * (0.85 + 0.13 * np.tanh((np.abs(x) - 0.85) / 0.13)), x)
    return x


def fire2(g, var):
    st, bass, mid, hi, dur, (pf, pa), crack, mech, echo, rms = HEAVY[g]
    jit = 1 + rng.uniform(-0.07, 0.07)
    out = heavy(st * jit, bass + rng.uniform(-1, 1), mid, hi + rng.uniform(-1, 1), dur)
    out = out / (np.abs(out).max() + 1e-9)
    place(out, pressure(pf * rng.uniform(0.92, 1.08), pa), 0.004)
    place(out, pressure(pf * 1.3, pa * 0.45), 0.03 * st)          # 두 번째 출렁 (가까운 반사)
    for k in range(int(rng.integers(2, 5))):                       # 초반 0.15초 안에 겹쳐 오는 반사 '쾅쾅'
        m = int(0.02 * SR)
        burst = bp(rng.standard_normal(m), 150, 3000) * env(m, 0.0005, 0.006)
        place(out, burst * rng.uniform(0.25, 0.5), rng.uniform(0.025, 0.14) * st)
    if crack:
        place(out, nwave(0.4 + 0.4 * crack, 1.1 * crack), 0.0)
    if mech:
        freqs, at, amp = mech
        place(out, clank([f * rng.uniform(0.95, 1.05) for f in freqs], amp=amp * 3), at * jit)
    if echo:
        src = out[:int(0.12 * SR)].copy()
        place(out, lp(src, 1200, 2) * 0.22, echo * rng.uniform(0.9, 1.15))
        place(out, lp(src, 700, 2) * 0.1, echo * 1.8 * rng.uniform(0.9, 1.1))
    x = loud(out, rms)
    fn = int(0.05 * SR)
    x[-fn:] *= np.linspace(1, 0, fn)
    return x.astype(np.float32)


def far2(g, var, supersonic):
    dur = 3.0 if g in ('sniper', 'rt20', 'shotgun') else 2.5
    st = {'pistol': 1.4, 'smg': 1.3, 'rifle': 1.8, 'shotgun': 2.0, 'sniper': 2.2, 'rt20': 2.6}[g]
    out = heavy(st, 6, -2, -30, dur)   # 먼 곳: 고음은 공기가 다 먹음
    out = out / (np.abs(out).max() + 1e-9)
    d0 = 0.05 if supersonic else 0.0
    out = np.concatenate([np.zeros(int(d0 * SR)), out])[:int(dur * SR)]
    if supersonic:
        place(out, hp(nwave(0.5, 0.7), 1500, 1), 0.0)
    src = out[:int(0.4 * SR)].copy()
    for dl, gn in [(0.45, 0.45), (0.95, 0.28), (1.5, 0.16)]:
        place(out, lp(src, 400, 2) * gn * rng.uniform(0.8, 1.2), dl * rng.uniform(0.85, 1.15))
    x = loud(out, 0.24, drive=1.8)
    fn = int(0.3 * SR)
    x[-fn:] *= np.linspace(1, 0, fn)
    return x.astype(np.float32)


if __name__ == '__main__':
    out = sys.argv[1]
    for g in HEAVY:
        for v in range(1, 5):
            write(f'{out}/{g}_fire_{v}.ogg', fire2(g, v))
    for g in ['pistol', 'smg', 'rifle', 'shotgun', 'sniper', 'rt20']:
        for v in range(1, 3):
            write(f'{out}/{g}_far_{v}.ogg', far2(g, v, g in ('rifle', 'sniper', 'rt20')))
    for v in range(1, 4):
        write(f'{out}/silenced_fire_{v}.ogg', silenced(v))
        write(f'{out}/bullet_whiz_{v}.ogg', whiz(v))
    for k in ['stone', 'dirt', 'metal']:
        for v in range(1, 3):
            write(f'{out}/bullet_impact_{k}_{v}.ogg', impact(k, v))
    print('ok')
