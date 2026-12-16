"""Follow the timber. Sawing in the south, grading by the hall, dry stocks uphill."""
from marches import bark, lamp, stair
from . import stores
from .frames import (ASHLAR, CHALK, OAK, STONE, SUN, WHITE, bedroom, chest, entry,
                     frame, furnace, loft, logstack, pendulum, pier, sideboard, site)
from .homes import dwelling
from .timber import BLUE, BOARD, FACING, RAIL, SIDES, SILL, STAVE, TIE, roof


def gantry(p, span, z, high, reach):
    """A frame with a raised tackle and one log caught between two slings."""
    for s in SIDES:
        pier(p,span*s,z,high)
        p.line(span*s,high-1,z-2,span*s,z+2,SILL)
        p.set(span*s,high-2,z-2,lamp())
        p.set(span*s,high-2,z+2,lamp())
        for k in range(1,4):
            p.post(s*(span-k),z,high-4+k,high-3+k,TIE)
        p.post(s*reach,z,high-6,high-1,'chain')
    p.line(-span-1,high,z,span+1,z,TIE)
    p.line(-reach-1,high-7,z,reach+1,z,bark('stripped_spruce','x'))
    for s in SIDES:
        p.set(s*reach,high-7,z,STAVE)
        p.set(s*span,high+1,z,BLUE)


def yard(p):
    # The centre remains below the east window of the common hall. Wood moves
    # from raw ends on the south side to planed lengths on the north side.
    p.line(37,0,-37,75,32,'coarse_dirt')
    for z in (-29,-16,8,23):
        p.line(41,0,z-4,73,z+4,BOARD)
        for x in (43,55,67):
            p.line(x,0,z-4,x,z+4,SILL)
        logstack(p,44,z,18 if z>0 else 13,courses=3,peeled=z<0)
        p.line(66,1,z-2,66,z+2,ASHLAR)
        p.set(66,2,z-2,lamp(False))
        p.line(68,1,z-2,71,z+2,'hay_block' if z>0 else 'white_wool')
        p.set(71,2,z+2,CHALK)
    with site(p,57,0):
        gantry(p,11,16,12,6)
        p.mark('delivery','grade_timber',(0,1,-4),'logs',district='timber_yard')
        p.guard('lumber_patrol',0,(-17,1,-4),(15,1,-4),'timber_yard')
    with site(p,60,-59):
        dwelling(p,'measuring','timber_yard',9,11,'cartographer',upper='register')
        logstack(p,4,-8,5,peeled=True)
        p.line(-6,1,5,-2,5,BOARD)
        p.set(-4,2,5,'flower_pot')
        p.mark('sight','wood_lots',(-3,1,4),'grading',district='timber_yard')
        stores.measure(p)
    with site(p,110,-59,1):
        # Ground curing benches, a separate fuel bay, and hanging rails upstairs.
        frame(p,10,14,upper=True,skin=STONE,steep=True)
        entry(p,'smokehouse','timber_yard','smoking',10,14)
        bedroom(p,10,14,'smokehouse','butcher','timber_yard')
        for y in (5,10):
            p.line(-10,y,0,10,0,TIE)
            pendulum(p,0,0,y)
        loft(p,'smokehouse','timber_yard',10,14,'drying',loot='explore')
        p.line(-9,10,-7,-3,-7,TIE)
        p.line(-9,10,1,-3,1,TIE)
        pendulum(p,-4,-7,10)
        p.line(4,10,-3,10,-3,TIE)
        pendulum(p,6,-3,10)
        p.fill(2,1,-13,2,4,-10,FACING)
        logstack(p,6,-12,7,courses=2,axis='z')
        furnace(p,9,-6,5)
        p.line(3,1,7,8,7,ASHLAR)
        p.set(4,2,7,'flower_pot')
        p.set(7,2,7,lamp(False))
        p.mark('sight','curing_table',(-3,1,8),'smoking',district='timber_yard')
        stores.smoke(p)
    with site(p,117,-24,2):
        dwelling(p,'drawknife','timber_yard',8,10,'toolsmith',side=True,skin=WHITE)
        logstack(p,4,-8,6,courses=2,axis='z',peeled=True)
        p.line(-6,1,4,-3,4,SILL)
        chest(p,'plane_sample','timber_yard','local',-6,8,'east')
        stores.drawknife(p)
    with site(p,117,18,1):
        dwelling(p,'wheelwright','timber_yard',10,12,'fletcher',steep=True,shingles='spruce')
        # A pair of upright, four-spoke wooden wheel blanks under the side window.
        for z in (-5,6):
            for x in range(3,8):
                for h in range(1,6):
                    radius=(x-5)**2+(h-3)**2
                    if 3<=radius<=5 or x==5 or h==3:
                        p.set(x,h,z,SILL if radius==0 else BOARD if radius<=1 else STAVE)
        p.line(-8,1,4,-3,4,'stripped_spruce_log axis=x')
        p.set(-3,2,4,lamp(False))
        stores.wheels(p)


