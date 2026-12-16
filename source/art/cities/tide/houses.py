"""Homes, commercial interiors and the work sequences behind the public counters."""
from marches import bark, front, lamp, slab, stair
from .arches import merchant_house
from . import interiors as decor
from .joinery import (BEAM, BRONZE, COPPER, IVORY, SILL, TEAL, VERDIGRIS,
                      bureau, cargo_number, chest, counter, crates, door, lantern,
                      rack, resident, salon, shell, sling, stairwell)


def quarters(p, number, job, area, w, d, y=1):
    """The work corner opens towards the hall. The bed is behind a solid return wall."""
    p.fill(1-w,y,-1,-2,y+4,-1,p.wattle)
    p.fill(-2,y,1-d,-2,y+4,-1,p.plank)
    p.post(-2,-3,y,y+2,None)
    p.line(1-w, y+3, -1, -3, -1, 'light_blue_stained_glass')
    p.line(1-w, y+4, -1, -2, -1, bark(BEAM,'x'))
    x, z = max(2-w,-7), max(2-d,-6)
    resident(p, number, job, area, x, y, z)
    if d > 8:
        p.line(x, y, 1-d, -3, 1-d, 'bookshelf' if job in
               ('librarian','cartographer') else 'stripped_jungle_wood')
    if w >= 10:
        p.line(1-w, y, -5, 1-w, -3, slab('jungle', True))
        p.set(1-w, y+1, -4, 'potted_fern')


def loft(p, w, d, use, *, occupied=False):
    """An accessible landing, parlour or production floor at the head of each flight."""
    p.line(-1, 6, 0, 1, d-1, 'stripped_dark_oak_wood')
    if use == 'charts':
        if not occupied:
            for x in (-w+1,-w+3,-w+5):
                p.fill(x,7,1-d,x,9,-2,'bookshelf')
        bureau(p, 1, 1-d, 7)
        p.line(-2, 7, 3, 2, 3, slab('jungle', True))
        for x in (-2,0,2):
            p.set(x, 7, 4, stair(p.wood,'south'))
    elif use == 'cloth':
        if not occupied:
            rack(p, -w+4, 3-d, True, 6)
        rack(p, -2, d-3, False, 6)
        p.post(0, 0, 7, 11, bark(BEAM))
        p.set(0, 9, 0, COPPER)
        p.line(2, 7, 2-d, 2, -1, 'cyan_wool')
        p.line(3, 7, 3-d, 3, -2, 'white_wool')
    else:
        if not occupied:
            bureau(p, -w+3, 1-d, 7)
            p.fill(1-w, 7, 3-d, 1-w, 9, -1, 'bookshelf')
            p.fill(-3,7,1-d,-3,10,-2,p.wattle)
            p.set(-3,9,-3,p.pane)
        salon(p, -3, 2, 7, BEAM)
        p.line(2,7,d-1,w-2,d-1,stair(p.wood,'south'))
        p.line(0,7,1-d,2,1-d,slab('dark_oak',True))
        p.set(0,8,1-d,'potted_cornflower')
        p.set(2,8,1-d,lamp(False))
    p.set(0,11,0,'sea_lantern')


def house(p, key, area, w, d, job, *, loft_use=None, service=None,
          style='hip', loggia=False, freight=False, copper=False,
          award=None, public=False, purpose=None):
    """A civic address and a real threshold. Warehouse doors stay open across five blocks."""
    shell(p, key, purpose or key, area, w, d, loft=bool(loft_use), loggia=loggia,
          style=style, freight=freight, double=public, copper=copper)
    if loft_use:
        loft(p, w, d, loft_use, occupied=bool(job and not service))
    if job:
        quarters(p, key+'_home',job,area,w,d,7 if loft_use and not service else 1)
    if service:
        counter(p,service,area)
    if award:
        chest(p,key+'_cache',award,area,2-w,7 if loft_use else 1,d-2,'east')


