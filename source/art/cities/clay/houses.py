"""Street fronts, working rooms and upper rooms of the medina."""
from marches import bark, front, lamp, slab, stair
from .fittings import fitting
from .courts import EARTH, RUST, SEAL, LIME, TILE, PAVE, CUT, rim, jamb
from .fabric import (BEAM, POST, LIT, ACCENT, RED, CREAM, bed, chamber, light,
                     pendant, patio_floor, screen, vault, stair_run, canopy,
                     bench, sitting, chest, frieze)


def lintel(p, x, z, colour, width=3):
    p.line(x-width,0,z+1,x+width,z+2,CUT)
    for a in range(-width,width+1):
        p.line(x+a,5,z+1,x+a,z+2,('white' if a%3==0 else colour)+'_wool')
    for a, face in ((-width,'west'),(width,'east')):
        p.post(x+a,z+2,1,5,POST)
        p.set(x+a,1,z+2,TILE)
        p.set(x+a,4,z+1,stair('acacia',face,True))
        p.set(x+a,6,z+2,lamp(False))
    p.line(x-width,5,z+2,x+width,z+2,BEAM)
    p.set(x,4,z+2,lamp())


def living(p, key, district, job, w, d, goods, shape, loot=None):
    """One household. Low kitchen courts, gallery houses and tower houses have
    different door axes, skylights, wall lengths and open/closed upper floors."""
    wall, shift, tint = {
        'kitchen': (EARTH,1,'orange'), 'tower': (RUST,0,'yellow'),
        'patio': (EARTH,2,'lime'), 'textile': (RUST,-2,'red'),
        'gallery': (LIME,1,'orange')}[shape]
    patio_floor(p,w,d)
    vault(p,w,d,6,wall,tint,inset=w%2)
    jamb(p,shift,d,0)
    p.mark('door',key+'_door',(shift,1,d),shape+'_home',district=district)
    chamber(p,-2,-d+6,0,key,district,job)
    with p.here(-4 if shape=='textile' else -3,0,d-4):
        fitting(p,key,goods)
    bench(p,4,-d+1,0,1,goods)
    pendant(p,2,-d+3,5,4)
    pendant(p,shift,d-2,5,4)
    p.set(0,0,d-1,CREAM)
    if shape in ('kitchen','patio'):
        # Outdoor kitchen, roof vent and a partially walled workyard.
        p.line(3,6,0,w-2,d-3,None)
        rim(p,2,-1,w-1,d-2,7,TILE)
        p.line(w-1,1,0,w-1,d-2,'bricks')
        p.set(w-1,1,1,front('furnace','west'))
        p.set(w-1,2,2,'water_cauldron level=2')
        p.set(w-1,2,3,'flower_pot')
        p.post(w-1,0,2,8,'bricks')
        p.set(w-1,9,0,slab('brick'))
        for z in (-1,d-2):
            support=4 if shape=='patio' else 2
            p.post(support,z,1,5,POST)
            p.line(support,5,z,w-1,z,BEAM)
        if shape=='patio':
            screen(p,-w+1,-1,7,d-1,RUST)
            p.fill(-w+1,1,d-1,-5,2,d-1,'bookshelf')
            lintel(p,shift,d,'orange')
        else:
            p.post(-w,d,7,8,EARTH)
            p.line(-w,7,-d,-w,d,slab(PAVE))
            p.line(-w,1,-1,-w,3,CUT)
        if loot:
            chest(p,loot,district,3,1,-d+3,'local')
    else:
        stair_run(p,w-3,d-2,0,6,half=1,material=TILE)
        # Short route on either side of the stair to the front terrace.
        with p.here(0,6,0):
            p.line(w-5,1,d-2,w-1,d-2,TILE)
            if shape=='tower':
                # The offset tower retreats two blocks from the main facade.
                with p.here(-3,0,5-d):
                    vault(p,3,4,6,EARTH,'orange')
                    jamb(p,0,4,0)
                    bench(p,0,-3,0,1,goods)
                    p.line(-1,1,-1,1,2,'red_carpet')
                    p.seat(-2,1,1,'west')
                    for a in (-3,3):
                        light(p,a,4,7)
                    pendant(p,0,0,5,4)
            elif shape=='gallery':
                with p.here(-3,0,5-d):
                    canopy(p,3,4,5,'orange',False)
                    screen(p,-3,3,1,-4,EARTH)
                    bench(p,0,-3,0,2,goods)
            else:
                for a in (-5,-1):
                    p.post(a,1-d,1,4,POST)
                    p.post(a,d-3,1,4,POST)
                    p.line(a,4,1-d,a,d-3,bark('acacia','z'))
                for n, colour in enumerate(('red','orange','yellow')):
                    z = 3-d+3*n
                    p.line(-5,4,z,-1,z,BEAM)
                    p.line(-4,3,z,-2,z,colour+'_wool')
                    p.set(-4,2,z,colour+'_wool')
                bench(p,-3,d-2,0,1,'cloth')
            if loot:
                chest(p,loot,district,-1,1,d-4,'explore',3)
            p.mark('sight',key+'_terrace',(0,1,d-2),'terrace',district=district)
            light(p,1,d-1)
        if shape=='textile':
            lintel(p,shift,d,'red')
        elif shape=='gallery':
            frieze(p,-w+1,w-1,d,4,4,RUST)


