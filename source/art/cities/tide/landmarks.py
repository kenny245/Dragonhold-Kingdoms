"""The copper lantern and the north court. Their galleries are reached by stairs."""
from marches import bark, lamp, slab, stair
from .houses import house
from . import interiors as decor
from .joinery import (BEAM, BRONZE, COPPER, IVORY, SILL, TEAL, VERDIGRIS, bollard,
                      bureau, chest, crates, hip, lantern, panel, salon, stairwell, vault)


def octagon(p, y, r, mat, hollow=False):
    """A chamfered ring with a double return at each diagonal joint."""
    if r < 3:
        p.slabbox(-r,-r,r,r,y,mat)
        return
    for z in range(-r,r+1):
        end = min(r, 2*r-3-abs(z))
        if not hollow or abs(z) == r:
            p.line(-end,y,z,end,z,mat)
        else:
            for s in (-1,1):
                p.set(s*end,y,z,mat)
                if end < r or abs(z) == r-3:
                    p.set(s*(end-1),y,z,mat)


def beacon(p, flights=8, *, tower='beacon', area='sound', prize=True):
    """Quarter turns with a broad landing and an inhabited room at every sixth rise."""
    height = 6*flights
    p.slabbox(-11,-11,11,11,0,IVORY)
    octagon(p,0,10,TEAL,True)
    for n in range(flights):
        h = 6*n
        octagon(p,h,9,IVORY if not n else p.plank)
        for i in range(1,6):
            octagon(p,h+i,9,IVORY if i in (1,5) else p.wattle,True)
        for r in range(4):
            with p.here(0,h,0,r):
                for x in (-5,5):
                    p.post(x,9,1,5,IVORY)
                    p.set(x,1,9,BRONZE)
                if n and n%2:
                    for x in (-3,0,3):
                        panel(p,x,2,9,0)
                else:
                    panel(p,0,2,9,2)
                p.line(-5,5,9,5,9,SILL)
        if not n%2:
            octagon(p,h,10,VERDIGRIS,True)
        else:
            octagon(p,h,9,BRONZE,True)
    octagon(p,height,11,IVORY)
    octagon(p,height,11,VERDIGRIS,True)
    octagon(p,height+1,11,'sandstone_wall',True)
    for n in range(flights):
        with p.here(0,n*6,0,(-n)%4):
            stairwell(p,5)
            # The stairs hug one wall, the opposite wall has a lit task for this shift.
            p.line(-7,1,-4,-7,4,slab('jungle',True))
            p.set(-7,2,-3,lamp(False))
            p.set(-7,2,3,lamp(False))
            if n%4 == 0:
                bureau(p,-2,-3)
                crates(p,-5,3)
            elif n%4 == 1:
                p.fill(-5,1,-4,-5,3,1,'bookshelf')
                bureau(p,0,1)
            elif n%4 == 2:
                salon(p,-2,1)
                p.line(-4,1,-4,1,-4,stair('jungle','north'))
            else:
                p.line(-3,1,-3,2,-3,'stripped_oak_wood')
                for x in (-3,0,2):
                    p.line(x,2,-3,x,-3,slab(VERDIGRIS))
            for x in (-4,1):
                for z in (-5,5):
                    lantern(p,x,z)
            if n == flights-1 and prize:
                chest(p,tower+'_watch','explore',area,-5,1,4,'east')
            if n == flights//2:
                p.mark('sight',tower+'_watchroom',(-4,1,-1),'watchroom',district=area)
    p.fill(-2,1,9,2,5,9,None)
    p.line(-2,0,8,2,11,SILL)
    vault(p,0,10,3,6)
    p.mark('door',tower,(0,1,8),'lighthouse',district=area)
    p.mark('landmark',tower+'_gallery',(0,height+1,9),'gallery',district=area)
    # A sheltered prism at the centre of a fully walkable lookout. Only the
    # optical assembly is glassed in. Visitors can walk all the way round it.
    with p.here(0,height,0):
        for r in range(4):
            with p.here(0,0,0,r):
                for x in (-4,4):
                    p.post(x,7,1,7,IVORY)
                    p.set(x,1,7,COPPER)
                    p.set(x,6,7,BRONZE)
                p.line(-4,7,7,4,7,bark(BEAM,'x'))
                p.line(-2,1,2,2,2,COPPER)
                p.fill(-2,2,2,2,6,2,'yellow_stained_glass')
                p.line(-2,6,2,2,2,VERDIGRIS)
                for x in (-6,6):
                    p.set(x,1,11,IVORY)
                    p.set(x,2,11,lamp(False))
        p.fill(-1,1,-1,1,6,1,'sea_lantern')
        octagon(p,7,9,BRONZE)
        octagon(p,8,9,VERDIGRIS,True)
        for i,r in enumerate((8,7,7,6,5,4,4,3,2,2,1),8):
            octagon(p,i,r,VERDIGRIS if i%4 else COPPER,True)
            if r > 1:
                octagon(p,i,r-1,VERDIGRIS,True)
        p.post(0,0,17,20,COPPER)
        p.set(0,21,0,'lightning_rod')


