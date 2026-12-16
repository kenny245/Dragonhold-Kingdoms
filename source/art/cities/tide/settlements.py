"""A ribbon of net lofts and a shorter four-flight lookout. Neither advertises a sea route."""
from marches import bark, lamp, slab, stair
from .harbour import pond, sill
from .houses import house
from .joinery import (BEAM, BRONZE, IVORY, SILL, TEAL, VERDIGRIS,
                      bollard, bureau, chest, crates, hip, lantern, rack, salon, sling, vault)
from .landmarks import beacon


def gateway(p, x, z, area):
    with p.here(x,0,z):
        p.slabbox(-6,-4,6,4,0,IVORY)
        for b in (-1,1):
            vault(p,0,b,4,6)
        p.slabbox(-5,-2,5,2,7,IVORY)
        hip(p,5,2,7,VERDIGRIS,BRONZE)
        for a in (-4,4):
            p.line(a,6,-1,a,1,bark(BEAM,'z'))
            lantern(p,a,0)
        p.line(-2,0,-4,2,4,SILL)
        p.mark('gate','south',(0,1,0),'road',district=area)


def pier(p, x, z, length):
    # The head stands on piles within a closed pond. Do not overwrite the bed.
    for a in range(-length,1):
        p.line(x+a,0,z-2,x+a,z+2,bark('jungle','x'))
        if a in (-length, -length//2,0):
            for b in (-2,2):
                p.post(x+a,z+b,-2,1,bark(BEAM))
                p.set(x+a,2,z+b,BRONZE)
                p.set(x+a,3,z+b,lamp(False))
    p.mark('sight','jetty',(x-length,1,z),'pier',district='shore')


def village(p):
    p.slabbox(-38,-33,33,31,0,IVORY)
    p.slabbox(-17,29,14,36,0,SILL)
    for x in (-15,8):
        p.line(x-3,0,-32,x+3,33,SILL)
        p.line(x,0,-32,x,33,IVORY)
    for z in (-31,-12,8,30):
        p.line(-18,0,z,30,z,TEAL)
        p.line(-17,0,z-1,29,z+1,IVORY)
    pond(p,{(x,z) for z in range(-28,28) for x in range(-35,-20)
            if min(x+35,-21-x)+min(z+28,27-z) >= 4})
    for z in (-21,-4,17):
        sill(p,-20,z,1)
    for z in (-15,12):
        sill(p,-36,z,3)
    pier(p,-20,7,9)
    gateway(p,8,33,'weirs')
    with p.here(-4,0,-21,1):
        house(p,'net_loft','weirs',8,6,'shepherd',loft_use='cloth',
              style='ridge',award='explore')
        rack(p,-3,-4,True)
        crates(p,-5,1)
        p.line(1,1,-4,4,-4,slab(p.wood,True))
    with p.here(-4,0,-2,1):
        house(p,'fish_buyer','weirs',8,6,'fisherman',service='market',
              public=True,loggia=True,style='hip')
        p.line(3,1,-3,5,-3,'packed_ice')
        p.line(3,1,2,5,2,bark(BEAM,'x'))
        p.set(3,2,2,'light_weighted_pressure_plate')
        p.set(5,2,2,lamp(False))
    with p.here(-4,0,18,1):
        house(p,'sail_dryer','weirs',8,7,'shepherd',award='local',
              style='terrace',public=True)
        rack(p,3,-4)
        p.line(-6,1,1,-3,1,'white_wool')
        p.line(1,1,3,6,3,'light_blue_wool')
    with p.here(21,0,-20,1):
        house(p,'knot_book','weirs',8,8,'librarian',loft_use='salon',
              loggia=True,style='ridge')
        bureau(p,-4,-5)
        p.line(-7,1,0,-4,0,'bookshelf')
        salon(p,-3,3)
    with p.here(21,0,0,1):
        house(p,'rope_walk','weirs',7,7,'fletcher',style='ridge',award='local')
        sling(p,3,-4)
        p.line(1,1,2,5,2,bark('oak','x'))
        p.line(-5,1,2,-2,2,slab(p.wood,True))
    with p.here(21,0,20,1):
        house(p,'salt_pan','weirs',8,6,'farmer',loggia=True,freight=True)
        crates(p,3,0)
        crates(p,-5,1)
        p.line(3,1,-4,6,-4,'calcite')
    for z in (-26,-14,-1,14,25):
        with p.here(31,0,z,1):
            p.slabbox(-3,-2,3,2,0,IVORY)
            rack(p,0,0,z<0)
    for z in (-13,0,21):
        bollard(p,4,z)
    chest(p,'waybread','supply','weirs',2,1,32,'south')
    bollard(p,-18,-8)
    p.mark('delivery','new_nets',(-15,1,-4),'nets',district='weirs')
    p.mark('landmark','net_pier',(-20,1,7),'jetty',district='shore')
    p.guard('jetty_watch',0,(-15,1,21),(-15,1,-21),'shore')
    p.guard('village_gate',1,(8,1,34),(8,1,11),'weirs')
    p.guard('east_watch',1,(8,1,-26),(8,1,4),'weirs')
    p.guard('cart_watch',2,(-14,1,30),(24,1,30),'weirs')
    p.route('net_walk',(8,1,33),(-15,1,30),(-29,1,7),(-6,1,-5),
            (-15,1,-31),(8,1,-31),(8,1,30),(8,1,33))


def keep(p):
    p.slabbox(-29,-24,27,24,0,IVORY)
    p.slabbox(-6,24,6,29,0,SILL)
    p.line(-2,0,0,2,27,SILL)
    p.line(-17,0,4,23,6,SILL)
    pond(p,{(x,z) for x in range(-27,-18) for z in range(-21,20)
            if min(x+27,-19-x)+min(z+21,19-z) >= 3})
    for z in (-13,0,14):
        sill(p,-18,z,1)
    pier(p,-18,8,6)
    gateway(p,0,24,'signal')
    with p.here(-5,0,-9):
        beacon(p,4,tower='lookout',area='signal')
    with p.here(16,0,-8):
        house(p,'stores','signal',8,7,'fisherman',loggia=True,public=True,
              service='market',style='ridge')
        crates(p,3,-4)
        salon(p,3,3)
    with p.here(16,0,13,1):
        house(p,'dispatch','signal',7,6,'cartographer',style='hip')
        bureau(p,3,-4)
        p.line(-5,1,2,-2,2,'bookshelf')
        p.line(2,1,2,5,2,stair(p.wood,'south'))
    with p.here(-11,0,14):
        p.slabbox(-5,-5,5,5,0,SILL)
        for z in (-4,4):
            vault(p,0,z,4,6)
        p.slabbox(-5,-5,5,5,7,IVORY)
        hip(p,5,5,7,'bricks',BRONZE)
        sling(p,0,-1)
        chest(p,'stores_box','supply','signal',-2,1,2,'south')
    bollard(p,4,6)
    p.mark('delivery','runners',(0,1,8),'cart',district='signal')
    p.guard('gate_watch',0,(0,1,25),(0,1,10),'signal')
    p.guard('lamp_round',1,(-16,1,5),(16,1,5),'signal')
    p.guard('pier_round',2,(-18,1,7),(-22,1,7),'signal')
    p.guard('mail_round',1,(4,1,8),(4,1,20),'signal')
    p.route('signal_walk',(0,1,24),(-24,1,8),(-5,1,-1),(-5,25,0),
            (-5,1,-1),(13,1,-6),(16,1,5),(4,1,20),(0,1,24))
