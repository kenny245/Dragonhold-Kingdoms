"""Open market precinct and the smaller trades away from the central circuit."""
from marches import bark, jobs, lamp, seq, stair
from .hall import annulus
from .roundhouse import bedside, pendant, shell


# Turned frames give each worker an individual view towards the street.
LODGE = {
    'pipes':('fletcher',2,'reed_pipes'), 'mews':('cartographer',1,'forest_roost'),
    'honey_press':('farmer',3,'wax_press'), 'cooper':(None,4,'cask_yard'),
    'cuttings':('farmer',2,'growing_room'), 'medlar':('butcher',0,'fruit_press'),
    'slips':('mason',4,'glaze_kitchen')
}


def press(p, material):
    """Crossbar, screw, weighted platen and a stone receiving pan."""
    p.line(-2,1,-1,2,1,'polished_andesite')
    for x in (-2,2):
        p.post(x,0,1,5,bark('dark_oak'))
        p.set(x,1,0,'chiseled_stone_bricks')
    p.line(-2,5,0,2,0,bark('oak','x'))
    p.line(-1,2,0,1,0,material)
    p.line(-1,3,0,1,0,'dark_oak_slab')
    p.post(0,0,3,6,bark('stripped_oak'))
    p.line(-2,4,1,2,1,bark('oak','x'))
    p.set(0,4,2,'birch_fence')
    p.set(0,1,2,'brown_terracotta' if material=='melon' else 'honeycomb_block')
    p.set(0,2,-1,'shroomlight')
    p.set(-1,2,1,'orange_stained_glass')


def cask(p):
    for x,z,d in annulus(p,0,1):
        p.post(x,z,1,3,'stripped_spruce_wood')
        p.set(x,2,z,'dark_oak_wood')
        p.set(x,4,z,'oak_slab')
    p.set(0,4,0,'stripped_oak_wood')


def bench(p, name):
    """Place the craft in the front half, visible from the threshold."""
    if name in ('honey_press','medlar'):
        with p.here(3,0,1):
            press(p,'honeycomb_block' if name=='honey_press' else 'melon')
        for z in (1,4):
            with p.here(-4,0,z):
                cask(p)
    elif name=='pipes':
        for x in (-5,4):
            for d in (0,1,2,3):
                p.post(x,d-1,1,d+2,bark('stripped_birch'))
                p.set(x,d+2,d-1,'dark_oak_slab')
                p.set(x+(1 if x<0 else -1),1,d-1,'note_block')
        p.line(-2,1,4,2,4,'oak_slab type=top')
        p.set(0,2,4,'potted_bamboo')
        p.set(2,2,4,lamp(False))
    elif name=='cooper':
        for x,z in ((-5,4),(-5,0),(-5,-4),(4,5),(4,0),(4,-5)):
            with p.here(x,0,z):
                cask(p)
        for z in (1,-1):
            p.line(-1,1,z,1,z,bark('stripped_oak','x'))
            p.set(0,2,z,'dark_oak_slab')
        p.line(-2,1,-7,2,-7,'stripped_oak_wood')
        p.set(0,2,-7,lamp(False))
    elif name=='slips':
        for x in (-4,4):
            for z,tone in enumerate(('green','yellow','orange','white','brown'),-1):
                p.set(x,1,z,tone+'_terracotta')
                p.set(x,2,z,'flower_pot')
            p.line(x,3,-1,x,3,'oak_slab type=top')
        p.line(-2,1,-2,1,-2,'clay')
        p.set(-2,2,-2,'potted_azure_bluet')
        p.set(1,2,-2,'potted_fern')
    elif name=='mews':
        for side in (-1,1):
            p.line(3*side,1,-2,3*side,3,bark('oak','z'))
            for z in (-2,1,3):
                p.post(4*side,z,1,3,bark('oak'))
                p.set(4*side,4,z,'spruce_slab')
            p.line(4*side,3,-2,4*side,3,bark('oak','z'))
            p.set(3*side,2,-1,'hay_block')
            p.set(3*side,2,2,'potted_oak_sapling')
    elif name=='cuttings':
        for s in (-1,1):
            for z in range(-1,5):
                x=s*(3 if z<2 else 4)
                p.set(x,1,z,'moss_block')
                p.set(x,2,z,('potted_birch_sapling','potted_fern','potted_oak_sapling')[z%3])
            p.line(6*s,1,-2,6*s,3,'oak_planks')
            p.line(6*s,2,-2,6*s,3,'lime_stained_glass')
            p.line(6*s,3,-2,6*s,3,'oak_slab')
    else:
        raise ValueError(('unknown lodge',name))


