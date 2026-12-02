#!/usr/bin/env python3
"""Compose feature graphics from ParkingMap geometry, without image generation.

Marketing SVG adapter for ParkingMap.kt's drawVehicle/predictedTracks and
Driving.kt's advance/parallelLesson. These are illustrations, not UI captures.
The selected second variant can also be exported to both store listings.
"""
import argparse
import hashlib
import json
import math
import os
import re
import subprocess
from pathlib import Path
from xml.sax.saxutils import escape

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / 'composeApp/src/commonMain/kotlin/ru/alex009/apps/parking/assistant'
OUT = ROOT / 'store/graphics/feature-native'
TMP = ROOT / '.local/feature-native'
os.environ.setdefault('MAGICK_THREAD_LIMIT', '2')
MAP = (SRC / 'ParkingMap.kt').read_text()
DRIVING = (SRC / 'Driving.kt').read_text()
COLORS = {name: '#' + value for name, value in
          re.findall(r'val (\w+) = Color\(0xFF([0-9A-F]{6})\)', MAP)}
# Read the actual training-car dimensions rather than choosing an art-only car.
VEHICLE = {name: float(value) for name, value in re.findall(
    r'(\w+): Float = ([\d.]+)f', DRIVING.split('data class Vehicle', 1)[1].split(') {', 1)[0])}
W, H = VEHICLE['width'], VEHICLE['length']
FRONT = H - VEHICLE['rearOverhang']
RADIUS = VEHICLE['wheelbase'] / math.tan(math.radians(VEHICLE['maxRoadWheelAngle']))


def rect(x, y, w, h, fill, r=0, extra=''):
    return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" fill="{fill}" {extra}/>'


def path(points, color, width=2, extra=''):
    d = ' '.join(('M' if i == 0 else 'L') + f'{x:.5f},{y:.5f}' for i, (x, y) in enumerate(points))
    return f'<path d="{d}" fill="none" stroke="{color}" stroke-width="{width}" vector-effect="non-scaling-stroke" stroke-linecap="round" stroke-linejoin="round" {extra}/>'


def local(pose, right, forward):
    x, y, a = pose
    return x + math.cos(a)*right + math.sin(a)*forward, y + math.sin(a)*right - math.cos(a)*forward


def advance(pose, distance, steering):
    x, y, a = pose
    curvature = math.tan(math.radians(VEHICLE['maxRoadWheelAngle']) * steering) / VEHICLE['wheelbase']
    if abs(curvature) < .00001:
        return x + distance*math.sin(a), y - distance*math.cos(a), a
    b = a + distance*curvature
    return x + (math.cos(a)-math.cos(b))/curvature, y + (math.sin(a)-math.sin(b))/curvature, math.atan2(math.sin(b), math.cos(b))


def car(pose, color, scale, steering=0, active=False):
    """Same proportions, layers, windows, lamps and steering as drawVehicle."""
    x, y, a = pose
    # drawParkingObjects constructs a distinct Vehicle for stationary barriers.
    front_extent = FRONT if active else H * .82
    wheelbase = VEHICLE['wheelbase'] if active else H * .6
    left, top = -W/2, -front_extent
    items = [rect(left+2/scale, top+4/scale, W, H, '#000', .22, 'opacity=".22"')]
    for side in (-1, 1):
        for front in (False, True):
            cx, cy = side*W*.47, -wheelbase if front else 0
            items.append(f'<g transform="rotate({steering*VEHICLE["maxRoadWheelAngle"] if front else 0} {cx} {cy})">' +
                         rect(cx-.13, cy-.3, .26, .6, '#071924', .06) + '</g>')
    items += [rect(left, top, W, H, color, .25),
              rect(left+W*.08, top+H*.05, W*.84, H*.14, '#fff', .15, 'opacity=".14"'),
              rect(left+W*.12, top+H*.24, W*.76, H*.23, COLORS['MapBackground'], .14, 'opacity=".92"'),
              rect(left+W*.12, top+H*.65, W*.76, H*.13, COLORS['MapBackground'], .10, 'opacity=".8"')]
    for side in (.12, .78):
        items += [rect(left+W*side, top+H*.025, W*.1, H*.035, '#E7F6EB', 2/scale),
                  rect(left+W*side, top+H*.94, W*.1, H*.025, '#B84E4D', 2/scale)]
    if active:
        items += [f'<circle r=".095" fill="white"/><circle r=".045" fill="{COLORS["MapBackground"]}"/>']
    return f'<g transform="translate({x} {y}) rotate({math.degrees(a)})">' + ''.join(items) + '</g>'


def parked_car(x, rear_y, scale):
    # Barrier bounds in Driving.kt use the active car's front extent; map
    # drawing then derives its own stationary vehicle's rear-axle origin.
    rear = rear_y - FRONT + H/2 + (H*.82-H*.18)/2
    return car((x, rear, 0), '#6F8797', scale)


