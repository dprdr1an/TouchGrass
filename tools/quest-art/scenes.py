from lib import *

def golden_hour():
    """Golden Hour Walk: easy walk on the river loop while the sky glows before sunset."""
    s = Svg()
    sky(s, '#F6B36B', '#FCE3B0', '#F8C98A')
    sun(s, 600, 250, 46, '#FFE3A0')
    cloud(s, 260, 120, 0.8, '#FFF1D6', 0.7); cloud(s, 760, 90, 0.6, '#FFF1D6', 0.6)
    hill(s, [(0, 300), (200, 270), (420, 300), (640, 262), (960, 292)], '#C98A5A', op=0.55)
    hill(s, [(0, 330), (260, 310), (520, 336), (760, 306), (960, 326)], P['g500'])
    # river with sun glints
    path(s, smooth([(960, 350), (700, 372), (520, 360), (330, 392), (0, 400)]) + ' L0,455 ' +
         smooth([(0, 455), (300, 440), (520, 410), (720, 398), (960, 386)])[1:].replace('M', 'L', 1) + ' Z', fill='#F4C27F')
    for x, y, w in [(560, 380, 70), (620, 392, 40), (470, 402, 50), (690, 386, 30)]:
        rect(s, x, y, w, 4, '#FFF0CC', rx=2, op=0.9)
    # riverside path
    hill(s, [(0, 470), (300, 452), (600, 440), (960, 430)], '#E9C796')
    hill(s, [(0, 500), (400, 488), (960, 470)], P['g600'])
    for x in (120, 820):
        round_tree(s, x, 340, 170, c1='#6E8F45', c2='#4E7337', trunk=P['brown_d'])
    # lamp post
    rect(s, 742, 300, 6, 150, P['g900'], rx=3); circ(s, 745, 300, 11, '#FFE7A8'); circ(s, 745, 300, 30, '#FFE7A8', 0.25)
    shadow(s, 452, 452, 28, 6)
    person(s, 450, 450, 100, shirt=P['g700'], pants=P['g900'], pose='walk', facing=1)
    grass_tufts(s, 480, 540, 26, P['g800'], seed=3)
    return s

def park_loop():
    """Park Loop Challenge: one full lap of the park loop trail, seen from above the trees."""
    s = Svg()
    sky(s, '#BFE0E6', '#EAF5EC')
    cloud(s, 200, 70, 0.7); cloud(s, 780, 60, 0.8)
    hill(s, [(0, 170), (300, 150), (650, 165), (960, 150)], P['g300'])
    rect(s, 0, 190, W, 350, P['g400'])
    hill(s, [(0, 190), (480, 176), (960, 190)], P['g400'])
    # loop path (ellipse ring) around a pond
    ell(s, 480, 360, 330, 120, '#EAD9B5')
    ell(s, 480, 360, 300, 98, P['g400'])
    ell(s, 480, 362, 150, 50, P['water'])
    ell(s, 470, 356, 110, 30, '#A6D1D8')
    # dashed lap markers on the path
    for i in range(24):
        a = i / 24 * 2 * math.pi
        x = 480 + 315 * math.cos(a); y = 360 + 109 * math.sin(a)
        circ(s, x, y, 2.6, '#FFFDF6', 0.9)
    # start gate
    rect(s, 448, 452, 8, 46, P['g900']); rect(s, 504, 452, 8, 46, P['g900']); rect(s, 440, 446, 80, 10, P['o'], rx=4)
    for x, y, h in [(150, 300, 90), (230, 250, 80), (760, 250, 85), (840, 300, 95), (120, 470, 110), (860, 480, 110), (330, 262, 60), (640, 262, 64)]:
        round_tree(s, x, y, h)
    person(s, 300, 448, 62, shirt=P['o_d'], pants=P['g900'], pose='run', facing=1)
    person(s, 690, 300, 46, shirt=P['y_d'], pants=P['g800'], pose='run', facing=-1)
    bush(s, 560, 470, 60, P['g500'])
    return s

