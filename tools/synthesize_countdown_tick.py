#!/usr/bin/env python3
# Copyright (c) 2026 Jens Köhler <jens+kritzelguess@koehler-speyer.de>
# SPDX-License-Identifier: MIT
# See LICENSE in the project root for the full license text.
"""Synthesize the countdown tick: a short, soft wooden knock with no recorded or third-party material.

The output is deterministic. Encode the WAV for the app with:

    python3 tools/synthesize_countdown_tick.py /tmp/countdown_tick.wav
    oggenc -Q -q 5 --serial 1 -o KritzelGuess/src/main/res/raw/countdown_tick.ogg /tmp/countdown_tick.wav

The app plays the last three ticks a minor third higher by resampling the same sound.
"""
import math
import struct
import sys
import wave

RATE = 48_000
DURATION_S = 0.09
PEAK = 10 ** (-3 / 20)  # -3 dBFS
ATTACK_S = 0.0012
RELEASE_S = 0.012

# (frequency in Hz, amplitude, decay time constant in seconds): a woody body, a quiet overtone and a warm thump.
PARTIALS = ((1180.0, 1.0, 0.014), (3200.0, 0.3, 0.006), (420.0, 0.25, 0.022))
PITCH_DROP = 0.04  # The body starts slightly sharp and settles, like a struck block.
PITCH_DROP_S = 0.004
CLICK_AMPLITUDE = 0.12
CLICK_DECAY_S = 0.0015
CLICK_SMOOTHING = 0.35  # One-pole low-pass on the click noise keeps it soft.


def noise():
    """A fixed linear congruential generator, so every run writes the same file."""
    state = 0x2F6E2B1
    while True:
        state = (1_103_515_245 * state + 12_345) & 0x7FFFFFFF
        yield state / 0x3FFFFFFF - 1.0


def envelope(t):
    attack = 0.5 - 0.5 * math.cos(math.pi * min(t / ATTACK_S, 1.0))
    remaining = DURATION_S - t
    release = 0.5 - 0.5 * math.cos(math.pi * min(remaining / RELEASE_S, 1.0))
    return attack * release


def samples():
    phases = [0.0] * len(PARTIALS)
    source = noise()
    click = 0.0
    for n in range(int(RATE * DURATION_S)):
        t = n / RATE
        value = 0.0
        for index, (frequency, amplitude, decay) in enumerate(PARTIALS):
            drop = 1.0 + PITCH_DROP * math.exp(-t / PITCH_DROP_S) if index == 0 else 1.0
            phases[index] += 2 * math.pi * frequency * drop / RATE
            value += amplitude * math.exp(-t / decay) * math.sin(phases[index])
        click += CLICK_SMOOTHING * (next(source) - click)
        value += CLICK_AMPLITUDE * math.exp(-t / CLICK_DECAY_S) * click
        yield value * envelope(t)


def main():
    if len(sys.argv) != 2:
        sys.exit("usage: synthesize_countdown_tick.py OUTPUT.wav")
    values = list(samples())
    scale = PEAK / max(abs(value) for value in values)
    frames = b"".join(struct.pack("<h", round(value * scale * 32_767)) for value in values)
    with wave.open(sys.argv[1], "wb") as output:
        output.setnchannels(1)
        output.setsampwidth(2)
        output.setframerate(RATE)
        output.writeframes(frames)


if __name__ == "__main__":
    main()
