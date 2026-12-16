"""Open dial, low book galleries, map bridge and the meridian instrument."""
from math import isqrt
from marches import bark, lamp, slab, stair
from .masonry import (COPPER, DIAL, GOLD, GLASS, GRILLE, INDIGO, LAMP, LIME, MAGENTA, PINE,
                      QUARTZ, SIDES, SKY, STONE, TURQUOISE, VIOLET, WHITE, WOOD, arch, cache,
                      desk, door, flight, pendant, resident, screen, star)
from .portal import DARK, GATE_Z, LEVELS, portal
from .tower import BRIDGE, TOWER_Z, octagon, tower

OBS_X = 54


def dial(p):
    """A twelve-hour band around an eight-pointed mosaic, readable from the belfry."""
    for x in range(-23, 24):
        for z in range(-23, 24):
            a, b = sorted((abs(x), abs(z)))
            d = x*x+z*z
            material = QUARTZ if d <= 18*18 else STONE
            if 18*18 < d <= 20*20:
                material = INDIGO
            if 20*20 < d <= 21*21:
                material = TURQUOISE
            if d <= 16*16:
                material = INDIGO if d > 14*14 else VIOLET
            if a*3+b <= 18 or 2*(b-a)+a <= 12 and a+b <= 22:
                material = GOLD if a == b or a == 0 else TURQUOISE
                if 2*a+b <= 10:
                    material = QUARTZ
            if (x == 0 or z == 0) and d > 18*18:
                material = COPPER
            if x%8 == z%8 == 0 and d > 21*21:
                material = LAMP
            p.set(x, 0, z, material)
    for x, z in ((0, 19), (10, 16), (16, 10), (19, 0), (16, -10), (10, -16)):
        for s in SIDES:
            star(p, x*s, z*s)
    for s in SIDES:
        for t in SIDES:
            star(p, 7*s, 7*t)
    star(p, 0, 0, size=3)
    p.mark('sight', 'brass_noon', (0, 1, 0), district=DIAL)


def arcade(p):
    """Facing south in local space. The inner colonnade looks onto the mosaic."""
    p.line(-24, 0, -4, 24, 4, STONE)
    p.line(-24, 0, -2, 24, 2, PINE)
    p.line(-24, 8, -4, 24, 4, DARK)
    for x in range(-20, 21, 8):
        for z in (-3, 3):
            arch(p, x, z, 4, 7)
        for a in (-4, 4):
            p.line(x+a, 7, -3, x+a, 3, bark('dark_oak', 'z'))
        p.line(x, 8, -2, x, 2, MAGENTA)
        p.line(x-1, 8, -2, x-1, 2, GLASS)
        p.line(x+1, 8, -2, x+1, 2, GLASS)
        pendant(p, x, 8, 0, 3)
        if abs(x) in (12, 20):
            p.fill(x-2, 1, -3, x+2, 3, -3, 'bookshelf')
            p.line(x-1, 1, 3, x+1, 3, stair('dark_oak', 'south'))
        if x in (-4, 4):
            p.set(x, 0, 0, LAMP)
    for z in SIDES:
        p.line(-24, 9, z*3, 24, z*3, slab('dark_prismarine'))


def drawing_bridge(p):
    """A single masonry span between two bearing walls. The lower street uses x=32."""
    p.line(17, 0, -3, 39, 3, STONE)
    for z in (-3, 0, 3):
        arch(p, 28, z, 9, BRIDGE-2, trim='bricks')
        for x in (19, 37):
            p.fill(x-1, 1, -3, x+1, 6, 3, 'bricks')
            p.line(x-1, 6, -3, x+1, 3, QUARTZ)
    for x in range(17, 40):
        p.line(x, BRIDGE-1, -3, x, 3, bark('dark_oak', 'z'))
        p.line(x, BRIDGE, -3, x, 3, QUARTZ)
        p.set(x, BRIDGE, 0, COPPER if x%2 else GOLD)
        for s in SIDES:
            p.set(x, BRIDGE, s*3, TURQUOISE)
            p.set(x, BRIDGE+1, s*3, GRILLE)
            if x%6 == 1:
                p.set(x, BRIDGE+1, s*3, WHITE)
                p.set(x, BRIDGE+2, s*3, lamp(False))
            if 21 <= x <= 35 and x%4 == 0:
                p.set(x, 0, s*3, LAMP)
    # Bronze scales from two directions converge at the key.
    for z in (-3, 3):
        for x in range(20, 37, 2):
            p.set(x, BRIDGE-1, z, LAMP if x == 28 else GOLD)
    p.mark('sight', 'sky_bridge', (28, BRIDGE+1, 0), district=SKY)
    p.mark('sight', 'shade_walk', (32, 1, 0), district=SKY)