def picnic():
    """Picnic With Friends: blanket on the grass, snacks shared face to face."""
    s = Svg()
    sky(s, '#BFE0E6', '#EEF6EA')
    cloud(s, 230, 80, 0.9); cloud(s, 720, 110, 0.7)
    hill(s, [(0, 250), (300, 225), (600, 245), (960, 220)], P['g300'])
    hill(s, [(0, 290), (480, 270), (960, 290)], P['g400'])
    round_tree(s, 800, 330, 280, w=230)
    ell(s, 790, 330, 150, 18, P['g600'], op=0.5)
    # blanket in perspective with gingham
    bl = [(250, 360), (690, 360), (760, 480), (180, 480)]
    poly(s, bl, '#F4EADC')
    for i in range(1, 8):
        t = i / 8
        x0 = 250 + (180 - 250) * 0; 
        xa = 250 + (690 - 250) * t; xb = 180 + (760 - 180) * t
        path(s, f'M{xa:.0f},360 L{xb:.0f},480', stroke=P['red'], sw=10, op=0.55, cap='butt')
    for j in range(1, 4):
        t = j / 4; y = 360 + 120 * t; xl = 250 + (180 - 250) * t; xr = 690 + (760 - 690) * t
        line(s, xl, y, xr, y, P['red'], 12, 0.45)
    # basket
    rect(s, 300, 360, 120, 70, P['wood'], rx=10)
    for yy in (378, 396, 414): line(s, 306, yy, 414, yy, P['brown'], 3, 0.6)
    path(s, 'M318,362 Q360,312 402,362', stroke=P['brown'], sw=8)
    # snacks
    ell(s, 520, 420, 54, 16, '#FFFFFF'); circ(s, 500, 412, 11, P['red']); circ(s, 524, 410, 11, '#E9A13B'); circ(s, 546, 414, 10, P['g500'])
    ell(s, 620, 395, 40, 12, '#FFFFFF'); poly(s, [(598, 392), (642, 392), (620, 372)], '#F2D28A')
    for x in (450, 680):
        rect(s, x, 432, 18, 28, '#FDF0C9', rx=4); rect(s, x, 432, 18, 8, '#F6C94E', rx=3)
    # friends sitting at the edges
    person(s, 210, 470, 100, shirt=P['o'], pants=P['g800'], pose='sit', facing=1)
    person(s, 735, 470, 100, shirt=P['g600'], pants='#3D4F7A', hair='#2B1D14', skin='#B77B52', pose='sit', facing=-1)
    grass_tufts(s, 490, 540, 24, P['g600'], seed=7)
    flowers(s, 300, 350, 14, ['#FFFFFF', P['y']], seed=4)
    return s

def sketch_park():
    """Sketch in the Park: a sketchbook on a bench, drawing the tree in front of you."""
    s = Svg()
    sky(s, '#CFE6E2', '#F2F6E8')
    cloud(s, 180, 90, 0.7)
    hill(s, [(0, 280), (400, 258), (960, 276)], P['g300'])
    rect(s, 0, 300, W, 240, P['g400'])
    # the real tree (subject)
    round_tree(s, 690, 330, 260, w=210, c1=P['g400'], c2=P['g500'])
    bush(s, 830, 330, 70, P['g500'])
    # bench + sketchbook easel-style on bench
    bench(s, 330, 470, 260)
    # open sketchbook
    poly(s, [(236, 430), (330, 412), (330, 330), (236, 348)], '#FFFDF6')
    poly(s, [(330, 412), (424, 430), (424, 348), (330, 330)], '#F7F3E8')
    line(s, 330, 330, 330, 412, P['stone'], 2)
    # the drawing of the tree (pencil lines)
    path(s, 'M372,402 L372,380', stroke=P['ink'], sw=3, op=0.7)
    path(s, 'M352,380 C340,360 352,342 372,346 C392,340 406,358 394,380 Z', stroke=P['ink'], sw=2.5, op=0.7)
    path(s, 'M250,400 Q290,390 320,394', stroke=P['ink'], sw=2, op=0.35)
    path(s, 'M250,384 Q285,376 318,380', stroke=P['ink'], sw=2, op=0.35)
    # pencil
    path(s, 'M430,452 L500,430', stroke=P['y'], sw=9, cap='butt'); poly(s, [(500, 425), (500, 435), (513, 429)], '#E9C79A'); circ(s, 512, 429, 2, P['ink'])
    grass_tufts(s, 480, 540, 24, P['g600'], seed=9)
    flowers(s, 330, 470, 10, ['#FFFFFF', P['pink']], seed=11)
    return s

def call_someone():
    """Call Someone You Miss: sitting on a bench outside, on a real phone call."""
    s = Svg()
    sky(s, '#BFDDE8', '#F1F3E3')
    cloud(s, 760, 90, 0.8); cloud(s, 220, 130, 0.5)
    hill(s, [(0, 300), (300, 280), (700, 300), (960, 285)], P['g300'])
    rect(s, 0, 320, W, 220, P['g400'])
    hill(s, [(0, 320), (480, 310), (960, 320)], P['g400'])
    round_tree(s, 240, 360, 250, w=200, c1=P['g400'], c2=P['g600'])
    rect(s, 0, 456, W, 84, '#E7D7B4')
    bench(s, 520, 470, 240)
    person(s, 500, 470, 118, shirt=P['o_d'], pants='#3D4F7A', pose='sit', facing=1)
    # small phone at ear: draw over hand
    rect(s, 499, 351, 9, 18, P['ink'], rx=2)
    # sound waves + heart bubble
    for i, r in enumerate((22, 36, 50)):
        path(s, f'M{540 + r * 0.2:.0f},{345 - r * 0.6:.0f} A{r},{r} 0 0 1 {540 + r * 0.2:.0f},{345 + r * 0.6:.0f}', stroke=P['g700'], sw=4, op=0.7 - i * 0.18)
    path(s, 'M610,230 h120 a22,22 0 0 1 22,22 v42 a22,22 0 0 1 -22,22 h-82 l-24,20 v-20 h-14 a22,22 0 0 1 -22,-22 v-42 a22,22 0 0 1 22,-22 Z', fill='#FFFDF6')
    path(s, 'M670,296 C640,278 640,254 656,252 C664,251 668,256 670,262 C672,256 676,251 684,252 C700,254 700,278 670,296 Z', fill=P['red'])
    flowers(s, 330, 450, 12, ['#FFFFFF', P['y']], seed=13)
    return s

