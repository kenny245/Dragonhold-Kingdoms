"""The two working ends of the city. The intervening lanes carry raw and finished goods."""
from marches import bark, lamp, slab, stair
from .houses import house
from . import interiors as decor
from .joinery import (BEAM, BRONZE, COPPER, IVORY, SILL, TEAL, VERDIGRIS, bollard,
                      bureau, crates, hip, rack, salon, sling)


def salt_pans(p):
    with p.here(-252,0,50):
        house(p,'salt_barn','salt',11,9,'fisherman',freight=True,
              style='ridge',loggia=True)
        for z in (1,5):
            p.line(-9,1,z,-4,z,'white_terracotta')
            p.line(4,1,z,9,z,'white_terracotta')
            p.line(5,2,z,7,z,'calcite')
        sling(p,5,-5)
        decor.salt(p)
    with p.here(-228,0,46):
        house(p,'basket_shop','salt',8,12,'farmer',award='local',public=True)
        crates(p,-6,3,True)
        crates(p,3,6,True)
        bureau(p,4,-6)
        p.line(2,1,-2,5,-2,'stripped_jungle_wood')
        decor.packing(p)
    # Shallow reflection trays and salt crust under glass. No running-water updates.
    for x in (-264,-246,-228):
        for z in (-3,17):
            with p.here(x,0,z):
                p.slabbox(-6,-7,6,7,-1,'prismarine_bricks')
                p.slabbox(-6,-7,6,7,0,'light_blue_stained_glass')
                p.band(6,7,0,SILL)
                for a in range(-5,6):
                    for b in range(-6,7):
                        if (2*a+b+x+z)%12 < 3 or a == 0:
                            p.set(a,0,b,'calcite')
                for a in (-6,6):
                    p.set(a,1,7,bark(BEAM))
                    p.set(a,2,7,lamp(False))
    for z in (0,17,34,54):
        with p.here(-184 if z == 17 else -212,0,z):
            p.slabbox(-6,-3,6,3,0,IVORY)
            rack(p,3,0)
    p.mark('delivery','salt_tally',(-252,1,65),'salt',district='salt')
    p.mark('sight','crystal_pans',(-256,1,7),'pans',district='salt')


def timber_basin(p):
    with p.here(254,0,5):
        house(p,'log_store','timber',12,9,'fletcher',loft_use='salon',
              freight=True,loggia=True,award='local',style='ridge')
        sling(p,-6,-5)
        for x in (-7,-5,-3,4,6):
            p.line(x,1,-1,x,6,bark('oak','z'))
            p.line(x,2,0,x,4,bark('jungle','z'))
        decor.lumber(p)
    with p.here(254,0,44,2):
        house(p,'yardstick','timber',10,11,'cartographer',public=True)
        bureau(p,4,-7)
        p.line(3,1,-3,7,-3,slab(BEAM, True))
        p.line(-7,1,4,7,4,bark('jungle','x'))
        p.line(-1,1,4,1,4,None)
        for x in (-7,-5,-3,3,5,7):
            p.set(x,2,4,'light_weighted_pressure_plate')
        salon(p,-5,7)
        decor.measure(p)
    for x in (235,248,261):
        for z in (-23,-11):
            with p.here(x,0,z):
                for i in (-4,4):
                    p.line(i,1,-3,i,3,bark(BEAM,'z'))
                for j in range(-2,3):
                    for i in range(2,5-abs(j)):
                        p.line(-5,i,j,5,j,bark('jungle' if x%2 else 'oak','x'))
                for a in (-3,3):
                    for z0 in (-3,3):
                        p.post(a,z0,1,4,bark(BEAM))
    for x in (152,169,186):
        with p.here(x,0,8):
            p.slabbox(-6,-5,6,5,0,IVORY)
            p.line(-2,0,6,2,12,SILL)
            sling(p,-2,0)
            crates(p,1,-3)
    p.mark('delivery','timber_ready',(254,1,19),'timber',district='timber')
    p.mark('sight','wood_end',(254,1,-17),'sawyers',district='timber')


def reserves(p):
    # A clear aisle through each lot remains useful in either phase. Nothing in a
    # construction task needs neighbour updates, a ticking block or an open flame.
    for phase,x,z,district,role in ((1,208,40,'timber','industry'),(2,-204,24,'salt','service')):
        with p.here(x,0,z):
            p.slabbox(-8,-8,8,8,0,SILL)
            p.band(8,8,0,TEAL)
            p.line(-1,0,-8,1,8,IVORY)
            for a in (-8,8):
                bollard(p,a,8)
            p.mark('extension',role+'_yard',(0,1,8),role,district=district)
            with p.extension(phase):
                for a in (-6,6):
                    for b in (-5,0,5):
                        p.post(a,b,1,6,bark(BEAM))
                        p.set(a,1,b,IVORY)
                        p.set(a,5,b,BRONZE)
                    p.line(a,6,-5,a,5,bark(BEAM,'z'))
                for b in (-5,0,5):
                    p.line(-6,6,b,6,b,bark(BEAM,'x'))
                    p.set(0,6,b,'sea_lantern')
                p.slabbox(-7,-6,7,6,7,p.plank)
                hip(p,7,6,7,'bricks' if phase == 1 else VERDIGRIS,BRONZE)
                if phase == 1:
                    for a in (-5,-3):
                        p.line(a,1,-4,a,4,bark('jungle','z'))
                        p.line(a,2,-3,a,3,bark('oak','z'))
                    p.line(3,1,-4,3,4,bark(BEAM,'z'))
                    for b in range(-4,5,2):
                        p.set(3,2,b,COPPER)
                else:
                    for a in (-4,4):
                        p.line(a,1,-4,a,2,stair('jungle','west' if a<0 else 'east'))
                        p.line(a,1,4,a,5,IVORY)
                        p.set(a,2,4,'cyan_stained_glass')
                        p.set(a,2,5,BRONZE)
                    p.line(-6,2,-4,-6,4,p.wattle)
                    p.line(6,2,-4,6,4,p.wattle)


def yards(p):
    salt_pans(p)
    timber_basin(p)
    reserves(p)