def observatory_shell(p):
    for y in (0, 10, BRIDGE):
        for x, z, edge in octagon(14, 4):
            p.set(x, y, z, INDIGO if edge else STONE if y != 10 else PINE)
            if edge and y == BRIDGE and not (x == -14 and abs(z) <= 2):
                p.set(x, y+1, z, GLASS)
    for r in range(4):
        with p.here(0, 0, 0, r):
            for y in (0, 10):
                for x in (-7, 0, 7):
                    span = 4 if not x else 3
                    arch(p, x, 14, span, y+8, y+1, TURQUOISE)
                    if not x and not y and r == 0:
                        continue
                    for dx in range(1-span, span):
                        p.post(x+dx, 14, y+1, y+6-abs(dx),
                               MAGENTA if not dx else GLASS)
                        p.set(x+dx, y+1, 14, LIME)
                # Stepped corner buttress closes gaps between straight faces.
                for a, b in ((10, 14), (11, 13), (12, 12), (13, 11), (14, 10)):
                    p.fill(a-1, y+1, b-1, a, y+9, b, QUARTZ)
                    p.post(a, b, y+2, y+8, VIOLET)
                p.line(-10, y+9, 14, 10, 14, INDIGO)
                for x in (-10, -4, 4, 10):
                    p.set(x, y+3, 14, LAMP)
            p.line(-7, 9, 7, 7, 7, bark('dark_oak', 'x'))
            p.post(7, 7, 1, 19, 'bricks')
            p.line(-7, 19, 7, 7, 7, bark('dark_oak', 'x'))
    door(p, 'meridian_gate', 'observatory', SKY, 0, 14, half=2)
    p.post(0, 14, 6, 7, 'chain')
    # Both flights lie on the east side so the bridge arrives on a solid landing.
    flight(p, 10, 0, 5, rise=10, width=3)
    with p.here(0, 10, 0, 2):
        flight(p, -8, 0, 5, rise=10, width=3)
    # Closed cheeks, returning handrail and low screen beneath the top flight.
    p.line(5, 21, -6, 5, 5, GRILLE)
    p.line(5, 21, -6, 9, -6, GRILLE)
    p.fill(5, 11, -4, 5, 18, 5, LIME)
    for z in range(-3, 5, 3):
        p.post(5, z, 12, 16, GLASS)
        p.set(5, 17, z, LAMP)
    p.line(13, 11, -4, 13, 6, GRILLE)


def observatory(p):
    observatory_shell(p)
    # Rainproof clock comparisons and a pair of clerks' desks behind a screen.
    p.line(-8, 1, -2, -8, 6, WOOD)
    for z in range(-2, 7, 2):
        p.set(-8, 2, z, COPPER if z else lamp(False))
    screen(p, -12, -4, 5)
    resident(p, 'noon_clerk', SKY, 'cartographer', (-10, -9), (-8, -7), (-9, -7), 'cyan')
    desk(p, 2, -8, 1, 4)
    desk(p, -5, 4, 1, 4)
    p.line(0, 0, -13, 0, 13, COPPER)
    p.line(-7, 0, 0, 7, 0, QUARTZ)
    p.set(0, 1, 0, WHITE)
    p.set(0, 2, 0, 'lightning_rod')
    for y in (0, 10):
        for x in (-10, -4, 2, 9):
            for z in (-9, 0, 9):
                if (x == 9 and not z) or y and x == 9:
                    continue
                p.set(x, y, z, LAMP)
    # The middle floor preserves older arc settings and engraved scale samples.
    for z in (-9, -5, 5, 9):
        p.fill(-10, 11, z, -4, 13, z, 'bookshelf')
        p.line(-10, 14, z, -4, z, slab('dark_oak'))
    for x in range(-10, 4):
        p.set(x, 10, 0, COPPER if x%3 else LAMP)
        p.set(x, 11, -2, WHITE if x%4 else GOLD)
    desk(p, -2, 5, 11, 5)
    p.mark('sight', 'arc_tables', (-3, 11, 0), district=SKY)
    p.mark('sight', 'arc_record', (0, 1, 5), district=SKY)
    # Open quadrant, copper and pale stone tick marks facing the drawing room.
    with p.here(0, BRIDGE, 0):
        for x in (-1, 1):
            p.line(x, 1, -9, x, 9, INDIGO)
            for z in range(-9, 10):
                p.set(x, 2, z, GOLD if z%3 == 0 else QUARTZ)
        p.line(0, 0, -12, 0, 12, COPPER)
        for z in range(10):
            high = isqrt(100-z*z)
            low = isqrt(100-(z+1)*(z+1))
            p.post(0, z, low+1, high+1, COPPER if z%3 else WHITE)
        p.post(0, 0, 1, 10, QUARTZ)
        p.line(0, 1, 0, 0, 10, QUARTZ)
        p.set(0, 12, 0, LAMP)
        for x in (-10, 10):
            for z in (-8, 8):
                p.set(x, 0, z, LAMP)
        for z in (-10, -6, -2, 2, 6, 10):
            p.set(-5, 0, z, LAMP if z%3 else WHITE)
            p.set(-6, 0, z, GOLD)
        p.line(-9, 1, -11, -3, -11, WOOD)
        p.set(-8, 2, -11, lamp(False))
        p.set(-3, 2, -11, WHITE)
        cache(p, 'first_light', SKY, 'rare', -5, 1, -11)
        p.mark('landmark', 'meridian_arc', (-5, 1, 0), 'meridian_arc', district=SKY)
        p.mark('sight', 'east_stair', (7, 1, 6), district=SKY)


def stars(p):
    high = LEVELS[p.variant][1]
    with p.here(0, high, 0):
        dial(p)
        for s in SIDES:
            with p.here(s*28, 0, 0, 1 if s > 0 else 3):
                arcade(p)
        for z in (-23, 23):
            for s in SIDES:
                star(p, 17*s, z)
        # The western line is continuous across the side aisle to the library stairs.
        for x in range(-22, -58, -5):
            star(p, x, 0)
        with p.here(0, 0, GATE_Z):
            portal(p)
            # In the full city, avoid rival job sites in these unstaffed alcoves.
            p.set(-13, 1, 0, 'bookshelf')
            p.set(13, 1, 0, WHITE)
        with p.here(0, 0, TOWER_Z):
            tower(p)
            with p.here(0, BRIDGE, 0):
                screen(p, 7, -4, 4)
                resident(p, 'chart_keeper', DIAL, 'cartographer', (9, -7), (4, 4), (5, 3))
            drawing_bridge(p)
            with p.here(OBS_X, 0, 0):
                observatory(p)
