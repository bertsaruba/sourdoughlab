"""Synthesises res/raw/gong.wav (a soft singing-bowl style gong). Run: python3 tools/make_gong.py"""
import math, struct, wave, os

RATE, SECONDS = 44100, 7.0
# (frequency ratio, amplitude, decay time constant in s) - inharmonic bowl partials
PARTIALS = [(1.00, 1.00, 2.6), (2.71, 0.55, 1.7), (5.15, 0.30, 1.0), (8.12, 0.14, 0.6), (11.6, 0.07, 0.35)]
BASE = 196.0  # G3

n = int(RATE * SECONDS)
samples = []
for i in range(n):
    t = i / RATE
    v = 0.0
    for ratio, amp, tau in PARTIALS:
        f = BASE * ratio
        beat = 1.0 + 0.25 * math.sin(2 * math.pi * 0.9 * t)  # slow shimmer
        v += amp * math.exp(-t / tau) * (math.sin(2 * math.pi * f * t) + 0.5 * math.sin(2 * math.pi * (f * 1.004) * t)) * beat
    attack = min(1.0, t / 0.004)
    tail = min(1.0, (SECONDS - t) / 0.5)
    samples.append(v * attack * tail)
peak = max(abs(s) for s in samples)
out = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "raw", "gong.wav")
with wave.open(out, "wb") as w:
    w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE)
    w.writeframes(b"".join(struct.pack("<h", int(s / peak * 0.85 * 32767)) for s in samples))
