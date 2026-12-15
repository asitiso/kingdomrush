"""Render short original percussion, horn and string cues for the offline Android game."""
from math import exp, pi, sin
from pathlib import Path
import random
import struct
import wave

OUT = Path(__file__).resolve().parents[1] / "assets" / "audio"
RATE = 22050


def render(name, notes):
    rng = random.Random(name)
    buf = [0.0] * int(RATE * (max(start+duration for start, duration, _, _, _ in notes) + .04))
    for start, duration, pitch, kind, volume in notes:
        for i in range(int(duration*RATE)):
            t = i/RATE
            if kind == 'drum':
                # A pitch drop and a short noisy attack give the skin a wooden frame.
                phase = 2*pi*(pitch*t+1.7*(1-exp(-t*19)))
                signal = (sin(phase)+.32*sin(phase*1.48))*exp(-t*11) + rng.uniform(-.18,.18)*exp(-t*45)
            elif kind == 'string':
                phase = 2*pi*(pitch*t + .65*(1-exp(-t*80)))
                signal = (.75*sin(phase)+.25*rng.uniform(-1,1))*exp(-t*42)
            elif kind == 'metal':
                phase = 2*pi*pitch*t
                signal = (.36*sin(phase)+.28*sin(2.67*phase)+.55*rng.uniform(-1,1))*exp(-t*35)
            elif kind == 'horn':
                phase = 2*pi*pitch*t + .11*sin(2*pi*5*t)
                signal = (sin(phase)+.32*sin(3*phase)+.13*sin(5*phase))*exp(-1.4*t)
            elif kind == 'wind':
                # Continuous downward sweep, with a soft band of filtered air.
                if i == 0:
                    air = 0.
                air += .22*(rng.uniform(-1,1)-air)
                phase = 2*pi*pitch*t*(1-.37*t/duration)
                signal = (air*2+.22*sin(phase))*sin(pi*t/duration)
            elif kind == 'ice':
                phase = 2*pi*pitch*t
                signal = (sin(phase)+.21*sin(2.62*phase)+.07*sin(3.47*phase))*exp(-8*t)
            elif kind == 'call':
                phase = 2*pi*pitch*t*(1.19-.26*t/duration) + .54*sin(t*96)
                signal = (sin(phase)+.16*sin(2*phase))*sin(pi*t/duration)**1.5
            elif kind == 'arc':
                phase = 2*pi*(pitch*t+14*(1-exp(-t*45)))
                signal = (.67*sin(phase+.8*sin(2.9*phase))+.36*rng.uniform(-1,1))*exp(-t*24)
            else:
                phase = 2*pi*pitch*t
                signal = (sin(phase)+.38*sin(2.01*phase)+.15*sin(3.98*phase))*exp(-t*10)
            env = min(1, t/.009, (duration-t)/.065)
            buf[int(start*RATE)+i] += volume * env * signal
    peak = max(1, max(abs(s) for s in buf))
    with wave.open(str(OUT/(name+'.wav')), 'wb') as file:
        file.setparams((1, 2, RATE, 0, 'NONE', 'not compressed'))
        file.writeframes(b''.join(struct.pack('<h', int(v/peak*26000)) for v in buf))


if __name__ == '__main__':
    OUT.mkdir(parents=True, exist_ok=True)
    render('tap', [(0,.11,580,'pluck',.32)])
    render('build', [(0,.16,155,'drum',.6),(.09,.32,393,'pluck',.58)])
    render('raise', [(0,.13,211,'drum',.38),(.018,.26,493.88,'pluck',.54),(.111,.35,659.25,'ice',.48)])
    render('crown', [(0,.20,164.81,'drum',.48),(.016,.29,493.88,'pluck',.47),(.111,.33,659.25,'pluck',.44),
                     (.195,.44,987.77,'ice',.41),(.213,.39,329.63,'pluck',.29)])
    render('switch', [(0,.21,664,'wind',.47),(.03,.15,659.25,'pluck',.41),(.108,.23,440,'pluck',.49)])
    render('focus', [(0,.15,417,'string',.61),(.022,.15,184,'drum',.4),(.051,.19,830.61,'metal',.38)])
    render('march', [(0,.40,100,'drum',.70),(.21,.40,115,'drum',.58),(.37,.55,220,'horn',.35)])
    render('signal', [(0,.46,293.66,'horn',.60),(.28,.5,440,'horn',.64)])
    render('breach', [(0,.38,85,'drum',.86),(.12,.38,63,'drum',.64)])
    render('win', [(i*.16,.48,n,'pluck',.68) for i,n in enumerate((293.66,392,440,587.33))])
    render('loss', [(0,.55,164.81,'horn',.43),(.33,.72,110,'horn',.47)])
    render('bow', [(0,.12,340,'string',.88)])
    render('stone', [(0,.21,83,'drum',.72),(.04,.12,59,'metal',.33)])
    render('clash', [(0,.16,610,'metal',.55)])
    render('thunder', [(0,.14,351,'arc',.59),(.047,.15,261,'arc',.45),
                       (.076,.25,98,'drum',.56),(.095,.21,764,'ice',.17)])
    render('sweep', [(0,.23,315,'wind',.68),(.065,.18,204,'wind',.42),
                     (.112,.20,812,'metal',.69),(.124,.25,131,'drum',.52)])
    render('volley', [(i*.047,.16,n,'string',.74) for i,n in enumerate((392,440,587.33))]
           + [(.004,.22,617,'wind',.44)])
    render('rally', [(0,.22,147,'drum',.68),(.09,.22,147,'drum',.58),
                     (.195,.38,98,'drum',.82),(.19,.28,293.66,'pluck',.22)])
    render('frost', [(0,.46,780,'wind',.37),(.01,.35,1174.66,'ice',.27),
                     (.056,.42,1568,'ice',.20),(.099,.48,880,'ice',.33)])
    render('falcon', [(0,.16,1510,'call',.30),(.09,.21,1180,'call',.22),
                      (.105,.27,475,'wind',.53),(.262,.15,382,'string',.62)])
    render('bulwark', [(0,.21,156,'drum',.48),(.071,.21,94,'drum',.65),
                       (.113,.43,367,'metal',.47),(.16,.41,196,'pluck',.33),
                       (.098,.41,172,'wind',.55)])
    render('horn', [(0,.20,220,'horn',.45),(.12,.26,330,'horn',.44),
                    (.29,.53,440,'horn',.42),(.31,.38,220,'drum',.32)])
    render('wind', [(0,.72,408,'wind',.52),(.06,.55,812,'wind',.39),
                    (.11,.50,1174.66,'ice',.16),(.21,.34,1568,'ice',.14)])
    render('tide', [(0,.76,114,'wind',.61),(.065,.66,176,'wind',.48),
                    (.18,.47,69,'drum',.45),(.28,.50,620,'wind',.43),
                    (.42,.27,1760,'ice',.11),(.46,.35,1174.66,'ice',.12)])
    render('fire', [(0,.33,522,'wind',.44),(.1,.32,432,'wind',.33),
                    (.22,.36,93,'drum',.61),(.31,.39,73,'drum',.63),
                    (.39,.30,114,'metal',.24),(.42,.54,163,'wind',.41)])