def predictions(pose, steering):
    items = []
    for direction in (-1, 1):
        edges = [[], []]
        p = (0, 0, 0)
        for _ in range(65):
            for edge, side in zip(edges, (-1, 1)):
                # predictedTracks is integrated in the car frame, then rotated.
                lx, ly = local(p, side*W/2, FRONT)
                edge.append(local(pose, lx, -ly))
            p = advance(p, direction*.05, steering)
        items += [path(edge, COLORS['Gold'], 2.2, 'opacity=".7"') for edge in edges]
    return ''.join(items)


def goal(x, y, width, length):
    center_y = y - (FRONT-VEHICLE['rearOverhang'])/2
    return (rect(x-width/2, center_y-length/2, width, length, COLORS['BrightMint'],
                 extra=f'fill-opacity=".13" stroke="{COLORS["BrightMint"]}" stroke-width="2.2" stroke-dasharray="8 6" vector-effect="non-scaling-stroke"') +
            f'<circle cx="{x}" cy="{center_y}" r=".45" fill="{COLORS["BrightMint"]}" opacity=".17"/>' +
            path([(x-.18, center_y), (x-.03, center_y+.15), (x+.24, center_y-.17)], COLORS['BrightMint']))


def parallel():
    turn = math.pi/4
    start = (2.2 - 2*RADIUS*(1-math.cos(turn)), 2.6 - 2*RADIUS*math.sin(turn), 0)
    route = [start]
    p = start
    for steering in (1, -1):
        count = math.ceil(RADIUS*turn/.035)
        for _ in range(count):
            p = advance(p, -RADIUS*turn/count, steering)
            route.append(p)
    assert math.dist(p[:2], (2.2, 2.6)) < 1e-8 and abs(p[2]) < 1e-8
    return start, route


def scene(kind, scale):
    _, route = parallel()
    if kind in (1, 2):
        p = route[round((len(route)-1)*(.35 if kind == 1 else .5))]
        items = [goal(2.2, 2.6, 2.7, 6), rect(3.65, -9, .25, 20, '#9DAFBA')]
        items += [parked_car(2.2, rear, scale) for rear in (-4.2, 8.4)]
        items += [path([q[:2] for q in route], COLORS['BrightMint'], 2, 'opacity=".4" stroke-dasharray="5 6"'),
                  predictions(p, 1), car(p, COLORS['BrightMint'], scale, 1, True)]
        return ''.join(items), p
    # Actual first-move lesson, with the wrong full-right reverse input.
    # Stop at first contact; do not invent a dramatic crash pose.
    p = (0, -2.8, 0)
    barriers = [[(x-.9, -1), (x+.9, -1), (x+.9, 3.4), (x-.9, 3.4)] for x in (-3, 3)]
    def body(pose):
        return [local(pose, right, forward) for right, forward in
                [(-W/2, FRONT), (W/2, FRONT), (W/2, -VEHICLE['rearOverhang']), (-W/2, -VEHICLE['rearOverhang'])]]
    def overlaps(a, b):
        for polygon in (a, b):
            for v, w in zip(polygon, polygon[1:]+polygon[:1]):
                axis = (-(w[1]-v[1]), w[0]-v[0])
                aa = [x*axis[0]+y*axis[1] for x, y in a]
                bb = [x*axis[0]+y*axis[1] for x, y in b]
                if max(aa) <= min(bb)+.00001 or max(bb) <= min(aa)+.00001:
                    return False
        return True
    for _ in range(1000):
        p = advance(p, -.01, 1)
        hit = next((b for b in barriers if overlaps(body(p), b)), None)
        if hit:
            break
    else:
        raise AssertionError('Expected native first-move collision')
    def clamped(q):
        return max(hit[0][0], min(q[0], hit[1][0])), max(-1, min(q[1], 3.4))
    corner = min(body(p), key=lambda q: math.dist(q, clamped(q)))
    ix, iy = clamped(corner)
    items = [goal(0, 2.6, 3, 6), parked_car(-3, 2.6, scale), parked_car(3, 2.6, scale),
             predictions(p, 1), car(p, '#FF9C84', scale, 1, True),
             f'<circle cx="{ix}" cy="{iy}" r=".6" fill="#FF9C84" opacity=".3"/>',
             f'<circle cx="{ix}" cy="{iy}" r=".19" fill="#FF9C84"/><circle cx="{ix}" cy="{iy}" r=".08" fill="white"/>']
    return ''.join(items), p


COPY = {
    'ru-RU': [('Когда', 'крутить руль?'), ('Парковка', 'по шагам.'), ('Ошибся?', 'Откати.')],
    'en-US': [('When should', 'you turn?'), ('Parking', 'step by step.'), ('Made a mistake?', 'Rewind.')],
}
NAMES = ['01-when-to-steer', '02-step-by-step', '03-rewind']