def counter(p,key,district,profile,d):
    colour = {'inn':'red','stable':'brown','exchange':'yellow','guild':'orange',
              'smith':'black','gems':'cyan','books':'blue','royal':'red',
              'market':'lime'}[profile]
    x,z = -3,9-d
    p.line(x-3,1,z,x+1,z,TILE)
    p.set(x,1,z,front(colour+'_glazed_terracotta','south'))
    p.set(x-3,2,z,lamp(False))
    p.set(x+1,2,z,'flower_pot')
    p.mark('shop',key+'_counter',(x,1,z),profile,(x,1,z+1),district)
    # Interrupt the colour above the counter to keep the customer aim clear.
    p.line(x-3,5,z,x+1,z,BEAM)
    for a in (x-3,x+1):
        p.set(a,6,z,POST)
    p.set(x-3,4,z,colour+'_wool')
    p.set(x+1,4,z,colour+'_wool')
    p.set(x,4,z,lamp())


def lodging(p,d,district):
    # Guest and proprietor have separate beds and separate doors.
    p.fill(0,1,6-d,6,6,6-d,EARTH)
    for x in (0,6):
        p.fill(x,1,1-d,x,6,5-d,EARTH)
        p.post(x,4-d,3,4,'yellow_stained_glass')
    for y, part in ((1,'lower'),(2,'upper')):
        p.set(2,y,6-d,front('acacia_door','north','half='+part))
    p.line(1,3,6-d,3,6-d,BEAM)
    bed(p,1,3-d,'yellow')
    p.mark('guest','guest_couch',(1,1,3-d),'lodging',(2,1,3-d),district)
    p.line(2,1,2-d,3,5-d,'pink_carpet')
    p.set(2,1,3-d,None)
    p.line(5,1,1-d,5,5-d,'acacia_planks')
    p.set(5,2,2-d,lamp(False))
    p.set(5,2,4-d,'flower_pot')
    p.set(4,1,5-d,'bookshelf')
    p.set(4,2,5-d,'water_cauldron level=1')
    pendant(p,2,3-d,6,5)


