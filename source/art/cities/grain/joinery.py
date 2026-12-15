"""Reusable details of the bastide. A room looks south, with floor at y=0."""
from marches import bark, front, jobs, lamp, slab, stair

LIME = 'smooth_sandstone'
PLASTER = 'white_terracotta'
STONE = 'stone_bricks'
OAK = 'oak_planks'
DARK = 'dark_oak_planks'
LIGHT = 'birch_planks'
POST = bark('dark_oak')
BEAM = bark('dark_oak', 'x')
TIE = bark('dark_oak', 'z')
GLASS = 'yellow_stained_glass'
BRASS = 'waxed_cut_copper'
GILT = 'yellow_terracotta'
CLOTH = 'yellow_wool'
FENCE = 'oak_fence'
SIGNS = ('yellow', 'white', 'orange', 'green', 'brown')
BOTH = (-1, 1)


def doorway(p, name, purpose, district, pos):
    p.mark('door', 'door_' + name, pos, purpose, district=district)


def find(p, name, tier, district, x, y, z, facing='south'):
    dx, dz = {'south': (0, 1), 'north': (0, -1), 'west': (-1, 0), 'east': (1, 0)}[facing]
    p.set(x, y, z, front('chest', facing, 'type=single'))
    p.mark('loot', 'chest_' + name, (x, y, z), tier, (x+dx, y, z+dz), district)


def counter(p, name, service, district, x, z, trim=BRASS):
    """The public side of a three-place counter. Business state lives outside the plan."""
    p.line(x-1, 1, z, x+1, z, DARK)
    p.set(x, 1, z, trim)
    p.set(x-1, 2, z, lamp(False))
    p.mark('shop', 'shop_' + name, (x, 1, z), service, (x, 1, z+1), district)


def bed(p, x, z, y=1, color='yellow'):
    for i, part in enumerate(('head', 'foot')):
        p.set(x, y, z+i, front(color+'_bed', 'north', 'part='+part))


def home(p, name, job, district, x, z):
    """A sleeping nook and job site, open to the south. Keep x+1 clear for the resident."""
    bed(p, x, z)
    p.set(x+2, 1, z, jobs[job])
    p.home('home_'+name, job, (x+1, 1, z+1), (x, 1, z), (x+2, 1, z), district)


def pendant(p, x, y, z, length=1):
    if length > 1:
        p.post(x, z, y+1, y+length-1, 'chain')
    p.set(x, y, z, lamp())
    if p.get(x, y+length, z) == 'air':
        p.set(x, y+length, z, BEAM)


def standard(p, x, z, h=4):
    p.set(x, 1, z, 'chiseled_sandstone')
    p.post(x, z, 2, h-1, FENCE)
    p.set(x, h, z, lamp(False))


def sheaf(p, x, y, z, material=CLOTH):
    """A raised, branching ear of wheat on a wall, five wide and seven high."""
    p.post(x, z, y, y+5, material)
    for i in range(3):
        for side in BOTH:
            p.set(x+side, y+i*2, z, material)
            p.set(x+2*side, y+i*2+1, z, material)
    p.set(x, y+6, z, material)


def flour(p, x, y, z):
    p.set(x, y, z, 'white_wool')
    p.set(x, y+1, z, 'sandstone_slab')


def pier(p, x, z, top, timber=True, y=1):
    p.set(x, y, z, 'chiseled_sandstone')
    p.post(x, z, y+1, top-1, POST if timber else LIME)
    p.set(x, top, z, BEAM if timber else 'cut_sandstone')