def svg(kind, lines):
    scale = 48 if kind != 2 else 43
    art, pose = scene(kind, scale)
    transform = ('translate(732 262)' if kind == 1 else
                 'translate(785 218) rotate(60)' if kind == 2 else 'translate(705 254)')
    font = 60 if max(map(len, lines)) < 14 else 51
    # Keep the actual scene geometry together; the layout changes its camera,
    # while the left-to-right veil makes room for a readable short headline.
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="500" viewBox="0 0 1024 500">
<title>{escape(' '.join(lines))}</title>
<defs>
 <pattern id="grid" width="53" height="53" patternUnits="userSpaceOnUse"><path d="M53 0H0V53" fill="none" stroke="#234253" stroke-width=".6"/></pattern>
 <linearGradient id="veil"><stop offset="0" stop-color="{COLORS['Ink']}"/><stop offset=".40" stop-color="{COLORS['Ink']}"/><stop offset=".60" stop-color="{COLORS['Ink']}" stop-opacity="0"/></linearGradient>
</defs>
{rect(0, 0, 1024, 500, COLORS['MapBackground'])}
{rect(0, 0, 1024, 500, 'url(#grid)')}
<g transform="{transform} scale({scale})">{art}</g>
{rect(0, 0, 1024, 500, 'url(#veil)')}
<text font-family="Arial, sans-serif" font-weight="700" font-size="{font}" letter-spacing="-1.6">
 <tspan x="76" y="233" fill="{COLORS['Paper']}">{escape(lines[0])}</tspan>
 <tspan x="76" y="309" fill="{COLORS['Gold'] if kind == 3 else COLORS['BrightMint']}">{escape(lines[1])}</tspan>
</text></svg>''', pose


def render_png(artwork, destination):
    TMP.mkdir(parents=True, exist_ok=True)
    destination.parent.mkdir(parents=True, exist_ok=True)
    source, raster = TMP/'render.svg', TMP/'render.png'
    source.write_text(artwork+'\n')
    subprocess.run(['rsvg-convert', str(source), '-o', str(raster)], check=True)
    subprocess.run(['magick', str(raster), '-alpha', 'off', '-strip', 'PNG24:'+str(destination)], check=True)


def render_selected_feature(locale, destination):
    """Shared by this CLI and render_store.py so store rebuilds keep variant 02."""
    artwork, _ = svg(2, COPY[locale][1])
    render_png(artwork, destination)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--publish-selected', action='store_true',
                        help='Also replace the RU/EN store featureGraphic.png with variant 02')
    args = parser.parse_args()
    OUT.mkdir(parents=True, exist_ok=True)
    TMP.mkdir(parents=True, exist_ok=True)
    records = []
    for locale, variants in COPY.items():
        target = OUT / locale
        target.mkdir(exist_ok=True)
        for kind, (name, lines) in enumerate(zip(NAMES, variants), 1):
            source = target / (name+'.svg')
            artwork, pose = svg(kind, lines)
            source.write_text(artwork+'\n')
            render_png(artwork, target/(name+'.png'))
            records.append({'asset': str((target/(name+'.png')).relative_to(ROOT)), 'pose': pose, 'headline': ' '.join(lines)})
        if args.publish_selected:
            render_selected_feature(locale, ROOT/'store/listings'/locale/'images/featureGraphic.png')
    # Both full-size and genuinely small previews; no generated images or
    # screenshots are inputs to this renderer.
    for locale in COPY:
        inputs = [str(OUT/locale/(name+'.png')) for name in NAMES]
        subprocess.run(['magick', 'montage', *inputs, '-tile', '1x3', '-geometry', '1024x500+0+12',
                        '-background', '#E3E9ED', str(OUT/(locale+'-preview.jpg'))], check=True)
        subprocess.run(['magick', 'montage', *inputs, '-thumbnail', '256x125', '-tile', '3x1', '-geometry', '+12+12',
                        '-background', '#E3E9ED', str(OUT/(locale+'-thumbnails.png'))], check=True)
    sources = [SRC/'ParkingMap.kt', SRC/'Driving.kt']
    manifest = {'method': 'deterministic SVG adapter of application geometry; no image generation',
                'selectedVariant': NAMES[1],
                'sourceSha256': {str(p.relative_to(ROOT)): hashlib.sha256(p.read_bytes()).hexdigest() for p in sources},
                'palette': COLORS, 'vehicle': VEHICLE, 'assets': records}
    (OUT/'provenance.json').write_text(json.dumps(manifest, ensure_ascii=False, indent=2)+'\n')
    print('Rendered six native-style concepts at 1024x500 with SVG sources and small previews.')
    if args.publish_selected:
        print('Published selected variant 02 to RU and EN store featureGraphic.png.')


if __name__ == '__main__':
    main()