def sawmill(p):
    """Open lifting shed. A boarded room closes only the west side, not the cart run."""
    p.line(-13,0,-16,13,16,STONE)
    p.line(-10,0,-14,10,14,BOARD)
    p.line(-3,0,-16,3,16,ASHLAR)
    for s in SIDES:
        p.line(s*11,8,-16,s*11,16,SILL)
        p.line(s*6,10,-16,s*6,16,SILL)
        p.fill(s*11,1,-13,s*11,2,13,STONE)
        for z in (-14,-7,0,7,14):
            pier(p,s*11,z,8)
            p.line(s*6,8,z,s*12,z,TIE)
            p.post(s*6,z,8,11,STAVE)
            p.line(-6,10,z,6,z,TIE)
            for k in (1,2,3):
                p.post(s*(11-k),z,4+k,5+k,TIE)
            pendulum(p,s*4,z,10,4)
        for z in (-14,14):
            p.post(s*6,z,10,16,STAVE)
            p.line(-6,16,z,6,z,TIE)
            for k in range(6):
                p.post(s*(5-k),z,16+k,17+k,TIE)
    roof(p,13,0,9,16)
    p.fill(-10,1,-12,-3,5,-12,BOARD)
    p.fill(-10,1,-12,-10,5,0,FACING)
    with p.here(-2,0,0):
        bedroom(p,8,12,'sawyer','toolsmith','fir_logging')
    sideboard(p,-9,3,6,'flower_pot')
    logstack(p,8,-11,12,courses=2,axis='z')
    # Split timbers and the channel of the saw table.
    p.line(5,1,3,9,12,OAK)
    p.line(6,2,3,6,12,SILL)
    p.line(8,2,3,8,12,SILL)
    p.post(7,7,2,7,'iron_bars')
    p.line(5,8,7,10,7,TIE)
    p.line(4,1,6,4,8,RAIL)
    p.mark('door','saw_shed',(0,1,14),'sawmill',district='fir_logging')
    p.mark('sight','cutting_line',(4,1,4),'saws',district='fir_logging')
    chest(p,'saw_supper','fir_logging','local',-9,12,'east')
    stores.mill(p)


def logging(p):
    with site(p,-32,253,2):
        sawmill(p)
    with site(p,35,253,1):
        dwelling(p,'forester','fir_logging',7,12,'fletcher',steep=True,skin=FACING)
        logstack(p,4,-9,5,courses=2,axis='z')
        chest(p,'winter_bread','fir_logging','supply',-5,8,'east')
        stores.forester(p)
    with site(p,29,194):
        p.line(-18,0,-16,18,15,'coarse_dirt')
        for z in (-12,12):
            p.line(-15,0,z-3,15,z+3,BOARD)
            logstack(p,-13,z,23)
        gantry(p,14,0,19,7)
        p.line(-14,0,-2,14,2,STONE)
        p.mark('landmark','high_tackle',(0,1,0),'fir_hoist',district='fir_logging')
    with site(p,34,224):
        p.line(-20,0,-5,20,4,'coarse_dirt')
        logstack(p,-18,0,15)
        logstack(p,4,0,15,peeled=True)
    with site(p,-33,205):
        p.line(-21,0,-4,21,4,'coarse_dirt')
        logstack(p,-17,0,13,courses=2)
        logstack(p,3,0,14,courses=3)
    with site(p,0,230):
        p.guard('south_loaders',1,(-51,1,0),(-8,1,0),'fir_logging')
        p.mark('delivery','sawn_lengths',(-32,1,0),'planks',district='fir_logging')