def working_side(p, key, district, profile, w, d, goods):
    """Back bays have enough depth to show how each counter is supplied."""
    if profile=='inn':
        lodging(p,d,district)
    elif profile=='stable':
        # An open, five-wide aisle from the gate. Keep the 3x3 completely free.
        for x in (0,6):
            p.line(x,1,1-d,x,7-d,'acacia_fence')
            p.post(x,7-d,1,5,POST)
        p.line(1,1,1-d,5,2-d,'hay_block')
        p.line(1,1,3-d,5,3-d,CUT)
        for x in (1,3,5):
            p.set(x,2,3-d,'water_cauldron level=2')
        p.mark('paddock','packhorse_yard',(3,1,6-d),'horse',district=district)
        p.line(0,5,7-d,6,7-d,BEAM)
        p.set(3,4,7-d,lamp())
    elif profile in ('books','guild'):
        for z in (1-d,5-d):
            bench(p,3,z,0,2,'books')
        for x in (1,5):
            p.set(x,1,3-d,'acacia_planks')
            p.set(x,2,3-d,lamp(False))
        # Low editorial desk with an inlaid strip below the parapet.
        p.line(1,1,8-d,5,8-d,'acacia_planks')
        p.set(3,1,8-d,CREAM)
        p.seat(3,1,7-d,'north')
        p.set(5,2,8-d,'flower_pot')
        if profile=='guild':
            p.mark('delivery','caravan_scales',(2,1,9-d),'consignment',district=district)
    elif profile in ('royal','gems','exchange'):
        # Eye-level glazed sample wall. Its case is behind the public counter.
        for x in range(1,7):
            p.post(x,1-d,1,5,CUT if x%3==1 else SEAL)
            p.set(x,3,1-d,LIT if x%2 else front(RED,'south'))
            p.set(x,3,2-d,('cyan' if profile=='gems' else 'yellow')+'_stained_glass')
            p.set(x,1,2-d,TILE)
            p.set(x,2,2-d,'flower_pot' if x%2 else front('orange_glazed_terracotta','south'))
        if profile=='royal':
            screen(p,1,6,1,6-d,EARTH)
            p.mark('sight','pierced_tiles',(4,1,7-d),'tile_samples',district=district)
        elif profile=='gems':
            for x in (1,5):
                p.set(x,1,6-d,'polished_blackstone')
                p.set(x,2,6-d,'lime_stained_glass')
                p.set(x,3,6-d,'yellow_stained_glass')
        else:
            p.line(1,1,5-d,5,5-d,'cut_copper')
            p.set(1,2,5-d,lamp(False))
            p.set(5,2,5-d,'flower_pot')
    elif profile=='smith':
        p.fill(1,1,1-d,6,4,2-d,'bricks')
        for a in (2,5):
            p.set(a,1,2-d,front('furnace','south'))
            p.post(a,1-d,5,11,'bricks')
            p.set(a,12,1-d,slab('brick'))
            p.set(a,4,2-d,LIT)
            p.set(a,1,6-d,'polished_andesite')
            p.set(a,2,6-d,front('anvil','south'))
        p.set(3,1,3-d,'water_cauldron level=3')
    else:
        bench(p,3,1-d,0,2,goods)
        for z in (4-d,7-d):
            bench(p,3,z,0,1,goods)
        if goods=='glass':
            for x in range(1,6):
                p.post(x,1-d,3,5,('light_blue','yellow','orange')[x%3]+'_stained_glass')
            p.set(3,4,1-d,LIT)
            p.mark('sight','blown_glass',(1,1,6-d),'glass_racks',district=district)


def terrace(p, w, d, goods, loft, loot, district):
    """Offset upper chamber on the back half. Leave a clear east-west roof path."""
    if loft=='shed':
        with p.here(-4,0,4-d if goods=='glass' else 5-d):
            canopy(p,4,3,5,'red')
            screen(p,-4,4,1,-3,RUST)
            bench(p,0,-2,0,2,goods)
    elif loft=='salon':
        with p.here(-4,0,5-d):
            vault(p,5,4,6,EARTH,'orange',1)
            jamb(p,0,4,0)
            bench(p,0,-3,0,2,goods)
            sitting(p,0,0)
            for x in (-5,5):
                light(p,x,-4,7)
    elif loft=='loggia':
        with p.here(-4,0,4-d):
            canopy(p,5,3,6,'white')
            p.fill(-5,1,-3,5,5,-3,RUST)
            p.fill(-5,1,-3,-5,5,3,EARTH)
            frieze(p,-4,4,-3,4,4)
            bench(p,0,-2,0,3,'books')
            p.line(-4,1,2,0,2,'red_carpet')
            p.seat(-3,1,1,'west')
    if loot:
        chest(p,loot,district,-7,1,d-2,'explore',1)
    for x,z in ((1-w,d-1),(w-1,1-d)):
        light(p,x,z)
    for z in (d-3, d-1):
        p.set(1-w,1,z,'flower_pot' if z==d-3 else CUT)
    p.set(1-w,2,d-1,lamp(False))


