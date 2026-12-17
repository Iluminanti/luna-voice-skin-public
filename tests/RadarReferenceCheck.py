#!/usr/bin/env python3
"""Check native radar dimensions and dash phases against the approved SVG."""
from html.parser import HTMLParser
from pathlib import Path
import math
import re

root = Path(__file__).resolve().parents[1]
reference = (root / 'preview/index.html').read_text(encoding='utf-8')
native = (root / 'src/local/luna/LunaView.java').read_text(encoding='utf-8')
motion = (root / 'src/local/luna/RadarMotion.java').read_text(encoding='utf-8')

class Circles(HTMLParser):
    def __init__(self):
        super().__init__()
        self.items = []
    def handle_starttag(self, tag, attrs):
        if tag == 'circle':
            self.items.append(dict(attrs))

parser = Circles()
parser.feed(reference)
def circle(name):
    matches = [item for item in parser.items if name in item.get('class', '').split()]
    assert len(matches) == 1, (name, len(matches))
    return matches[0]

def java_array(source, name):
    match = re.search(r'\b' + name + r'\s*=\s*\{([^}]+)\}', source)
    assert match, name
    return [float(part.strip().removesuffix('f')) for part in match.group(1).split(',')]

def svg_array(item):
    return [float(part) for part in item['stroke-dasharray'].split()]

# SVG's 180-unit viewBox contains a .9-scaled radar; 1 SVG radius unit is
# therefore exactly 1/100 of the square cell's radius.
for name, radius in [('core-rx', .826), ('core-relay-rx', .635),
                     ('core-inner-accent', .455), ('core-index', .22),
                     ('direction-wave', .78), ('core-meter-rx', .355)]:
    item = circle(name)
    assert math.isclose(float(item['r']) / 100, radius), name
    assert re.search(r'r\s*\*\s*' + re.escape(str(radius).lstrip('0')) + r'f', native), name

for name, constant in [('core-relay-rx', 'RELAY_RX'), ('core-relay-tx', 'RELAY_TX')]:
    assert svg_array(circle(name)) == java_array(motion, constant), name
for name, constant in [('direction-wave', 'WAVE_DASH'), ('core-index', 'CENTER_INDEX')]:
    assert svg_array(circle(name)) == java_array(native, constant), name
outer_passive = next(item for item in parser.items if 'core-passive' in item.get('class', '').split() and item.get('r') == '74.2')
assert svg_array(outer_passive) == java_array(native, 'PASSIVE_OUTER')

def css_pattern(selector):
    match = re.search(re.escape(selector) + r'\s*\{([^}]*)\}', reference)
    assert match, selector
    declaration = re.search(r'stroke-dasharray:\s*([\d.\s]+);', match.group(1))
    assert declaration, selector
    return [float(part) for part in declaration.group(1).split()]

for selector, constant in [('.core-rx', 'RX_OUTER'),
        ('.luna[data-phase="processing"] .core-rx', 'THINK_OUTER'),
        ('.core-inner-accent', 'TX_INNER'),
        ('.luna[data-phase="processing"] .core-tx .core-passive', 'THINK_INNER')]:
    assert css_pattern(selector) == java_array(native, constant), selector
for selector, constant in [('.luna[data-phase="processing"] .core-relay-rx', 'THINK_RX'),
        ('.luna[data-phase="processing"] .core-relay-tx', 'THINK_TX')]:
    assert css_pattern(selector) == java_array(motion, constant), selector

# Positive SVG dashoffset moves the pattern backwards along the circle.
for name, prefix in [('core-relay-rx', 'reverse'), ('core-relay-tx', 'reverse'),
                     ('core-index', None)]:
    angle = -float(circle(name)['stroke-dashoffset']) * 3.6
    needle = (prefix + (' + ' if angle >= 0 else ' - ') + str(abs(angle))) if prefix else str(angle)
    assert needle in native, (name, needle)

inner = next(item for item in parser.items if 'core-passive' in item.get('class', '').split() and item.get('r') == '30.4')
assert svg_array(inner) == java_array(native, 'PASSIVE_INNER')
assert 'inner + ' + str(-float(inner['stroke-dashoffset']) * 3.6) in native
assert 'float tableHeight = dialColumn;' in native
assert 'clamp(w * .06125f, 18, 49)' in native
print('LUNA native radar geometry matches approved SVG data')
