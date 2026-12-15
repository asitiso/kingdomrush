"""Render a repeatable 144 s *offline* mix check, including several overlapping cues."""
import wave
from pathlib import Path
import numpy as np

ROOT = Path(__file__).resolve().parents[1]
AUDIO = ROOT / "assets" / "audio"
OUT = ROOT / "build" / "audio"
OUT.mkdir(parents=True,exist_ok=True)
RATE = 22050
duration = 144
rng = np.random.default_rng(244)
t = np.arange(RATE*duration)/RATE
song = np.resize(np.fromfile(AUDIO/"ridge.pcm", "<i2") / 32768., len(t))
drum = np.resize(np.fromfile(AUDIO/"marching.pcm", "<i2") / 32768., len(t))
loops = ((12,44), (49,82), (94,138))
wave_mask = np.zeros_like(t,dtype=bool)
for start,end in loops:
    wave_mask |= (t>=start)&(t<end)
lead = np.where(t>=138, .21, np.where(wave_mask,.55,.66))
beat = np.where(t>=138,0,np.where(t>=121,.61,np.where(wave_mask,.41,0)))
score = song*lead+drum*beat
fx = np.zeros((len(score),2))
bank={}
for path in AUDIO.glob("*.wav"):
    with wave.open(str(path),"rb") as f:
        assert f.getframerate()==RATE and f.getnchannels()==1 and f.getsampwidth()==2
        bank[path.stem]=np.frombuffer(f.readframes(f.getnframes()),"<i2") / 32768.


def play(time,name,levels=(.60,.60),speed=1):
    sound=bank[name]
    if speed!=1:
        sound=np.interp(np.arange(0,len(sound)-1,speed),np.arange(len(sound)),sound)
    p=int(time*RATE)
    fx[p:p+len(sound)] += sound[:,None]*np.array(levels)

for when in (1,2,3.5,5.48,7,9,12,46,48.8,88,89.5,91,94,132):
    play(when,'tap')
for when in (7.1,9,46,88,89.5,91):
    play(when,'build')
for start,end in loops:
    play(start,"march")
    play(start+10,"signal")
    at=start+1
    while at<end-.18:
        pan=rng.random()
        volume=rng.uniform(.22,.265)
        play(at,rng.choice(["stone","clash","bow","thunder"]),(volume*(1-.45*pan),volume*(.55+.45*pan)),rng.uniform(.94,1.06))
        at+=rng.uniform(.165,.36)
    for i,when in enumerate(np.arange(start+1.6,end-.6,1.54)):
        play(when,("frost","rally","volley","sweep","falcon","bulwark")[i%6],(.39,.39))
for at,order in [(7.7,"raise"),(8.44,"crown"),(13.8,"focus"),(24.8,"switch")]:
    if order!="focus":
        play(at,"tap")
    play(at,order,(.49,.49))
play(78,"breach")
play(121,"march")
play(132,"signal")
for start,name in zip((19.43,57.6,98.10,131.81),("horn","wind","tide","fire")):
    play(start,"tap")
    play(start,name,(.49,.49))
play(138,"win")

for name, music, effects in [("default",.90,.95),("full",1,1)]:
    mix = .775*(score[:,None]*(music*music)+fx*(effects*effects))
    peak=np.max(np.abs(mix))
    print(name, "peak",round(20*np.log10(peak),2),"dBFS", "samples over unity", np.count_nonzero(abs(mix)>1))
    assert peak<1
    with wave.open(str(OUT/(name+".wav")),"wb") as dst:
        dst.setparams((2,2,RATE,0,"NONE",""))
        dst.writeframes(np.rint(mix*32767).astype("<i2").tobytes())
