"""Grade, crossing and paving, with no default pad outside the walked streets."""
from marches import bark, lamp, stair, step
from .layout import BROOK, EXTENSIONS, GATES, LANES, PLOTS, PORCHES, ROADS, YARDS
from .roundhouse import ring


def grade(variant, z):
    """Height of the top of the road block. Halls never straddle a riser."""
    if variant == 'A':
        return min(0, max(-2, 215-z)) + min(4,max(0,-85-z)) + min(4,max(0,-189-z))
    return min(2,max(0,-85-z)) + min(1,max(0,-189-z))


def trace(points):
    """A four-connected line. Use the same tie breaking in the cart section tests."""
    yield points[0]
    for (a,b), (x,z) in zip(points, points[1:]):
        length = max(abs(x-a), abs(z-b))
        i, j = a, b
        for k in range(1, length+1):
            u = round(a + (x-a)*k/length)
            v = round(b + (z-b)*k/length)
            if i != u:
                i = u
                yield i, j
            if j != v:
                j = v
                yield i, j


def paths():
    for name, points in ROADS.items():
        half = 3 if name in ('ring','south','east','timber','shade','court','herbs') else 2
        yield name, points, half
    for name, points in LANES.items():
        yield name, points, 2 if name in ('court_road','herbal','return','wash') else 1
    for key,_,x,z,turn,end in YARDS:
        i,j=step(0,7,turn)
        yield 'yard_'+key, [(x+i,z+j),end], 1
    for lots in PLOTS.values():
        for key, x, z, r in lots:
            turn, *ends = PORCHES[key]
            i, j = step(0,r-1,turn)
            yield key+'_spur', [(x+i,z+j), *ends], 2 if key in PLOTS_SHOP else 1


PLOTS_SHOP = {name for name,*_ in PLOTS['ring']} | {'oath', 'court'}


def roadbed():
    """Keep the closest centreline per column. Junctions share just one pavement."""
    bed = {}
    for name, path, width in paths():
        for x,z in trace(path):
            for a in range(x-width,x+width+1):
                for b in range(z-width,z+width+1):
                    d = max(abs(a-x),abs(b-z))
                    old = bed.get((a,b))
                    if old is None or old[1]-old[0] < width-d:
                        bed[a,b] = d, width, name
    return bed


def millrace(p):
    """A rock-lined, stepped burn. Glazed tiles below glass avoid flowing updates."""
    depth = 3 if p.variant=='A' else 1
    ditch = {}
    for a,b in trace(BROOK):
        for x in range(a-6,a+7):
            for z in range(b-6,b+7):
                d = ring(x-a,z-b)
                if d <= 6 and d < ditch.get((x,z),10):
                    ditch[x,z] = d
    for x in range(-21,-2):
        for z in range(65,82):
            d = max(0, ring(x+12,z-73)-5)
            if d <= 4:
                ditch[x,z] = min(ditch.get((x,z),4), d)
    for (x,z),d in ditch.items():
        y = grade(p.variant,z)
        k = (x*7+z*3)%13
        if d <= 2:
            p.set(x,y-depth-1,z,('dark_prismarine','prismarine_bricks','clay')[k%3])
            p.set(x,y-depth,z,'shroomlight' if k==3 and d==2 else
                  ('cyan_stained_glass' if p.variant=='A' else 'light_blue_stained_glass'))
        else:
            lo = y-max(0,depth+2-d)
            p.post(x,z,lo-1,lo,'mossy_cobblestone' if k<6 else 'andesite')
            if d==6:
                p.set(x,y,z,'grass_block')
            elif d==4 and (x+z)%8==3:
                p.set(x,lo,z,'shroomlight')
    return ditch


def streets(p):
    ditch = millrace(p)
    bed = roadbed()
    for (x,z),(d,width,name) in bed.items():
        y = grade(p.variant,z)
        if (x,z) in ditch:
            material = bark('dark_oak','x') if d==width else 'oak_planks'
            if ditch[x,z] in (3,4):
                p.post(x,z,y-(3 if p.variant=='A' else 1),y-1,'mossy_stone_bricks')
        elif d==width:
            material = 'mossy_stone_bricks' if (x+z)%6 else 'cracked_stone_bricks'
        elif name in ('coppice','nursery','resin','ridge','graft','orchard','seed','wattle'):
            material = ('coarse_dirt' if (x+3*z)%5 else 'rooted_dirt')
        else:
            material = ('stone_bricks','andesite','stone_bricks','stone_bricks',
                        'polished_andesite','stone_bricks','cobblestone')[(3*x-z)%7]
        if y > grade(p.variant,z+1):
            p.set(x,y-1,z,'cobblestone')
            material = stair('stone_brick','north')
        p.set(x,y,z,material)
    # Repeated stone thresholds at cart entrances give the landmark lookup
    # five full non-natural samples, even on B's relatively level approach.
    for x,z in GATES.values():
        y = grade(p.variant,z)
        p.line(x-3,y,z-3,x+3,z+3,'polished_andesite')
        p.line(x-1,y,z-1,x+1,z+1,'chiseled_stone_bricks')
    p.set(245,0,164,'shroomlight')  # Last cart turn at the outer nursery.
    return bed


def wayside(p, bed):
    """Alternate edge lamps with inlaid amber studs, leaving the road width intact."""
    issued = set()
    for name,path,width in paths():
        for n, (x,z) in enumerate(trace(path)):
            if n%12:
                continue
            y = grade(p.variant,z)
            if any((x+dx,z+dz) in issued for dx in range(-3,4) for dz in range(-3,4)):
                continue
            issued.add((x,z))
            dirs = [(1,0),(-1,0),(0,-1),(0,1)]
            if n%24:
                dirs.reverse()
            for i,j in dirs:
                a,b = x+(width+1)*i,z+(width+1)*j
                if (a,b) in bed or grade(p.variant,b) != y or grade(p.variant,b+1)!=y:
                    continue
                if any(abs(a-u)<=8 and abs(b-v)<=8 for u,v in EXTENSIONS.values()):
                    continue
                if p.get(a,y,b)!='air' or any(p.get(a,h,b)!='air' for h in range(y-3,y+7)):
                    continue
                p.set(a,y,b,'mossy_cobblestone')
                p.set(a,y+1,b,bark('oak'))
                p.set(a,y+2,b,p.fence)
                p.set(a,y+3,b,lamp(False))
                break
            # A pair of flush resin studs borders each string of lamps.
            for i,j in [(0,0),*dirs]:
                a,b = x+i,z+j
                if p.get(a,y,b) in ('coarse_dirt','rooted_dirt','stone_bricks','cobblestone',
                                     'andesite','polished_andesite','oak_planks') and (a,b) in bed:
                    p.set(a,y,b,'shroomlight')
                    break
