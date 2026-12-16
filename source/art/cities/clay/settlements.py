"""Red Clay Village, Sand Gate and additive decoration of the six Charter phases."""
from marches import bark, front, lamp, slab, stair
from .courts import EARTH, RUST, LIME, CUT, PAVE, TILE, rim
from .fabric import (BEAM, POST, LIT, RED, ashlar,
                     light, chest, palm, frieze)
from .streets import reach
from .houses import house, living
from .towers import tower, portal
from .medina import rest, well
from .outskirts import firing_chamber

VILLAGE = 'biscuit_yard'
KEEP = 'sand_post'
FRONTIER = 'canal_settlement'


def drying(p):
    """Sun-drying yard beside the kiln. Racks face the central passage."""
    p.line(-5,0,-6,5,6,PAVE)
    rim(p,-5,-6,5,6,0,TILE)
    for x in (-4,4):
        p.line(x,1,-5,x,5,'acacia_planks')
        for z in (-5,0,5):
            p.post(x,z,1,4,POST)
            p.set(x,5,z,lamp(False))
        p.line(x,4,-5,x,5,bark('acacia','z'))
        for z in (-4,-3,-2,-1,1,2,3,4):
            p.set(x,2,z,'flower_pot')
            p.set(x,3,z,slab('acacia',True))
        p.set(x,5,0,lamp(False))
    for z in (-5,5):
        p.line(-4,4,z,4,z,BEAM)
        p.set(0,3,z,lamp())
    for x in (-3,-2,2,3):
        p.line(x,4,-4,x,4,'orange_wool' if x%2 else 'white_wool')


def village(p):
    p.line(-35,0,-35,34,33,'sandstone' if p.variant=='A' else 'coarse_dirt')
    rim(p,-35,-35,34,33,0,ashlar(p))
    p.line(-3,0,-37,3,37,PAVE)
    p.line(-37,0,0,37,4,PAVE)
    for d in (-3,3):
        p.line(d,0,-37,d,37,TILE)
        for z in range(-36,38,10):
            p.set(d,0,z,LIT)
    with p.here(0,0,33):
        portal(p,'south',VILLAGE,half=2,depth=2,height=8)
    with p.here(5,0,-33):
        reach(p,60,((8,2),(24,2),(35,2),(49,3)),(3,16,29,41,56))
    with p.here(-12,0,-9):
        firing_chamber(p,5,5,((0,4),))
    p.mark('landmark','village_flue',(-12,1,-2),'kiln',district=VILLAGE)
    with p.here(-26,0,-9):
        drying(p)
        p.mark('delivery','village_racks',(0,1,3),'clay',district=VILLAGE)
        chest(p,'dry_clay',VILLAGE,-3,1,-2,'local',3)
    with p.here(20,0,16,1):
        house(p,'village_buyer',VILLAGE,'mason',10,10,'pots','market','shed')
    with p.here(-26,0,13,3):
        living(p,'village_baker',VILLAGE,'butcher',8,9,'fruit','kitchen')
    with p.here(-11,0,29,2):
        living(p,'village_spinner',VILLAGE,'shepherd',7,7,'cloth','textile','sun_fibre')
    with p.here(-26,0,-26):
        living(p,'village_farmer',VILLAGE,'farmer',7,8,'fruit','patio','kitchen_jar')
    with p.here(-10,0,-26):
        living(p,'village_glazier',VILLAGE,'mason',7,7,'glass','gallery')
    with p.here(20,0,-25):
        living(p,'village_jars',VILLAGE,'leatherworker',9,9,'jars','tower')
    for x,z in ((-11,13),(13,-6),(28,-6),(28,30)):
        palm(p,x,z,7,fruit=x==28)
        light(p,x+3,z-3)
    with p.here(14,0,31,2):
        rest(p,'jars','red')
        chest(p,'village_fare',VILLAGE,3,1,0,'supply',1)
    with p.here(20,0,-6):
        well(p)
    p.mark('road','village_north',(0,1,-36),'cart',district=VILLAGE)
    for i,(x,z,X,Z) in enumerate(((1,37,1,22),(-1,-34,-1,-14),
                                  (-26,2,-7,2),(8,2,29,2))):
        p.guard('kiln_post_'+str(i),i%3,(x,1,z),(X,1,Z),VILLAGE)
    p.route('kiln_day',(0,1,36),(0,1,16),(8,1,16),(20,1,13),(8,1,16),
            (0,1,2),(-12,1,-2),(-26,1,-6),(-28,1,-11),(-26,1,2),
            (-17,1,12),(-11,1,21),(0,1,24),(0,1,36))


