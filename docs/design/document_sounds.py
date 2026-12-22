#!/usr/bin/env python3
"""Synthesize the diplomacy sound effects using NumPy and FFmpeg (libvorbis).

Run from the checkout with: python docs/design/document_sounds.py
"""

import argparse
from pathlib import Path
import subprocess

import numpy as np


RATE = 44_100
PEAK_DBFS = -4.25
ROOT = Path(__file__).resolve().parents[2]
OUTPUT = Path("neoforge/diplomacy/src/main/resources/assets/empirecraft_diplomacy/sounds")


def time(seconds):
    return np.arange(round(seconds * RATE)) / RATE


def band_noise(rng, t, low, high):
    """Shape white noise into a band with smooth roll-offs."""
    spectrum = np.fft.rfft(rng.standard_normal(len(t)))
    f = np.fft.rfftfreq(len(t), d=1 / RATE)
    weight = (f / np.sqrt(f * f + low * low)) ** 3 / np.sqrt(1 + (f / high) ** 8)
    filtered = np.fft.irfft(spectrum * weight, n=len(t))
    return filtered / np.sqrt(np.mean(filtered ** 2))


def add(signal, start, material, level=1):
    offset = round(start * RATE)
    length = min(len(material), len(signal) - offset)
    signal[offset:offset + length] += level * material[:length]


def tap(rng, duration, modes, band, noise_level):
    """A contact transient with the brief resonances of its material."""
    t = time(duration)
    sound = np.zeros_like(t)
    for frequency, decay, level in modes:
        tone = np.sin(2 * np.pi * frequency * t + rng.uniform(-.2, .2))
        sound += level * tone * np.exp(-t / decay)
    sound += noise_level * band_noise(rng, t, *band) * np.exp(-t / .009)
    return sound * np.minimum(t / .0011, 1)


def seal(rng, variant):
    signal = np.zeros(len(time((.57, .66)[variant])), dtype=np.float64)
    mark = (.071, .086)[variant]
    # Leather and a light wax grab precede the much heavier wood-on-table impact.
    add(signal, mark - .035, tap(rng, .08, [(238, .014, .22)], (320, 2100), .20), .24)
    wood = [(106 + 22 * variant, .056, .72), (189 + 14 * variant, .030, .36),
            (333 - 42 * variant, .025, .24), (621, .014, .095), (1260, .008, .045)]
    add(signal, mark, tap(rng, .36, wood, (450, 3900), .24))
    add(signal, mark + (.027, .034)[variant], tap(rng, .12, [(278, .020, .40)], (580, 2800), .11), .29)
    add(signal, mark + .186, tap(rng, .08, [(387, .015, .17)], (1600, 4700), .22), .15)
    return signal


def friction(rng, seconds, band, speed, grain):
    t = time(seconds)
    u = t / seconds
    # Granules of unequal spacing and amplitude model stick-slip motion.
    contact = np.interp(u, np.linspace(0, 1, 19), rng.uniform(.46, 1.0, 19))
    pressure = np.sin(np.pi * u) ** .72 * contact
    phase = 2 * np.pi * speed * (t + .37 * t * u)
    grains = (.52 + .48 * np.cos(phase + 3.0 * np.sin(2 * np.pi * 9 * t))) ** 2
    return band_noise(rng, t, *band) * pressure * (1 - grain + grain * grains)


def quill(rng, variant):
    schedule = (
        [(.034, .18, .95), (.257, .22, 1), (.523, .135, .72)],
        [(.041, .29, .87), (.38, .115, .65), (.556, .239, 1)],
        [(.026, .13, .67), (.19, .16, .85), (.415, .225, 1), (.694, .232, .78)],
    )[variant]
    signal = np.zeros(len(time((.80, .94, 1.07)[variant])), dtype=np.float64)
    for index, (start, duration, level) in enumerate(schedule):
        band = (790 + 100 * variant, 4770 + 600 * (index % 2))
        slide = friction(rng, duration, band, rng.uniform(67, 132), .71)
        curl = friction(rng, duration, (2450, 7440), rng.uniform(162, 260), .85)
        add(signal, start, slide + .38 * curl, level)
        attack = tap(rng, .035, [(1340, .002, .17)], (1650, 6350), .23)
        add(signal, start + .005, attack, .35 * level)
    return signal


