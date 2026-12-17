#!/usr/bin/env python3
"""Build the offline voice overlay from the maintained browser preview."""
import base64
import sys
from pathlib import Path

root = Path(__file__).resolve().parents[1]
target = Path(sys.argv[1])
html = (root / 'preview/index.html').read_text(encoding='utf-8')
font = base64.b64encode((root / 'assets/antonio.ttf').read_bytes()).decode('ascii')
font_path = '../assets/antonio.ttf'
autoplay = "if (new URLSearchParams(location.search).get('scene') !== 'controls') showPreview();"
assert html.count(font_path) == 1 and html.count(autoplay) == 1
html = html.replace(font_path, 'data:font/ttf;base64,' + font)
html = html.replace(autoplay, '')
html = html.replace("const animation = element.getAnimations().find", "const animation = (element.getAnimations ? element.getAnimations() : []).find")
html = html.replace("element.getAnimations().find(animation => animation.animationName === 'core-turn')", "(element.getAnimations ? element.getAnimations() : []).find(animation => animation.animationName === 'core-turn')")
html = html.replace("animation.updatePlaybackRate(initialRates[index] + (target - initialRates[index]) * eased);", "if (animation.updatePlaybackRate) animation.updatePlaybackRate(initialRates[index] + (target - initialRates[index]) * eased); else animation.playbackRate = initialRates[index] + (target - initialRates[index]) * eased;")
html = html.replace('</style>', '''
  .dashboard, .preview-controls, .simulate-voice { display: none !important; }
  .transcript { font-size: calc(clamp(20px, min(5.15vi, 6dvh), 48px) * var(--prototype-text-scale, 1)); }
  .prototype-docked .terminal-header, .prototype-docked .station, .prototype-docked .transcript,
  .prototype-docked .signal { display: none; }
  .prototype-docked .luna { padding: 4px; display: block; }
</style>''', 1)
html = html.replace('</style>', (root / 'prototype/webview-performance.css').read_text(encoding='utf-8') + '\n</style>', 1)
html = html.replace('</script>', (root / 'prototype/bridge.js').read_text(encoding='utf-8') + '\n</script>', 1)
target.write_text(html, encoding='utf-8')
