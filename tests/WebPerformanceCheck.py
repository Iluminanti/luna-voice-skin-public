#!/usr/bin/env python3
"""Check the packaged overlay receives the intended lightweight overrides."""
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[1]
with tempfile.TemporaryDirectory() as temp:
    page = Path(temp) / 'overlay.html'
    subprocess.run(['python3', str(root / 'scripts/generate-webview.py'), str(page)], check=True)
    html = page.read_text(encoding='utf-8')
    styles = html.split('</style>', 1)[0]
    override = (root / 'prototype/webview-performance.css').read_text(encoding='utf-8')
    assert override in styles
    assert 'web-marker-breathe' in styles and 'web-relay-rx' in styles and 'web-relay-tx' in styles
    assert '.luna .rail-fill { filter: none; }' in override
    assert '.response-burst-wave { filter: drop-shadow(0 0 3px var(--amber)); }' in styles
    assert 'window.lunaPrototypeApply' in html
print('LUNA WebView performance overrides passed')