def keep(p):
    p.line(-27,0,-27,27,26,'sandstone' if p.variant=='A' else 'stone_bricks')
    p.line(-3,0,-29,3,29,PAVE)
    p.line(-18,0,26,-8,28,CUT)
    p.line(-26,0,3,26,7,CUT)
    for x in (-3,3):
        p.line(x,0,-29,x,29,TILE)
        for z in range(-26,29,11):
            p.set(x,0,z,LIT)
    with p.here(0,0,17):
        portal(p,'south',KEEP)
    with p.here(-13,0,17):
        tower(p,'red_post',KEEP,2,'jars',loot='gate_ribbon')
    with p.here(12,0,17):
        tower(p,'sun_post',KEEP,1,'cloth')
    for x,X in ((-27,-22),(20,27)):
        p.fill(x,1,16,X,5,18,EARTH)
        p.line(x,6,16,X,18,TILE)
        frieze(p,x,X,18,4,5)
        for a in range(x,X+1,2):
            p.set(a,7,18,CUT)
    # The three dwellings open toward the rest court. The western ledge
    # serves the supply stall. A rear channel and two crossings mark the exit.
    with p.here(-16,0,-9,3):
        house(p,'post_host',KEEP,'farmer',10,10,'fruit','market','')
    with p.here(17,0,-14,1):
        living(p,'post_saddler',KEEP,'leatherworker',7,8,'cloth','gallery')
    with p.here(17,0,1,1):
        living(p,'post_cook',KEEP,'butcher',7,7,'jars','kitchen')
    with p.here(-22,0,-24,3):
        reach(p,44,((8,2),(22,3),(37,2)),(3,15,29,42))
    with p.here(-14,0,5,3):
        rest(p,'jars','orange',3)
        chest(p,'watch_supplies',KEEP,2,1,0,'supply',1)
    with p.here(6,0,-3):
        well(p)
    palm(p,-23,6,7)
    palm(p,24,11,8)
    for x in (-3,3):
        light(p,x,26)
    p.mark('gate','sand_rear',(0,1,-26),'cart',district=KEEP)
    p.mark('landmark','sand_twins',(0,1,26),'paired_towers',district=KEEP)
    for i,(x,z,X,Z) in enumerate(((-1,25,-1,8),(2,25,2,8),
                                  (-2,-3,-2,-20),(1,-9,1,-26))):
        p.guard('sand_guard_'+str(i),i%3,(x,1,z),(X,1,Z),KEEP)
    p.route('rest_and_water',(0,1,28),(0,1,5),(-10,1,5),(0,1,5),
            (-4,1,-9),(-16,1,-6),(0,1,-9),(0,1,-26),(0,1,-14),
            (8,1,-14),(6,1,-6),(0,1,5),(-13,1,9),(-13,15,12),
            (-13,1,25),(0,1,28))


def border(p):
    """Append only to free cells. Keep the stage and use of every old fixture."""
    p.rank=1
    for x in (-9,9):
        p.set(x,1,-4,'water_cauldron level=3')
        light(p,x,-2)
    p.rank=2
    chest(p,'canal_provisions',FRONTIER,-14,1,4,'supply')
    for x in (-10,10):
        p.line(x,1,1,x,2,TILE)
        p.set(x,2,1,lamp(False))
        p.set(x,2,2,'flower_pot')
    p.rank=3
    # The clay drying bench is east of the log yard, out of its working faces.
    for z in range(7,16):
        p.set(18,0,z,CUT)
        p.set(18,1,z,'acacia_planks')
        if z in (7,11,15):
            p.post(18,z,2,4,POST)
            p.set(18,5,z,lamp(False))
        else:
            p.set(18,2,z,'flower_pot')
            p.set(18,3,z,slab('acacia',True))
        p.set(18,4,z,bark('acacia','z'))
    p.rank=4
    for x,profile in ((-9,'market'),(9,'smith')):
        p.set(x,1,4,front(RED,'south'))
        p.mark('shop','canal_'+profile,(x,1,4),profile,(x,1,5),FRONTIER)
    chest(p,'canal_samples',FRONTIER,17,1,2,'local',2)
    for side in (-1,1):
        for x in (11,16):
            p.post(x*side,2,1,5,POST)
            p.set(x*side,1,2,EARTH)
            p.set(x*side,6,2,lamp(False))
        for x in range(11,17):
            p.line(x*side,5,1,x*side,4,'red_wool' if x%3 else 'white_wool')
        p.line(11*side,5,2,16*side,2,BEAM)
    p.rank=5
    for side in (-1,1):
        x=side*26
        p.line(x,0,-16,x,13,CUT)
        for z in (-15,-8,-1,6,13):
            p.post(x,z,1,5,EARTH)
            p.set(x,4,z,LIME)
            p.set(x,6,z,lamp(False))
            for dx in (24,25):
                p.set(side*dx,5,z,BEAM)
        p.line(x,5,-15,x,13,bark('acacia','z'))
    p.rank=6
    # West of the flat farm roof. Stairs arrive flush with the old overhang.
    for z in range(6,17):
        p.set(-18,0,z,CUT)
        height=min(z-6,5)
        if height:
            if height>1:
                p.fill(-19,1,z,-18,height-1,z,RUST)
            p.line(-19,height,z,-18,z,stair(PAVE,'south') if z<=11 else TILE)
    for z in (12,16):
        p.post(-19,z,6,9,EARTH)
        p.set(-19,10,z,lamp(False))
    p.line(-19,9,12,-19,16,bark('acacia','z'))
    p.line(-19,9,14,-17,14,BEAM)
    p.set(-18,8,14,lamp())
    p.set(-18,6,16,'flower_pot')
    chest(p,'canal_rooftop',FRONTIER,-17,6,15,'explore',2)
