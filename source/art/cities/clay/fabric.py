"""Masonry shared by the sunny courts. Coordinates in this file are floor-relative."""
from marches import bark, front, lamp, slab, stair, jobs, DIR, step
from .courts import EARTH, RUST, SEAL, LIME, CUT, PAVE, TILE, TIMBER, rim, jamb, private_room

SHADE = 'sunshade'
INN = 'caravanserai'
GUILD = 'caravan_guild'
HOMES = 'well_lane'
KILNS = 'red_kilns'
GARDENS = 'palm_groves'
WATER = 'watercourt'
SUN = 'sun_disc'
RED = 'red_glazed_terracotta'
CREAM = 'chiseled_sandstone'
ACCENT = 'yellow_terracotta'
LIT = 'shroomlight'
BEAM = bark(TIMBER, 'x')
POST = bark(TIMBER)
WALL = 'red_sandstone_wall'


def ashlar(p):
    return 'stone_bricks' if p.variant == 'B' else CUT


def chest(p, key, district, x, y, z, category='local', facing=0):
    dx, dz = step(0, 1, facing)
    p.set(x, y, z, front('chest', DIR[facing], 'type=single'))
    p.mark('loot', key, (x,y,z), category, (x+dx,y,z+dz), district)


def bed(p, x, z, colour='orange'):
    for dz, part in ((0,'head'), (1,'foot')):
        p.set(x, 1, z+dz, front(colour+'_bed', 'north', 'part='+part))


def chamber(p, x, z, r, key, district, job):
    """Wall to the rear, door to the fore, job on the public side of the door."""
    with p.here(x, 0, z, r):
        p.fill(-3, 1, -6, 3, 6, -6, EARTH)
        p.post(1, -6, 3, 4, 'yellow_stained_glass')
        private_room(p, 0, 0, 0, district, job, key)
        if job in ('farmer','toolsmith','cartographer','leatherworker','fletcher','cleric'):
            p.set(2, 1, 1, jobs[job])
        p.line(-2, 6, -5, 2, -1, 'acacia_planks')
        p.line(-2, 5, -2, 2, -2, BEAM)
        p.set(-2, 1, -1, 'crafting_table')


def light(p, x, z, y=0):
    p.set(x, y+1, z, CUT)
    p.set(x, y+2, z, lamp(False))


def pendant(p, x, z, ceiling, bottom, material=TIMBER):
    p.set(x, ceiling, z, bark(material))
    if ceiling-bottom > 1:
        p.post(x, z, bottom+1, ceiling-1, 'chain')
    p.set(x, bottom, z, lamp())


def frieze(p, start, end, z, y, repeat=6, shade=SEAL):
    """A run of stepped chevrons under the parapet, framed by timber ends."""
    for x in range(start, end+1):
        index = (x-start) % repeat
        a = min(index, repeat-index)
        p.set(x, y+(a==0), z, shade if a>1 else LIME)
        if a==0:
            p.set(x, y, z, front(RED, 'south'))
        if a==2:
            p.set(x, y+1, z, LIME)


def patio_floor(p, w, d, trim=TILE):
    p.line(-w, 0, -d, w, d, PAVE)
    rim(p, 1-w, 1-d, w-1, d-1, 0, trim)
    for x in (2-w, w-2):
        for z in (2-d, d-2):
            p.set(x, 0, z, CREAM)


def screen(p, a, b, y, z, material):
    """A pierced wind screen braced at both uprights."""
    for x in range(a, b+1):
        p.set(x, y, z, material)
        p.set(x, y+3, z, BEAM)
        if x in (a,b):
            p.post(x, z, y+1, y+2, POST)
        else:
            p.set(x, y+1+(x%2), z, LIME)
            if x%4==1:
                p.set(x, y+1, z, material)


def vault(p, w, d, h, wall, tint='orange', inset=0):
    """Single courtyard shell. Slits face the street. Rooms and voids are cut later."""
    for y in range(1,h):
        rim(p, -w, -d, w, d, y, ashlar(p) if y==1 else wall)
    p.line(-w, h, -d, w, d, TILE if wall==EARTH else PAVE)
    rim(p, -w, -d, w, d, h+1, wall)
    for r in range(4):
        width, depth = (d,w) if r%2 else (w,d)
        with p.here(0,0,0,r):
            for x in range(2-width+inset,width-1,4+inset):
                p.post(x, depth, 3, 4, tint+'_stained_glass')
                p.set(x, 2, depth, CUT)
            for x in (-width, width):
                p.post(x,depth,1,h-1,RUST if wall==EARTH else EARTH)
                p.set(x,h+1,depth,CUT)
                p.set(x,h+2,depth,slab(PAVE))
            if r in (0,2):
                frieze(p, 1-width, width-1, depth, h-2, 5+inset, SEAL if r==0 else RUST)
            else:
                p.line(1-width,h-2,depth,width-1,depth,LIME)
                for x in range(2-width,width,5):
                    p.set(x,h-2,depth,BEAM)
    for z in range(2-d,d,5):
        p.line(1-w,h-1,z,w-1,z,BEAM)


