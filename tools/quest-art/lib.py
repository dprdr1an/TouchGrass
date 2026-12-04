"""Shared art direction for Touch Grass quest illustrations.

Flat, soft-gradient scenes in the app palette (forest greens, cream, warm yellow/orange),
rounded shapes, no text, no logos, no faces. Canvas 960x540; key subject kept inside the
safe area x 170..790, y 70..470 so 2.3:1 list cards and ~1.2:1 detail headers both crop well.
"""
import math, random

W, H = 960, 540

P = dict(
    cream='#F7F3E8', surface='#FFFDF6', ink='#1B3A2A',
    g900='#0E2A1E', g800='#173D2C', g700='#24563A', g600='#2F6E47', g500='#3A7D4E',
    g400='#5E9A63', g300='#86B77E', g200='#B5D4A4', g100='#DCEBD5', g50='#EAF3E5',
    y='#F6C94E', y_l='#FDF0C9', y_d='#B8861B', o='#F2A43A', o_l='#FCE7C6', o_d='#D46B34',
    red='#D9573B', pink='#F3B7A1', sky='#BFE0E6', sky_l='#E4F2EF', water='#7FB8C4', water_d='#5C9AAA',
    brown='#8A5A3B', brown_l='#B07A52', brown_d='#5E3B26', wood='#C9925E', stone='#C8C2B2',
)

class Svg:
    def __init__(self):
        self.defs = []
        self.body = []
        self._id = 0

    def uid(self, p='g'):
        self._id += 1
        return f'{p}{self._id}'

    def add(self, s):
        self.body.append(s)

    def lin(self, stops, x1=0, y1=0, x2=0, y2=1):
        i = self.uid('l')
        st = ''.join(f'<stop offset="{o}" stop-color="{c}"/>' for o, c in stops)
        self.defs.append(f'<linearGradient id="{i}" x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}">{st}</linearGradient>')
        return f'url(#{i})'

    def rad(self, stops, cx=0.5, cy=0.5, r=0.5):
        i = self.uid('r')
        st = ''.join(f'<stop offset="{o}" stop-color="{c}" stop-opacity="{a}"/>' for o, c, a in stops)
        self.defs.append(f'<radialGradient id="{i}" cx="{cx}" cy="{cy}" r="{r}">{st}</radialGradient>')
        return f'url(#{i})'

    def svg(self):
        return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">'
                f'<defs>{"".join(self.defs)}</defs>{"".join(self.body)}</svg>')

# ---------- primitives ----------