def gate_quarter(p):
    with p.here(-73,3,188,1):
        house(p,'post_house','gate',8,7,'cartographer',style='ridge',award='supply')
        bureau(p,3,-4)
        p.fill(5,1,-2,5,3,1,'bookshelf')
        p.line(-5,1,2,-2,2,p.plank)
        p.set(-5,2,2,lamp(False))
        salon(p,3,3)
        decor.post(p)
    with p.here(-108,0,148,3):
        house(p,'horse_court','gate',12,10,'leatherworker',service='stable',
              style='ridge',freight=True)
        # Inside the yard there are two stalls, a hayloft rail and a broad ride-out.
        for x in (2,6,10):
            p.line(x,1,-8,x,-3,'dark_oak_fence')
            p.post(x,-3,1,5,bark(BEAM))
        p.line(2,5,-3,10,-3,bark(BEAM,'x'))
        for x in (3,7):
            p.line(x,1,-8,x+1,-8,'hay_block')
        p.slabbox(1,0,5,4,0,SILL)
        p.mark('paddock','hand_over',(3,1,2),'horse',district='gate')
        crates(p,-10,5,True)
        p.line(7,1,6,10,6,'hay_block')
        p.line(7,2,6,9,6,'hay_block')
        p.line(-6,1,6,-4,6,slab(BEAM,True))
        decor.stable(p)
    with p.here(-67,0,149,1):
        house(p,'pilot_inn','gate',11,10,'butcher',loft_use='salon',
              service='inn',loggia=True,award='local',public=True)
        # The prepaid room is separate from the keeper's civic bed and has its own door.
        p.fill(1,1,-9,1,5,-1,p.wattle)
        p.fill(1,1,-1,6,5,-1,p.wattle)
        p.fill(6,1,-9,6,5,-1,p.plank)
        door(p,3,1,-1)
        p.set(3,1,-4,front('white_bed','north','part=head'))
        p.set(3,1,-3,front('white_bed','north','part=foot'))
        p.mark('guest','guest_bed',(3,1,-4),'room',(2,1,-4),'gate')
        p.set(4,1,-4,p.plank)
        p.set(4,2,-4,lamp(False))
        bureau(p,3,-8)
        p.line(-9,1,1,-9,6,'bricks')
        p.set(-9,2,2,'potted_red_tulip')
        for x in (-5,4):
            salon(p,x,5)
        p.line(-9,2,3,-9,4,'light_weighted_pressure_plate')
        p.line(6,1,9,9,9,stair('jungle','south'))
        decor.inn(p)


def fish_market(p):
    with p.here(-66,0,111,2):
        house(p,'fish_hall','fish',12,9,'fisherman',service='market',style='ridge',
              loggia=True,freight=True,copper=True)
        # Three tall shutter openings on the water side, with white scales along the aisle.
        for z in (-5,0,5):
            p.fill(-12,1,z-1,-12,4,z+1,None)
            p.line(-11,0,z,-9,z,TEAL)
        p.line(-2,0,1,2,8,IVORY)
        for x in (-2,2):
            p.line(x,0,-8,x,8,TEAL)
        # Scales, ice tables, baskets of produce. The service block has a clear top.
        p.set(-5,2,1,'light_weighted_pressure_plate')
        for a in (-7,0,6):
            p.line(4,1,a,9,a,'packed_ice' if a else SILL)
            for x in (4,9):
                p.post(x,a,2,4,bark(BEAM))
            p.line(4,5,a,9,a,bark(BEAM,'x'))
            p.set(6,2,a,'heavy_weighted_pressure_plate')
            p.set(7,2,a,'melon' if a == 6 else 'blue_ice')
            p.set(8,2,a,lamp(False))
        p.line(-10,1,5,-5,5,slab('jungle',True))
        p.set(-8,2,5,'pumpkin')
        p.set(-6,2,5,'melon')
        p.mark('delivery','fish_scale',(0,1,4),'fish',district='fish')
        decor.fish(p)
    with p.here(-112,0,111,3):
        house(p,'ice_house','fish',10,10,'butcher',public=True)
        p.line(-7,1,3,-3,3,'packed_ice')
        p.line(-7,2,3,-6,3,'blue_ice')
        p.line(0,1,-7,6,-7,'packed_ice')
        crates(p,0,-5)
        # A genuinely sunken room with back, sides and floor. Only the stair interrupts
        # its dry stone ceiling. Surface water is more than sixty blocks away.
        p.slabbox(-9,-9,9,9,-6,'prismarine_bricks')
        for h in range(-5,0):
            p.band(9,9,h,IVORY if h%2 else SILL)
        stairwell(p,6,-6)
        for x in (-7,-3,1):
            p.fill(x,-5,-7,x+1,-4,-2,'packed_ice')
            p.set(x,-3,-6,'blue_ice')
            p.line(x,-5,2,x+1,6,'stripped_dark_oak_wood')
        for x in (-5,3):
            for z in (-5,4):
                lantern(p,x,z,0)
        p.mark('sight','ice_cellar',(4,-5,-4),'cellar',district='fish')
        decor.ice(p)
    with p.here(-66,0,84):
        house(p,'brining_house','fish',10,6,'fisherman',style='ridge',public=True)
        rack(p,4,-3,True)
        p.line(2,1,2,8,2,'stripped_jungle_wood')
        p.line(3,2,2,6,2,slab('quartz'))
        crates(p,-8,2)
        decor.brining(p)
    with p.here(-36,0,114,2):
        house(p,'net_house','fish',9,8,'shepherd',loft_use='cloth',
              style='terrace',award='local')
        rack(p,-5,-5,True)
        p.line(-8,1,0,-4,0,'cyan_wool')
        p.line(-7,2,0,-6,0,'white_wool')
        salon(p,-4,3)
        p.line(2,1,-6,4,-6,slab(BEAM,True))
        p.set(3,2,-6,lamp(False))
        decor.net_loft(p)
    for x,z in ((-107,89),(-123,89),(-34,89),(-23,89)):
        with p.here(x,0,z):
            p.slabbox(-4,-3,4,3,0,IVORY)
            rack(p,0,-1,x%2==0)
            p.line(-2,1,1,2,1,'stripped_oak_wood')
            p.set(2,2,1,lamp(False))
    p.mark('road','catch_lane',(-19,1,96),'quay',district='fish')


