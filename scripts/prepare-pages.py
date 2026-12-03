#!/usr/bin/env python3
"""Build the public support/privacy tree without dependencies or private app data."""
from pathlib import Path
import html
import re
import sys

root = Path(__file__).resolve().parents[1]

def inline(text):
    text = html.escape(text)
    text = re.sub(r'\*\*(.*?)\*\*', r'<strong>\1</strong>', text)
    text = re.sub(r'`(.*?)`', r'<code>\1</code>', text)
    return text

def markdown(text):
    out, paragraph, listing = [], [], False
    def flush():
        if paragraph:
            out.append('<p>' + inline(' '.join(paragraph)) + '</p>')
            paragraph.clear()
    for line in text.splitlines():
        if not line.startswith('- ') and listing:
            out.append('</ul>')
            listing = False
        if line.startswith('#'):
            flush()
            level = len(line) - len(line.lstrip('#'))
            out.append(f'<h{level}>' + inline(line[level:].strip()) + f'</h{level}>')
        elif line.startswith('- '):
            flush()
            if not listing:
                out.append('<ul>')
                listing = True
            out.append('<li>' + inline(line[2:]) + '</li>')
        elif line.strip():
            paragraph.append(line.strip('_'))
        else:
            flush()
    flush()
    if listing:
        out.append('</ul>')
    return '\n'.join(out)

style = '<style>body{max-width:70ch;margin:3rem auto;padding:0 1.25rem;font:1rem/1.65 system-ui;color:#242036;background:#fffaf2}a{color:#814026}h1,h2{line-height:1.2}h2{margin-top:2rem}code{overflow-wrap:anywhere}</style>'
def page(title, content):
    return '<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>' + title + '</title>' + style + '<main>' + content + '</main></html>\n'

files = {
    'support/index.html': (root / 'support/index.html').read_text(),
    'privacy/index.html': page('Screen Porch privacy policy', markdown((root / 'PRIVACY.md').read_text()) + '<p><a href="../">Screen Porch</a></p>'),
    'index.html': page('Screen Porch', '<h1>Screen Porch</h1><p>A private Android TV home screen for families.</p><ul><li><a href="support/">Decode a support code</a></li><li><a href="privacy/">Privacy policy</a></li><li><a href="https://github.com/prestonegit/screen-porch">Source code and documentation</a></li></ul>'),
    '.nojekyll': '',
}
for name, content in files.items():
    target = root / 'public' / name
    if '--check' in sys.argv:
        if not target.exists() or target.read_text() != content:
            raise SystemExit(f'Outdated public file: {name}; run python3 scripts/prepare-pages.py')
    else:
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(content)
print('Public support/privacy files are current.')
