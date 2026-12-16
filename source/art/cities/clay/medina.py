"""The low courts. Shade, cloth, food, glass and pottery identify each approach."""
from marches import bark, front, lamp, stair, slab
from .courts import (DYE,POTS,EARTH,RUST,SEAL,LIME,CUT,PAVE,TILE,TIMBER,
                     workshops,rim,jamb)
from .fabric import (SHADE, INN, GUILD, HOMES, KILNS, WATER, SUN,
                     BEAM, POST, LIT, RED, CREAM, WALL, light, chest, pendant,
                     palm, bench, sitting, screen, canopy, portico, frieze)
from .houses import house,living
from .towers import city_gate
from .streets import grade


def rest(p,goods,colour='red',w=5):
    """A small lean-to. No household, new job, container or door quota."""
    p.line(-w,0,-3,w,3,CUT)
    canopy(p,w,3,5,colour)
    screen(p,-w,w,1,-3,EARTH)
    bench(p,0,-2,0,w-2,goods)
    p.line(-w+1,1,1,-w+2,1,stair('acacia','west'))
    p.line(w-2,1,1,w-1,1,stair('acacia','east'))


def well(p):
    """A shallow, covered draw-well with pulleys and adjacent jars."""
    p.line(-3,0,-3,3,3,PAVE)
    rim(p,-2,-2,2,2,1,TILE)
    p.line(-1,1,-1,1,1,'water')
    for x in (-2,2):
        p.post(x,0,1,5,POST)
        p.set(x,1,0,CUT)
        p.line(x,5,-2,x,2,bark('acacia','z'))
        p.set(x,4,1,lamp())
    p.line(-2,5,-2,2,2,'orange_wool')
    p.line(-2,5,0,2,0,BEAM)
    p.post(0,0,2,4,'chain')
    p.set(0,2,0,'water_cauldron level=2')
    p.set(-2,2,2,'flower_pot')
    p.set(2,2,2,'flower_pot')


def shade(p):
    with p.here(-31,0,245):
        city_gate(p,'south',SHADE)
    with p.here(-66,0,253,3):
        living(p,'bread_host',SHADE,'farmer',8,8,'fruit','kitchen')
        p.mark('relief','shade_bread',(1,1,10),'relief',district=SHADE)
        chest(p,'southern_rations',SHADE,-3,1,9,'supply')
    with p.here(-56,0,203,3):
        house(p,'money_weigher',SHADE,'cartographer',12,10,'jars','exchange','salon')
    with p.here(6,0,190,1):
        living(p,'water_carrier',SHADE,'leatherworker',9,8,'jars','patio')
    with p.here(-31,0,201):
        well(p)
    for x,z,h in ((-42,190,10),(-25,211,9),(-4,211,8),(8,217,7),(-61,183,7)):
        palm(p,x,z,h)
        light(p,x-3,z+3)
    # The folded lane, bounded on the left by a perforated earth wall, frames
    # the inner palms and the cloth over the next bend.
    for x,X in ((-70,-40),(-25,-20)):
        p.fill(x,1,225,X,5,225,EARTH)
        frieze(p,x,X,225,4,6)
        for a in range(x+1,X,4):
            p.post(a,225,2,3,'orange_stained_glass')
            p.post(a,224,1,5,CUT)
            p.set(a,6,224,TILE)
    with p.here(-25,0,192):
        portico(p,-7,5,0,3,-2,6,RUST)
        bench(p,-1,-1,0,2,'jars')
    with p.here(-60,0,217,2):
        rest(p,'fruit','orange')
    with p.here(-3,0,222,2):
        rest(p,'jars','orange',7)
    with p.here(-31,0,166):
        p.line(-6,0,-2,6,2,CUT)
        canopy(p,5,2,8,'orange')
        for x in (-4,4):
            p.line(x,6,-1,x,1,'red_wool')
            p.set(x,7,0,'orange_wool')
    p.mark('sight','shade_well',(-31,1,205),'well',district=SHADE)


