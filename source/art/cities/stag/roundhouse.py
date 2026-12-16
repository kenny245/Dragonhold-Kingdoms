"""The herbarium, an inhabited map shop, in its own south-facing frame."""
from math import isqrt
from marches import bark, front, lamp, seq, stair


def ring(x, z):
    """Nearest whole radius, using integer arithmetic at a voxel centre."""
    return (isqrt(4 * (x*x + z*z)) + 1) // 2


def herbarium(p):
    # The two rings are structurally distinct. Outer daub rests on stone. The
    # narrower inner timber ring takes the rafters above the occupied perimeter.
    for x in seq(-10, 10):
        for z in seq(-10, 10):
            r = ring(x, z)
            if r > 10:
                continue
            if r >= 8:
                paving = 'gravel' if r == 9 else 'coarse_dirt'
                if abs(x) <= 1 and z > 0:
                    paving = bark('oak', 'x')
                if paving == 'gravel':
                    p.set(x, -1, z, 'cobblestone')
                p.set(x, 0, z, paving)
            elif r == 7:
                p.set(x, 0, z, 'cobblestone')
                p.set(x, 1, z, p.wall)
                p.post(x, z, 2, 4, p.wattle)
                if abs(x) in (2, 5) or abs(z) == 2:
                    p.post(x, z, 1, 4, bark('oak'))
                if max(abs(x), abs(z)) == 7 and min(abs(x), abs(z)) == 1:
                    p.set(x, 2, z, 'yellow_stained_glass')
            else:
                paving = 'oak_planks' if r in (2, 3) else p.plank
                p.set(x, 0, z, p.stone if r <= 1 else paving)
            if r > 9:
                continue
            # Lap each course over the one below, leave a raised eyebrow just
            # above the twin leaves of the door. A dark outer binding, pale
            # reed courses and an independently capped apex read from afar.
            top = 12 - r + int(z >= 7 and -2 <= x <= 1)
            rib = not x or not z or abs(x) == abs(z)
            p.set(x, top-1, z, 'dark_oak_wood' if rib or r == 8 else 'oak_planks')
            p.set(x, top, z, 'stripped_spruce_wood' if r in (1, 9) else 'stripped_oak_wood')
            if r in (4, 5):
                p.set(x, 7, z, 'dark_oak_wood')
    for x in (-1, 1):
        for z in (-1, 1):
            for a, b in ((x*2, z*4), (x*4, z*2)):
                p.set(a, 1, b, 'mossy_cobblestone')
                p.post(a, b, 2, 6, bark(p.beam))
    for x, side in ((-1, 'left'), (0, 'right')):
        for y, half in ((1, 'lower'), (2, 'upper')):
            p.set(x, y, 7, front('oak_door', 'north', 'half='+half+' hinge='+side))
    for x in (-2, 1):
        p.post(x, 7, 1, 4, bark(p.beam))
    p.line(-2, 3, 7, 1, 7, bark(p.beam, 'x'))
    p.set(0, 3, 8, lamp())
    p.set(0, 13, 0, 'dark_oak_slab')
    for x in (-7,7):
        for z in (-7,7):
            p.set(x,0,z,'shroomlight')

    # No open fire or generic storage with a loot table. Visitors circulate
    # around the amber hearth. Reading to the east, sleep and work to the west.
    p.set(0, 0, 0, 'shroomlight')
    p.set(0, 1, 0, 'orange_stained_glass')
    for x in (-3, 3):
        p.post(x, 3, 4, 6, 'chain')
        p.set(x, 3, 3, lamp())
    p.fill(2, 1, -5, 3, 2, -5, 'bookshelf')
    p.line(3, 1, -1, 4, -1, 'oak_slab type=top')
    p.set(4, 2, -1, 'potted_fern')
    for x in (3, 4):
        p.set(x, 1, 1, stair('oak', 'south'))
    p.line(5, 1, 0, 5, 2, 'bookshelf')
    p.set(5, 2, 1, lamp(False))
    p.line(-2, 1, -3, 0, -3, 'oak_planks')
    p.line(-2, 2, -3, -1, -3, 'oak_fence')
    p.set(0, 2, -3, lamp(False))
    p.set(-1, 1, -5, front('green_bed', 'north', 'part=head'))
    p.set(-1, 1, -4, front('green_bed', 'north', 'part=foot'))
    p.set(-5, 1, -1, 'cartography_table')
    p.set(-5, 1, 1, 'bookshelf')
    p.set(-5, 2, 1, 'potted_azure_bluet')
    p.line(-3, 1, -1, -3, 1, 'stripped_oak_wood')
    p.set(-3, 2, -1, lamp(False))
    p.mark('door', 'herbarium', (0, 1, 7), 'map_room', district='herbs')
    p.home('leaf_mapper', 'cartographer', (-4, 1, -1), (-1, 1, -5), (-5, 1, -1), 'herbs')
    p.mark('shop', 'books', (-3, 1, 1), 'books', (-2, 1, 1), 'herbs')


