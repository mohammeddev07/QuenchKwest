"""Render QuenchKwest's short D–A–E water-drop motif using only the standard library."""
from math import exp, pi, sin, tanh
from pathlib import Path
import struct
import wave

rate = 44100
notes = [(0, 587.33, .9), (.165, 880, .73), (.39, 1318.51, .68)]


def drop(t, hz):
    if t < 0:
        return 0
    phase = 2*pi*hz*(t - .003*(1-exp(-60*t)))
    return (1-exp(-600*t)) * (
        sin(phase)*exp(-7*t) + .26*sin(2.013*phase)*exp(-16*t)
        + .11*sin(3.1*phase)*exp(-35*t) + .32*sin(.5*phase)*exp(-6*t))


def sample(t):
    mix = sum(level*(drop(t-at, hz) + .12*drop(t-at-.087, hz))
              for at, hz, level in notes)
    return int(26000*tanh(mix)*min(1, (1.5-t)*10))


path = Path(__file__).resolve().parents[1] / "app/src/main/res/raw/quench_chime.wav"
with wave.open(str(path), 'wb') as out:
    out.setparams((1, 2, rate, 0, 'NONE', 'NONE'))
    out.writeframes(b''.join(struct.pack('<h', sample(i/rate)) for i in range(rate*3//2)))