def tree_spotting():
    """Tree Spotting: five different kinds of trees side by side in the botanical garden."""
    s = Svg()
    sky(s, '#C7E4E4', '#F2F6E6')
    cloud(s, 470, 70, 0.8)
    hill(s, [(0, 330), (480, 312), (960, 330)], P['g300'])
    rect(s, 0, 360, W, 180, P['g400'])
    ground = 400
    pine(s, 190, ground, 210)
    birch(s, 330, ground, 200)
    round_tree(s, 480, ground, 240, w=190, c1=P['g400'], c2=P['g500'])
    willow(s, 640, ground, 210)
    cypress(s, 780, ground, 230)
    for x in (190, 330, 480, 640, 780):
        shadow(s, x, ground + 4, 46, 8, 0.15)
        rect(s, x - 14, ground + 22, 28, 16, '#FFFDF6', rx=4)   # blank garden plaque
        rect(s, x - 2, ground + 38, 4, 14, P['brown_d'])
    hill(s, [(0, 500), (480, 470), (960, 500)], '#E7D7B4')
    flowers(s, 430, 470, 16, [P['pink'], '#FFFFFF', P['y']], seed=15)
    return s

def bird_watch():
    """Bird Watching: three different birds by the lake, binoculars on the rail."""
    s = Svg()
    sky(s, '#DDEEEA', '#F6F0DC')
    sun(s, 820, 120, 30, '#FFE7A8')
    hill(s, [(0, 280), (300, 250), (600, 275), (960, 245)], P['g300'])
    rect(s, 0, 290, W, 120, P['water']); rect(s, 0, 290, W, 30, '#A6D1D8')
    for x, y, w in [(200, 330, 90), (520, 350, 120), (760, 320, 70)]:
        rect(s, x, y, w, 4, '#E4F2EF', rx=2, op=0.8)
    # reeds
    for i in range(14):
        x = 60 + i * 18
        path(s, f'M{x},{420} q{6},-50 {2},-{90 + (i % 3) * 14}', stroke=P['g600'], sw=4)
    for x in (80, 116, 152):
        ell(s, x + 4, 330 - (x % 3) * 8, 5, 14, P['brown'])
    rect(s, 0, 400, W, 140, P['g400'])
    # branch with birds
    path(s, 'M960,190 C800,200 640,182 500,228', stroke=P['brown_d'], sw=12)
    path(s, 'M620,192 l-30,-30', stroke=P['brown_d'], sw=7)
    for cx, cy, body, belly in [(560, 200, '#3E7CB1', '#DCEBF0'), (670, 178, P['red'], '#F6D7C8'), (770, 180, P['y_d'], P['y_l'])]:
        ell(s, cx, cy, 24, 18, body); ell(s, cx + 3, cy + 5, 14, 11, belly); circ(s, cx - 18, cy - 12, 12, body)
        poly(s, [(cx - 28, cy - 13), (cx - 40, cy - 9), (cx - 28, cy - 7)], P['o']); circ(s, cx - 20, cy - 14, 2.6, P['ink'])
        poly(s, [(cx + 16, cy - 4), (cx + 38, cy + 4), (cx + 18, cy + 8)], body)
    # flying bird
    path(s, 'M330,150 q14,-14 28,0 q14,-14 28,0', stroke=P['ink'], sw=4, op=0.7)
    # wooden rail + binoculars
    rect(s, 0, 440, W, 14, P['wood']); rect(s, 0, 478, W, 12, P['wood'])
    for x in (60, 330, 600, 870): rect(s, x, 430, 16, 110, P['brown'], rx=3)
    for x in (420, 470):
        rect(s, x, 398, 40, 46, P['g900'], rx=14); circ(s, x + 20, 444, 18, P['g800']); circ(s, x + 20, 444, 10, '#7FB8C4')
    rect(s, 452, 408, 24, 16, P['g800'], rx=4)
    return s

