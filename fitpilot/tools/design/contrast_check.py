#!/usr/bin/env python3
"""WCAG 2.x contrast of every Material role pair in Theme.kt (light and dark). Usage: python3 -I contrast_check.py <Theme.kt>"""
import re, sys

def scheme(src, name):
    body = re.search(r'private val %s = \w+ColorScheme\((.*?)\n\)' % name, src, re.S).group(1)
    out = {}
    for k, v in re.findall(r'(\w+) = Color(?:\(0x([0-9A-Fa-f]{8})\)|\.White)', body):
        out[k] = 'FFFFFFFF' if v == '' else v
    for k in re.findall(r'(\w+) = Color\.White', body): out[k] = 'FFFFFFFF'
    return out

def lum(h):
    r, g, b = (int(h[i:i + 2], 16) / 255 for i in (2, 4, 6))
    f = lambda c: c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4
    return 0.2126 * f(r) + 0.7152 * f(g) + 0.0722 * f(b)

def ratio(a, b):
    la, lb = sorted((lum(a), lum(b)), reverse=True)
    return (la + 0.05) / (lb + 0.05)

PAIRS = [('primary', 'onPrimary'), ('primaryContainer', 'onPrimaryContainer'), ('secondary', 'onSecondary'),
         ('secondaryContainer', 'onSecondaryContainer'), ('tertiary', 'onTertiary'), ('tertiaryContainer', 'onTertiaryContainer'),
         ('error', 'onError'), ('errorContainer', 'onErrorContainer'), ('surface', 'onSurface'), ('surface', 'onSurfaceVariant'),
         ('surfaceContainerLow', 'onSurface'), ('surfaceContainerLow', 'onSurfaceVariant'), ('surfaceContainerHigh', 'onSurfaceVariant'),
         ('surfaceContainerHighest', 'onSurfaceVariant'), ('inverseSurface', 'inverseOnSurface'), ('surface', 'primary'),
         ('surfaceContainerLow', 'primary'), ('surface', 'secondary'), ('surface', 'tertiary'), ('surface', 'error')]

src = open(sys.argv[1], encoding='utf8').read()
worst = 99
for name in ('Light', 'Dark'):
    s = scheme(src, name)
    print(f'## {name}')
    for bg, fg in PAIRS:
        r = ratio(s[bg], s[fg]); worst = min(worst, r)
        print(f'{bg:>24} / {fg:<22} {r:5.2f}:1  {"OK" if r >= 4.5 else ("OK testo grande" if r >= 3 else "NO")}')
print(f'Minimo: {worst:.2f}:1')
sys.exit(0 if worst >= 4.5 else 1)