def accounts(p):
    with p.here(-68,0,18):
        house(p,'guild_hall','scales',13,11,'cartographer',loft_use='charts',
              service='guild',public=True,loggia=True,copper=True)
        for z in (-7,-3,3,7):
            bureau(p,5,z)
        for x in (-10,-6,-2):
            p.fill(x,1,5,x,3,8,'bookshelf')
        for a in (-7,7):
            p.post(a,0,1,5,IVORY)
            p.set(a,5,0,COPPER)
        p.line(-6,0,3,-6,9,SILL)
        # A low west return makes the accounting room L-shaped. Open through to the court.
        p.slabbox(-18,-11,-13,1,0,IVORY)
        p.fill(-17,1,-11,-17,5,1,p.wattle)
        p.fill(-16,1,-11,-14,5,-11,SILL)
        p.line(-16,5,1,-13,1,bark(BEAM,'x'))
        p.slabbox(-19,-12,-13,2,6,BRONZE)
        p.fill(-13,1,-4,-13,4,-2,None)
        p.fill(-16,1,-10,-16,3,-7,'bookshelf')
        p.slabbox(-19,-12,-13,2,0,IVORY)
        lantern(p,-16,-5)
        decor.guild(p)
    with p.here(-70,0,55,3):
        house(p,'exchange_house','scales',9,10,'librarian',service='exchange',
              style='terrace',public=True,loggia=True)
        for x in (2,6):
            p.fill(x,1,-7,x,3,-3,'bookshelf')
            bureau(p,x,4)
        p.line(2,1,0,6,0,SILL)
        p.set(3,2,0,'light_weighted_pressure_plate')
        p.set(5,2,0,'heavy_weighted_pressure_plate')
        p.line(-6,1,5,-3,5,stair('jungle','south'))
        decor.exchange(p)
    with p.here(-26,0,64):
        p.slabbox(-12,-10,13,10,0,IVORY)
        merchant_house(p)
        # Keep all five loading lanes open. Dashes return on the stair side and
        # above the upper threshold by the old manifest.
        cargo_number(p,-9,0,0)
        cargo_number(p,-5,0,0)
        cargo_number(p,5,6,4)
        p.line(-8,7,-7,-2,-7,'bookshelf')
        p.line(-8,8,-7,-5,-7,'bookshelf')
        rack(p,-5,-3,True,6)
        salon(p,-4,0,7)
        p.set(0,11,0,'sea_lantern')
        decor.warehouse(p)
    with p.here(-115,0,52,3):
        house(p,'corner_store','scales',11,9,'fisherman',loft_use='salon',
              loggia=True,freight=True,style='ridge')
        sling(p,-6,-5)
        crates(p,-8,2,True)
        crates(p,2,-6,True)
        # Lateral loading door to the northern branch lane.
        p.fill(11,1,-7,11,5,-3,None)
        p.line(3,0,-5,11,-5,TEAL)
        p.mark('delivery','corner_loading',(7,1,-5),'cart',district='scales')
        decor.corner(p)
    with p.here(-114,0,18):
        house(p,'sealed_store','scales',11,8,None,freight=True)
        for x in (-8,-5,3,7):
            crates(p,x,-5,True)
            crates(p,x,3)
        p.line(-8,1,0,-3,0,'iron_bars')
        for z in (-3,0,3):
            cargo_number(p,0,0,z)
        sling(p,5,0)
        decor.bonded(p)
    for x in (-157,-147,-137):
        cargo_number(p,x,0,72)
    for z in (71,64,60):
        cargo_number(p,-88,0,z)
    for x in (-81,-69,-59,-52):
        cargo_number(p,x,0,69)
    for x in (-47,-39):
        cargo_number(p,x,0,64)
    chest(p,'west_provisions','supply','scales',-159,1,78,'north')


