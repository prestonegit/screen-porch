#!/usr/bin/env python3
"""Prepare the user's three recordings for continuous, offline scene playback.

Original MP3s stay untouched. No intro fade or upward normalization is applied.
See licenses/Calm-Audio.txt for source names, licenses and reproduction instructions.
"""
from array import array
from pathlib import Path
import argparse
import hashlib
import json
import math
import subprocess
import sys
import wave

root = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser()
parser.add_argument('--source-dir', type=Path, default=root / 'artifacts/selected-calm-sources')
args = parser.parse_args()
rate, channels = 24_000, 2
assets = root / 'app/src/main/res/raw'
assets.mkdir(parents=True, exist_ok=True)
manifest = {'sample_rate': rate, 'channels': channels, 'encoding': 'PCM_S16LE', 'scenes': {}}
for scene, name, overlap_seconds in [('day', 'nature', 1.5), ('night', 'city', 3), ('sunset', 'beach', 2.5)]:
    source = args.source_dir / (name + '.mp3')
    result = subprocess.run(['ffmpeg', '-v', 'error', '-i', str(source), '-ac', str(channels),
        '-ar', str(rate), '-f', 's16le', '-'], check=True, capture_output=True)
    raw = array('h'); raw.frombytes(result.stdout)
    if sys.byteorder != 'little': raw.byteswap()
    overlap = int(rate * overlap_seconds)
    edge = overlap * channels
    assert len(raw) > 2 * edge and len(raw) % channels == 0
    middle = raw[edge:-edge]
    join = array('f')
    for frame in range(overlap):
        angle = frame / overlap * math.pi / 2
        for channel in range(channels):
            i = frame * channels + channel
            join.append(raw[-edge + i] * math.cos(angle) + raw[i] * math.sin(angle))
    # Only attenuate if the circular overlap would otherwise approach clipping.
    peak = max(max(abs(x) for x in middle), max(abs(x) for x in join))
    gain = min(1.0, 32767 * .95 / max(1, peak))
    pcm = array('h', (round(x * gain) for x in middle))
    pcm.extend(round(x * gain) for x in join)
    frames = len(pcm) // channels
    if sys.byteorder != 'little': pcm.byteswap()
    data = pcm.tobytes()
    filename = name + '_loop.pcm'
    (assets / filename).write_bytes(data)
    # Local previews are for the owner; Pixabay files are not published as standalone downloads.
    with wave.open(str(args.source_dir / (name + '-loop-preview.wav')), 'wb') as out:
        out.setparams((channels, 2, rate, 0, 'NONE', 'not compressed')); out.writeframes(data)
    manifest['scenes'][scene] = {'file': filename, 'frames': frames, 'seconds': frames / rate,
        'overlap_seconds': overlap_seconds, 'gain': gain,
        'source_sha256': hashlib.sha256(source.read_bytes()).hexdigest(),
        'pcm_sha256': hashlib.sha256(data).hexdigest()}
    print(f'{scene}: {frames/rate:.2f}s stereo loop, gain {gain:.3f}')
(assets / 'calm_audio.json').write_text(json.dumps(manifest, indent=2) + '\n')
