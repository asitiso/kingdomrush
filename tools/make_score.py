"""Offline score for Sanseong. Write clock-matched 16-bit mono stems for Score.java."""
from pathlib import Path
import math
import numpy as np

OUT = Path(__file__).resolve().parents[1] / "assets" / "audio"
RATE, BEAT = 22050, 13230                          # 100 bpm
rng = np.random.default_rng(705)
music = np.zeros(24*4*BEAT)
drums = np.zeros(4*4*BEAT)


def add(buf, beat, samples):
    start = round(beat*BEAT) % len(buf)
    n = min(len(buf)-start, len(samples))
    buf[start:start+n] += samples[:n]
    buf[:len(samples)-n] += samples[n:]


def note(voice, at, key, beats, amp):
    f = 440 * (2**((key-69)/12))
    t = np.arange(int(beats*BEAT))/RATE
    two = 2*math.pi
    if voice == "silk":
        # Stretched partials, finger release and a late small pitch bend.
        s = two*(f*t + .08*(1-np.exp(-18*t)) + .012*np.sin(28*t)*np.minimum(1,t*3))
        v = sum(a*np.sin(k*s*(1+.00048*k*k))*np.exp(-(1.35+k*.34)*t)
                for k, a in enumerate((0, .94, .42, .21, .15, .08, .05)) if k)
        v += .12*rng.normal(size=len(t))*np.exp(-85*t)
        attack, release = .003, .16
    elif voice == "wind":
        # Breath and vibrato arrive after the start of the note.
        s = two*(f*t - .43*(1-np.exp(-22*t)) + .055*np.sin(30*t)*np.minimum(1,t*1.8))
        v = (np.sin(s)+.22*np.sin(2*s)+.069*np.sin(3*s))*(.86+.14*np.cos(4.8*t))
        v += .044*np.convolve(rng.normal(size=len(t)), [.31,.33,.2,.13,.07], mode="same")
        attack, release = .14, .21
    elif voice == "bow":
        v = np.zeros_like(t)
        for detune in (-.003, .002, 0):
            s = two*((1+detune)*f*t + .014*np.sin(25*t) + rng.random())
            v += (np.sin(s)+.32*np.sin(2*s)+.19*np.sin(3*s)+.09*np.sin(5*s))*.42
        attack, release = .56, .82
    elif voice == "drum":
        s = two*(f*t + 2.6*(1-np.exp(-26*t)))
        v = (np.sin(s)+.38*np.sin(1.52*s)+.23*np.sin(2.13*s))*np.exp(-6.7*t)
        v += .25*rng.normal(size=len(t))*np.exp(-58*t)
        attack, release = .003, .08
    else:
        s = two*f*t
        v = (.5*np.sin(s)+.27*np.sin(2.21*s)+rng.normal(size=len(t))*.25)*np.exp(-29*t)
        attack, release = .0015, .03
    env = np.minimum(np.clip(t/attack, 0, 1), np.clip((t[-1]-t)/release, 0, 1))
    add(drums if voice in ("drum", "wood") else music, at, amp*v*env)


# Six four-bar exchanges. The last answer leads back to D.
for bar, (root, fifth, colour, high) in enumerate([
    (38,45,53,57),(36,43,52,55),(34,41,50,53),(33,40,48,52),
    (38,45,53,57),(41,48,55,60),(36,43,52,55),(38,45,53,57),
    (43,50,57,62),(41,48,55,60),(38,45,53,57),(36,43,50,55),
    (34,41,50,53),(36,43,52,55),(38,45,53,57),(38,45,50,57),
    (41,48,57,60),(36,43,52,55),(43,50,57,62),(38,45,53,57),
    (34,41,50,53),(36,43,52,55),(33,40,48,52),(38,45,50,57)
]):
    at=bar*4
    note("bow",at-.36,root,5.55,.26)
    note("bow",at-.28,fifth+12,5.2,.127)
    for pos,key,amp in ((0,root+12,.64),(.76,fifth+12,.32),(1.5,colour+7,.23),
                        (2.04,high+5,.31),(3.27,colour+7,.24)):
        if pos>1 and bar%4==3: continue
        # Snap the answering string to the same five notes as the pipe.
        if pos>1:
            key=min((n for n in range(48,77) if n%12 in (2,5,7,9,0)),key=lambda n:abs(n-key))
        note("silk",at+pos+rng.uniform(-.022,.022),key,2.62,amp)
    if bar%4==3:
        for k,pitch in enumerate((57,60,62) if bar%8==3 else (62,57,53)):
            note("silk",at+2.42+.52*k,pitch,1.48,.27-.04*k)

for at,phrase in [
    (1,[(0,69,1.2),(1.2,72,.64),(1.85,74,2.7),(5.15,72,1.6),(7.05,69,3.2)]),
    (16,[(.58,65,1.4),(2,67,.72),(2.82,69,2.35),(5.75,72,1.3),(7.12,69,.78),(7.9,67,1.2),(9.28,65,.91),(10.37,62,3.8)]),
    (32,[(.5,67,2.65),(3.12,69,1),(4.13,72,2.2),(6.42,74,.78),(7.23,77,1.7),(9,74,3.7)]),
    (48,[(1,65,1.55),(2.7,69,1.2),(4,67,2.7),(7,65,1),(8.06,62,3.46)]),
    (65,[(0,69,1.25),(1.25,72,.65),(1.98,74,2.6),(5,72,1.45),(6.52,67,1.3),(8,69,2.2),(10.36,65,2.78)]),
    (80,[(1,65,1.75),(2.8,67,1.45),(4.3,69,2),(6.4,72,.79),(7.18,69,2.0),(9.42,65,1.5),(11,62,3.7)])
]:
    for pos,key,dur in phrase:
        note("wind",at+pos,key,dur,.29 if key<=72 else .236)

for bar in range(4):
    for pos,amp,tone in [(0,.78,87),(.78,.35,134),(1.5,.46,113),(2,.68,90),(3.02,.45,119),(3.5,.24,125)]:
        if pos==3.5 and bar%2==0: continue
        note("drum",bar*4+pos,tone,1.22,amp)
    for pos in (.5,1.48,2.76,3.45):
        note("wood",bar*4+pos,560+bar*15,.42,.28)
    if bar==3:
        for i in range(3):note("drum",15.24+i*.25,130+i*5,.46,.25+i*.13)

# Wrap the room reflections across the seam. Do not put a fade on the master loop.
music = music + .16*np.roll(music,round(.19*RATE)) + .11*np.roll(music,round(.368*RATE)) + .065*np.roll(music,round(.583*RATE))
drums = drums + .095*np.roll(drums,round(.15*RATE))
OUT.mkdir(parents=True,exist_ok=True)
for name,samples,level in [("ridge",music,.21),("marching",drums,.185)]:
    signal = np.tanh(samples*level/np.std(samples))
    (OUT/(name+".pcm")).write_bytes(np.rint(signal*32767).astype("<i2").tobytes())
    print(name, len(samples)/RATE, "s  peak", np.max(abs(signal)), "rms", np.std(signal))