def crinkle(rng, duration, band, density):
    """Mix overlapping short paper fibers with the moving sheet's broader swish."""
    t = time(duration)
    slow = friction(rng, duration, band, 34, .34)
    ticks = np.zeros_like(t)
    for start in sorted(rng.uniform(.003, duration - .011, density)):
        decay = rng.uniform(.004, .013)
        t_tick = time(decay * 4)
        fiber = band_noise(rng, t_tick, 1300, rng.uniform(3900, 7700))
        fiber *= np.exp(-t_tick / decay) * np.minimum(t_tick / .0008, 1)
        add(ticks, start, fiber, rng.uniform(.08, .34))
    return .67 * slow + .44 * ticks * np.sin(np.pi * t / duration)


def paper(rng, folding):
    signal = np.zeros(len(time(.78 if folding else .87)), dtype=np.float64)
    if folding:
        moves = [(.046, .263, (430, 4300), 14, .49),
                 (.298, .202, (660, 6250), 26, 1.03),
                 (.511, .180, (390, 4400), 13, .47)]
        creases = [(.331, .28), (.449, .44), (.593, .18)]
    else:
        moves = [(.033, .163, (570, 4400), 13, .53),
                 (.183, .335, (390, 5840), 27, .95),
                 (.486, .252, (480, 5150), 16, .56)]
        creases = [(.181, .27), (.304, .38), (.544, .21)]
    for start, duration, band, density, level in moves:
        add(signal, start, crinkle(rng, duration, band, density), level)
    for start, level in creases:
        add(signal, start, tap(rng, .046, [(455, .009, .21)], (650, 6600), .60), level)
    return signal


def archive_chest(rng):
    signal = np.zeros(len(time(1.43)), dtype=np.float64)
    latch = [(1090, .010, .37), (2391, .006, .25), (3638, .004, .12)]
    add(signal, .023, tap(rng, .07, latch, (1250, 5800), .22), .62)
    add(signal, .079, tap(rng, .08, [(289, .026, .39), (735, .014, .23)], (520, 3600), .18), .60)
    t = time(.36)
    u = t / .36
    # The hinge opens in little bursts, changing speed under the lid's weight.
    pressure = np.sin(np.pi * u) ** 1.35 * (.52 + .48 * np.cos(2 * np.pi * (21 * t + 10 * t * u)))
    phase = 2 * np.pi * (146 * t - 40 * t * u + 28 * t * u * u)
    hinge = .38 * band_noise(rng, t, 210, 2200) + .33 * np.sin(phase) + .18 * np.sin(2.51 * phase)
    add(signal, .113, hinge * pressure, .66)
    lid = [(88, .050, .67), (142, .043, .43), (280, .029, .37), (541, .018, .21)]
    add(signal, .462, tap(rng, .34, lid, (380, 2900), .25), 1.05)
    add(signal, .546, crinkle(rng, .36, (410, 5750), 24), .79)
    add(signal, .831, crinkle(rng, .304, (545, 6400), 26), .65)
    add(signal, 1.098, crinkle(rng, .218, (380, 4390), 13), .42)
    return signal


def encode(destination, signal):
    fade = round(RATE * .022)
    signal[-fade:] *= np.linspace(1, 0, fade)
    signal *= 10 ** (PEAK_DBFS / 20) / np.max(np.abs(signal))
    subprocess.run([
        "ffmpeg", "-hide_banner", "-loglevel", "error", "-nostdin", "-y",
        "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "pipe:0",
        "-c:a", "libvorbis", "-q:a", "6", "-flags:a", "+bitexact", "-threads", "1",
        "-map_metadata", "-1", "-fflags", "+bitexact", "-serial_offset", "0",
        str(destination),
    ], input=signal.astype("<f4").tobytes(), check=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=ROOT, help="repository root")
    args = parser.parse_args()
    destination = args.root / OUTPUT
    destination.mkdir(parents=True, exist_ok=True)
    for variant in range(2):
        encode(destination / f"seal_stamp_{variant + 1}.ogg", seal(np.random.default_rng(50 + variant), variant))
    for variant in range(3):
        encode(destination / f"quill_{variant + 1}.ogg", quill(np.random.default_rng(80 + variant), variant))
    encode(destination / "paper_open.ogg", paper(np.random.default_rng(31), folding=False))
    encode(destination / "paper_fold.ogg", paper(np.random.default_rng(32), folding=True))
    encode(destination / "chest_archive.ogg", archive_chest(np.random.default_rng(15)))


if __name__ == "__main__":
    main()
