#!/usr/bin/env python3
"""Writes the mod's placeholder sounds: plain synthesized tones and noise, mono Ogg Vorbis.

Needs ffmpeg with libvorbis on the path. Run from anywhere; it overwrites the files in
src/main/resources/assets/eldritchhorror/sounds.
The kraken's are recordings, listed in CREDITS.md, and not made here.
"""

import math
import random
import struct
import subprocess
from pathlib import Path

RATE = 44100
OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/eldritchhorror/sounds"


def sine(phase):
    return math.sin(2 * math.pi * phase)


def low_pass(samples, cutoff):
    """Dulls everything above the cutoff frequency, in hertz."""
    keep = math.exp(-2 * math.pi * cutoff / RATE)
    out, last = [], 0.0
    for sample in samples:
        last = sample + keep * (last - sample)
        out.append(last)
    return out


def noise(rng, seconds):
    return [rng.uniform(-1, 1) for _ in range(int(seconds * RATE))]


def whisper(rng):
    """Breathy noise in uneven syllables."""
    hiss = noise(rng, 2.0)
    dull = low_pass(hiss, 1500)
    duller = low_pass(hiss, 5000)
    return [(b - a) * max(0, sine(1.7 * t) * sine(4.3 * t + 0.1)) ** 0.7
            for t, a, b in timed(dull, duller)]


def footsteps(rng):
    """Four dull thuds."""
    thuds = low_pass(noise(rng, 2.2), 220)
    return [thud * math.exp(-28 * (t % 0.55)) for t, thud in timed(thuds)]


def screech(rng, seconds, pitch, cutoff):
    """A harsh wail that rises, wavers and falls."""
    phase = 0.0
    wail = []
    for t, rough in timed(noise(rng, seconds)):
        phase += pitch * (0.7 + 0.6 * math.sin(math.pi * t / seconds) + 0.06 * sine(13 * t)) / RATE
        wail.append(0.6 * sine(phase + 0.35 * sine(1.51 * phase)) + 0.3 * sine(2.03 * phase) + 0.25 * rough)
    return low_pass(wail, cutoff)


def drone(rng):
    """Low notes slightly out of tune with each other."""
    return [sine(55 * t) + 0.8 * sine(58.3 * t) + 0.5 * sine(82 * t) + 0.3 * sine(110.7 * t)
            for t, _ in timed(range(4 * RATE))]


def croak(rng, seconds, pitch, rise, cutoff):
    """A throat full of water: a low note broken up into slow pulses, with bubbles in it."""
    phase = pulse = 0.0
    sound = []
    for t, wet in timed(low_pass(noise(rng, seconds), 700)):
        share = t / seconds
        bend = 1 + rise * math.sin(math.pi * share)
        phase += pitch * bend / RATE
        pulse += (26 - 12 * share) * bend / RATE
        throat = math.exp(-5 * (pulse % 1))
        voice = sine(phase + 0.5 * sine(0.5 * phase)) + 0.5 * sine(2.02 * phase) + 0.3 * sine(3.97 * phase)
        bubbles = 0.3 * sine(7 * phase + 2 * sine(9 * t)) * max(0, sine(5.3 * t)) ** 4
        sound.append((throat * (voice + 2.5 * wet) + bubbles * throat) * math.sin(math.pi * share) ** 0.5)
    return low_pass(sound, cutoff)


def timed(*tracks):
    for i, values in enumerate(zip(*tracks)):
        yield (i / RATE, *values)


def write(name, samples, peak):
    fade = int(0.08 * RATE)
    last = len(samples) - 1
    faded = [s * min(1, i / fade, (last - i) / fade) for i, s in enumerate(samples)]
    scale = peak * 32767 / max(abs(s) for s in faded)
    pcm = struct.pack(f"<{len(faded)}h", *(round(s * scale) for s in faded))
    subprocess.run(
        ["ffmpeg", "-loglevel", "error", "-y", "-f", "s16le", "-ar", str(RATE), "-ac", "1", "-i", "-",
         "-c:a", "libvorbis", "-q:a", "2", "-fflags", "+bitexact", "-flags:a", "+bitexact",
         str(OUT / f"{name}.ogg")],
        input=pcm, check=True)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    rng = random.Random(1)
    write("whisper", whisper(rng), 0.5)
    write("false_footsteps", footsteps(rng), 0.7)
    write("screech_far", screech(rng, 3.0, 620, 900), 0.6)
    write("screech_near", screech(rng, 2.0, 780, 6000), 0.9)
    write("omen_drone", drone(rng), 0.7)
    write("deep_one_croak", croak(rng, 1.5, 68, 0.15, 900), 0.7)
    write("deep_one_hurt", croak(rng, 0.6, 118, 0.7, 2200), 0.8)


if __name__ == "__main__":
    main()
