# v0.43.50 스프레이 소리: 캔 흔드는 구슬 딸그락 2번 + 칙— 분사(고역 잡음, 끝에서 압 빠짐) / 다 칠하면 뚜껑 딸깍
import numpy as np, subprocess, os, wave
from scipy.signal import butter, sosfilt
SR = 44100
rng = np.random.default_rng(4350)
OUT = 'src/main/resources/assets/tycooncraft/sounds/gear'
os.makedirs(OUT, exist_ok=True)

def band(x, lo, hi, o=4):
    return sosfilt(butter(o, [lo, hi], 'bandpass', fs=SR, output='sos'), x)

def save(name, x, peak=0.8):
    x = x / (np.max(np.abs(x)) + 1e-9) * peak
    tmp = '/tmp/' + name + '.wav'
    with wave.open(tmp, 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((np.clip(x, -1, 1) * 32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg', '-v', 'quiet', '-y', '-i', tmp, '-c:a', 'libvorbis', '-q:a', '5', os.path.join(OUT, name + '.ogg')], check=True)
    print(name, round(len(x) / SR, 2))

def rattle(n):   # 캔 속 교반 구슬: 짧은 금속성 딸깍 여러 번
    x = np.zeros(n)
    t = np.arange(int(0.03 * SR)) / SR
    for k in range(7):
        at = int((0.02 + k * 0.045 + rng.uniform(-0.008, 0.008)) * SR)
        f = rng.uniform(2600, 3400)
        click = np.sin(2 * np.pi * f * t) * np.exp(-t / 0.004) + 0.5 * np.sin(2 * np.pi * f * 1.7 * t) * np.exp(-t / 0.003)
        if at + len(t) < n:
            x[at:at + len(t)] += click * rng.uniform(0.6, 1.0)
    return x

n = int(1.55 * SR)
x = np.zeros(n)
r = rattle(int(0.36 * SR))
x[:len(r)] += r * 0.9
s0 = int(0.42 * SR)
m = n - s0
tt = np.arange(m) / SR
hiss = band(rng.standard_normal(m), 3500, 14000) + 0.35 * band(rng.standard_normal(m), 900, 3000)
envl = np.minimum(1, tt / 0.03) * (1 - 0.25 * tt / tt[-1]) * np.minimum(1, (tt[-1] - tt) / 0.06)
flutter = 1 + 0.06 * np.sin(2 * np.pi * 23 * tt)
x[s0:] += hiss * envl * flutter * 0.55
save('spray', x, 0.7)

n = int(0.25 * SR)
t = np.arange(n) / SR
cap = band(rng.standard_normal(n), 1500, 6000) * np.exp(-t / 0.012)
cap[int(0.09 * SR):] += (band(rng.standard_normal(n - int(0.09 * SR)), 2000, 7000) * np.exp(-t[:n - int(0.09 * SR)] / 0.008)) * 0.8
save('spray_done', cap, 0.6)