def resin_vault(p):
    """A lined underground room below the resin shed. A single broad stair turns south."""
    frame(p,13,10,skin=FACING,stone=True)
    entry(p,'resin_house','resin_depot','resin',13,10)
    bedroom(p,13,10,'resin_house','leatherworker','resin_depot')
    p.line(-13,5,0,13,0,TIE)
    for x in (-7,0,5,10):
        pendulum(p,x,0)
    p.line(-11,1,4,-4,4,BOARD)
    for x in range(-10,-3,2):
        p.set(x,2,4,'orange_stained_glass')
    logstack(p,10,-7,13,courses=2,axis='z')
    p.line(-10,-6,-8,10,8,STONE)
    for s in SIDES:
        p.fill(s*10,-5,-8,s*10,-1,8,STONE)
        p.fill(-10,-5,s*8,10,-1,s*8,STONE)
        p.line(-9,-1,6*s,9,6*s,TIE)
        for x in (-8,-2,7):
            p.post(x,s*6,-5,-1,ASHLAR)
        for x in (-6,2,5):
            pendulum(p,x,s*6,-1,2)
        p.line(-7,-5,s*3,-1,s*3,BOARD)
        for x in range(-6,0,2):
            p.set(x,-4,s*3,'orange_stained_glass')
            p.set(x,-5,s*3,SUN)
    for z in range(-2,4):
        y=z-3
        p.fill(4,-5,z,6,0,z,None)
        p.line(4,y,z,6,z,stair('stone_brick','south'))
        if y>-5:
            p.fill(4,-5,z,6,y-1,z,STONE)
        for x in (3,7):
            p.set(x,1,z,RAIL)
            p.set(x,0,z,SILL)
    p.line(3,1,-3,7,-3,RAIL)
    p.mark('sight','resin_stair',(5,1,4),'cellar',district='resin_depot')
    p.mark('sight','amber_shelves',(1,-5,0),'cellar',district='resin_depot')
    chest(p,'resin_sample','resin_depot','explore',-8,0,'east',-5)
    stores.resin(p)


def depot(p):
    with site(p,-87,-254):
        resin_vault(p)
    with site(p,-14,-244,2):
        dwelling(p,'packhouse','resin_depot',6,15,'shepherd',side=True,steep=True)
        stores.packs(p)
    with site(p,-69,-200):
        dwelling(p,'fuel','resin_depot',7,9,'fletcher',upper='woodpile',reward='local')
        logstack(p,0,-7,4,courses=2)
        stores.fuel(p)
    with site(p,-15,-198):
        p.line(-8,0,-14,11,15,'coarse_dirt')
        for z in (-11,-3,5,12):
            logstack(p,-6,z,14)
    with site(p,-51,-259):
        p.line(-15,0,-12,13,8,'coarse_dirt')
        for x in (-11,-3,6):
            logstack(p,x,-10,15,axis='z')
        p.line(-15,0,6,13,8,BOARD)

def additions(p):
    # Each initial plot is fully paved. No wall, pile or roof enters the initial cells.
    for n,x,z,turn,key,use,district in (
            (1,68,243,2,'kiln_shelter','industry','fir_logging'),
            (2,-48,-199,0,'pack_relay','service','resin_depot')):
        with site(p,x,z):
            p.line(-8,0,-8,7,7,STONE)
            p.line(-5,0,-6,5,6,BOARD)
            for s in SIDES:
                p.line(s*5,0,-6,s*5,6,SILL)
        with p.extension(n), site(p,x,z,turn):
            p.mark('extension',key,(0,1,6),use,district=district)
            for s in SIDES:
                p.line(s*5,5,-7,s*5,7,SILL)
                for a in (-6,0,6):
                    pier(p,s*5,a,5)
                    p.line(-6,5,a,6,a,TIE)
                    p.line(s*5,6,a,s*6,a,SILL)
                if n==1:
                    # Lapped courses dry in two racks with air spaces between planks.
                    for h in (1,3):
                        p.line(s*3,h,-5,s*4,5,SILL)
                    for a in (-5,0,5):
                        p.set(s*4,2,a,STAVE)
                else:
                    p.line(s*3,1,-5,s*4,-3,'hay_block')
                    p.line(s*3,1,2,s*4,2,TIE)
                    p.line(s*3,1,3,s*4,3,stair('spruce','south'))
                    p.line(s*5,2,-5,s*5,5,SILL)
                    p.line(s*5,3,-5,s*5,5,FACING)
            for a in (-6,0,6):
                p.post(0,a,6,11,STAVE)
                pendulum(p,0,a)
            roof(p,7,0,6,7)