def lighthouse_jetty(p):
    with p.here(39,0,164,2):
        beacon(p)
    with p.here(69,0,176,2):
        house(p,'lantern_makers','sound',10,8,'mason',loft_use='salon',
              style='ridge',copper=True,public=True)
        for x in (-7,-3,1):
            p.line(x,1,-5,x,1,'stripped_oak_wood')
            for z in (-5,-2,1):
                p.set(x,2,z,COPPER)
                p.set(x,3,z,lamp(False))
        salon(p,-4,4)
        decor.lenses(p)
    with p.here(-41,0,149,2):
        house(p,'watch_lodge','sound',9,8,'cartographer',style='ridge',
              award='supply')
        bureau(p,4,-5)
        p.line(-7,1,2,-4,2,stair(p.wood,'south'))
        p.line(2,1,1,6,1,slab(p.wood,True))
        p.line(2,1,2,6,2,stair(p.wood,'south'))
        p.set(6,2,1,lamp(False))
        decor.signals(p)
    p.slabbox(-45,133,-37,139,0,IVORY)
    p.mark('relief','petition',(-41,1,136),'watch',district='sound')
    p.mark('sight','lantern_foot',(39,1,150),'beacon',district='sound')


def cabinet(p):
    """Side galleries are two floors. The central chamber rises through both."""
    p.slabbox(-39,-19,39,21,0,IVORY)
    p.slabbox(-34,-16,34,16,0,SILL)
    for z in (-17,17):
        p.fill(-35,1,z,35,11,z,p.wattle)
        for x in range(-32,33,4):
            p.post(x,z,1,11,IVORY)
            p.set(x,6,z,BRONZE)
            for y in (2,8):
                if x < 32:
                    panel(p,x+2,y,z,1)
        p.line(-35,6,z,35,z,bark(BEAM,'x'))
        p.line(-35,12,z,35,z,COPPER)
    for side in (-1,1):
        x = side*35
        p.fill(x,1,-17,x,11,17,SILL)
        for z in range(-14,15,4):
            p.post(x,z,2,4,p.pane)
            p.post(x,z,8,10,p.pane)
        p.line(x,12,-17,x,17,bark(BEAM,'z'))
        p.slabbox(side*14,-16,side*34,16,6,p.plank)
        p.slabbox(side*14,-18,side*36,18,12,IVORY)
        with p.here(side*25,0,0):
            hip(p,11,18,12,'bricks',BRONZE)
            # Lending room, archive stacks and the outer loggia.
            stairwell(p,-1)
            for a in (-7,7):
                for b in (-12,-5,6,12):
                    p.post(a,b,1,11,IVORY)
                    p.set(a,6,b,BRONZE)
                    for h in (6,12):
                        lantern(p,a-1,b,h)
                for b in (-14,10):
                    bureau(p,a//2,b)
                    salon(p,a//2,b,7)
            for a in (-7,-5,5,7):
                p.fill(a,7,-6,a,9,5,'bookshelf')
            p.line(-5,1,14,5,14,stair(p.wood,'south'))
            p.post(0,-15,1,5,bark(BEAM))
            p.set(0,2,-14,'sea_lantern')
        for z in (-12,-4,4,12):
            with p.here(14*side,0,z,1):
                vault(p,0,0,4,6)
                vault(p,0,0,4,12,6)
                p.line(-4,7,0,4,0,'dark_oak_fence')
        # Copper-capped belvederes stop just below the main roof ridge.
        for z in (-15,15):
            with p.here(side*33,0,z):
                for a in (-3,3):
                    for b in (-3,3):
                        p.post(a,b,12,20,IVORY)
                        p.set(a,18,b,BRONZE)
                p.slabbox(-3,-3,3,3,16,IVORY)
                p.slabbox(-3,-3,3,3,20,COPPER)
                p.post(0,0,17,19,'sea_lantern')
                hip(p,4,4,20,VERDIGRIS,COPPER)
    for z in (-17,17):
        p.fill(-14,12,z,14,18,z,IVORY)
        for a in range(-12,13,4):
            panel(p,a,14,z,1,4)
    for x in (-14,14):
        p.fill(x,12,-17,x,18,17,IVORY)
        for z in range(-15,16,3):
            p.post(x,z,14,17,p.pane)
    p.slabbox(-15,-18,15,18,19,p.plank)
    hip(p,15,18,19,VERDIGRIS,BRONZE)
    for x in (-12,12):
        for z in (-13,-6,6,13):
            p.post(x,z,1,18,IVORY)
            p.set(x,1,z,TEAL)
            p.set(x,12,z,COPPER)
            p.line(x,17,z,14 if x > 0 else -14,z,BRONZE)
    for z in (-10,0,10):
        p.line(-13,17,z,13,z,bark(BEAM,'x'))
        p.line(-13,18,z,13,z,SILL)
        p.post(0,z,12,16,'chain')
        p.set(0,11,z,'sea_lantern')
        for i in (-2,2):
            p.line(i,11,z,i//2,z,BRONZE)
            p.line(0,11,z+i,0,z+i//2,BRONZE)
            p.set(i,10,z,lamp())
            p.set(0,10,z+i,lamp())
    # A floor compass surrounds a clear 7x7 assembly space. Seating stays on the sides.
    for x in range(-10,11):
        for z in range(-10,11):
            r = abs(x)+abs(z)
            if r in (6,7,10):
                p.set(x,0,z,BRONZE if r == 7 else TEAL)
            elif r == 0 or r == 4 and x*z == 0:
                p.set(x,0,z,'sea_lantern')
    for s in (-1,1):
        x = 9*s
        for z in (-8,-2,4,10):
            p.line(x,1,z,x,z+3,stair(BEAM,'east' if s > 0 else 'west'))
            p.line(x-s,1,z,x-s,z+3,slab(p.wood,True))
            p.set(x-s,2,z,lamp(False))
        p.line(4*s,0,3,4*s,17,TEAL)
        p.line(5*s,0,4,5*s,17,IVORY)
    p.line(-4,1,-15,4,-15,SILL)
    p.line(-2,2,-15,2,-15,stair(TEAL))
    p.line(-4,1,-14,4,-14,stair(IVORY))
    for x in (-5,-3,3,5):
        p.post(x,-16,1,9,VERDIGRIS)
        p.set(x,10,-16,'sea_lantern')
    for z in (17,20):
        p.fill(-4,1,z,4,7,z,None)
        vault(p,0,z,5,8)
        for x in (-29,-21,-13,13,21,29):
            vault(p,x,z,4,7)
    p.slabbox(-35,18,35,20,8,SILL)
    p.line(-35,9,20,35,20,'sandstone_wall')
    for x in (-33,-25,-17,-9,-5,5,9,17,25,33):
        p.line(x,7,17,x,20,bark(BEAM,'z'))
        lantern(p,x,19,7)
        p.set(x,9,20,BRONZE)
    for x in (-2,2):
        p.set(x,8,17,'shroomlight')
        p.set(x,0,21,'sea_lantern')
    p.mark('door','audience_hall',(0,1,16),'palace',district='court')
    p.mark('court','assembly',(0,1,0),'audience',district='court')
    p.mark('landmark','sea_dais',(0,1,21),'court',district='court')
    p.mark('sight','assembly_gallery',(16,7,0),'gallery',district='court')


def north_court(p):
    with p.here(0,9,-117):
        cabinet(p)
    with p.here(-34,3,-65):
        house(p,'seal_room','court',10,7,'cartographer',loft_use='charts',public=True)
        for x in (-6,0,4):
            bureau(p,x,-4)
        p.line(-8,1,1,-3,1,SILL)
        p.set(-5,2,1,'light_weighted_pressure_plate')
        p.line(-8,1,4,-4,4,stair('jungle','south'))
        decor.seal(p)
    with p.here(34,3,-65):
        house(p,'copper_studio','court',10,7,'mason',service='royal',
              loft_use='salon',award='explore',public=True,copper=True)
        # A framed window and a length of the paving are laid out for inspection.
        for a in (1,5):
            p.post(a,-5,1,5,VERDIGRIS)
        p.line(1,1,-5,5,-5,BRONZE)
        p.line(1,5,-5,5,-5,COPPER)
        p.fill(2,2,-5,4,4,-5,'cyan_stained_glass')
        for z in range(-2,6):
            p.line(2,0,z,5,z,TEAL if z%4 else SILL)
            p.set(2+abs(z%4-2),0,z,VERDIGRIS)
        p.line(-8,1,4,-3,4,slab('jungle',True))
        p.set(-6,2,4,'heavy_weighted_pressure_plate')
        p.set(-8,2,4,lamp(False))
        decor.copper(p)
    for side in (-1,1):
        for z,y in ((-51,3),(-73,3),(-83,6),(-90,6),(-96,9)):
            for x in (8,16):
                bollard(p,side*x,z,y)
        for a in (23,40):
            for z in (-85,-89):
                p.line(side*a,7,z,side*(a+8),z,SILL)
                p.line(side*(a+1),8,z,side*(a+7),z,p.leaves)