def well_court(p):
    with p.here(-123,2,-27,3):
        house(p,'inlayer','garden',10,9,'mason',loft_use='salon',
              service='gems',loggia=True,public=True,style='ridge')
        # The samples are behind the glass. The actual counter stands in front of it.
        for x in (1,3,5):
            p.post(x,-5,1,3,SILL)
            p.set(x,2,-4,('cyan_terracotta','lime_terracotta','blue_terracotta')[x//2])
            p.set(x,1,-4,TEAL)
            p.post(x,-3,1,3,'light_blue_stained_glass')
            p.set(x,3,-4,'sea_lantern')
        bureau(p,3,4)
        for i in range(7):
            p.set(-2+i%3,0,i+1,VERDIGRIS)
        decor.jeweller(p)
    with p.here(-92,2,-28,1):
        house(p,'weavers','garden',11,8,'shepherd',style='terrace',award='local')
        rack(p,4,-4,False)
        rack(p,5,3,True)
        p.line(-8,1,1,-5,1,'blue_wool')
        p.line(-7,2,1,-6,1,'white_wool')
        p.line(-4,1,4,-2,4,stair('jungle','south'))
        decor.weaving(p)
    with p.here(-122,3,-72):
        house(p,'well_house','garden',11,8,'librarian',loft_use='salon',
              award='explore',loggia=True)
        p.fill(-10,1,-7,-5,3,-7,'bookshelf')
        p.fill(-4,1,-7,-4,4,-2,p.wattle)
        bureau(p,-7,-5)
        for x in (-7,2):
            salon(p,x,2)
        p.line(1,1,-6,8,-6,'bricks')
        p.line(2,2,-6,4,-6,slab('brick'))
        p.set(7,2,-6,lamp(False))
        decor.parlour(p)
    with p.here(-87,3,-72):
        house(p,'sun_house','garden',10,9,'shepherd',loft_use='salon',
              style='terrace')
        rack(p,-6,-5,True)
        salon(p,-5,3)
        p.line(2,1,-6,8,-6,'white_wool')
        p.line(3,2,-6,5,-6,'cyan_wool')
        # A second flight beside the first, with a daylight opening onto the roof.
        p.slabbox(-2,-2,2,2,13,None)
        p.line(-2,14,0,2,0,None)
        p.line(0,11,0,2,0,None)
        stairwell(p,1,6)
        p.line(1,7,8,3,8,stair('jungle','south'))
        rack(p,-5,-5,False,12)
        rack(p,-5,4,True,12)
        p.line(5,13,3,8,3,stair(p.wood,'south'))
        p.set(8,13,-7,IVORY)
        p.set(8,14,-7,lamp(False))
        p.mark('sight','drying_terrace',(4,13,-4),'rooftop',district='garden')
        decor.sun_house(p)
    # Rain well and its brick-lined cone. No open shaft can swallow a passer-by.
    with p.here(-107,2,-34):
        p.slabbox(-4,-4,4,4,0,IVORY)
        p.band(4,4,0,TEAL)
        p.band(2,2,1,IVORY)
        p.band(2,2,2,slab(IVORY))
        p.slabbox(-1,-1,1,1,1,'blue_stained_glass')
        p.set(0,0,0,'sea_lantern')
        for a in (-2,2):
            p.post(a,0,2,6,bark(BEAM))
        p.line(-2,6,0,2,0,bark(BEAM,'x'))
        p.post(0,0,4,5,'chain')
        p.set(0,3,0,BRONZE)
    p.mark('sight','rain_well',(-107,3,-29),'rain',district='garden')


def book_street(p):
    with p.here(79,3,-76,1):
        house(p,'map_house','basin',12,11,'cartographer',loft_use='charts',
              service='books',public=True,loggia=True,style='ridge')
        for x in (3,6):
            p.fill(x,1,-9,x,3,-4,'bookshelf')
        bureau(p,4,3)
        p.line(-9,1,5,-4,5,'bookshelf')
        p.line(-9,2,5,-7,5,'bookshelf')
        p.mark('sight','chart_loggia',(0,7,12),'balcony',district='basin')
        decor.chart_room(p)
    with p.here(76,0,-26,1):
        house(p,'copyists','basin',10,8,'librarian',style='hip')
        for x in (2,6):
            for z in (-5,2):
                bureau(p,x,z)
        p.fill(-9,1,2,-9,3,6,'bookshelf')
        salon(p,-4,4)
        decor.copyists(p)
    with p.here(119,0,-24):
        house(p,'tidal_clock','basin',11,10,'cartographer',loft_use='salon',
              award='explore',style='terrace',public=True)
        p.fill(-9,1,-8,-5,2,-8,'bookshelf')
        bureau(p,-6,-5)
        # Counting table and a model of the three soundings used at the gate.
        for z,height in ((-5,2),(-2,3),(1,4)):
            p.post(3,z,1,height,TEAL)
            p.set(3,height,z,IVORY)
            p.line(-4,1,z,-1,z,slab('jungle',True))
            p.set(-3,2,z,lamp(False))
        p.line(0,0,-8,0,8,TEAL)
        p.line(-7,1,6,-4,6,stair('jungle','south'))
        decor.clock(p)
    with p.here(122,3,-76,1):
        house(p,'tide_school','basin',10,12,'librarian',loggia=True,
              style='ridge',public=True)
        for z in (0,4,8):
            for x in (-6,5):
                p.line(x-2,1,z,x+2,z,slab('jungle',True))
                p.line(x-1,1,z+1,x+1,z+1,stair('jungle','south'))
                p.set(x+2,2,z,lamp(False))
        p.fill(2,1,-8,8,3,-8,'bookshelf')
        bureau(p,5,-5)
        decor.school(p)
    for x,z in ((69,-6),(87,-6),(109,-5),(129,-5)):
        with p.here(x,0,z-4):
            p.slabbox(-4,-1,4,1,0,IVORY)
            p.line(-3,1,0,3,0,stair('jungle','north'))
            for s in (-4,4):
                p.set(s,1,0,SILL)
                p.set(s,2,0,lamp(False))


def shipyard(p):
    sea = p.variant == 'A'
    with p.here(67,0,58):
        house(p,'rib_shed','slip',13,8,'toolsmith',loft_use='salon',
              freight=True,loggia=True,style='ridge',award='explore',
              purpose='boat_shed' if sea else 'wagon_shed')
        sling(p, -8, -4)
        p.line(-10,1,2,-4,2,bark('jungle','x'))
        p.line(-9,2,2,-6,2,bark('jungle','x'))
        p.line(-10,1,4,-4,4,bark('jungle','x'))
        p.line(4,1,-5,7,-5,'stripped_oak_wood')
        p.line(5,2,-5,6,-5,'light_weighted_pressure_plate')
        p.mark('delivery','spare_ribs',(0,1,4),'timber',district='slip')
        decor.frames(p)
    with p.here(69,0,99,2):
        house(p,'nail_house','slip',11,9,'toolsmith',loft_use='salon',
              service='smith',style='ridge',public=True)
        # Closed forge and die table. No open flame, no flowing water.
        p.fill(1,1,-7,6,4,-6,'bricks')
        p.line(2,2,-6,5,-6,'shroomlight')
        p.line(2,2,-5,5,-5,'iron_bars')
        p.line(2,1,-5,5,-5,'polished_blackstone_bricks')
        p.line(1,1,1,4,1,'stripped_oak_wood')
        p.set(3,2,1,'heavy_weighted_pressure_plate')
        p.set(1,2,1,lamp(False))
        crates(p,-8,5,True)
        p.fill(8,1,-8,9,20,-7,'bricks')
        p.slabbox(8,-8,9,-7,21,BRONZE)
        decor.smith(p)
    with p.here(118,0,64,1):
        house(p,'winch_house','slip',12,9,'mason',freight=True,
              style='hip',award='local')
        for x in (-6,6):
            sling(p,x,4)
        p.line(2,1,-6,8,-6,bark(BEAM,'x'))
        p.line(2,2,-6,5,-6,'chain axis=x')
        p.line(5,1,-2,8,-2,slab('jungle',True))
        p.set(6,2,-2,lamp(False))
        decor.winch(p)
    with p.here(118,0,104,1):
        house(p,'oarmaker','slip',10,9,'fletcher',loft_use='salon',
              style='terrace',loggia=True)
        for x in (-8,-6,-4):
            p.line(x,1,-6,x,5,bark('oak','z'))
            p.line(x,2,-5,x,-3,slab('oak'))
            p.line(x,2,2,x,4,slab('oak'))
        bureau(p,3,-6)
        salon(p,3,4)
        decor.oars(p)
    if sea:
        p.slabbox(50,72,86,86,0,SILL)
        # Curved ribs on keel blocks. Scaffold is open on both long sides.
        p.line(52,1,79,84,79,bark(BEAM,'x'))
        for x in range(53,84,3):
            span = min(5, 2+min(x-53,83-x)//3)
            for s in (-1,1):
                for i in range(1,span+1):
                    h = max(1,i-1)
                    p.set(x,h,79+s*i,bark(p.wood,'z'))
                    if h > 1:
                        p.set(x,h-1,79+s*i,bark(p.wood))
                p.post(x,79+s*span,max(1,span-1),span+1,bark(p.wood))
        for z in (72,86):
            for x in (54,69,83):
                p.post(x,z,1,10,bark(BEAM))
                p.line(x,10,72,x,86,bark(BEAM,'z'))
            p.line(54,9,z,83,z,bark(BEAM,'x'))
        for x in (54,69,83):
            p.post(x,79,7,9,'chain')
            p.set(x,6,79,lamp())
        p.mark('sight','launch_cradle',(50,1,79),'keel',district='slip')
    else:
        p.slabbox(16,66,92,89,0,SILL)
        for z in (71,86):
            for x in (30,53,76):
                with p.here(x,0,z):
                    p.line(-6,1,0,6,0,bark(BEAM,'x'))
                    for i in (-4,4):
                        p.line(i,1,-3,i,3,bark('jungle','z'))
                        for a in (-3,3):
                            p.set(i,1,a,TEAL)
                            p.set(i,2,a,BRONZE)
                    p.slabbox(-5,-2,5,2,2,p.plank)
                    sling(p,0,0)
        p.mark('sight','wheel_shop',(50,1,79),'cart',district='slip')

def rope_walk(p):
    """On the east bank, follow planks from the street to the drying nets and the slip."""
    # A shaded measuring table faces the head of the timber road. The long work surface
    # has visible copper inlays, and three sizes of cargo are sorted beside it.
    with p.here(118,0,34):
        for x in (-10,0,10):
            for z in (-3,3):
                p.post(x,z,1,5,bark(BEAM))
                p.set(x,1,z,SILL)
            p.line(x,6,-3,x,3,bark(BEAM,'z'))
            lantern(p,x,0)
        for z in (-3,3):
            p.line(-10,6,z,10,z,bark(BEAM,'x'))
        for x in range(-11,12):
            p.line(x,7,-4,x,4,'white_wool' if x%4 in (0,1) else 'cyan_wool')
        p.line(-8,1,1,8,1,bark('oak','x'))
        for x in range(-8,9,4):
            p.set(x,1,1,BRONZE)
        for x in (-9,-3,5):
            crates(p,x,-3,x == -9)
    # Nets suspended between uprights read from both the high gallery and street level.
    # Keep the sloped northern lane and the east-west route through this forecourt clear.
    for x in (61,72,83):
        with p.here(x,0,9):
            rack(p,0,0,x!=72)
            p.line(-3,1,-2,3,-2,bark(p.wood,'x'))
            p.set(3,2,-2,lamp(False))
    for x in (58,89):
        with p.here(x,0,31):
            sling(p,0,0)
            crates(p,-4,2)
    for x,z in ((65,-42),(92,-13),(114,8),(126,8),(89,60),(139,77)):
        with p.here(x,0,z):
            p.slabbox(-2,-2,2,2,0,SILL)
            p.slabbox(-1,-1,1,1,0,'grass_block')
            p.post(0,0,1,4,bark('acacia'))
            p.slabbox(-1,-1,1,1,5,p.leaves)
            for a in (-1,1):
                p.line(a,4,-2,a,2,p.leaves)
                p.line(-2,4,a,2,a,p.leaves)
            p.set(-2,1,2,IVORY)
            p.set(-2,2,2,lamp(False))