def bike_brunch():
    """Bike to Brunch: riding the harbour path to a café with outdoor seating."""
    s = Svg()
    sky(s, '#BFE0EE', '#F2F3E2')
    cloud(s, 260, 90, 0.8); cloud(s, 700, 70, 0.6)
    # harbour water + boats
    rect(s, 0, 250, W, 120, P['water']); rect(s, 0, 250, W, 18, '#A6D1D8')
    for x, c in [(150, P['red']), (330, '#FFFDF6')]:
        poly(s, [(x - 50, 300), (x + 50, 300), (x + 36, 322), (x - 36, 322)], c)
        line(s, x, 300, x, 230, P['g900'], 4); poly(s, [(x + 2, 236), (x + 2, 296), (x + 46, 296)], '#FFFDF6' if c != '#FFFDF6' else P['y'])
    # café with striped awning on the right
    rect(s, 640, 200, 320, 180, '#F4EADC')
    for i in range(8):
        poly(s, [(640 + i * 40, 200), (680 + i * 40, 200), (690 + i * 40, 240), (650 + i * 40, 240)], P['g600'] if i % 2 == 0 else '#FFFDF6')
    rect(s, 690, 262, 90, 70, '#A6D1D8', rx=4); rect(s, 820, 262, 90, 118, P['g700'], rx=4)
    # path
    rect(s, 0, 370, W, 170, '#E2D2B0')
    hill(s, [(0, 470), (480, 460), (960, 470)], P['g400'])
    line(s, 0, 420, 620, 420, '#FFFDF6', 5, 0.9)
    # outdoor table with pancakes (in front of the café)
    rect(s, 760, 380, 8, 74, P['g900']); ell(s, 764, 380, 56, 11, '#FFFDF6')
    ell(s, 764, 371, 30, 7, '#F2D28A'); ell(s, 764, 364, 28, 7, '#E8B96A'); ell(s, 764, 358, 10, 4, P['y'])
    rect(s, 820, 392, 8, 62, P['g900']); rect(s, 812, 372, 40, 8, P['g700'], rx=3); rect(s, 840, 340, 8, 40, P['g700'], rx=3)
    s.add('<g transform="translate(70,0)">')
    # bike + rider
    def wheel(cx, cy):
        circ(s, cx, cy, 34, 'none'); s.add(f'<circle cx="{cx}" cy="{cy}" r="32" fill="none" stroke="{P["ink"]}" stroke-width="7"/>')
        circ(s, cx, cy, 5, P['ink'])
    wheel(300, 430); wheel(430, 430)
    path(s, 'M300,430 L350,380 L430,430 M350,380 L405,378 L430,430 M300,430 L370,430 L405,378 M342,366 L362,366 M405,378 L398,356 L418,352', stroke=P['g700'], sw=7)
    rect(s, 410, 340, 40, 22, P['wood'], rx=4)  # front basket
    ell(s, 430, 336, 14, 8, '#E8B96A')           # croissant
    person(s, 360, 420, 112, shirt=P['o'], pants=P['g900'], pose='walk', facing=1)
    path(s, 'M345,313 A15,15 0 0 1 375,313 Z', fill=P['g600'])   # helmet on the head
    rect(s, 343, 310, 38, 6, P['g700'], rx=3)
    s.add('</g>')
    return s

def hilltop_hike():
    """Hilltop Hike: zig-zag trail to the summit marker, big view at the top."""
    s = Svg()
    sky(s, '#A9D3E3', '#EEF4E6')
    sun(s, 170, 110, 34, '#FFF1C2')
    cloud(s, 760, 100, 0.8)
    hill(s, [(0, 330), (180, 260), (360, 300), (560, 240), (760, 290), (960, 250)], '#9CC3A8')
    hill(s, [(0, 400), (160, 330), (300, 360), (480, 150), (660, 360), (820, 320), (960, 380)], P['g500'])
    hill(s, [(330, 300), (480, 150), (630, 300)], P['g400'], op=0.6)
    # zig-zag trail
    path(s, 'M560,540 L380,470 L560,410 L420,350 L520,290 L460,235 L482,170', stroke='#E9D9B4', sw=12)
    # summit marker flag
    rect(s, 478, 112, 6, 50, P['g900']); poly(s, [(484, 114), (524, 126), (484, 138)], P['o'])
    rect(s, 466, 156, 30, 14, P['stone'], rx=3)
    # eagle
    path(s, 'M640,150 q20,-18 40,0 q20,-18 40,0', stroke=P['ink'], sw=5)
    person(s, 470, 230, 46, shirt=P['red'], pants=P['g900'], pose='reach', facing=1)
    for x, y, h in [(90, 470, 120), (150, 490, 140), (820, 470, 130), (880, 500, 150), (760, 520, 110)]:
        pine(s, x, y, h)
    hill(s, [(0, 520), (480, 500), (960, 520)], P['g700'])
    return s