def lodge(p,name,district,r):
    w=r-3
    job,style,purpose=LODGE[name]
    shell(p,w,style,cart=name in ('honey_press','cooper','medlar'))
    p.mark('door','door_'+name,(0,1,w),purpose,district=district)
    bench(p,name)
    if job:
        # These are pair houses with separate east and west sleeping alcoves.
        # There is one actual household and a drying bench in the opposite bay.
        s=-1 if name in ('mews','cuttings','pipes') else 1
        z=-w+3
        bedside(p,s*2,z,'lime' if s==1 else 'green')
        p.set(s*3,1,z,'birch_planks')
        p.set(s*3,2,z,lamp(False))
        p.line(s,1,z+2,s*3,z+2,p.plank)
        p.line(s,2,z+2,s*3,z+2,p.fence)
        p.line(s,3,z+2,s*3,z+2,bark('oak','x'))
        p.set(-s*2,1,z,jobs[job])
        p.line(-s*4,1,z+1,-s*4,z+2,'spruce_slab type=top')
        p.set(-s*4,2,z+1,'potted_fern')
        p.home('house_'+name,job,(-s,1,z),(s*2,1,z),(-s*2,1,z),district)
    for x,z in ((0,-4),(0,4),(-6,0),(6,0)):
        pendant(p,x,4,z)
    if name in ('cooper','honey_press','cuttings','medlar'):
        p.mark('sight',purpose,(0,1,5),purpose,district=district)


def acorn_court(p):
    """The market's second ring. Four cart aisles meet under an open oculus."""
    for x,z,d in annulus(p,0,14):
        paving = 'polished_andesite' if min(abs(x),abs(z))<=2 else 'oak_planks'
        if d in (5,12,14):
            paving = 'stone_bricks'
        p.set(x,0,z,paving)
        if 5<=d<=13:
            y = 7+(13-d)//2
            p.post(x,z,y-1,y,'stripped_spruce_wood' if d in (5,13) else 'stripped_oak_wood')
            if not x or not z or abs(x)==abs(z):
                p.set(x,y,z,'dark_oak_wood')
    for turn,wares in enumerate((('hay_block','pumpkin','melon'),
                                  ('orange_stained_glass','honeycomb_block','shroomlight'),
                                  ('moss_block','moss_block','moss_block'),
                                  ('green_wool','white_wool','yellow_wool'))):
        with p.here(0,0,0,turn):
            p.line(-4,7,10,4,10,bark('oak','x'))
            p.set(0,6,10,lamp())
            for a in (-4,4):
                p.line(a,7,4,a,10,bark('oak','z'))
                for z in (4,10):
                    p.post(a,z,1,8,bark('dark_oak'))
                    p.set(a,1,z,p.wall)
                    p.set(a,5,z,'shroomlight')
            p.line(5,1,5,7,5,'stripped_oak_wood')
            p.line(5,1,8,7,8,'spruce_slab type=top')
            for x,v in enumerate(wares,5):
                p.set(x,2,5,v)
                p.set(x,2,8,'potted_fern' if turn==2 else 'flower_pot')
            p.line(6,4,5,6,8,bark('oak','z'))
            p.post(6,6,5,8,'chain')
            p.set(6,3,6,lamp())
            p.line(-1,0,2,1,2,'stripped_birch_wood')
            p.set(0,0,3,'shroomlight')
    p.mark('door','door_acorn',(0,1,12),'acorn_court',district='ring')
    p.mark('landmark','acorn_arcade',(0,1,0),'acorn_arcade',district='ring')
