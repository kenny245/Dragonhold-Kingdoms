"""Covered winter exchange. Customers queue off the cart lanes, never behind the goods."""
from marches import lamp, slab, stair
from . import household, wares
from .frames import (ASHLAR, CHALK, OAK, STONE, SUN, WHITE, bed, bedroom, chest, door, entry,
                     frame, furnace, loft, logstack, pendulum, pier, sideboard, site)
from .timber import BLUE, BOARD, FACING, RAIL, SIDES, SILL, STAVE, TIE, bent, roof, trading_bays


def arcade(p):
    """One market, with a common spine. Leave all three west lane crossings open."""
    with site(p,-20,96):
        p.line(-12,0,-34,12,34,STONE)
        for s in SIDES:
            p.line(2*s,0,-34,2*s,34,ASHLAR)
            p.line(4*s,0,-34,4*s,34,SILL)
            p.line(10*s,5,-34,10*s,34,SILL)
            p.line(5*s,8,-34,5*s,34,SILL)
        for z in (-32,-26,-20,-14,-8,-2,4,10,32):
            bent(p,z,5,8)
            p.post(0,z,9,16,STAVE)
            for s in SIDES:
                p.line(s*5,5,z,s*11,z,TIE)
                pier(p,s*10,z,5)
                pendulum(p,s*8,z)
            pendulum(p,0,z,8,2)
        with p.here(0,0,21):
            trading_bays(p,sample=False)
        roof(p,12,0,5,34)
        # The same open basket as the village stall, read from the central aisle.
        for k,row in enumerate(SIGNS['market']):
            for j,bit in enumerate(row):
                p.set(-6,7-k,21+j,CHALK if bit=='#' else BLUE)
        p.line(-6,7,20,-6,26,SILL)
        p.set(-6,7,23,CHALK)
        p.line(-6,7,21,-5,21,TIE)
        p.line(-6,7,25,-5,25,TIE)
        # A raised bell frame turns the low arcade into a visible wayfinding point.
        for s in SIDES:
            p.post(s*5,32,9,20,STAVE)
            p.post(s*3,32,14,21,FACING)
            p.line(s*5,18,31,s*5,34,SILL)
            for k in range(7):
                x = s*(6-k)
                p.fill(x,18+k,30,x,19+k,34,SILL)
                p.line(x,20+k,30,x,34,stair('dark_prismarine','east' if s<0 else 'west'))
        p.line(-5,20,32,5,32,TIE)
        p.line(-3,21,32,3,32,TIE)
        p.fill(-1,18,32,1,19,32,'yellow_terracotta')
        p.set(0,20,32,'chain')
        p.set(0,17,32,SUN)
        # Bales, cut timber, venison and a pair of scales. None are merchant stock.
        for z, stock in ((-29,'wheat'),(-17,'cloth'),(-5,'food'),(7,'flitches')):
            for s in SIDES:
                if stock=='flitches':
                    logstack(p,8*s,z-2,5,courses=2,axis='z',peeled=True)
                else:
                    p.line(6*s,1,z-1,9*s,z+1,BOARD)
                    if stock=='wheat':
                        p.line(7*s,2,z,9*s,z,'hay_block')
                        p.set(8*s,3,z,'pumpkin')
                    elif stock=='cloth':
                        for i, colour in enumerate(('light_blue','white','blue')):
                            p.line((7+i)*s,2,z-1,(7+i)*s,z+1,colour+'_wool')
                    else:
                        p.set(s*7,2,z,'flower_pot')
                        p.set(s*9,2,z,'melon')
                    p.set(s*6,2,z,lamp(False))
        wares.winter_market(p)
        p.mark('door','market_hall',(0,1,32),'market',district='winter_arcade')
        p.mark('landmark','tally_bell',(0,1,34),'tally_bell',district='winter_arcade')
        p.mark('delivery','market_load',(8,1,14),'arcade_supplies',district='winter_arcade')
        p.guard('weigh_patrol',0,(2,1,-29),(2,1,27),'winter_arcade')


# A small trade emblem on the projecting gable, visible from the other side of the street.
# Planks, longship, ring, open book, anvil, jewel, truss, bed and horseshoe.
SIGNS = {
    'market':   ('..#..', '.#.#.', '#.#.#', '#####'),
    'guild':    ('..#..', '.###.', '..#..', '#####'),
    'exchange': ('.###.', '#..##', '##..#', '.###.'),
    'books':    ('##.##', '#.#.#', '#.#.#', '#####'),
    'smith':    ('#####', '.###.', '..#..', '.###.'),
    'gems':     ('.###.', '#...#', '.#.#.', '..#..'),
    'royal':    ('..#..', '.#.#.', '#####', '#...#'),
    'inn':      ('#....', '#####', '#####', '#...#'),
    'stable':   ('#...#', '#...#', '#...#', '.###.'),
}


