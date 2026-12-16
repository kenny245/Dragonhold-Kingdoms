"""The visible work between gathering a branch and selling a finished object."""
from marches import bark, lamp, seq, stair
from .hall import annulus
from .layout import YARDS
from .lodges import cask, press
from .streets import grade


def yard_ground(p, kind, style):
    """Each court has a through aisle three blocks wide and an uphill hedge."""
    for x,z,d in annulus(p,0,9):
        mat='grass_block' if d>7 else 'coarse_dirt'
        if abs(x)<=1:
            mat='stone_bricks'
        elif 2<=abs(x)<=6 and abs(z)<=5:
            mat='moss_block' if kind in ('seedlings','herbs','skep') else 'oak_planks'
        if p.get(x,0,z)=='air':
            p.set(x,0,z,mat)
        if d==8 and z<3 and abs(x)>2 and (x*z+style)%4:
            p.set(x,1,z,'mossy_cobblestone' if style%2 else p.leaves)
    for x in (-3,3):
        p.set(x,1,7,p.wall)
        p.post(x,7,2,3,bark('oak'))
        p.set(x,4,7,lamp(False))
        p.set(7 if x>0 else -7,0,0,'shroomlight')
    if style%2==0:
        p.line(-3,3,7,3,7,bark('dark_oak','x'))
        p.line(-2,4,7,2,7,'spruce_slab')
    p.set(0,0,-5,'shroomlight')


def split_logs(p,s,skin):
    for z in (-5,0):
        for a in (3,4,5):
            p.line(s*a,1,z,s*a,z+4,bark(skin,'z'))
        for k in (3,5):
            p.line(s*k,2,z,s*k,z+4,bark(skin,'z'))
        for end in (z,z+4):
            for a in (2,6):
                p.post(s*a,end,1,2,'oak_fence')
    p.line(4*s,2,-4,4*s,3,bark(skin,'z'))
    p.line(4*s,3,-3,4*s,2,bark('stripped_oak','z'))


def shed(p,s,canopy):
    """Lean-to with knee braces and a lowered back. Timber, reeds or canvas."""
    for z in (-4,4):
        p.post(s*6,z,1,4,bark('oak'))
        p.post(s*2,z,1,6,bark('dark_oak'))
        p.line(s*2,4,z,s*6,z,bark('oak','x'))
    p.line(s*2,5,-4,s*2,4,bark('dark_oak','z'))
    p.line(s*6,4,-4,s*6,4,bark('oak','z'))
    for a in seq(2,6):
        h=6-(a-2)//2
        material=canopy if a not in (2,6) else 'stripped_spruce_wood'
        p.line(s*a,h,-5,s*a,5,material)
        if a in (3,5):
            p.line(s*a,h-1,-4,s*a,4,bark('oak','z'))
    p.line(s*2,4,0,s*4,0,bark('dark_oak','x'))
    p.set(s*2,3,0,lamp())


def saw(p,s):
    shed(p,s,'oak_planks')
    for z in (-3,3):
        p.line(s*3,1,z,s*5,z,'oak_planks')
    p.line(s*4,2,-3,s*4,3,bark('birch','z'))
    p.line(s*4,3,-1,s*4,1,'iron_bars')
    p.line(s*5,1,-2,s*5,1,'stripped_birch_wood')
    p.set(s*5,2,1,'yellow_wool')


def frames(p,s,kind):
    cloth={'dye':('green_wool','yellow_wool','light_blue_wool'),
           'hides':('brown_wool','light_gray_wool','orange_wool'),
           'rods':('stripped_oak_wood','stripped_birch_wood','oak_fence')}
    for k,z in enumerate((-4,0,4)):
        for i in (2,6):
            p.post(s*i,z,1,4,bark('oak'))
        p.line(s*2,4,z,s*6,z,bark('dark_oak','x'))
        for a in range(3,6):
            fabric=cloth[kind][(k+(a==5))%3]
            p.post(s*a,z,1 if kind=='rods' else 2+(a==5),3,fabric)
        p.set(s*2,5,z,lamp(False))