def plant_something():
    """Plant Something: a pot, soil and a new sprout on the windowsill, watering can ready."""
    s = Svg()
    rect(s, 0, 0, W, H, '#F4EADC')
    # window with garden view
    rect(s, 250, 50, 460, 300, '#FFFDF6', rx=10)
    rect(s, 266, 66, 428, 268, s.lin([(0, '#BFE0E6'), (1, '#E6F2E3')]), rx=4)
    hill(s, [(266, 280), (420, 250), (560, 270), (694, 245)], P['g300'], bottom=334)
    round_tree(s, 340, 300, 120, c1=P['g400'], c2=P['g500']); round_tree(s, 620, 290, 100)
    rect(s, 474, 66, 12, 268, '#FFFDF6'); rect(s, 266, 194, 428, 10, '#FFFDF6')
    # sill
    rect(s, 210, 350, 540, 26, P['wood'], rx=6); rect(s, 0, 376, W, 164, '#E9DCC6')
    # pot with sprout
    poly(s, [(410, 470), (550, 470), (535, 360), (425, 360)], P['o_d'])
    rect(s, 410, 348, 140, 24, '#E07A45', rx=6)
    ell(s, 480, 352, 62, 9, P['brown_d'])
    path(s, 'M480,350 C478,320 482,300 480,270', stroke=P['g600'], sw=7)
    path(s, 'M480,300 C450,300 430,280 432,262 C456,262 476,278 480,300 Z', fill=P['g500'])
    path(s, 'M481,285 C506,286 528,266 528,248 C504,248 484,264 481,285 Z', fill=P['g400'])
    # watering can
    path(s, 'M610,470 L610,410 Q610,396 624,396 L690,396 Q704,396 704,410 L704,470 Z', fill=P['g600'])
    path(s, 'M610,420 L566,382 L560,388 L604,440', fill=P['g600'])
    path(s, 'M704,412 C738,410 738,452 704,452', stroke=P['g700'], sw=8)
    for i in range(3): line(s, 556 - i * 10, 380 + i * 6, 540 - i * 12, 392 + i * 10, P['water'], 4, 0.8)
    # seed packet (no text) + trowel
    rect(s, 260, 400, 80, 70, '#FFFDF6', rx=6); circ(s, 300, 428, 16, P['y']); circ(s, 300, 428, 7, P['o_d'])
    path(s, 'M350,470 L380,430', stroke=P['brown'], sw=10); poly(s, [(374, 432), (398, 400), (404, 424), (386, 440)], P['stone'])
    return s

def no_phone_coffee():
    """No-Phone Coffee: a cup of coffee at a café window table, no screen in sight."""
    s = Svg()
    rect(s, 0, 0, W, H, '#EADBC4')
    # café window with street trees
    rect(s, 120, 40, 720, 290, '#6B4A33', rx=10)
    rect(s, 136, 56, 688, 258, s.lin([(0, '#CFE6E2'), (1, '#F3EBD6')]), rx=4)
    hill(s, [(136, 270), (480, 255), (824, 270)], P['g300'], bottom=314)
    for x in (230, 420, 640, 760): round_tree(s, x, 300, 130, c1=P['g400'], c2=P['g500'])
    rect(s, 476, 56, 8, 258, '#6B4A33')
    # hanging plant
    line(s, 200, 0, 200, 40, P['brown_d'], 3); bush(s, 200, 60, 50, P['g500'])
    # table
    rect(s, 0, 360, W, 180, '#C99B6D'); rect(s, 0, 360, W, 10, '#B48256')
    # saucer + cup + steam
    ell(s, 470, 470, 120, 24, '#FFFDF6'); ell(s, 470, 466, 92, 16, '#EFE8DA')
    path(s, 'M398,382 L408,458 Q470,476 532,458 L542,382 Z', fill='#FFFDF6')
    ell(s, 470, 382, 72, 16, '#F2EBDD'); ell(s, 470, 384, 62, 11, '#6E4426')
    path(s, 'M452,384 c10,-6 26,-6 36,0 c-10,6 -26,6 -36,0 z', fill='#C99B6D')
    path(s, 'M542,400 C584,398 584,446 532,446', stroke='#FFFDF6', sw=14)
    for x in (440, 474, 506):
        path(s, f'M{x},350 C{x - 14},325 {x + 14},310 {x},285', stroke='#FFFDF6', sw=6, op=0.75)
    # croissant on small plate + spoon
    ell(s, 720, 470, 70, 16, '#FFFDF6')
    path(s, 'M670,462 C680,430 760,430 770,462 C750,450 690,450 670,462 Z', fill='#E2A659')
    for x in (700, 720, 740): line(s, x, 440, x - 4, 456, '#B97A35', 3)
    path(s, 'M600,490 L640,470', stroke='#C8C2B2', sw=6)
    # a book instead of a phone
    rect(s, 150, 430, 140, 50, P['g600'], rx=4); rect(s, 150, 470, 140, 10, '#FFFDF6', rx=2)
    return s