def house(p, key, district, job, w, d, goods, profile='', loft='shed', loot=None):
    """Architectural bay shared by the shops. The courtyard, rear and loft vary."""
    if w<10 or d<10:
        raise ValueError(('insufficient room for shop bays',key))
    patio_floor(p,w,d,SEAL if profile=='royal' else TILE)
    wall = RUST if profile in ('guild','gems','inn','royal') else EARTH
    vault(p,w,d,7,wall,'yellow' if loft=='salon' else 'orange',inset=d%2)
    door = 2 if profile=='stable' else (1 if loft=='loggia' else 0)
    jamb(p,door,d,0,2 if profile else 1)
    p.mark('door',key+'_door',(door,1,d),profile or goods+'_store',district=district)
    lintel(p,door,d,'orange' if wall==RUST else 'red',4 if profile else 3)
    chamber(p,-4,6-d,0,key,district,job)
    if profile:
        counter(p,key,district,profile,d)
    working_side(p,key,district,profile,w,d,goods)
    for z in range(2-d,d,7):
        pendant(p,1-w+1,z,6,4)
        pendant(p,w-3,z,6,5)
    bench(p,1-w,d-4,3,2,goods)
    if profile=='stable':
        p.fill(3-w,1,4,6-w,2,d-2,'hay_block')
    elif profile=='guild':
        for x in (-7,-3):
            p.line(x,1,4,x,d-3,'acacia_planks')
            p.seat(x,1,d-2,'south')
            p.set(x,2,4,lamp(False))
            p.line(x,6,4,x,d-3,bark('acacia','z'))
    elif profile=='inn':
        sitting(p,-5,d-4)
    else:
        with p.here(-5,0,d-4):
            fitting(p,key,goods)
        # The narrow runner is the edge of the original carpet on the public walk.
        p.line(-3,1,d-5,-3,d-3,'yellow_carpet')
        p.set(-3,1,d-4,'cyan_carpet' if goods=='glass' else 'red_carpet')
    if loft:
        # Open well to the sky. It does not overlap the chimney or the guest bay.
        if profile not in ('inn','stable','smith') and goods!='glass':
            p.line(-6,7,d-6,-3,d-2,None)
            rim(p,-7,d-7,-2,d-1,8,CUT)
            for a in (-7,-2):
                p.line(a,6,d-7,a,d-1,bark('acacia','z'))
                p.post(a,d-1,1,5,POST)
        stair_run(p,w-3,5,0,7,material=TILE)
        with p.here(0,7,0):
            terrace(p,w,d,goods,loft,loot,district)
            p.mark('sight',key+'_loft',(w-3,1,-3),'upper_bay',district=district)
            light(p,w-5,-3)
    else:
        p.fill(w-3,1,0,w-1,1,d-3,'acacia_planks')
        bench(p,w-2,-2,1,2,goods)
        for a in range(1,d-2,2):
            p.set(w-2,2,a,'flower_pot')
        if loot:
            chest(p,loot,district,w-4,1,4,'local',1)
    if profile=='royal':
        for x in (-w+2,w-2):
            p.post(x,d,2,10,CUT)
            for y in (2,6,9):
                p.set(x,y,d,front(RED,'south'))
            p.set(x,11,d,lamp(False))
    for x,z in ((0,d-3),(0,1),(3,5-d)):
        if p.get(x,4,z)=='air':
            pendant(p,x,z,6,4)
    shop_front(p,profile,w,d,goods)


def balance(p,x,z,y,arm):
    """Hanging copper pans on a timber beam, under an actual cross tie."""
    p.post(x,z,y,y+2,POST)
    p.line(x-arm,y,z,x+arm,z,BEAM)
    for dx in (-arm,arm):
        p.post(x+dx,z,y-2,y-1,'chain')
        p.line(x+dx-1,y-3,z,x+dx+1,z,'cut_copper_slab')
        p.set(x+dx,y-3,z,'cut_copper')