def shopfront(p, key, profile, district, job, w, d, *, top=5):
    # In a large building the family occupies a self-contained bay. Delivery passes
    # behind its back wall, so the head of the bed stays within ten of the till.
    a,b = min(w,8),min(d,8)
    if w>a:
        p.fill(-a,1,-b,-a,4,-2,FACING)
    if d>b:
        p.fill(-a,1,-b,-1,4,-b,BOARD)
    bedroom(p,a,b,key,job,district,vendor=True)
    p.line(-4,1,2,-2,2,TIE)
    p.set(-3,1,2,ASHLAR)
    p.set(-4,2,2,lamp(False))
    p.mark('shop',key+'_desk',(-3,1,2),profile,(-3,1,3),district)
    p.line(-w,5,1,w,1,TIE)
    pendulum(p,0,1)
    for k,row in enumerate(SIGNS[profile]):
        for i,bit in enumerate(row):
            p.set(i-2,top+5-k,d+1,CHALK if bit=='#' else BLUE)
    p.line(-3,top+1,d+1,3,d+1,TIE)


def money_houses(p):
    # The guild has a cargo ledger upstairs. Money-changing is done in a low
    # masonry strongroom, the charts stall sits across the west street.
    with site(p,-47,121,3):
        frame(p,9,10,upper=True,skin=WHITE)
        entry(p,'factor','winter_arcade','guild',9,10)
        shopfront(p,'factor','guild','winter_arcade','cartographer',9,10,top=10)
        loft(p,'factor','winter_arcade',9,10,'register',loot='local')
        sideboard(p,5,-7,5,'potted_fern')
        p.line(1,1,6,7,6,stair('dark_oak','north'))
        p.line(-8,1,5,-8,8,'hay_block')
        p.line(-9,10,0,9,0,TIE)
        pendulum(p,0,0,10)
        wares.guild(p)
    with site(p,-47,84,3):
        frame(p,7,9,stone=True,skin=STONE,steep=True)
        entry(p,'assay','winter_arcade','exchange',7,9)
        shopfront(p,'assay','exchange','winter_arcade','mason',7,9)
        p.fill(2,1,-6,5,3,-6,STONE)
        p.fill(2,1,-5,2,3,-2,'iron_bars')
        p.line(3,1,-5,5,-5,'yellow_terracotta')
        p.set(4,2,-5,SUN)
        p.line(2,1,-1,5,-1,TIE)
        p.line(2,2,-1,5,-1,p.pane)
        sideboard(p,5,2,5)
        p.line(-5,1,6,-3,6,stair('dark_oak','south'))
        p.mark('sight','counting_room',(3,1,0),'bullion',district='winter_arcade')
        wares.exchange(p)
    with site(p,-73,83,3):
        frame(p,8,10,upper=True,steep=True,ridge='spruce')
        entry(p,'map_house','winter_arcade','books',8,10)
        shopfront(p,'map_house','books','winter_arcade','librarian',8,10,top=10)
        loft(p,'map_house','winter_arcade',8,10,'charts')
        for x in (2,6):
            p.fill(x,1,-8,x,3,-4,'bookshelf')
        p.line(-6,1,6,-3,6,slab('dark_oak',True))
        p.set(-5,1,6,TIE)
        p.set(-5,2,6,'flower_pot')
        p.line(-8,10,1,8,1,TIE)
        pendulum(p,0,1,10)
        wares.bookshop(p)


def workshops(p):
    # South is the handoff to the carts. Workpieces go north through each sales room.
    with site(p,20,81,2):
        frame(p,8,11,stone=True,skin=STONE,steep=True,open_back=True)
        entry(p,'sawsmith','fir_joiners','smith',8,11)
        shopfront(p,'sawsmith','smith','fir_joiners','toolsmith',8,11)
        furnace(p,7,-5,15)
        p.line(3,1,-7,3,-2,ASHLAR)
        p.set(3,2,-5,'anvil')
        p.set(3,2,-3,lamp(False))
        p.line(3,1,2,6,2,stair('dark_oak','north'))
        sideboard(p,-6,5,4,'flower_pot')
        p.mark('sight','forge',(4,1,-5),'tools',district='fir_joiners')
        wares.smithy(p)
    with site(p,46,81,2):
        frame(p,6,12,skin=WHITE,ridge='dark_prismarine',open_back=True)
        entry(p,'amber_cut','fir_joiners','gems',6,12)
        shopfront(p,'amber_cut','gems','fir_joiners','mason',6,12)
        p.line(3,1,-9,3,-1,OAK)
        for z in (-8,-5,-2):
            p.set(3,2,z,'small_amethyst_bud facing=up')
            p.set(4,1,z,SUN)
            p.set(4,2,z,'orange_stained_glass')
        for z in (3,7):
            p.line(2,1,z,4,z,BOARD)
            p.set(3,2,z,'light_blue_stained_glass')
            p.set(4,2,z,lamp(False))
        sideboard(p,-4,6,4)
        wares.amber(p)
    with site(p,71,81,2):
        frame(p,9,12,upper=True,skin=FACING,open_back=True)
        entry(p,'beamwright','fir_joiners','royal',9,12)
        shopfront(p,'beamwright','royal','fir_joiners','fletcher',9,12,top=10)
        loft(p,'beamwright','fir_joiners',9,12,'woodpile',loot='explore')
        p.line(-9,10,0,9,0,TIE)
        pendulum(p,0,0,10)
        logstack(p,5,-10,7,courses=2,axis='z')
        p.line(2,1,-9,2,-3,SILL)
        p.set(2,2,-8,CHALK)
        p.set(2,2,-4,lamp(False))
        # Opposite displays show the carved beam ends and lapped blue shingles.
        for n in range(4):
            p.line(n+2,1,6,n+2,9,STAVE)
            p.set(n+2,2,6,CHALK if n%2 else BLUE)
            p.line(n+2,2,7,n+2,9,stair('dark_prismarine','north'))
        p.line(-7,1,6,-7,10,BOARD)
        for z in (6,8,10):
            p.post(-7,z,2,3,FACING)
            p.set(-6,3,z,stair('spruce','west',True))
            p.set(-7,4,z,TIE)
        p.mark('sight','carving_bench',(1,1,-6),'joinery',district='fir_joiners')
        wares.carving(p)
    with site(p,44,101):
        p.mark('delivery','tool_street',(0,1,-1),'workshop',district='fir_joiners')
        p.guard('plane_guard',1,(-20,1,0),(29,1,0),'fir_joiners')

