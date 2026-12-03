#!/usr/bin/env python3
"""Publish only public/ to gh-pages; exclude application data and signing material."""
import json
from pathlib import Path
import subprocess
root = Path(__file__).resolve().parents[1]
repo = 'repos/prestonegit/screen-porch'
def api(method, path, body=None, missing_ok=False):
    args = ['gh', 'api', '--method', method, f'{repo}/{path}']
    if body is not None:
        args += ['--input', '-']
    result = subprocess.run(args, input=json.dumps(body) if body is not None else None,
                            text=True, capture_output=True, cwd=root)
    if result.returncode:
        if missing_ok and '(HTTP 404)' in result.stderr:
            return None
        raise SystemExit(result.stderr)
    return json.loads(result.stdout) if result.stdout.strip() else None
subprocess.run(['python3', str(root / 'scripts/prepare-pages.py'), '--check'], check=True)
files = [{'path': str(p.relative_to(root / 'public')), 'mode': '100644',
          'type': 'blob', 'content': p.read_text()}
         for p in sorted((root / 'public').rglob('*')) if p.is_file()]
assert {f['path'] for f in files} == {'.nojekyll', 'index.html', 'support/index.html', 'privacy/index.html'}
tree = api('POST', 'git/trees', {'tree': files})
ref = api('GET', 'git/ref/heads/gh-pages', missing_ok=True)
parent = ref['object']['sha'] if ref else None
old = api('GET', 'git/commits/' + parent) if parent else None
if not old or old['tree']['sha'] != tree['sha']:
    commit = api('POST', 'git/commits', {'message': 'Publish Screen Porch support and privacy pages',
                 'tree': tree['sha'], 'parents': [parent] if parent else []})
    if parent:
        api('PATCH', 'git/refs/heads/gh-pages', {'sha': commit['sha']})
    else:
        api('POST', 'git/refs', {'ref': 'refs/heads/gh-pages', 'sha': commit['sha']})
page = api('GET', 'pages', missing_ok=True)
if not page:
    page = api('POST', 'pages', {'source': {'branch': 'gh-pages', 'path': '/'}, 'build_type': 'legacy'})
assert page['source']['branch'] == 'gh-pages' and page['source']['path'] == '/'
print('Published public pages: ' + page['html_url'])