def shop_front(p,profile,w,d,goods):
    """Finished fittings on the public side, separate from the working bay."""
    if profile=='guild':
        # A high weigh-house with two recessed bays beside the carpeted hall.
        p.line(1-w,0,d+1,w-1,d+6,PAVE)
        for a in (-13,-6,6,13):
            p.post(a,d+5,1,9,EARTH)
            p.set(a,1,d+5,CUT)
            p.set(a,9,d+5,SEAL)
            p.line(a,8,d,a,d+5,bark('acacia','z'))
            p.set(a,10,d+5,lamp(False))
        for s in (-1,1):
            p.line(6*s,8,d+1,13*s,d+4,TILE)
            p.line(6*s,8,d+5,13*s,d+5,BEAM)
            bench(p,9*s,d+1,0,2,'jars' if s>0 else 'cloth')
        p.line(-6,9,d+5,6,d+5,BEAM)
        p.line(-5,9,d+1,5,d+4,'orange_wool')
        balance(p,0,d+5,8,3)
        for x in (-6,6):
            p.set(x,6,d+5,LIT)
        p.line(-1,1,d-6,1,d-1,'red_carpet')
    elif profile=='exchange':
        # Frosted counter windows and a warm copper ceiling over the balance.
        p.line(0,6,2,4,5,'cut_copper')
        p.line(2,6,3,2,5,BEAM)
        balance(p,2,4,5,1)
        p.line(1,1,5,4,5,stair('acacia','south'))
        for x in (-w+1,w-1):
            p.line(x,8,-3,x,6,'cut_copper_slab')
        p.line(-3,5,d+1,3,d+1,'cut_copper')
    elif profile=='gems':
        # Amber lantern over the low display table and a cyan mullioned slit.
        p.line(1,1,3,3,5,'polished_blackstone')
        p.set(2,2,4,LIT)
        for x in (1,3):
            p.post(x,4,2,3,'cyan_stained_glass')
            p.post(x,d,4,6,'yellow_stained_glass')
        p.set(2,3,4,'lime_stained_glass')
        p.line(0,7,3,4,6,'yellow_stained_glass')
        rim(p,0,3,4,6,8,TILE)
        p.line(1,8,4,3,5,'cyan_stained_glass')
        p.line(1,9,4,3,4,'yellow_stained_glass')
    elif profile=='books':
        # The cabinet of maps has low reading steps and a glass clerestory.
        for a in (2,4):
            p.line(a,1,2,a,6,'bookshelf')
            p.line(a,2,2,a,6,'bookshelf')
            p.set(a,2,4,LIT)
        p.line(1,7,2,4,7,'light_blue_stained_glass')
        for z in (2,4,6):
            p.line(1,8,z,4,z,BEAM)
        p.line(1,1,7,4,7,stair('acacia','north'))
        p.set(5,1,7,'crafting_table')
    elif profile=='inn':
        # Open tea patio over the breakfast table. The roof path turns north
        # of this balustrade, rather than crossing the opening.
        p.line(-7,7,6,-3,8,None)
        rim(p,-8,5,-2,9,8,CUT)
        for x in (-8,-2):
            p.line(x,6,5,x,9,bark('acacia','z'))
            p.post(x,9,1,5,POST)
        p.line(1,7,1-d,5,4-d,'yellow_stained_glass')
        p.set(3,7,2-d,front(RED,'south'))
        p.fill(2,1,6,5,1,8,'bricks')
        p.set(3,1,6,front('furnace','north'))
        p.set(4,2,8,'water_cauldron level=3')
        p.set(2,2,7,'flower_pot')
    elif profile=='stable':
        # Daylight over the full approach to the sale pen. The lintels here
        # span the aisle without any post inside the delivery volume.
        p.line(1,7,3-d,5,d-2,None)
        rim(p,0,2-d,6,d-1,8,RUST)
        for z in (3-d,5-d,8-d,3,d-2):
            p.line(0,7,z,6,z,BEAM)
            if z!=5-d:
                p.set(3,6,z,lamp())
        p.line(1-w,8,2-d,-3,0,slab(PAVE))
        screen(p,2-w,-2,8,1,EARTH)
        for x in (7,10):
            p.line(x,1,3,x,d-4,'dark_oak_fence')
            p.set(x,1,2,POST)
            p.set(x,2,2,lamp(False))
    elif profile=='smith':
        p.fill(w-3,1,3,w-2,3,7,'bricks')
        p.set(w-3,2,5,LIT)
        p.set(w-4,2,5,'iron_bars')
        p.set(w-4,1,5,'polished_blackstone')
        for x in (2,5):
            p.fill(x-1,7,2-d,x+1,8,3-d,TILE)
            p.line(x,7,1-d,x,2-d,'bricks')
        for a in (-7,7):
            p.post(a,d,2,8,'bricks')
            p.set(a,9,d,lamp(False))
    elif profile=='royal':
        for r in range(4):
            with p.here(2,0,4,r):
                p.set(0,0,1,front(RED,'south'))
                p.set(1,0,1,ACCENT)
                p.set(0,0,2,CREAM)
        for s in (-1,1):
            p.line(s*6,0,d+1,s*10,d+1,TILE)
            screen(p,min(s*6,s*10),max(s*6,s*10),1,d+1,SEAL)
        p.line(-5,6,d,5,d,'yellow_terracotta')
        for x in (-4,0,4):
            p.set(x,6,d,front(RED,'south'))
    elif goods=='glass':
        for x in range(-7,0):
            p.post(x,d,2,4,('light_blue','yellow','orange')[x%3]+'_stained_glass')
        p.line(-7,5,d,-1,d,BEAM)
        p.fill(1,1,3,3,3,5,'bricks')
        p.set(2,2,3,LIT)
        p.set(2,2,2,'orange_stained_glass')
        p.set(2,1,3,front('furnace','north'))
    elif goods=='pots':
        p.line(1,1,4,3,5,'clay')
        for x in (1,3):
            p.set(x,2,4,'flower_pot')
        p.line(1,6,4,5,4,BEAM)
        p.line(1,7,4,5,5,'orange_stained_glass')