def relay(p):
    with site(p,24,118,2):
        frame(p,11,11,upper=True,steep=True,skin=WHITE)
        entry(p,'inn','winter_relay','inn',11,11)
        shopfront(p,'inn','inn','winter_relay','butcher',11,11,top=10)
        loft(p,'inn','winter_relay',11,11,'lodging')
        p.line(-11,10,0,11,0,TIE)
        pendulum(p,0,0,10)
        # The ground-floor guest room opens directly opposite the welcome desk.
        p.fill(1,1,-4,6,4,-4,BOARD)
        p.fill(1,1,2,6,4,2,BOARD)
        for x in (1,6):
            p.fill(x,1,-3,x,4,1,FACING)
        door(p,1,0,'east')
        bed(p,3,0,'light_blue')
        p.set(3,1,-1,BOARD)
        p.set(3,2,-1,'flower_pot')
        pendulum(p,3,0)
        p.mark('guest','guest_bed',(3,1,0),'visitor',(2,1,0),'winter_relay')
        p.line(3,1,6,8,6,TIE)
        p.line(3,1,7,8,7,stair('dark_oak','south'))
        p.set(6,2,6,lamp(False))
        p.line(-8,1,6,-3,6,TIE)
        p.line(-8,1,7,-3,7,stair('dark_oak','south'))
        p.set(-6,2,6,'flower_pot')
        furnace(p,10,-7,5)
        sideboard(p,-10,-8,5)
        for x in (2,5,8):
            p.fill(x,6,-10,x,9,-5,BOARD)
            p.set(x+1,6,-9,OAK)
            p.set(x+1,7,-9,lamp(False))
            p.line(x+2,6,-9,x+2,-6,'white_wool')
        p.mark('sight','sleeping_bay',(6,6,-7),'bunks',district='winter_relay')
        wares.inn(p)
    with site(p,65,119,2):
        frame(p,11,10,ridge='spruce',skin=FACING,open_back=True)
        entry(p,'post_stable','winter_relay','stable',11,10)
        shopfront(p,'post_stable','stable','winter_relay','leatherworker',11,10)
        # Unloading and pickup have their own tall opening and a 5-wide run.
        p.fill(1,1,10,6,6,11,None)
        p.fill(1,1,-10,6,6,-10,None)
        for z in (-10,10):
            p.line(0,7,z,7,z,TIE)
            pier(p,7,z,7)
            p.line(0,7,z,7,z+1,TIE)
        p.line(1,0,-10,6,12,ASHLAR)
        p.mark('paddock','remount',(3,1,3),'horse',district='winter_relay')
        for z in (-8,-4,0,4,8):
            p.line(7,1,z,10,z,RAIL)
            p.post(7,z,1,5,STAVE)
            p.set(10,1,z+1,'hay_block')
            p.set(9,1,z+1,'hay_block')
            p.line(7,5,z,11,z,TIE)
            pendulum(p,9,z)
        p.line(-8,1,6,-4,6,slab('spruce',True))
        chest(p,'tack_box','winter_relay','local',-8,8,'east')
        wares.stable(p)
    with site(p,-34,185):
        frame(p,6,13,side_entry=True,skin=FACING)
        entry(p,'relay_lodge','winter_relay','courier',6,13,True)
        bedroom(p,6,13,'relay_lodge','fletcher','winter_relay')
        furnace(p,5,-7,5)
        p.line(-4,1,6,3,6,TIE)
        p.line(-4,1,7,3,7,stair('spruce','south'))
        p.set(2,2,6,lamp(False))
        sideboard(p,-5,2,4)
        p.line(-6,5,0,6,0,TIE)
        pendulum(p,0,0)
        chest(p,'relay_pack','winter_relay','supply',-4,10,'east')
        household.courier(p)
        p.mark('sight','message_table',(0,1,5),'courier',district='winter_relay')