def craftsmen(p):
    with p.here(-36,0,88):
        workshops(p,p.variant)
    with p.here(-96,0,49):
        living(p,'madder_picker',DYE,'farmer',10,9,'cloth','patio','red_roots')
    with p.here(-90,0,89,2):
        living(p,'warp_worker',DYE,'shepherd',11,10,'cloth','textile','loom_ledger')
    with p.here(-53,0,49):
        living(p,'silk_binder',DYE,'shepherd',8,9,'cloth','tower')
    with p.here(-12,0,28):
        house(p,'tile_broker',POTS,'mason',10,10,'pots','','',loot='unglazed_tiles')
    with p.here(14,0,26):
        living(p,'glass_sorter',POTS,'leatherworker',9,8,'glass','kitchen')
    with p.here(14,0,85):
        house(p,'glass_blower',POTS,'mason',10,10,'glass','','shed')
        jamb(p,-10,0,1)
        p.mark('delivery','glass_cart',(-9,1,0),'glass',district=POTS)
    for x,z,r,goods,dye in ((-111,78,3,'cloth','yellow'),(-79,46,1,'jars','orange'),
                             (-14,61,0,'pots','red'),(14,61,2,'glass','yellow')):
        with p.here(x,0,z,r):
            rest(p,goods,dye)
    # Chromatic clue visible through the second bend and around the roof route.
    for z in (119,144):
        for x in (-42,-25):
            p.line(x-1,0,z-1,x+1,z+1,CUT)
            p.post(x,z,1,8,POST)
            p.set(x,9,z,lamp(False))
        p.set(-27,0,z,PAVE)
        p.line(-42,8,z,-25,z,BEAM)
        for a in (-40,-39,-38,-28,-27,-26):
            p.post(a,z,6,7,'red_wool' if a%3 else 'yellow_wool')
    for x,z in ((-111,55),(-105,97),(-78,58),(-11,15),(23,43)):
        palm(p,x,z,6,fruit=True)


def guilds(p):
    with p.here(75,0,23):
        house(p,'caravan_factor',GUILD,'cartographer',16,12,'books','guild','loggia','old_manifest')
        for x in (-12,11):
            p.line(x,8,5,x,10,TILE)
            p.post(x,10,9,13,EARTH)
            p.set(x,14,10,lamp(False))
    with p.here(106,0,50,1):
        house(p,'stone_polisher',GUILD,'mason',11,10,'glass','gems','salon')
    with p.here(44,0,25,3):
        living(p,'goods_reader',GUILD,'librarian',9,10,'books','gallery')
    with p.here(239,0,-5,3):
        city_gate(p,'east',GUILD)
        chest(p,'raw_clay_supplies',GUILD,-5,1,14,'supply',3)
    for x in (43,58,102,114):
        with p.here(x,0,67,2):
            rest(p,'cloth' if x<70 else 'glass','red' if x%2 else 'orange')
    for x,z in ((43,42),(65,44),(90,44),(108,23)):
        palm(p,x,z,7)
        light(p,x,z+4)
    # A long weigh-house arcade with a gap looking west onto the main crossroad.
    with p.here(133,0,42,3):
        p.line(-29,0,-6,29,6,CUT)
        portico(p,-28,-3,0,5,-5,7)
        portico(p,4,28,0,5,-5,6,RUST)
        for a in (-23,-13,9,17,24):
            bench(p,a,-4,0,1,'pots' if a<0 else 'fruit')
        p.mark('sight','merchant_veranda',(0,1,0),'weigh_house',district=GUILD)


def caravan(p):
    with p.here(53,0,123):
        house(p,'inn_host',INN,'butcher',13,11,'jars','inn','loggia')
    with p.here(114,0,146,1):
        house(p,'horse_master',INN,'leatherworker',13,11,'cloth','stable','',loot='horse_sundries')
    with p.here(90,0,118):
        living(p,'tea_brewer',INN,'farmer',9,8,'jars','patio','tea_basket')
    with p.here(56,0,169,2):
        living(p,'harness_maker',INN,'leatherworker',10,9,'cloth','tower')
    for x,z,h in ((64,145,11),(88,137,10),(96,157,8),(44,151,6),(125,118,7)):
        palm(p,x,z,h)
        light(p,x-3,z-3)
    with p.here(117,0,174,2):
        portico(p,-12,17,0,4,-4,6)
        for a in (-8,0,10):
            bench(p,a,0,0,2,'jars')
    with p.here(114,0,118):
        rest(p,'fruit','yellow')
    with p.here(73,0,157):
        p.line(-3,0,-3,3,3,CUT)
        well(p)
    p.mark('sight','caravan_rest',(70,1,146),'inn_court',district=INN)