def arch(p, a, b, z, top=6, *, y=1, trim=LIME):
    """One bay of a covered street. Shoulder blocks sit above the cart clearance."""
    for x, k, f in ((a, 1, 'west'), (b, -1, 'east')):
        pier(p, x, z, top, False, y)
        p.set(x+k, top-1, z, stair('smooth_sandstone', f, True))
        if b-a >= 7:
            p.set(x+k, top-1, z, trim)
            p.set(x+k, top-2, z, stair('smooth_sandstone', f, True))
            p.set(x+2*k, top-1, z, stair('smooth_sandstone', f, True))
    p.line(a, top, z, b, z, trim)
    p.set((a+b)//2, top, z, 'chiseled_sandstone')


def frame(p, w, d, eave, *, tone=PLASTER, levels=1, variant=0):
    """Half-timbered infill, stone quoins, cross windows, and a beam grid on each floor."""
    p.line(-w, 0, -d, w, d, LIGHT if variant % 3 == 1 else OAK)
    for rot in range(4):
        with p.here(0, 0, 0, rot):
            a, b = (d, w) if rot % 2 else (w, d)
            p.fill(-a, 1, b, a, eave, b, tone)
            p.line(-a, 0, b, a, b, STONE)
            p.line(-a, 1, b, a, b, LIME)
            p.line(-a, eave, b, a, b, BEAM)
            bays = max(2, round(a*2/(5+variant % 3)))
            studs = [round(i*2*a/bays)-a for i in range(bays+1)]
            for x in studs:
                p.post(x, b, 1, eave-1, POST)
                if abs(x) == a:
                    p.post(x, b, 1, min(3, eave-1), 'cut_sandstone')
                    p.set(x, 1, b+1, stair('smooth_sandstone', 'north'))
                p.set(x, eave-1, b+1, stair('dark_oak', 'north', True))
            for level in range(levels):
                y = 6*level
                if y:
                    p.line(-a, y, b, a, b, BEAM)
                for i, (left, right) in enumerate(zip(studs, studs[1:])):
                    center = (left+right)//2
                    double = right-left >= 5 and (variant+i+rot+level) % 3
                    end = center+int(bool(double))
                    pane = GLASS if (i+level+variant) % 4 == 0 else 'glass'
                    p.fill(center, y+2, b, end, y+3, b, pane)
                    p.line(center, y+1, b+1, end, b+1, slab('spruce', True))
                    if right-left >= 5:
                        for x, face in ((center-1, 'west'), (end+1, 'east')):
                            if x in (left, right):
                                continue
                            p.post(x, b+1, y+2, y+3, front('spruce_trapdoor', 'south', 'open=true'))
                    if y+4 < eave:
                        p.line(center, y+4, b, end, b, BEAM)
                        if (i+variant+rot) % 4 == 1 and level == 1:
                            p.set(center, y+2, b+1, 'potted_red_tulip')
    for level in range(1, levels):
        y = 6*level
        p.line(1-w, y, 1-d, w-1, d-1, OAK)
        for z in range(2-d, d-1, 5):
            p.line(1-w, y-1, z, w-1, z, BEAM)


def entry(p, z, *, x=0, half=1, height=4, door=False, canopy=True):
    """Cut through wall, keystones, and all window trim up to the lintel."""
    p.fill(x-half, 1, z, x+half, height, z+1, None)
    for s in BOTH:
        p.post(x+s*(half+1), z, 1, height, POST)
        p.post(x+s*(half+1), z+1, 1, height, None)
    p.line(x-half-1, height+1, z, x+half+1, z, BEAM)
    if door:
        assert half == 0
        for y, part in ((1, 'lower'), (2, 'upper')):
            p.set(x, y, z, front('oak_door', 'north', 'half='+part))
        p.set(x, 3, z, GLASS)
    if canopy:
        p.line(x-half-1, height+1, z+1, x+half+1, z+1, BEAM)
        p.line(x-half-1, height+1, z+2, x+half+1, z+2, stair('brick', 'north'))
        for s in BOTH:
            pendant(p, x+s*(half+1), height, z+1)


def truss(p, w, z, y, rise):
    p.line(-w, y, z, w, z, BEAM)
    p.post(0, z, y+1, y+rise, POST)
    for x in range(1, w+1):
        h = y+round((w-x)*rise/w)
        for s in BOTH:
            p.post(s*x, z, h, y+round((w-x+1)*rise/w), BEAM)
            if x <= w//2:
                p.post(s*x, z, y+round((x-1)*rise/w), y+round(x*rise/w), BEAM)


def _dormer(p, run, high, eave, timber):
    """A glazed loft vent and its little transverse roof meet the main pitch."""
    front_z = run-3
    spring = eave+round(high*3/run)
    for x in range(-2, 3):
        crest = spring+5-abs(x)
        for z in range(front_z, 0, -1):
            slope = eave+round(high*(run-z)/run)
            if slope > crest:
                break
            if abs(x) == 2:
                p.post(x, z, slope, crest, POST)
            if z == front_z:
                p.post(x, z, spring, crest, POST if abs(x) in (0, 2) else PLASTER)
                if abs(x) == 1:
                    p.post(x, z, spring+1, spring+2, GLASS)
            p.set(x, crest, z, stair(timber, 'east' if x < 0 else 'west') if x else DARK)
        p.set(x, crest, front_z+1, stair(timber, 'east' if x < 0 else 'west') if x else DARK)
        p.set(x, crest-1, front_z+1, BEAM)
    p.line(-2, spring, front_z+1, 2, front_z+1, slab('spruce', True))
    p.set(0, spring+1, front_z-1, 'shroomlight')
    p.set(0, spring+6, front_z, slab(timber))


def roof(p, w, d, eave, *, variant=0, tile='brick', open_ends=False, dormers=()):
    """Tiled double pitch, ribbed verge, tie beams, vent and end finials."""
    run = w+1
    high = (run*2+1)//3 if variant % 3 != 2 else run
    for x in range(-run, run+1):
        h = eave+round(high*(run-abs(x))/run)
        h_next = eave+round(high*(run-abs(x)+1)/run)
        side = 'east' if x < 0 else 'west'
        slope = stair(tile, side) if x and h_next > h else slab(tile)
        p.line(x, h, -d-1, x, d+1, slope)
        if abs(x) < run:
            p.line(x, h-1, -d, x, d, 'bricks' if tile == 'brick' else DARK)
        for s in BOTH:
            if not open_ends and h > eave+1:
                p.post(x, s*d, eave, h-2, POST if x % 4 == 0 else PLASTER)
                if abs(x) in (1, 2) and h >= eave+4:
                    p.post(x, s*d, eave+1, h-2, GLASS)
            p.set(x, h-1, s*(d+1), BEAM)
    for z in range(-d+2, d, max(4, d//2)):
        truss(p, w, z, eave-1, max(1, high-2))
    ridge = eave+high
    p.line(0, ridge, -d-1, 0, d+1, 'bricks' if tile == 'brick' else DARK)
    p.line(0, ridge+1, -d-1, 0, d+1, slab('spruce'))
    for z in (-d-1, d+1):
        p.set(0, ridge+1, z, FENCE)
        p.set(0, ridge+2, z, 'lightning_rod')
    for s, z in dormers:
        with p.here(0, 0, z, 3 if s > 0 else 1):
            _dormer(p, run, high, eave, 'spruce' if tile == 'brick' else 'brick')
    return ridge


def flue(p, x, z, top, y=1):
    p.post(x, z, y, top, 'bricks')
    p.set(x, top, z, 'brick_slab')
    p.set(x, top-1, z, 'chiseled_sandstone')


def flight(p, x, z, *, y=0, width=2, rise=6, timber='oak', rail=True):
    """Straight run towards -z. Upper landing starts at z-rise."""
    p.fill(x, y+1, z, x+width-1, y+rise+3, z-rise+1, None)
    for j in range(rise):
        if j:
            p.line(x, y+j, z-j, x+width-1, z-j, stair(timber, 'south', True))
        p.line(x, y+j+1, z-j, x+width-1, z-j, stair(timber, 'north'))
        if rail:
            p.post(x-1, z-j, y+1, y+j+1, OAK)
            p.set(x-1, y+j+2, z-j, FENCE)
    if rail:
        p.line(x-1, y+rise+1, z, x-1, z-rise+1, FENCE)
        p.line(x, y+rise+1, z+1, x+width-1, z+1, FENCE)


def table(p, x, z, n, y=1, runner='yellow'):
    p.line(x, y, z, x+n-1, z, slab('spruce', True))
    for i in range(n):
        if i % 3 == 0:
            p.set(x+i, y, z, DARK)
            p.set(x+i, y+1, z, lamp(False))
        else:
            p.set(x+i, y+1, z, runner+'_carpet')
            for dz, f in ((1, 'south'), (-1, 'north')):
                p.set(x+i, y, z+dz, stair('oak', f))


def oven(p, x, z):
    p.fill(x-2, 1, z-1, x+2, 3, z, 'bricks')
    p.line(x-1, 4, z-1, x+1, z, slab('brick'))
    p.line(x-1, 1, z, x+1, z, STONE)
    p.line(x-1, 2, z, x+1, z, 'shroomlight')
    p.line(x-1, 2, z+1, x+1, z+1, 'orange_stained_glass')
    p.line(x-1, 1, z+1, x+1, z+1, 'smooth_stone')
    p.line(x-1, 3, z+1, x+1, z+1, stair('brick', 'north'))


def stall(p, x, z, rotation, color='yellow', goods='melon'):
    with p.here(x, 0, z, rotation):
        for i in range(-3, 4):
            cloth = ('white' if i % 2 else color)+'_wool'
            p.line(i, 5, -1, i, 1, cloth)
            for s in BOTH:
                p.set(i, 4, s*2, cloth)
                if abs(i) == 3:
                    p.post(i, s, 1, 4, FENCE)
        p.line(-2, 1, 1, 2, 1, OAK)
        for i in (-2, -1, 2):
            p.set(i, 2, 1, goods)
        pendant(p, 0, 4, 0)
