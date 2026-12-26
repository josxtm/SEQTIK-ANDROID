#!/usr/bin/env python3
"""Pure estimates, no audio generation/import/firmware. Rate must be actual source rate."""
from fractions import Fraction
import json

def estimate(presets, notes, velocities, seconds, rate, channels, sample_bytes, realtime_factor):
    n=presets*notes*velocities
    frames=Fraction(str(seconds))*rate*n
    assert frames.denominator==1
    assert min(presets,notes,velocities,rate,channels,sample_bytes)>0 and seconds>0 and realtime_factor>0
    return {'clips':n,'audio_seconds':float(frames/rate),'pcm_bytes':int(frames)*channels*sample_bytes,'wall_seconds_ESTIMATE':float(frames/rate/Fraction(str(realtime_factor)))}

if __name__=='__main__':
    p=estimate(4,3,2,2,44100,2,2,1/7)
    b=estimate(128,12,3,2,44100,2,2,1/7)
    assert p['clips']==24 and p['pcm_bytes']==8467200 and round(p['wall_seconds_ESTIMATE'])==336
    assert b['clips']==4608 and b['pcm_bytes']==1625702400 and round(b['wall_seconds_ESTIMATE'])==64512
    print(json.dumps({'mode':'ESTIMATE_ONLY_NO_AUDIO','assumed_rate':44100,'assumed_speed_relative_to_realtime':1/7,'pilot':p,'illustrative_bulk':b,'bytes_per_min_PCM16_stereo':44100*2*2*60},indent=2))
