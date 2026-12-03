#!/usr/bin/env python3
"""Validate all three bundled scene loops against their generation manifest."""
from array import array
from pathlib import Path
import hashlib
import json
import math
import sys
root = Path(__file__).resolve().parents[1]
assets = root / 'app/src/main/res/raw'
manifest = json.loads((assets / 'calm_audio.json').read_text())
assert manifest['sample_rate'] == 24_000 and manifest['channels'] == 2
assert set(manifest['scenes']) == {'day', 'sunset', 'night'}
seen = set()
for scene, info in manifest['scenes'].items():
    data = (assets / info['file']).read_bytes()
    assert len(data) == info['frames'] * 4
    assert hashlib.sha256(data).hexdigest() == info['pcm_sha256']
    assert info['pcm_sha256'] not in seen
    seen.add(info['pcm_sha256'])
    pcm = array('h'); pcm.frombytes(data)
    if sys.byteorder != 'little': pcm.byteswap()
    peak = max(abs(x) for x in pcm) / 32768
    rms = math.sqrt(sum(x*x for x in pcm[:48_000])/48_000)/32768
    assert 0 < peak <= .951 and rms > .00001, 'Clipped or silent recording'
    assert info['gain'] <= 1, 'Keep user-selected levels; do not amplify'
    print(f'{scene}: {info["seconds"]:.2f}s stereo, peak {peak:.3f}, audible start, checksum verified')
