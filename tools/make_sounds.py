#!/usr/bin/env python3
"""Synthesize tiny WAV sound effects (stdlib only) into app/src/main/res/raw/."""
import math, os, struct, wave

RATE = 22050
OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                   "app/src/main/res/raw")
os.makedirs(OUT, exist_ok=True)


def write(name, samples):
    path = os.path.join(OUT, name)
    with wave.open(path, "w") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        frames = b"".join(
            struct.pack("<h", int(max(-1, min(1, s)) * 32767)) for s in samples)
        w.writeframes(frames)
    print("wrote", path, len(samples), "samples")


def sine(freq, dur, vol=0.8, decay=6.0):
    n = int(RATE * dur)
    return [vol * math.exp(-decay * t / dur) * math.sin(2 * math.pi * freq * t)
            for t in (i / RATE for i in range(n))]


def noise(dur, vol=0.5, decay=8.0, seed=7):
    import random
    rnd = random.Random(seed)
    n = int(RATE * dur)
    return [vol * math.exp(-decay * t / dur) * rnd.uniform(-1, 1)
            for t in (i / RATE for i in range(n))]


def click():
    # short UI blip: tone + tiny noise tick
    return [a + b for a, b in zip(sine(1500, 0.04, 0.7, 14),
                                   noise(0.04, 0.25, 14, seed=1))]


def dice():
    # dice rattle: several noise bursts with random gaps
    out = []
    for k, (bd, gap, v) in enumerate([(0.03, 0.02, 0.8), (0.025, 0.015, 0.7),
                                      (0.03, 0.02, 0.6), (0.02, 0.03, 0.5),
                                      (0.035, 0.02, 0.45), (0.03, 0.0, 0.4)]):
        out += noise(bd, v, 6, seed=10 + k)
        out += [0.0] * int(RATE * gap)
    return out[:int(RATE * 0.28)]


def move():
    # token "pok" tap: quick low-mid tone with noise transient
    n = int(RATE * 0.07)
    tone = sine(520, 0.07, 0.8, 18)
    tr = noise(0.07, 0.3, 20, seed=3)
    return [a + b for a, b in zip(tone, tr)]


def capture():
    # descending whoosh + final thud
    n = int(RATE * 0.35)
    out = []
    for i in range(n):
        t = i / RATE
        f = 900 - 650 * (t / 0.35)
        out.append(0.75 * math.exp(-4 * t) * math.sin(2 * math.pi * f * t))
    # thud
    thud = [s * 0.9 for s in sine(140, 0.12, 0.9, 10)]
    out += thud
    return out


def win():
    # rising fanfare: C5 E5 G5 C6 then sustained C6+E6 chord
    notes = [523.25, 659.25, 783.99, 1046.5]
    out = []
    for f in notes:
        out += sine(f, 0.14, 0.8, 5)
        out += [0.0] * int(RATE * 0.02)
    out += sine(1046.5, 0.6, 0.7, 2.5)
    out += [s * 0.6 for s in sine(1318.5, 0.6, 0.7, 2.5)]
    return out


def ladder():
    # rising climb: quick ascending steps
    out = []
    for k in range(6):
        f = 400 * (1.25 ** k)
        out += sine(f, 0.06, 0.7, 8)
    return out


def snake():
    # descending slide with wobble
    n = int(RATE * 0.5)
    out = []
    for i in range(n):
        t = i / RATE
        f = 700 - 520 * (t / 0.5) + 40 * math.sin(2 * math.pi * 8 * t)
        out.append(0.7 * math.exp(-3 * t) * math.sin(2 * math.pi * f * t))
    return out


write("click.wav", click())
write("dice.wav", dice())
write("move.wav", move())
write("capture.wav", capture())
write("win.wav", win())
write("ladder.wav", ladder())
write("snake.wav", snake())
print("SOUNDS_DONE")