def farmers_market():
    """Farmers Market Haul: a stall under a striped awning, crates of fresh produce."""
    s = Svg()
    sky(s, '#C3E2E8', '#F4F1E0')
    cloud(s, 820, 70, 0.7)
    hill(s, [(0, 250), (480, 230), (960, 248)], P['g300'])
    rect(s, 0, 300, W, 240, '#E7D7B4')
    # stall frame + awning
    for x in (170, 790): rect(s, x - 6, 120, 12, 300, P['brown'])
    path(s, 'M150,120 L810,120 L810,180 L150,180 Z', fill='#FFFDF6')
    for i in range(11):
        x = 150 + i * 60
        path(s, f'M{x},120 L{x + 30},120 L{x + 30},180 L{x},180 Z', fill=P['g600'] if i % 2 == 0 else '#FFFDF6')
    for i in range(11):
        cx = 165 + i * 60
        path(s, f'M{cx - 30},180 a30,22 0 0 0 60,0 Z', fill=P['g600'] if i % 2 == 0 else '#FFFDF6')
    # counter
    rect(s, 150, 330, 660, 120, P['wood'], rx=8); rect(s, 150, 330, 660, 14, P['brown_l'], rx=6)
    # crates of produce
    def crate(x, color, r, n=7, shape='circle', leaf=None):
        rect(s, x, 270, 140, 70, P['brown_l'], rx=6); line(s, x + 8, 300, x + 132, 300, P['brown'], 3, 0.5)
        rnd = random.Random(x)
        for i in range(n):
            cx = x + 20 + (i % 4) * 33 + (8 if i >= 4 else 0); cy = 266 - (i // 4) * 16
            if shape == 'carrot':
                poly(s, [(cx - 8, cy - 12), (cx + 8, cy - 12), (cx, cy + 24)], color); path(s, f'M{cx},{cy - 12} l-6,-14 M{cx},{cy - 12} l6,-14', stroke=P['g500'], sw=4)
            else:
                circ(s, cx, cy, r, color)
                if leaf: ell(s, cx + 4, cy - r, 5, 3, leaf, rot=-30)
    crate(180, P['red'], 15, leaf=P['g600'])
    crate(340, P['o'], 0, shape='carrot')
    crate(500, '#7DB04B', 14)
    crate(650, '#8E4C8A', 13)
    # basket of greens on counter + paper bag
    bush(s, 330, 380, 60, P['g500']); rect(s, 290, 372, 90, 50, P['wood'], rx=8)
    rect(s, 600, 352, 70, 80, '#D7B98D', rx=4); circ(s, 620, 350, 14, P['red']); ell(s, 646, 346, 20, 10, P['y'])
    # shopper with tote
    person(s, 860, 500, 120, shirt=P['y_d'], pants=P['g800'], pose='stand')
    rect(s, 872, 430, 30, 36, '#F4EADC', rx=4); bush(s, 887, 432, 22, P['g400'])
    return s

def sunrise_stretch():
    """Sunrise Stretch: morning stretch on a mat in the park as the sun comes up."""
    s = Svg()
    sky(s, '#F7C7A6', '#FFF1D6', '#FBD9B5')
    sun(s, 480, 300, 70, '#FFE09A')
    for i in range(10):
        a = math.pi + i * math.pi / 9
        line(s, 480 + 100 * math.cos(a), 300 + 100 * math.sin(a), 480 + 150 * math.cos(a), 300 + 150 * math.sin(a), '#FFE7B6', 5, 0.7)
    hill(s, [(0, 330), (250, 300), (500, 320), (760, 295), (960, 320)], '#A9B98A')
    hill(s, [(0, 380), (480, 360), (960, 380)], P['g400'])
    rect(s, 0, 380, W, 160, P['g400'])
    for x, h in [(110, 200), (850, 220)]: round_tree(s, x, 390, h, c1='#7FA663', c2='#5F8A4C')
    # mat
    poly(s, [(370, 470), (590, 470), (620, 510), (340, 510)], P['g700'])
    poly(s, [(370, 470), (590, 470), (594, 476), (366, 476)], P['g600'])
    person(s, 480, 488, 150, shirt=P['o_d'], pants=P['g900'], pose='stretch')
    rect(s, 640, 470, 34, 44, '#FFFDF6', rx=8); rect(s, 640, 470, 34, 10, P['g600'], rx=5)  # bottle
    grass_tufts(s, 400, 540, 30, P['g600'], seed=21)
    flowers(s, 420, 540, 12, ['#FFFFFF', P['y']], seed=22)
    return s

def trail_run():
    """Trail Run 5K: running a dirt trail through the woods, roots and all."""
    s = Svg()
    sky(s, '#CFE5DB', '#EFF3E3')
    hill(s, [(0, 240), (300, 210), (620, 235), (960, 205)], '#A7C8A3')
    for i, x in enumerate(range(-20, 1000, 70)):
        pine(s, x, 300 + (i % 3) * 8, 170 + (i % 4) * 20, c1='#4F8A62', c2='#3E7352')
    rect(s, 0, 300, W, 240, P['g500'])
    # dirt trail winding to the front
    path(s, smooth([(470, 300), (520, 340), (430, 390), (560, 450), (420, 540)]) + ' L640,540 ' +
         smooth([(640, 540), (700, 450), (560, 390), (600, 340), (500, 300)])[1:].replace('M', 'L', 1) + ' Z', fill='#C9A273')
    # roots
    for d in ['M500,460 q30,-10 60,4', 'M470,500 q40,-14 90,0', 'M520,420 q20,-8 40,2']:
        path(s, d, stroke=P['brown_d'], sw=6)
    for x, h in [(80, 260), (200, 300), (780, 290), (900, 250)]:
        pine(s, x, 540, h, c1=P['g700'], c2=P['g800'])
    shadow(s, 520, 404, 30, 6)
    person(s, 520, 400, 130, shirt=P['o'], pants=P['g900'], pose='run', facing=-1)
    # km post
    rect(s, 652, 360, 12, 70, P['wood'], rx=3); rect(s, 640, 350, 36, 22, P['y'], rx=4)
    bush(s, 360, 420, 60, P['g600']); bush(s, 700, 460, 70, P['g600'])
    return s

def frisbee():
    """Frisbee in the Park: a crew tossing a frisbee across the field."""
    s = Svg()
    sky(s, '#B5DCEA', '#EEF6EA')
    cloud(s, 180, 90, 0.9); cloud(s, 820, 120, 0.6)
    hill(s, [(0, 300), (300, 275), (650, 296), (960, 270)], P['g300'])
    rect(s, 0, 320, W, 220, P['g400'])
    for x, h in [(80, 180), (900, 200)]: round_tree(s, x, 340, h)
    # mowing stripes
    for i in range(6): rect(s, 0, 330 + i * 36, W, 18, P['g500'], op=0.35)
    # flight arc + disc
    path(s, 'M260,330 Q480,150 690,300', stroke='#FFFDF6', sw=4, op=0.85)
    for i, x in enumerate((300, 340, 380)): circ(s, x, 300 - i * 30, 3, '#FFFDF6', 0.8)
    ell(s, 520, 214, 38, 11, P['o_d'], rot=-12); ell(s, 520, 210, 30, 7, P['o'], rot=-12)
    person(s, 250, 460, 130, shirt=P['g700'], pants='#3D4F7A', pose='throw', facing=1)
    person(s, 720, 470, 130, shirt=P['y_d'], pants=P['g900'], skin='#B77B52', hair='#2B1D14', pose='reach', facing=-1)
    person(s, 600, 420, 80, shirt=P['red'], pants=P['g800'], pose='run', facing=1)
    for x in (250, 720, 600): shadow(s, x, 462 if x != 600 else 422, 26, 6)
    grass_tufts(s, 480, 540, 24, P['g600'], seed=31)
    return s

def cloud_watch():
    """Cloud Watching: lying back in the grass, finding shapes in the clouds."""
    s = Svg()
    sky(s, '#8FC8E0', '#DDF0F0')
    # a whale-shaped cloud and a bunny-shaped cloud, plus regular ones
    for cx, cy, r in [(360, 170, 60), (420, 150, 70), (500, 160, 62), (560, 178, 46)]:
        circ(s, cx, cy, r, '#FFFFFF')
    rect(s, 300, 170, 300, 60, '#FFFFFF', rx=30)
    path(s, 'M600,190 q40,-40 70,-20 q-20,10 -26,30 q24,-4 40,10 q-40,10 -84,0 Z', fill='#FFFFFF')  # tail
    circ(s, 330, 172, 6, '#BFDDE8')                                                     # eye spot
    for cx, cy, r in [(760, 260, 34), (790, 246, 26), (734, 268, 22)]: circ(s, cx, cy, r, '#FFFFFF', 0.95)
    ell(s, 772, 214, 9, 26, '#FFFFFF', rot=-10); ell(s, 792, 216, 9, 24, '#FFFFFF', rot=12)  # bunny ears
    cloud(s, 170, 300, 0.9, '#FFFFFF', 0.85)
    # grass blades framing the bottom (viewer lying in the grass)
    hill(s, [(0, 420), (240, 400), (480, 430), (720, 398), (960, 420)], P['g400'])
    rnd = random.Random(41)
    for i in range(70):
        x = i * 14 + rnd.uniform(-5, 5); h = rnd.uniform(60, 150)
        bend = rnd.uniform(-30, 30)
        path(s, f'M{x - 6:.0f},540 Q{x + bend / 2:.0f},{540 - h / 2:.0f} {x + bend:.0f},{540 - h:.0f} Q{x + bend / 2 + 4:.0f},{540 - h / 2:.0f} {x + 6:.0f},540 Z',
             fill=rnd.choice([P['g500'], P['g600'], P['g400']]))
    flowers(s, 460, 520, 10, ['#FFFFFF', P['y']], seed=42, r=6)
    # a sun hat resting in the grass
    ell(s, 470, 500, 70, 16, '#E9C796'); ell(s, 470, 486, 38, 22, '#F2D8A8'); rect(s, 434, 488, 72, 8, P['o_d'], rx=3)
    return s

def stargazing():
    """Stargazing Session: a clear night at the lookout, a constellation overhead."""
    s = Svg()
    sky(s, '#0E1F33', '#2C4A63', '#18324A')
    stars(s, 140, 360, seed=51)
    # milky way band
    path(s, 'M0,330 C260,200 600,160 960,40 L960,120 C620,230 280,270 0,400 Z', fill='#FFFFFF', op=0.06)
    # Big Dipper-like constellation with lines
    pts = [(560, 90), (620, 110), (680, 120), (735, 140), (760, 200), (835, 205), (845, 145)]
    for a, b in zip(pts, pts[1:]): line(s, *a, *b, '#DCE8F2', 2, 0.6)
    line(s, 735, 140, 845, 145, '#DCE8F2', 2, 0.6)
    for x, y in pts: circ(s, x, y, 5, '#FFF6D8'); circ(s, x, y, 12, '#FFF6D8', 0.18)
    circ(s, 160, 110, 26, '#F4EEDC'); circ(s, 172, 102, 22, '#0E1F33')  # crescent moon
    # hills & lookout
    hill(s, [(0, 400), (240, 360), (500, 390), (760, 350), (960, 380)], '#1E3A3A')
    hill(s, [(0, 460), (300, 430), (560, 450), (960, 420)], '#16302A')
    for x, h in [(80, 150), (130, 120), (880, 160)]: pine(s, x, 470, h, c1='#18332C', c2='#11261F')
    # blanket + telescope
    poly(s, [(360, 470), (600, 470), (630, 500), (330, 500)], '#3F5F7F')
    path(s, 'M500,470 L470,400 M500,470 L530,400 M500,470 L500,410', stroke='#0B1622', sw=5)
    path(s, 'M440,380 L570,330', stroke='#C9D6E2', sw=20, cap='butt'); path(s, 'M560,334 L584,325', stroke='#8FA4B8', sw=26, cap='butt')
    person(s, 640, 470, 104, shirt='#2F6E47', pants='#0B1622', skin='#C99172', hair='#1A120C', pose='reach', facing=-1)
    # thermos
    rect(s, 380, 446, 18, 30, '#D46B34', rx=4)
    rect(s, 0, 500, W, 40, '#11261F')
    return s

def default():
    """Fallback for unknown keys: a calm, generic outdoor scene in the same style."""
    s = Svg()
    sky(s, '#BFE0E6', '#F2F6E8')
    sun(s, 700, 140, 40, '#FFE9A8')
    cloud(s, 260, 110, 0.8)
    hill(s, [(0, 330), (260, 280), (520, 320), (760, 270), (960, 310)], P['g300'])
    hill(s, [(0, 400), (300, 360), (640, 390), (960, 350)], P['g500'])
    hill(s, [(0, 470), (480, 440), (960, 470)], P['g600'])
    path(s, smooth([(470, 360), (520, 400), (440, 450), (520, 540)]) + ' L600,540 ' +
         smooth([(600, 540), (530, 450), (590, 400), (500, 360)])[1:].replace('M', 'L', 1) + ' Z', fill='#E9D9B4')
    for x, h in [(200, 200), (780, 180)]: round_tree(s, x, 420, h)
    grass_tufts(s, 470, 540, 20, P['g800'], seed=61)
    return s

ALL = dict(golden_hour=golden_hour, park_loop=park_loop, picnic=picnic, sketch_park=sketch_park,
           call_someone=call_someone, tree_spotting=tree_spotting, bird_watch=bird_watch, bike_brunch=bike_brunch,
           hilltop_hike=hilltop_hike, plant_something=plant_something, no_phone_coffee=no_phone_coffee,
           farmers_market=farmers_market, sunrise_stretch=sunrise_stretch, trail_run=trail_run, frisbee=frisbee,
           cloud_watch=cloud_watch, stargazing=stargazing, default=default)
