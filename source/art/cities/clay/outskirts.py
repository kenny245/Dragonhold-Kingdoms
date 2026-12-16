"""The eastern ceramic kilns, irrigated date gardens and the two reserved plots."""
from marches import bark, front, lamp, slab, stair
from .courts import EARTH, RUST, SEAL, CUT, PAVE, TILE, TIMBER, rim
from .fabric import (KILNS, GARDENS, POST, BEAM, LIT,
                     light, chest, screen, palm, bench, sitting, portico)
from .houses import house, living
from .medina import rest
from .streets import pool


def firing_chamber(p,rise,wall_radius,flues):
    """Stepped, double skinned bottle kiln. An inert glazed firing slit lets
    the worker inspect the light box without opening a fire block."""
    w=wall_radius
    p.line(-w-1,0,-w-1,w+1,w+3,'bricks')
    for y in range(1,rise+w-1):
        r=w-max(0,y-rise)
        for x in range(-r,r+1):
            for z in range(-r,r+1):
                dist=x*x+z*z
                if (r-2)**2<=dist<=(r+0.4)**2:
                    p.set(x,y,z,TILE if y in (1,4,rise) else 'bricks')
    top=rise+w-2
    p.line(-2,top,-2,2,2,'bricks')
    for dx,height in flues:
        for y in range(1,height+1):
            rim(p,dx-1,-1,dx+1,1,top+y,SEAL if y%3 else 'bricks')
        p.set(dx,top,0,'blackstone')
    p.fill(-2,1,w-3,2,3,w-3,'blackstone')
    p.fill(-1,1,w-2,1,3,w,None)
    p.set(0,1,w-3,front('furnace','south'))
    for x in (-1,1):
        p.set(x,2,w-3,LIT)
        p.set(x,2,w-2,'orange_stained_glass')
    p.line(-1,3,w-2,1,w-2,'iron_bars')
    for s,face in ((-2,'west'),(2,'east')):
        p.post(s,w+1,1,5,'bricks')
        p.set(s//2,4,w+1,stair('brick',face,True))
        light(p,s,w+2)
    p.line(-2,5,w+1,2,w+1,TILE)


def kilns(p):
    for x,z,r,h,w,vents in (
            (185,32,0,6,7,((-1,3),(1,5))),
            (212,67,2,8,8,((0,8),)),
            (215,28,1,5,6,((0,4),)),
            (242,29,0,7,6,((-1,6),(1,4)))):
        with p.here(x,0,z,r):
            firing_chamber(p,h,w,vents)
    with p.here(185,0,89,2):
        house(p,'kiln_smith',KILNS,'toolsmith',11,10,'jars','smith','',loot='mould_box')
    with p.here(240,0,88,2):
        living(p,'kiln_loader',KILNS,'mason',10,10,'pots','gallery')
    with p.here(211,0,89,2):
        portico(p,-10,10,0,5,-5,6)
        for x in (-7,0,7):
            bench(p,x,0,0,1,'pots')
    p.mark('landmark','bottle_kilns',(212,1,55),'twin_flues',district=KILNS)
    p.mark('delivery','ochre_bank',(194,1,46),'ochre',district=KILNS)
    for z in (22,32):
        with p.here(200,0,z):
            pool(p,-2,-2,2,2)
            p.post(-3,3,1,3,EARTH)
            p.set(-3,4,3,lamp(False))
            p.fill(4,1,-2,5,2,2,'clay')
    for x,z,r in ((176,60,3),(182,66,2),(200,62,1),(250,61,1)):
        with p.here(x,0,z,r):
            p.line(-4,1,0,4,0,'acacia_planks')
            for a in (-4,0,4):
                p.post(a,0,1,4,POST)
                p.set(a,5,0,lamp(False))
            for a in (-3,-2,-1,1,2,3):
                p.set(a,2,0,'flower_pot')
                p.set(a,3,0,slab('acacia',True))
                p.set(a,4,0,'flower_pot')
    for x,z,r in ((169,33,3),(250,16,0)):
        with p.here(x,0,z,r):
            rest(p,'pots','orange')


def fruit_bed(p,x,z):
    """Hand-watered plots. The lower planting tier has no crop entity."""
    p.line(x-5,0,z-5,x+5,z+5,'grass_block')
    rim(p,x-5,z-5,x+5,z+5,0,CUT)
    palm(p,x,z,7,fruit=True)
    for d in (-4,4):
        for a in (-3,-1,1,3):
            p.set(x+d,1,z+a,'flowering_azalea' if a==-1 else 'azalea')
        p.set(x,1,z+d,'melon' if d<0 else 'pumpkin')


def groves(p):
    with p.here(-221,0,89):
        living(p,'date_packer',GARDENS,'farmer',10,10,'fruit','gallery')
    with p.here(-199,0,150,2):
        living(p,'irrigator',GARDENS,'farmer',10,9,'jars','kitchen')
    with p.here(-237,0,149,2):
        portico(p,-12,12,0,5,-6,6)
        for x in (-9,-4,4,9):
            bench(p,x,2,0,1,'fruit')
        chest(p,'orchard_bread',GARDENS,0,1,-1,'supply')
    for x,z in ((-251,84),(-240,96),(-200,86),(-189,98),(-180,83),
                (-255,153),(-219,148),(-182,153)):
        fruit_bed(p,x,z)
    for x,z in ((-258,102),(-230,103),(-213,103),(-252,132),(-236,128),(-196,128),(-178,128)):
        palm(p,x,z,8+(x%3))
        light(p,x-3,z-3)
    p.mark('delivery','date_press',(-237,1,142),'fruit',district=GARDENS)
    p.mark('sight','palm_sluice',(-221,1,122),'irrigation',district=GARDENS)
    # The near orchard repeats the canopy and woven crates of the outlying press.
    for x,z in ((-109,138),(-91,157),(-76,140),(-63,158),(-79,184),(-96,181)):
        fruit_bed(p,x,z)
    for x,z,Z in ((-117,133,159),(-66,130,154),(-86,165,185)):
        with p.here(x,0,z):
            pool(p,-1,1,1,Z-z-1)
    with p.here(-99,0,192,2):
        rest(p,'fruit','yellow')


def yards(p):
    """Initial pads include every column of future work. Each addition is
    independent and has an open door to the original, solid approach."""
    for n,x,z,r,name,district in ((1,232,61,2,'bisque_racks',KILNS),
                                  (2,-125,217,0,'date_hostel',GARDENS)):
        with p.here(x,0,z,r):
            # The marker is on the inside lip, directly over the permanent slab.
            p.line(-7,0,-8,8,7,CUT)
            rim(p,-7,-8,8,7,0,TILE)
            p.line(-2,0,-8,2,7,PAVE)
            for dx in (-1,1):
                p.set(dx,0,0,LIT)
            for a in (-7,8):
                for b in (-8,7):
                    light(p,a,b)
            with p.extension(n):
                p.mark('extension',name,(0,1,7),'industry' if n==1 else 'service',district=district)
                for a in (-6,6):
                    for b in (-6,0,6):
                        p.post(a,b,1,6,EARTH)
                        p.set(a,1,b,CUT)
                        p.set(a,7,b,TILE)
                    p.line(a,6,-6,a,6,bark(TIMBER,'z'))
                for b in (-6,0,6):
                    p.line(-6,6,b,6,b,BEAM)
                    for a in (-3,3):
                        p.set(a,5,b,lamp())
                if n==1:
                    screen(p,-6,6,1,-6,RUST)
                    for a in (-5,-4,-3,3,4,5):
                        p.line(a,6,-5,a,5,'acacia_planks' if a%2 else 'orange_wool')
                    for a in (-4,4):
                        p.line(a,1,-4,a,4,'acacia_planks')
                        for b in (-4,0,4):
                            p.post(a,b,1,5,POST)
                        for b in (-3,-2,-1,1,2,3):
                            p.set(a,2,b,'flower_pot')
                            p.set(a,3,b,slab('acacia',True))
                            p.set(a,4,b,'flower_pot')
                    p.fill(-6,1,-5,-5,2,-3,'clay')
                else:
                    p.line(-6,7,-6,6,6,TILE)
                    rim(p,-6,-6,6,6,8,EARTH)
                    p.fill(-6,1,-6,6,5,-6,RUST)
                    for a in (-4,-2,0,2,4):
                        p.post(a,-6,3,4,'orange_stained_glass')
                    p.fill(-2,1,-6,2,4,-6,None)
                    p.line(-2,5,-6,2,-6,BEAM)
                    for a in (-6,6):
                        p.fill(a,1,-5,a,4,5,EARTH)
                        for b in (-3,2):
                            p.post(a,b,2,3,'yellow_stained_glass')
                    sitting(p,-3,0)
                    bench(p,4,-1,1,3,'jars')
                    p.line(-4,1,-5,2,-4,'red_carpet')
                    p.line(0,1,-3,0,5,'orange_carpet')
