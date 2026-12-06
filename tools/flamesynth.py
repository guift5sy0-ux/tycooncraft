# v0.43.41 화염방사기 소리: 이어서 반복되는 분사음(loop) + 점화 + 밸브 잠김
# 연소 소음은 100~500 Hz 에 몰린 넓은 대역 굉음이 난류로 출렁이고, 노즐의 고압 분사 쉿 소리와 탁탁 튀는 소리가 섞인다.
import numpy as np, subprocess, os, sys
from scipy.signal import butter, sosfilt, sosfiltfilt

SR = 44100
rng = np.random.default_rng(4341)
OUT = sys.argv[1] if len(sys.argv) > 1 else 'src/main/resources/assets/tycooncraft/sounds/gun'


def band(x, lo, hi, order=4):
    if lo <= 0:
        sos = butter(order, hi, 'lowpass', fs=SR, output='sos')
    elif hi >= SR / 2:
        sos = butter(order, lo, 'highpass', fs=SR, output='sos')
    else:
        sos = butter(order, [lo, hi], 'bandpass', fs=SR, output='sos')
    return sosfilt(sos, x)


def smooth_noise(n, rate_hz):
    """천천히 출렁이는 0 근처 값 (난류 세기 변화)"""
    k = max(2, int(n * rate_hz / SR) + 3)
    pts = rng.standard_normal(k)
    xs = np.linspace(0, k - 1, n)
    i = np.floor(xs).astype(int)
    f = xs - i
    f = f * f * (3 - 2 * f)
    i2 = np.minimum(i + 1, k - 1)
    return pts[i] * (1 - f) + pts[i2] * f


def crackles(n, per_sec, gain):
    out = np.zeros(n)
    count = int(n / SR * per_sec)
    for _ in range(count):
        at = rng.integers(0, n - 2000)
        L = rng.integers(60, 600)
        burst = rng.standard_normal(L) * np.exp(-np.arange(L) / (L / 5))
        out[at:at + L] += burst * gain * (0.3 + rng.random())
    return band(out, 900, 9000, 2)


def roar(n):
    w = rng.standard_normal(n)
    low = band(w, 45, 260) * 1.0                     # 깊은 웅웅 (연소)
    mid = band(rng.standard_normal(n), 220, 1400) * 0.55   # 화르르 몸통
    hiss = band(rng.standard_normal(n), 2500, 11000) * 0.16  # 노즐 고압 분사
    t1 = 1 + 0.35 * smooth_noise(n, 9)    # 난류 출렁임 (빠름)
    t2 = 1 + 0.25 * smooth_noise(n, 2.5)  # 느린 숨
    t3 = 1 + 0.5 * smooth_noise(n, 22)
    x = low * t1 * t2 + mid * t3 * t2 + hiss * (1 + 0.2 * smooth_noise(n, 30))
    x += crackles(n, 26, 0.9)
    return x


def norm(x, peak=0.89):
    return x / (np.max(np.abs(x)) + 1e-9) * peak


def soft(x, drive=1.6):
    return np.tanh(x * drive) / np.tanh(drive)


def save(name, x):
    tmp = '/tmp/' + name + '.wav'
    import wave
    d = (np.clip(x, -1, 1) * 32767).astype('<i2')
    with wave.open(tmp, 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes(d.tobytes())
    subprocess.run(['ffmpeg', '-v', 'quiet', '-y', '-i', tmp, '-c:a', 'libvorbis', '-q:a', '6', os.path.join(OUT, name + '.ogg')], check=True)
    print(name, round(len(x) / SR, 2), 's')


# ── 반복 분사음: 끝과 처음을 겹쳐 이음매 없이 ──
for v in (1, 2):
    L = int(SR * 3.0)
    X = int(SR * 0.4)
    x = roar(L + X)
    fade = np.linspace(0, 1, X)
    fade = np.sin(fade * np.pi / 2)
    y = x[:L].copy()
    y[:X] = x[:X] * fade + x[L:L + X] * np.cos(np.linspace(0, 1, X) * np.pi / 2)
    y = soft(norm(y, 1.0), 1.3)
    save('flame_loop_%d' % v, norm(y, 0.9))

# ── 점화: 파일럿 딸깍 + 가스가 확 붙는 "후웅" + 굉음으로 이어짐 ──
for v in (1, 2):
    L = int(SR * 0.9)
    t = np.arange(L) / SR
    click = np.zeros(L)
    c0 = int(SR * 0.005)
    click[c0:c0 + 300] = band(rng.standard_normal(300), 1500, 9000) * np.exp(-np.arange(300) / 40)
    a = 0.012 + 0.006 * v
    env = np.clip((t - a) / 0.07, 0, 1) ** 1.5
    whoomp = band(rng.standard_normal(L), 35, 180) * np.exp(-np.maximum(t - a, 0) / 0.18) * (t > a) * 2.2   # 공기 밀려나는 쿵
    body = roar(L) * env
    tail = np.where(t > 0.55, 1 - (t - 0.55) / 0.35, 1.0)
    y = click * 1.6 + whoomp + body * tail
    save('flame_ignite_%d' % v, norm(soft(norm(y, 1.0), 1.5), 0.92))

# ── 끝: 밸브 잠기고 남은 불이 "푸슉" 꺼지며 짧은 쉿 ──
for v in (1, 2):
    L = int(SR * 0.6)
    t = np.arange(L) / SR
    body = roar(L) * np.exp(-t / (0.07 + 0.02 * v))
    puff = band(rng.standard_normal(L), 60, 400) * np.exp(-t / 0.12) * 0.8
    hiss = band(rng.standard_normal(L), 3000, 10000) * np.exp(-np.maximum(t - 0.04, 0) / 0.18) * 0.25 * (t > 0.04)
    clk = np.zeros(L)
    c0 = int(SR * 0.03)
    clk[c0:c0 + 250] = band(rng.standard_normal(250), 800, 5000) * np.exp(-np.arange(250) / 35) * 0.9
    y = body + puff + hiss + clk
    save('flame_end_%d' % v, norm(soft(norm(y, 1.0), 1.3), 0.8))
