# v0.43.48 의료품 소리: 붕대 감기(천 스치는 소리 + 찍 찢기), 구급상자(지퍼 + 딸깍 + 부스럭), 진통제(알약 달그락 + 꿀꺽)
import numpy as np, subprocess, os, wave
from scipy.signal import butter, sosfilt
SR = 44100
rng = np.random.default_rng(4348)
OUT = 'src/main/resources/assets/tycooncraft/sounds/med'
os.makedirs(OUT, exist_ok=True)

def band(x, lo, hi, o=4):
    sos = butter(o, [lo, hi], 'bandpass', fs=SR, output='sos') if lo > 0 else butter(o, hi, 'lowpass', fs=SR, output='sos')
    return sosfilt(sos, x)

def env(n, a, r):
    t = np.arange(n) / SR
    return np.minimum(1, t / max(a, 1e-4)) * np.exp(-t / r)

def save(name, x, peak=0.8):
    x = x / (np.max(np.abs(x)) + 1e-9) * peak
    tmp = '/tmp/' + name + '.wav'
    with wave.open(tmp, 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((np.clip(x, -1, 1) * 32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg', '-v', 'quiet', '-y', '-i', tmp, '-c:a', 'libvorbis', '-q:a', '5', os.path.join(OUT, name + '.ogg')], check=True)
    print(name, round(len(x) / SR, 2))

def rustle(n, density, lo=1500, hi=9000):
    out = np.zeros(n)
    for _ in range(int(n / SR * density)):
        at = rng.integers(0, n - 3000); L = rng.integers(300, 2500)
        out[at:at + L] += rng.standard_normal(L) * env(L, 0.002, L / SR / 4) * (0.3 + rng.random())
    return band(out, lo, hi)

# 붕대: 2초. 천을 감는 스침이 0.7초마다 한 바퀴씩 + 처음 찍 찢는 소리
n = int(SR * 2.0); t = np.arange(n) / SR
wrap = rustle(n, 60) * (0.6 + 0.4 * np.sin(2 * np.pi * t / 0.7) ** 2)
rip = np.zeros(n); L = int(SR * 0.22)
rip[:L] = band(rng.standard_normal(L), 900, 6000) * env(L, 0.01, 0.08) * (1 + 0.8 * np.sign(np.sin(2 * np.pi * 90 * np.arange(L) / SR)))
save('bandage', wrap + rip * 1.4)

# 구급상자: 지퍼(빠른 딸깍 연속) 0.5초 + 뚜껑 딸깍 + 뒤적임
n = int(SR * 1.6); out = np.zeros(n)
zl = int(SR * 0.5)
for i, at in enumerate(np.cumsum(rng.integers(int(SR * 0.006), int(SR * 0.012), 70))):
    if at + 200 >= zl: break
    out[at:at + 200] += rng.standard_normal(200) * env(200, 0.0002, 0.0012)
out[:zl] = band(out[:zl], 1800, 9000) * 1.3
c = int(SR * 0.6)
out[c:c + 600] += band(rng.standard_normal(600), 600, 5000) * env(600, 0.0003, 0.004) * 3
out[c + 1200:c + 1500] += band(rng.standard_normal(300), 1200, 6000) * env(300, 0.0002, 0.003) * 2
out += np.concatenate([np.zeros(int(SR * 0.7)), rustle(n - int(SR * 0.7), 25, 800, 6000)]) * 0.8
save('medkit', out)

# 진통제: 뚜껑 돌림 + 알약 달그락 + 꿀꺽
n = int(SR * 1.2); out = np.zeros(n)
for at in rng.integers(int(SR * 0.1), int(SR * 0.75), 26):   # 알약이 플라스틱 통에 부딪힘
    L = 260; f = rng.uniform(2500, 4500)
    out[at:at + L] += np.sin(2 * np.pi * f * np.arange(L) / SR) * env(L, 0.0002, 0.004) * (0.4 + rng.random())
cap = int(SR * 0.02); out[cap:cap + 2200] += band(rng.standard_normal(2200), 700, 4000) * env(2200, 0.002, 0.02) * 0.8
g = int(SR * 0.9); L = int(SR * 0.18); tt = np.arange(L) / SR
out[g:g + L] += np.sin(2 * np.pi * (180 - 300 * tt) * tt) * env(L, 0.01, 0.05) * 0.9 + band(rng.standard_normal(L), 100, 900) * env(L, 0.005, 0.04) * 0.6
save('pills', out)

# ── v0.43.48 부목: 벨크로 찍찍 두 번 + 띠 조이는 소리 ──
n = int(SR * 1.8); out = np.zeros(n)
for at in (0.15, 0.9):
    a = int(SR * at); L = int(SR * 0.32)
    rip = np.zeros(L)
    pos = 0
    while pos < L - 120:   # 벨크로: 작은 딱딱 소리가 빠르게 이어짐
        rip[pos:pos + 120] += rng.standard_normal(120) * env(120, 0.0002, 0.0015) * (0.5 + rng.random())
        pos += rng.integers(40, 110)
    out[a:a + L] += band(rip, 1200, 9000) * np.linspace(1, 0.5, L)
for at in (0.6, 1.45):   # 조임: 천 스침 + 플라스틱 버클 딸깍
    a = int(SR * at); L = int(SR * 0.2)
    out[a:a + L] += band(rng.standard_normal(L), 500, 4000) * env(L, 0.02, 0.06) * 0.5
    out[a + L - 300:a + L] += band(rng.standard_normal(300), 1500, 7000) * env(300, 0.0002, 0.003) * 1.5
save('splint', out)

# ── 전기톱 (2행정 엔진) ──
SAW = 'src/main/resources/assets/tycooncraft/sounds/chainsaw'
os.makedirs(SAW, exist_ok=True)


def engine(n, rpm_hz, rough=0.15):
    """폭발 펄스열 + 배기 공명 + 체인 쉿 소리. rpm_hz 는 초당 폭발 수 (배열 가능)"""
    rpm = np.broadcast_to(np.asarray(rpm_hz, dtype=float), (n,))
    ph = np.cumsum(rpm / SR)
    out = np.zeros(n)
    k = np.floor(ph).astype(int)
    starts = np.flatnonzero(np.diff(k, prepend=k[0]) > 0)
    for s in starts:
        L = min(int(SR / max(rpm[s], 1) * 1.2), n - s)
        if L <= 8: continue
        t = np.arange(L) / SR
        amp = 1 + rough * rng.standard_normal()
        out[s:s + L] += amp * (np.exp(-t / 0.004) * np.sin(2 * np.pi * 95 * t) + 0.6 * band(rng.standard_normal(L), 300, 2500) * np.exp(-t / 0.003))
    body = band(out, 60, 3500, 2)
    whine = band(rng.standard_normal(n), 2500, 8000) * 0.08 * (rpm / 150)
    return body + whine


def save_to(dirn, name, x, peak=0.85):
    global OUT
    o = OUT; OUT = dirn; save(name, x, peak); OUT = o


# 시동: 줄 당김 두 번(쉭) + 털털 + 걸림 → 공회전으로
n = int(SR * 1.8); out = np.zeros(n)
for at, L in ((0.0, 0.28), (0.45, 0.3)):
    a = int(SR * at); m = int(SR * L)
    t = np.arange(m) / SR
    out[a:a + m] += band(rng.standard_normal(m), 400, 3000) * np.sin(np.pi * t / L) * 0.7
    out[a:a + m] += np.sin(2 * np.pi * (60 + 300 * t / L) * t) * np.sin(np.pi * t / L) * 0.3   # 플라이휠 돌아가는 웅
c = int(SR * 0.8)
rpm = np.concatenate([np.linspace(18, 60, int(SR * 0.4)), np.full(n - c - int(SR * 0.4), 48.0)])
out[c:] += engine(n - c, rpm, 0.4) * np.minimum(1, np.arange(n - c) / (SR * 0.05))
save_to(SAW, 'start', out)

# 공회전 반복 (이음매 없이): 48 Hz 폭발, 돌기 따라 약간 출렁
L = int(SR * 2.0); X = int(SR * 0.25)
x = engine(L + X, 48 + 2 * np.sin(np.linspace(0, 6 * np.pi, L + X)), 0.12)
y = x[:L].copy(); f = np.linspace(0, 1, X)
y[:X] = x[:X] * f + x[L:L + X] * (1 - f)
save_to(SAW, 'run', y, 0.8)

# 끄기: 회전 떨어지며 털털 멈춤
n = int(SR * 0.9)
rpm = np.maximum(4, 48 * np.exp(-np.arange(n) / (SR * 0.25)))
save_to(SAW, 'stop', engine(n, rpm, 0.5) * np.exp(-np.arange(n) / (SR * 0.35)), 0.7)

# 톱질: 걸려서 회전이 떨어진 엔진 + 날이 파고드는 거친 소리
n = int(SR * 0.6)
rpm = 110 - 40 * np.sin(np.linspace(0, np.pi, n))
cut = engine(n, rpm, 0.3) + band(rng.standard_normal(n), 700, 6000) * 0.5 * (0.6 + 0.4 * np.abs(np.sin(np.linspace(0, 40, n))))
save_to(SAW, 'cut', cut * np.minimum(1, np.arange(n) / (SR * 0.02)) * np.minimum(1, (n - np.arange(n)) / (SR * 0.08)), 0.8)