def rect(s, x, y, w, h, fill, rx=0, op=1):
    s.add(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{rx}" fill="{fill}" opacity="{op}"/>')

def circ(s, cx, cy, r, fill, op=1):
    s.add(f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="{fill}" opacity="{op}"/>')

def ell(s, cx, cy, rx, ry, fill, op=1, rot=0):
    t = f' transform="rotate({rot} {cx} {cy})"' if rot else ''
    s.add(f'<ellipse cx="{cx}" cy="{cy}" rx="{rx}" ry="{ry}" fill="{fill}" opacity="{op}"{t}/>')

def path(s, d, fill='none', stroke=None, sw=0, op=1, cap='round', join='round'):
    st = f' stroke="{stroke}" stroke-width="{sw}" stroke-linecap="{cap}" stroke-linejoin="{join}"' if stroke else ''
    s.add(f'<path d="{d}" fill="{fill}" opacity="{op}"{st}/>')

def poly(s, pts, fill, op=1):
    s.add(f'<polygon points="{" ".join(f"{x},{y}" for x, y in pts)}" fill="{fill}" opacity="{op}"/>')

def line(s, x1, y1, x2, y2, stroke, sw, op=1):
    s.add(f'<line x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" stroke="{stroke}" stroke-width="{sw}" stroke-linecap="round" opacity="{op}"/>')

def smooth(pts, close_bottom=None):
    """Catmull-Rom through pts -> cubic path. close_bottom=y closes down to that y."""
    d = f'M{pts[0][0]:.1f},{pts[0][1]:.1f}'
    for i in range(len(pts) - 1):
        p0 = pts[max(i - 1, 0)]; p1 = pts[i]; p2 = pts[i + 1]; p3 = pts[min(i + 2, len(pts) - 1)]
        c1 = (p1[0] + (p2[0] - p0[0]) / 6, p1[1] + (p2[1] - p0[1]) / 6)
        c2 = (p2[0] - (p3[0] - p1[0]) / 6, p2[1] - (p3[1] - p1[1]) / 6)
        d += f' C{c1[0]:.1f},{c1[1]:.1f} {c2[0]:.1f},{c2[1]:.1f} {p2[0]:.1f},{p2[1]:.1f}'
    if close_bottom is not None:
        d += f' L{pts[-1][0]},{close_bottom} L{pts[0][0]},{close_bottom} Z'
    return d

def hill(s, pts, fill, bottom=H, op=1):
    path(s, smooth(pts, bottom), fill=fill, op=op)

def sky(s, top, bottom, mid=None):
    stops = [(0, top), (1, bottom)] if mid is None else [(0, top), (0.55, mid), (1, bottom)]
    rect(s, 0, 0, W, H, s.lin(stops))

def sun(s, cx, cy, r, color, glow=True):
    if glow:
        circ(s, cx, cy, r * 3.2, s.rad([(0, color, 0.55), (1, color, 0)]))
    circ(s, cx, cy, r, color)

def cloud(s, cx, cy, sc=1.0, fill='#FFFFFF', op=0.9):
    for dx, dy, r in [(-38, 6, 22), (-12, -8, 30), (20, -2, 26), (44, 8, 18)]:
        circ(s, cx + dx * sc, cy + dy * sc, r * sc, fill, op)
    rect(s, cx - 56 * sc, cy + 4 * sc, 116 * sc, 22 * sc, fill, rx=11 * sc, op=op)

def round_tree(s, x, ground, h=120, w=None, c1=None, c2=None, trunk=None):
    w = w or h * 0.62
    c1 = c1 or P['g500']; c2 = c2 or P['g600']; trunk = trunk or P['brown']
    rect(s, x - w * 0.06, ground - h * 0.42, w * 0.12, h * 0.42, trunk, rx=w * 0.04)
    ell(s, x, ground - h * 0.66, w / 2, h * 0.36, c2)
    ell(s, x - w * 0.1, ground - h * 0.72, w * 0.38, h * 0.28, c1)
    ell(s, x + w * 0.18, ground - h * 0.6, w * 0.22, h * 0.17, c1, op=0.8)

def pine(s, x, ground, h=140, c1=None, c2=None):
    c1 = c1 or P['g700']; c2 = c2 or P['g800']
    rect(s, x - h * 0.03, ground - h * 0.16, h * 0.06, h * 0.16, P['brown_d'])
    for i, (wf, yf) in enumerate([(0.42, 0.16), (0.34, 0.42), (0.25, 0.66)]):
        top = ground - h * (yf + 0.36)
        poly(s, [(x, top), (x - h * wf, ground - h * yf), (x + h * wf, ground - h * yf)], c2 if i % 2 == 0 else c1)
    poly(s, [(x, ground - h), (x - h * 0.1, ground - h * 0.8), (x, ground - h * 0.82)], c1, op=0.6)

def birch(s, x, ground, h=150):
    rect(s, x - 6, ground - h * 0.75, 12, h * 0.75, '#F1EDE2', rx=5)
    for t in (0.2, 0.35, 0.5, 0.62):
        rect(s, x - 6, ground - h * t, 7, 4, P['ink'], rx=2, op=0.7)
    ell(s, x, ground - h * 0.78, h * 0.24, h * 0.26, P['g300'])
    ell(s, x - 12, ground - h * 0.86, h * 0.16, h * 0.16, P['g200'])

def cypress(s, x, ground, h=160):
    rect(s, x - 4, ground - 18, 8, 18, P['brown_d'])
    ell(s, x, ground - h * 0.55, h * 0.13, h * 0.47, P['g800'])
    ell(s, x - 5, ground - h * 0.62, h * 0.07, h * 0.3, P['g700'])

def willow(s, x, ground, h=150):
    rect(s, x - 7, ground - h * 0.55, 14, h * 0.55, P['brown'], rx=5)
    ell(s, x, ground - h * 0.68, h * 0.42, h * 0.3, P['g400'])
    for i in range(9):
        xx = x - h * 0.38 + i * h * 0.095
        path(s, f'M{xx},{ground - h * 0.6} q{4},{h * 0.25} {-2},{h * 0.42}', stroke=P['g300'], sw=9)

def bush(s, x, ground, w=70, c=None):
    c = c or P['g500']
    for dx, r in [(-0.3, 0.3), (0.05, 0.38), (0.35, 0.28)]:
        circ(s, x + dx * w, ground - r * w * 0.6, r * w, c)

def grass_tufts(s, y0, y1, n, color, seed=1, h=14):
    rnd = random.Random(seed)
    for _ in range(n):
        x = rnd.uniform(0, W); y = rnd.uniform(y0, y1); hh = h * rnd.uniform(0.6, 1.2)
        path(s, f'M{x - 5:.0f},{y:.0f} l3,{-hh:.0f} M{x:.0f},{y:.0f} l0,{-hh * 1.25:.0f} M{x + 5:.0f},{y:.0f} l-3,{-hh:.0f}', stroke=color, sw=2.5)

def flowers(s, y0, y1, n, colors, seed=2, r=4):
    rnd = random.Random(seed)
    for _ in range(n):
        circ(s, rnd.uniform(20, W - 20), rnd.uniform(y0, y1), r * rnd.uniform(0.7, 1.2), rnd.choice(colors))

def shadow(s, cx, cy, rx, ry, op=0.18):
    ell(s, cx, cy, rx, ry, P['g900'], op=op)

def person(s, x, ground, h=110, shirt=None, pants=None, skin='#E2A47C', hair=None, pose='stand', facing=1):
    """Faceless rounded figure. pose: stand, walk, run, reach, sit, stretch, phone, throw."""
    shirt = shirt or P['o']; pants = pants or P['g800']; hair = hair or P['brown_d']
    u = h / 110
    hip = (x, ground - 48 * u)
    sh = (x, ground - 82 * u)
    lw = 9 * u
    def limb(a, b, c, color, w):
        path(s, f'M{a[0]:.1f},{a[1]:.1f} L{b[0]:.1f},{b[1]:.1f} L{c[0]:.1f},{c[1]:.1f}', stroke=color, sw=w)
    f = facing
    if pose == 'sit':
        hip = (x, ground - 30 * u); sh = (x, ground - 64 * u)
        limb(hip, (x + 26 * u * f, hip[1]), (x + 30 * u * f, ground), pants, lw * 1.2)
        limb(hip, (x + 22 * u * f, hip[1] + 2 * u), (x + 24 * u * f, ground), pants, lw * 1.2)
    elif pose in ('walk', 'run'):
        k = 1.0 if pose == 'walk' else 1.5
        limb(hip, (x + 10 * u * k * f, ground - 26 * u), (x + 18 * u * k * f, ground), pants, lw)
        limb(hip, (x - 6 * u * k * f, ground - 22 * u), (x - 18 * u * k * f, ground - (6 if pose == 'run' else 0) * u), pants, lw)
    else:
        limb(hip, (x - 6 * u, ground - 24 * u), (x - 8 * u, ground), pants, lw)
        limb(hip, (x + 6 * u, ground - 24 * u), (x + 8 * u, ground), pants, lw)
    # torso
    path(s, f'M{sh[0]:.1f},{sh[1]:.1f} L{hip[0]:.1f},{hip[1]:.1f}', stroke=shirt, sw=22 * u)
    # arms
    if pose == 'stretch':
        limb(sh, (x - 12 * u, sh[1] - 26 * u), (x - 8 * u, sh[1] - 52 * u), shirt, lw * 0.9)
        limb(sh, (x + 12 * u, sh[1] - 26 * u), (x + 8 * u, sh[1] - 52 * u), shirt, lw * 0.9)
    elif pose == 'phone':
        limb(sh, (x - 12 * u * f, sh[1] + 16 * u), (x - 12 * u * f, sh[1] + 30 * u), shirt, lw * 0.9)
        limb(sh, (x + 14 * u * f, sh[1] + 10 * u), (x + 9 * u * f, sh[1] - 16 * u), shirt, lw * 0.9)
    elif pose == 'throw':
        limb(sh, (x + 20 * u * f, sh[1] - 4 * u), (x + 38 * u * f, sh[1] - 14 * u), shirt, lw * 0.9)
        limb(sh, (x - 14 * u * f, sh[1] + 14 * u), (x - 22 * u * f, sh[1] + 30 * u), shirt, lw * 0.9)
    elif pose == 'reach':
        limb(sh, (x + 14 * u * f, sh[1] - 20 * u), (x + 20 * u * f, sh[1] - 44 * u), shirt, lw * 0.9)
        limb(sh, (x - 14 * u * f, sh[1] + 14 * u), (x - 18 * u * f, sh[1] + 30 * u), shirt, lw * 0.9)
    elif pose in ('walk', 'run'):
        k = 1.0 if pose == 'walk' else 1.4
        limb(sh, (x - 12 * u * k * f, sh[1] + 16 * u), (x - 20 * u * k * f, sh[1] + 30 * u), shirt, lw * 0.9)
        limb(sh, (x + 12 * u * k * f, sh[1] + 14 * u), (x + 22 * u * k * f, sh[1] + (20 if pose == 'run' else 30) * u), shirt, lw * 0.9)
    elif pose == 'sit':
        limb(sh, (x + 10 * u * f, sh[1] + 18 * u), (x + 24 * u * f, sh[1] + 26 * u), shirt, lw * 0.9)
    else:
        limb(sh, (x - 12 * u, sh[1] + 18 * u), (x - 14 * u, sh[1] + 34 * u), shirt, lw * 0.9)
        limb(sh, (x + 12 * u, sh[1] + 18 * u), (x + 14 * u, sh[1] + 34 * u), shirt, lw * 0.9)
    # head (faceless) + hair cap
    hx, hy = sh[0], sh[1] - 18 * u
    circ(s, hx, hy, 11.5 * u, skin)
    path(s, f'M{hx - 12 * u:.1f},{hy - 1 * u:.1f} A{12 * u:.1f},{12 * u:.1f} 0 0 1 {hx + 12 * u:.1f},{hy - 1 * u:.1f} Q{hx:.1f},{hy - 6 * u:.1f} {hx - 12 * u:.1f},{hy - 1 * u:.1f} Z', fill=hair)
    return (hx, hy), sh

def bench(s, x, ground, w=170, color=None):
    color = color or P['wood']
    dark = P['brown']
    for lx in (x - w * 0.4, x + w * 0.4):
        rect(s, lx - 5, ground - 38, 10, 38, P['g900'], rx=3)
    rect(s, x - w / 2, ground - 44, w, 10, color, rx=4)
    rect(s, x - w / 2, ground - 84, w, 9, color, rx=4)
    rect(s, x - w / 2, ground - 68, w, 9, color, rx=4)
    rect(s, x - w * 0.42, ground - 84, 6, 44, dark, rx=3)
    rect(s, x + w * 0.42 - 6, ground - 84, 6, 44, dark, rx=3)

def stars(s, n, y_max, seed=5, color='#FFFFFF'):
    rnd = random.Random(seed)
    for _ in range(n):
        circ(s, rnd.uniform(0, W), rnd.uniform(0, y_max), rnd.choice([0.8, 1.1, 1.5, 2.0]), color, op=rnd.uniform(0.45, 1))

def grain_vignette(s):
    # soft vignette to unify the set
    rect(s, 0, 0, W, H, s.rad([(0.55, '#000000', 0), (1, '#0E2A1E', 0.18)], r=0.75))