def bedside(p, x, z, tone='green'):
    for n, part in enumerate(('head','foot')):
        p.set(x,1,z+n,front(tone+'_bed','north','part='+part))


def reward(p, name, profile, district, x, y, z, facing='south'):
    from marches import step, DIR
    a,b = step(0,1,DIR.index(facing))
    p.set(x,y,z,front('chest',facing,'type=single'))
    p.mark('loot',name,(x,y,z),profile,(x+a,y,z+b),district)


def pendant(p, x, y, z):
    """Drop a chain to a light from the first solid beam overhead."""
    for h in range(y+1,y+25):
        if p.get(x,h,z)!='air':
            if h>y+1:
                p.post(x,z,y+1,h-1,'chain')
            p.set(x,y,z,lamp())
            return
    raise ValueError(('missing beam',p.at(x,y,z)))


def thatch(p, w, tie, style):
    """Lap roof courses. The visible ring at the hem is two blocks outside the wall."""
    tone,hem = (
        ('stripped_oak_wood','stripped_spruce_wood'),
        ('stripped_spruce_wood','dark_oak_wood'),
        ('oak_planks','stripped_dark_oak_wood'),
        ('stripped_birch_wood','oak_wood'),
        ('spruce_planks','mossy_stone_bricks'),
    )[style%5]
    for x in seq(-w-2,w+2):
        for z in seq(-w-2,w+2):
            d = ring(x,z)
            if d>w+2:
                continue
            h = w-d
            if h>0 and style%3!=0:
                h = (h*(4 if style%3==1 else 3)+2)//5
            top = tie+1+h
            # Lift the entrance hem, sliding the extra course beneath the next.
            if z>=w and abs(x)<=2:
                top += 1
            rib = not x or not z or abs(x)==abs(z)
            under = 'dark_oak_wood' if rib or d in (w,w+2) else p.plank
            p.set(x,top-1,z,under)
            cap = hem if d in (1,w+2) else tone
            if d==w-2 and style%2:
                cap = hem
            if rib and 1<d<w and style in (2,4):
                cap = 'oak_wood'
            p.set(x,top,z,cap)
            if d==0:
                apex = top
    p.set(0,apex+1,0,'dark_oak_slab')
    if style in (1,3):
        p.post(0,0,apex+1,apex+2,bark('oak'))
        p.set(0,apex+3,0,'stripped_birch_wood')
        for i in (-1,1):
            p.set(i,apex+2,0,bark('oak','x'))
            p.set(i,apex+3,0,'oak_fence')


def porch(p, w, arch, style=0):
    """Flared shelter, tied to the inner ring. Cart bays have a five-high lintel."""
    span = arch+1 if arch else 2
    top = 6 if arch else 4
    for i in (-span,span):
        for z in (w,w+2):
            p.set(i,1,z,p.wall)
            p.post(i,z,2,top,bark('dark_oak'))
        p.line(i,top,w,i,w+2,bark('dark_oak','z'))
    p.fill(-span+1,1,w,span-1,top-1,w+2,None)
    p.line(-span,top,w,span,w+2,bark('oak','x'))
    p.line(-span,top+1,w+2,span,w+2,'dark_oak_slab')
    for i in (-span+1,span-1):
        p.set(i,top-1,w+2,lamp())
    if not arch:
        p.post(1,w,1,top-1,bark('oak'))
        for x,hinge in ((-1,'left'),(0,'right')):
            for y,part in ((1,'lower'),(2,'upper')):
                p.set(x,y,w,front(('spruce' if style%2 else 'oak')+'_door',
                                  'north','half='+part+' hinge='+hinge))
        p.line(-1,3,w,0,w,bark('oak','x'))
    # Horizontal sill avoids a permanent gap above the door under the hood.
    p.line(-span,top+1,w,span,w,'stripped_oak_wood')