def stair_run(p, x, z, r, n, half=1, material=PAVE, side=RUST):
    """From the landing (x,1,z) to (x,n+1,z-n), looking north before rotation."""
    with p.here(x, 0, z, r):
        p.fill(-half,1,-n,half,n+3,-1,None)
        p.line(-half,n+1,0,half,0,CUT)
        for i in range(1,n+1):
            if i>1:
                p.fill(-half,1,-i,half,i-1,-i,side)
            p.line(-half,i,-i,half,-i,stair(material,'north'))
            for a in (-half-1,half+1):
                p.post(a,-i,1,i,side)
                p.set(a,i+1,-i,CUT)
                p.set(a,n+1,-i,CUT)


def canopy(p, w, d, h=5, dye='red', striped=True):
    """A flat, textile-topped gallery with sills. Its entrance lies at +Z."""
    for x in range(-w, w+1):
        colour = 'white' if striped and x%4==0 else dye
        p.line(x,h,-d,x,d,colour+'_wool')
    for z in (-d,d):
        p.line(-w,h,z,w,z,BEAM)
        for x in (-w,w):
            p.post(x,z,1,h,CUT if h>6 else POST)
            p.set(x,h+1,z,TILE)
            p.set(x,1,z,ashlar(p))
    for x in (-w,w):
        p.line(x,h,-d,x,d,bark(TIMBER,'z'))
    for x in (0,) if w<6 else (-w+2, w-2):
        p.line(x,h,-d,x,d,bark('acacia','z'))
        p.set(x,h-1,0,lamp())


def bench(p, x, z, r, size=2, goods='pots'):
    with p.here(x,0,z,r):
        p.line(-size,1,0,size,0,'acacia_planks')
        if goods == 'books':
            p.fill(-size,1,0,size,3,0,'bookshelf')
            p.line(-size,4,0,size,0,slab('acacia'))
            p.set(0,2,0,LIT)
            return
        for a in range(-size,size+1):
            if a==-size:
                item = lamp(False)
            elif goods=='fruit':
                item = 'melon' if a%2 else 'pumpkin'
            elif goods=='cloth':
                item = ('red','yellow','orange','pink')[a%4]+'_wool'
            elif goods=='jars':
                item = 'water_cauldron level=3' if a%2 else 'flower_pot'
            elif goods=='glass':
                item = ('cyan','orange','yellow')[a%3]+'_stained_glass'
            else:
                item = 'flower_pot' if a%2 else front('orange_glazed_terracotta','south')
            p.set(a,2,0,item)


def sitting(p,x,z,r=0):
    with p.here(x,0,z,r):
        p.line(-2,1,-1,2,1,'red_carpet')
        p.line(-1,1,0,1,0,'acacia_planks')
        p.set(-1,2,0,'flower_pot')
        p.set(1,2,0,lamp(False))
        for side, face in ((-1,'north'),(1,'south')):
            for a in (-1,1):
                p.seat(a,1,side,face)


def palm(p, x, z, h=7, fruit=False):
    """Shaded orchard with stepped palm fans, or the lower fruiting canopy."""
    p.line(x-3,0,z-3,x+3,z+3,'grass_block')
    rim(p,x-3,z-3,x+3,z+3,0,CUT)
    p.post(x,z,1,h,bark('jungle' if not fruit else 'acacia'))
    if fruit:
        for y,radius in ((h-2,2),(h-1,3),(h,3),(h+1,2),(h+2,1)):
            for a in range(-radius,radius+1):
                for b in range(-radius,radius+1):
                    if a*a+b*b<=radius*radius+1 and (a or b or y>h):
                        leaf = 'flowering_azalea' if (a+b*3+y)%7==0 else 'azalea'
                        p.set(x+a,y,z+b,leaf+'_leaves persistent=true distance=1')
    else:
        with p.here(x,h,z):
            for r in range(4):
                with p.here(0,0,0,r):
                    p.set(0,0,1,'jungle_leaves persistent=true distance=1')
                    p.line(0,1,0,0,2,p.leaves)
                    p.line(0,1,2,0,3,p.leaves)
                    p.line(0,0,3,0,3,p.leaves)
                    p.line(1,0,1,1,2,p.leaves)
                    p.line(1,-1,2,2,2,p.leaves)
                    p.set(1,-1,1,ACCENT)
                    p.set(0,-1,3,p.leaves)
            p.set(0,2,0,p.leaves)
    for dx,dz in ((1,1),(-1,-1)):
        p.set(x+dx,1,z+dz,'flowering_azalea' if fruit else 'grass')


def portico(p, a, b, y, front, back, h, material=EARTH):
    """Shaded eaves, timber brackets and an interrupted low parapet."""
    p.line(a,y+h,back,b,front,TILE)
    for z in (front,back):
        p.line(a,y+h,z,b,z,BEAM)
    for x in sorted({*range(a,b-3,6), b}):
        for z in (front,back):
            p.post(x,z,y+1,y+h-1,material)
            p.set(x,y+1,z,CUT)
            p.set(x,y+h+1,z,material)
        p.line(x,y+h,back,x,front,bark('acacia','z'))
        for d,face in ((-1,'east'),(1,'west')):
            if a<=x+d<=b:
                p.set(x+d,y+h-1,front,stair(PAVE,face,True))
        if x<b:
            p.set(x,y+h-1,(back+front)//2,lamp())
