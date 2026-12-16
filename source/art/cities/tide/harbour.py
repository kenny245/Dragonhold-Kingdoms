"""A tidal entrance or a sealed water court. Both banks have dry return paths."""
from marches import bark, lamp, stair
from .arches import bridge, gate
from .joinery import (BEAM, BRONZE, COPPER, IVORY, SILL, TEAL, VERDIGRIS, bollard,
                      crates, hip, lantern, sling, vault)

BASIN = 2
INLET = 292


def waterline(z, sea):
    """West/east extents of the navigable section. Width changes are capped by stone."""
    if z <= 12:
        return max(6, min(33, 33+(z+24), 33-3*(z-3))), max(6, min(42, 42+2*(z+22), 42-4*(z-3)))
    if not sea:
        return 6, 6
    if 55 <= z <= 111:
        return 6, max(6, min(42, 6+3*(z-55), 6+2*(111-z)))
    if 137 <= z <= 181:
        return max(6, min(22, 6+2*(z-137), 6+2*(181-z))), max(6, min(17, 6+z-137, 6+181-z))
    if 197 <= z <= 268:
        return min(31, 6+2*(z-197), 6+268-z), min(34, 6+2*(z-197), 6+268-z)
    return 6, 6


def wet_columns(sea):
    """The centre pier ends at z=0. The inner slips pass behind it on both sides."""
    for z in range(-39, INLET+1 if sea else 80):
        west, east = waterline(z, sea)
        for x in range(-west, east+1):
            if z <= 0 and abs(x) <= 5:
                continue
            if -9 <= z <= 12 and 17 <= abs(x) <= 21:
                continue
            if sea and (197 <= z <= 223 and -12 <= x <= -8 or
                        237 <= z <= 268 and 8 <= x <= 12 or
                        20 <= x <= 24 and (59 <= z <= 69 or 93 <= z <= 107)):
                continue
            yield x, z


def pond(p, wet, *, sea=False):
    """A two-deep source basin, with a masonry bed below and a full collar around it."""
    rim = set()
    for x, z in sorted(wet):
        p.set(x, -3, z, 'prismarine_bricks')
        p.post(x, z, -2, -1, 'water')
        p.set(x, 0, z, None)
        for a,b in ((x+1,z),(x-1,z),(x,z+1),(x,z-1)):
            if (a,b) not in wet and not (sea and b == INLET+1):
                rim.add((a,b))
    for x, z in sorted(rim):
        p.post(x, z, -3, 0, IVORY)


def sill(p, x, z, turn, length=1):
    """Water is at local +Z. The lowest tread is flush with it. A gauge marks the exit."""
    with p.here(x,0,z,turn):
        for a in range(-length, length+1):
            if p.get(a,-1,1) != 'water' or p.get(a,-1,0) != IVORY:
                raise ValueError(('bad landing', p.at(a,0,0)))
            p.set(a, 0, 0, None)
            p.set(a, -1, -1, IVORY)
            p.set(a, 0, -1, stair(IVORY))
        for b in (length+1, -length-1):
            for y in range(4):
                p.set(b, y, 0, IVORY if not y%2 else TEAL)
            p.set(b, 4, 0, lamp(False))


def landing_steps(p, sea):
    sill(p, 0, 0, 0, 2)
    for sign in (-1, 1):
        sill(p, 17*sign, -3, 3 if sign < 0 else 1)
        bollard(p, 20*sign, -8)
    sill(p, 21, 0, 3)
    for z in (-17, -6):
        sill(p, -34, z, 3)
        sill(p, 43, z, 1)
    for x in (-12, 7):
        sill(p, x, -40, 0)
    for z in (21, 50):
        sill(p, -7, z, 3)
        sill(p, 7, z, 1)
    if not sea:
        sill(p, -7, 71, 3)
        sill(p, 7, 71, 1)
        return
    sill(p, -12, 212, 1)
    sill(p, 12, 254, 3)
    for z in (65, 98):
        sill(p, 20, z, 1)
        sill(p, 24, z, 3)
    for x, z in ((-8,216), (8,242), (8,255), (-7,73), (-7,96), (-7,118), (7,120), (43,77), (43,88),
                 (-23,151), (-23,165), (18,151), (18,165),
                 (-7,185), (7,185), (-32,216), (35,216), (-32,236), (35,236),
                 (-7,274), (7,274), (-7,286), (7,286)):
        sill(p, x, z, 3 if x < 0 else 1, 2 if z == 96 else 1)
    for x, z in ((-11,222), (11,238)):
        bollard(p, x, z)
    p.mark('dock', 'south_inlet', (0,-1,INLET), 'inlet', (7,1,INLET), 'sound')
    p.mark('dock', 'inner_basin', (0,-1,BASIN), 'basin', (0,0,0), 'basin')
    for key, water, feet, district in (
            ('fish_steps', (-6,-1,96), (-7,0,96), 'fish'),
            ('launch_steps', (42,-1,77), (43,0,77), 'slip'),
            ('outer_steps', (34,-1,216), (35,0,216), 'sound')):
        p.mark('dock', key, water, 'berth', feet, district)