def plants(p,s,kind):
    flowers=('azure_bluet','dandelion','cornflower','poppy','oxeye_daisy')
    for n,z in enumerate((-5,-2,1,4)):
        p.line(2*s,0,z,6*s,z,'moss_block')
        for a in seq(2,6):
            if kind=='seedlings':
                if a in (3,5):
                    p.set(s*a,1,z,bark('oak'))
                    p.set(s*a,2,z,p.leaves)
                    if n%2:
                        p.set(s*a,3,z,p.leaves)
                else:
                    p.set(s*a,1,z,'fern')
            else:
                p.set(s*a,1,z,flowers[(a+n)%len(flowers)])
            if a in (2,6):
                p.set(s*a,1,z,'oak_slab')
    if kind=='seedlings' or p.variant=='B':
        for z in (-5,4):
            for a in (2,6):
                p.post(s*a,z,1,5,bark('oak'))
            p.line(2*s,5,z,6*s,z,bark('stripped_oak','x'))
        for a in (2,4,6):
            p.line(s*a,5,-5,s*a,4,bark('oak','z'))
            for z in (-3,0,2):
                p.set(s*a,6,z,p.leaves)
        p.set(2*s,4,0,lamp())


def skep(p,s):
    """Banded wicker skeps under a rain cap. No beehive block entities."""
    for z in (-4,0,4):
        p.line(s*2,1,z,s*6,z,'oak_slab type=top')
        for i in (3,5):
            p.set(s*i,2,z,'honeycomb_block')
            p.set(s*i,3,z,'spruce_slab')
        p.set(s*4,2,z,'potted_dandelion')
        p.set(s*2,2,z,lamp(False))


def hearth(p,s,coal):
    """Sealed ceramic or charcoal clamp. No lit fire or ticking furnaces."""
    with p.here(s*4,0,0,0 if s<0 else 2):
        material='deepslate_bricks' if coal else 'bricks'
        for x,z,d in annulus(p,0,2):
            p.post(x,z,1,5-d,material)
            if d<=1:
                p.set(x,6-d,z,'coal_block' if coal else 'terracotta')
            if d==2:
                p.set(x,4,z,'stone_brick_slab')
        p.set(0,1,2,'shroomlight')
        p.set(0,2,2,'orange_stained_glass')
        p.line(-1,1,3,1,3,'stone_brick_slab')
        p.line(-1,1,-4,1,-4,material)
        p.set(0,2,-4,lamp(False))


def shelter(p,s,horse):
    shed(p,s,'stripped_oak_wood')
    if horse:
        p.line(5*s,1,-3,5*s,3,'oak_fence')
        p.line(3*s,1,3,5*s,3,'hay_block')
        p.set(4*s,2,3,'hay_block')
        p.line(3*s,1,-3,5*s,-3,'stripped_oak_wood')
        p.set(4*s,2,-3,'light_blue_stained_glass')
    else:
        p.line(s*5,1,-3,s*5,3,stair('oak','west' if s<0 else 'east'))
        p.line(s*3,1,-2,s*3,2,'oak_slab type=top')
        p.set(s*3,2,1,'potted_fern')
        p.set(s*3,2,-1,lamp(False))


def goods(p,kind):
    if kind=='fruit':
        with p.here(-4,0,-2):
            press(p,'melon')
        for z in (-4,0,4):
            with p.here(4,0,z):
                cask(p)
        p.line(-5,1,3,-2,4,'hay_block')
        p.set(-4,2,4,'pumpkin')
        p.set(-3,2,3,'melon')
    elif kind in ('skep','herbs','seedlings'):
        plants(p,-1,kind)
        if kind=='skep':
            skep(p,1)
        elif kind=='herbs':
            frames(p,1,'dye')
        else:
            plants(p,1,'herbs')
    elif kind in ('shelter','horses'):
        shelter(p,-1,kind=='horses')
        shelter(p,1,False)
    elif kind in ('coal','kiln'):
        hearth(p,-1,kind=='coal')
        if kind=='coal':
            split_logs(p,1,'dark_oak')
        else:
            shed(p,1,'green_wool')
            for z in range(-3,4):
                p.set(4,1,z,('terracotta','green_terracotta','brown_terracotta')[z%3])
                p.set(4,2,z,'flower_pot')
    elif kind in ('rods','hides','dye'):
        frames(p,-1,kind)
        if kind=='rods':
            split_logs(p,1,'birch')
        else:
            shed(p,1,'white_wool')
            for z in (-3,0,3):
                p.line(3,1,z,5,z,'stripped_oak_wood')
                p.set(4,2,z,'brown_wool' if kind=='hides' else 'blue_wool')
    elif kind in ('saws','logs'):
        split_logs(p,-1,'oak')
        if kind=='saws':
            saw(p,1)
        else:
            split_logs(p,1,'stripped_oak')
    else:
        raise ValueError(('unknown industry',kind))


def yards(p):
    for style,(key,kind,x,z,turn,_) in enumerate(YARDS):
        with p.here(x,grade(p.variant,z),z,turn):
            yard_ground(p,kind,style)
            goods(p,kind)