def roof_crossing(p):
    """Route from the dyed swatches, across the potters' terrace, into the inn.
    Ground galleries under the last two runs are open to the freight road."""
    for x,z,X,Z in ((-6,84,4,84),(14,95,14,126),(14,126,40,126)):
        w=2
        a,b = (w,0) if x==X else (0,w)
        p.line(x-a,0,z-b,X+a,Z+b,PAVE)
        p.line(x-a,7,z-b,X+a,Z+b,'acacia_planks')
        for sign in (-1,1):
            p.line(x+a*sign,6,z+b*sign,X+a*sign,Z+b*sign,
                   bark(TIMBER,'z' if a else 'x'))
            p.line(x+a*sign,8,z+b*sign,X+a*sign,Z+b*sign,TILE)
            p.set(x+a*sign,9,z+b*sign,lamp(False))
            p.set(X+a*sign,9,Z+b*sign,lamp(False))
    for x in (-6,4):
        p.line(x,8,83,x,85,None)
    p.line(13,8,95,15,95,None)
    p.line(40,8,125,40,127,None)
    p.line(12,0,124,16,128,CUT)
    p.line(12,7,124,16,128,'acacia_planks')
    p.line(12,8,124,16,128,None)
    p.line(12,8,124,12,128,TILE)
    p.line(12,8,128,16,128,TILE)
    p.set(16,9,126,None)
    p.set(14,9,124,None)
    p.set(12,9,126,lamp(False))
    p.set(14,9,128,lamp(False))
    for z in (99,104,116,123):
        for a in (12,16):
            p.post(a,z,1,6,EARTH)
            p.set(a,1,z,CUT)
            p.set(a,9,z,lamp(False))
            for dz,face in ((-1,'south'),(1,'north')):
                p.set(a,5,z+dz,stair(PAVE,face,True))
        p.line(12,6,z,16,z,BEAM)
    for x in (18,24,33,38):
        for a in (124,128):
            p.post(x,a,1,6,EARTH)
            p.set(x,1,a,CUT)
            p.set(x,9,a,lamp(False))
            for dx,face in ((-1,'east'),(1,'west')):
                p.set(x+dx,5,a,stair(PAVE,face,True))
        p.line(x,6,124,x,128,bark(TIMBER,'z'))
    for a in (12,16):
        p.set(a,6,110,LIT)
    p.mark('sight','caravan_bridge',(14,8,110),'gallery',district=INN)
    p.mark('sight','glass_bridge',(0,8,84),'kilns',district=POTS)


def wells(p):
    with p.here(-169,0,-8,3):
        living(p,'well_baker',HOMES,'butcher',9,10,'fruit','kitchen')
    with p.here(-111,0,-7,1):
        living(p,'jar_family',HOMES,'mason',8,10,'jars','tower')
    with p.here(-123,0,17,2):
        living(p,'well_tailor',HOMES,'shepherd',9,8,'cloth','patio','wedding_cloth')
    h=grade(p.variant,-58)
    with p.here(-124,h,-58):
        living(p,'roof_cooks',HOMES,'farmer',9,10,'fruit','gallery')
    with p.here(-94,h,-58):
        living(p,'tea_weaver',HOMES,'shepherd',10,9,'cloth','textile')
    with p.here(-133,0,-9):
        well(p)
        p.mark('sight','jar_well',(0,1,3),'community_well',district=HOMES)
    for x,z in ((-150,-13),(-151,18),(-102,17),(-130,-18)):
        palm(p,x,z,7,fruit=True)
        light(p,x+3,z-3)
    with p.here(-168,0,19):
        portico(p,-10,11,0,5,-4,6)
        bench(p,-5,-3,0,2,'fruit')
        sitting(p,2,0)
        chest(p,'tea_spices',HOMES,7,1,-2)
    for x in (-136,-111,-80):
        with p.here(x,h,-53):
            palm(p,0,0,7,fruit=True)
    with p.here(-54,h,-59):
        rest(p,'jars','white')
    # Perforated street screen with doors opening into the residential square.
    for x,X in ((-185,-148),(-135,-98)):
        screen(p,x,X,1,-24,RUST)
        for a in range(x+2,X-1,7):
            light(p,a,-23)


def guards(p):
    for index,(x,z,X,Z,district) in enumerate((
            (-33,256,-33,236,SHADE),(222,-5,249,-5,GUILD),(-31,68,-31,103,POTS),
            (79,57,79,72,GUILD),(71,145,81,145,INN),(-141,-18,-141,20,HOMES),
            (36,-74,70,-74,WATER),(24,-200,24,-209,SUN))):
        h=grade(p.variant,z)+1
        p.guard('daywatch_'+str(index),index%3,(x,h,z),(X,h,Z),district)