def shell(p, w, style, loft=False, cart=False, open_sides=False):
    """The drip line, floor, frame and conical roof occupy at most radius w+3."""
    tie = 10 if loft else 7 if cart else 5
    for x in seq(-w-3,w+3):
        for z in seq(-w-3,w+3):
            d = ring(x,z)
            if d>w+3:
                continue
            if d>w:
                ground = 'coarse_dirt' if d!=w+2 else 'andesite'
                if z>0 and abs(x)<=3 or open_sides and abs(z)<=2:
                    ground = bark('oak','x' if z>0 and abs(x)<=3 else 'z')
                p.set(x,0,z,ground)
                continue
            if d==w:
                p.set(x,0,z,'cobblestone')
                if open_sides and abs(z)<=2:
                    p.post(x,z,tie-1,tie,'dark_oak_wood')
                    continue
                post = abs(x) in (2,w-2) or abs(z)==2
                p.post(x,z,1,tie,bark('oak') if post else p.wattle)
                p.set(x,1,z,p.wall)
                p.set(x,tie,z,'dark_oak_wood')
                if not post and min(abs(x),abs(z)) in (0,1,4):
                    for y in ((2,7) if loft else (2,)):
                        p.post(x,z,y,y+1,'yellow_stained_glass' if style%2 else 'lime_stained_glass')
                if loft:
                    p.set(x,5,z,'spruce_wood')
            else:
                tile = 'oak_planks' if d in (2,w-2) else p.plank
                if not x or not z:
                    tile = 'stripped_oak_wood'
                if cart and abs(x)<=2:
                    tile = p.stone
                p.set(x,0,z,tile)
    thatch(p,w,tie,style)
    # Four resin beads mark the runoff band where the eave turns away from
    # the street. The illuminated stone remains flush with the drip channel.
    n=round((w+2)*.7071)
    for x in (-n,n):
        for z in (-n,n):
            p.set(x,0,z,'shroomlight')
    if w>=11:
        for x in (-w-3,w+3):
            p.set(x,0,0,'shroomlight')
    porch(p,w,2 if cart else 0,style)
    if open_sides:
        for x in (-w,w):
            for z in (-3,3):
                p.post(x,z,1,tie,bark('oak'))
            p.line(x,tie-1,-3,x,3,bark('dark_oak','z'))
    # Four pairs of posts with knees carry a second, narrower roof ring.
    if w>=8:
        a = w-2
        for x in (-a,a):
            for z in (-3,3):
                p.post(x,z,1,tie,bark('dark_oak'))
                p.set(x,1,z,'mossy_cobblestone')
            p.line(x,tie,-3,x,3,bark('dark_oak','z'))
        for z in (-3,3):
            p.line(-a,tie,z,a,z,bark('oak','x'))
        for x in (-3,3):
            for z in (-a,a):
                p.post(x,z,1,tie,bark('oak'))
                p.set(x,1,z,'mossy_cobblestone')
            p.line(x,tie,-a,x,a,bark('oak','z'))
    else:
        for x in (-3,3):
            p.line(x,5,-4,x,4,bark('oak','z'))
        for z in (-4,4):
            p.line(-3,5,z,3,z,bark('oak','x'))


def loft_room(p, w, style, name, district, wares, prize=None):
    """Genuine five-step stair. Rail each side of the opening, including the foot end."""
    assert w>=8
    for x in seq(-w+1,w-1):
        for z in seq(-w+1,w-1):
            if ring(x,z)>=w:
                continue
            if p.get(x,5,z)=='air':
                p.set(x,5,z,bark('oak','x') if z%4==0 else p.plank)
    for x in (3,4):
        for n in range(5):
            z, y = 3-n,n+1
            p.post(x,z,y,7,None)
            p.set(x,y,z,stair('oak','north'))
            if n:
                p.set(x,y-1,z,bark('dark_oak','x'))
    for x in (2,5):
        p.line(x,6,-1,x,4,p.fence)
        for z in (-1,4):
            p.set(x,6,z,bark('oak'))
            p.set(x,7,z,lamp(False))
    p.line(3,6,4,4,4,p.fence)
    # Storage and reading benches stand either side of a woven divider.
    p.fill(-4,6,1,-1,7,1,'bookshelf' if style%2 else 'stripped_birch_wood')
    p.line(-4,8,1,-1,1,bark('oak','x'))
    p.set(-2,7,1,'orange_stained_glass')
    p.line(-4,6,4,-1,4,'oak_slab type=top')
    p.set(-4,7,4,'potted_fern')
    p.set(-1,7,4,lamp(False))
    for x in (-3,-2):
        p.set(x,6,3,stair('spruce','north'))
    p.line(-4,6,-4,-2,-4,wares[0])
    p.line(-4,7,-4,-3,-4,wares[1])
    p.set(-4,8,-4,lamp(False))
    for x in (-1,1):
        p.set(x,6,-w+2,'oak_planks')
        p.set(x,7,-w+2,wares[(x+1)//2])
    p.line(-1,6,-1,0,0,'green_carpet')
    pendant(p,0,9,0)
    p.mark('sight','loft_'+name,(3,6,-2),name+'_loft',district=district)
    if prize:
        reward(p,'stash_'+name,prize,district,-4,6,-2,'east')
    else:
        p.set(-4,6,-2,wares[0])