def water_gate(p, sea):
    """Twin copper caps and lateral galleries mark the last narrowing of the bay."""
    with p.here(0,0,192):
        gate(p, 'water_west' if sea else 'cart_west', 'east_bank')
        for side in (-1, 1):
            with p.here(11*side,0,0):
                for i in range(4):
                    with p.here(0,0,0,i):
                        for x in (-3,3):
                            p.post(x,3,12,19,IVORY)
                        p.line(-3, 19, 3, 3, 3, SILL)
                        p.line(-3, 15, 3, 3, 3, BRONZE)
                        p.set(0, 15, 3, 'sea_lantern')
                p.slabbox(-3, -3, 3, 3, 15, IVORY)
                p.slabbox(-3, -3, 3, 3, 19, SILL)
                hip(p, 4, 4, 19, VERDIGRIS, COPPER)
                p.post(0, 0, 16, 18, 'sea_lantern')
                p.post(0, 0, 23, 24, 'dark_oak_fence')
                p.set(0, 25, 0, 'lightning_rod')
        p.mark('landmark', 'twin_portals', (-11,1,-4),
               'water_gate' if sea else 'cart_gate', district='sound')


def dry_wharf(p):
    """Former southern basin becomes two freight sheds and an open axis under a portico."""
    p.slabbox(-24, 81, 24, 235, 0, SILL)
    p.line(-2, 0, 81, 2, 232, SILL)
    p.line(0, 0, 81, 0, 232, IVORY)
    for side in (-1, 1):
        p.line(side*4, 0, 83, side*4, 231, TEAL)
        for z in (107, 155, 211):
            with p.here(side*19, 0, z):
                for a in (-3,3):
                    for b in (-7,0,7):
                        p.post(a, b, 1, 5, bark(BEAM))
                        p.set(a, 1, b, IVORY)
                    p.line(a, 6, -7, a, 7, bark(BEAM,'z'))
                p.slabbox(-4, -8, 4, 8, 6, 'jungle_planks')
                hip(p, 4, 8, 6, 'bricks', VERDIGRIS)
                crates(p, -1, -5, z != 211)
                sling(p, 0, 4)
                lantern(p, 0, 0)
        for z in (87, 119, 174, 227):
            with p.here(side*19, 0, z):
                # Wheels inset beside the cargo bed, a long tongue to the next hook.
                for x in (-2,2):
                    p.set(x, 1, -1, TEAL)
                    p.set(x, 1, 1, TEAL)
                p.slabbox(-1, -2, 1, 2, 1, 'dark_oak_planks')
                p.line(0, 1, 3, 0, 5, bark(BEAM,'z'))
                p.line(-1, 2, 0, 1, 0, 'hay_block')
    with p.here(0, 0, 132):
        for z in (-5,5):
            for x in (-11,0,11):
                vault(p, x, z, 4, 7)
            for s in (-1,1):
                p.post(20*s,z,1,7,SILL)
        for x in (-20,-15,-7,-4,4,7,15,20):
            p.line(x, 7, -5, x, 5, bark(BEAM,'z'))
            lantern(p, x, 0, 7)
        p.slabbox(-21, -6, 21, 6, 7, SILL)
        hip(p, 21, 6, 7, VERDIGRIS, BRONZE)
        p.mark('sight','cart_crossing',(0,1,0),'portico',district='slip')
    p.mark('delivery', 'pack_train', (0,1,96), 'cart', district='fish')


def outer_yards(p):
    """Tied timber, measured baskets and the rough hoists on the outer mole."""
    for side, x in ((-1,-41),(1,44)):
        with p.here(x,0,226,3 if side < 0 else 1):
            for a in (-12,0,12):
                with p.here(a,0,0):
                    sling(p, 0, 0)
                    p.line(0, 5, -3, 0, 3, bark(BEAM, 'z'))
                    p.post(0, 3, 3, 4, 'chain')
                    p.set(0, 2, 3, 'lantern hanging=true')
                    p.post(0, -3, 1, 5, bark(BEAM))
                    crates(p, -4, -5, bool(a))
        for z in (205, 221, 230, 241):
            bollard(p, -36 if side < 0 else 39, z)
    for side in (-1,1):
        for z in (257, 270, 282):
            bollard(p, side*(6+max(0,268-z)+5), z)


def harbour(p):
    sea = p.variant == 'A'
    # Make the paved apron follow every change in the shoreline. No water extends
    # into untouched columns except the one authorised opening on the southern edge.
    for z in range(-44, INLET+1 if sea else 235):
        w, e = waterline(max(-39,z), sea)
        p.line(-w-9, 0, z, e+9, z, SILL)
    p.slabbox(-42, -44, 51, 17, 0, IVORY)
    p.slabbox(-24, 34, 24, 46, 0, IVORY)
    p.slabbox(-24, 184, 24, 199, 0, IVORY)
    p.slabbox(-24, 124, 24, 140, 0, IVORY)
    if sea:
        p.slabbox(14, 53, 27, 59, 0, SILL)
        p.slabbox(14, 103, 27, 116, 0, SILL)
        p.slabbox(-49, 204, -26, 244, 0, SILL)
        p.slabbox(27, 204, 52, 244, 0, SILL)
    pond(p, set(wet_columns(sea)), sea=sea)
    landing_steps(p, sea)
    with p.here(0,0,40):
        bridge(p)
        p.mark('landmark', 'folded_arch', (0,7,1), 'bridge', district='scales')
    if sea:
        with p.here(0,0,132):
            bridge(p, 'south_crown')
        outer_yards(p)
    else:
        dry_wharf(p)
    water_gate(p, sea)
    for a in (-4,4):
        for z in (-34, -19, -6):
            bollard(p, a, z)
        p.line(a, 0, -41, a, -2, TEAL)
    for z in (16,29,53):
        for a in (-7,7):
            bollard(p, a, z)
    p.mark('sight', 'pier_head', (0,1,-3), 'basin', district='basin')
