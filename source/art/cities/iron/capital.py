"""Ironspine's layout. Positions in the tables are centres, in east / south order."""
from marches import bark, lamp, slab, stair
from .court import gatehouse, high_hall, scales, tower
from .fittings import shopfront
from .gallery import galleries, streets
from .households import family
from .ridge import LEVELS, lowlands, ridge, stairs, haulway, pad, way
from .rooms import trade, common, dwelling, moulds, furnace, stock, chimney
from .stone import BRICK, TILE, CUT, RIB, BOOT, BRASS, BLUE, ASH, TIMBER, arch, beacon, loot, crane, drop


def bazaar(p):
    # The nearest merchant accepts a delivery before the traveller has to climb.
    for name, district, x, z, r, width, depth, roof, loft in (
        ('guild', 'weighing', 25, 99, 1, 11, 10, 'lantern', True),
        ('inn', 'coaches', -25, 99, 3, 10, 9, 'ridge', True),
        ('stable', 'coaches', -69, 100, 0, 11, 8, 'vault', False),
        ('exchange', 'market', -25, 62, 3, 8, 9, 'flat', False),
        ('market', 'market', 25, 62, 1, 10, 9, 'vault', True),
        ('gems', 'market', -69, 62, 2, 9, 7, 'lantern', False),
        ('books', 'market', 69, 62, 2, 8, 9, 'ridge', True),
        ('smith', 'furnace', 114, 14, 0, 11, 8, 'flat', False),
    ):
        with p.here(x, 0, z, r):
            trade(p, name, district, width, depth, roof, loft)
            shopfront(p, name, width, depth)
            if name in ('inn', 'guild', 'books'):
                reward='explore' if name=='books' else 'local'
                loot(p, name+'_parcel', reward, district, 2, 7, 4, 'west')
    with p.here(69, 0, 100):
        common(p,'warehouse','weighing','granary',12,9,'vault')
        loot(p,'millers_meal','local','weighing',3,7,-4,'west')
    with p.here(-66,0,14):
        common(p,'baths','bathhouse','baths',10,9,'lantern',False)
        loot(p,'guest_towels','local','bathhouse',-8,1,-6,'east')
    with p.here(-28,0,119):
        scales(p)
    with p.here(0,0,130):
        gatehouse(p,'south')
    p.mark('road','south_road',(0,1,159),'cart',district='weighing')
    p.mark('relief','alms',(9,1,119),'relief',district='weighing')
    p.mark('road','cross',(0,1,36),'cart',district='market')
    p.guard('toll_walk',1,(0,1,114),(0,1,53),'weighing')
    p.guard('crossing',2,(-78,1,36),(80,1,36),'market')


def homes(p, m, top):
    # Each residence has independent, clear side alleys. Front bay, depth, raised
    # floor, porch and orientation vary even among the houses cut into one seam.
    rows = {
        (0, 'bathhouse'): (
            ('dyer', 'shepherd', -92,14,0,8,9,'ridge',True,False),
            ('leathers', 'leatherworker', -122,16,0,9,7,'flat',False,True),
            ('quarrier', 'mason', -149,12,0,7,9,'vault',True,False),
        ),
        (0, 'market'): (
            ('apples', 'farmer', 100,63,1,7,7,'flat',False,True),
            ('paper', 'librarian', -100,63,3,8,6,'ridge',True,False),
            ('smithy_row', 'toolsmith',139,63,2,9,7,'vault',False,True),
            ('wool', 'shepherd',-139,63,2,8,9,'lantern',True,False),
        ),
        (0, 'coaches'): (
            ('saddler', 'leatherworker',-95,99,1,7,6,'flat',False,True),
            ('porter', 'butcher',95,99,3,6,7,'ridge',True,False),
        ),
        (m, 'gallery'): (
            ('bellows', 'leatherworker',-97,-43,0,7,8,'backed',True,False),
            ('glazier', 'mason',-120,-44,0,9,7,'flat',False,True),
            ('lampmaker', 'toolsmith',-145,-43,0,7,9,'backed',True,True),
            ('ink', 'cartographer',-168,-42,0,6,6,'ridge',False,False),
        ),
        (m, 'artisans'): (
            ('wire', 'toolsmith',99,-44,0,8,8,'backed',False,True),
            ('tanner', 'leatherworker',124,-42,0,8,6,'vault',True,False),
            ('carver', 'mason',148,-43,0,7,9,'backed',True,True),
            ('weaver', 'shepherd',170,-43,0,6,7,'flat',False,False),
        ),
        (top, 'crown'): (
            ('chancellor','librarian',-79,-111,0,8,7,'lantern',True,False),
            ('engineer','mason',79,-110,0,7,9,'flat',True,True),
        ),
    }
    for (h,district), plots in rows.items():
        for name,job,x,z,r,w,d,roof,upper,porch in plots:
            with p.here(x,h,z,r):
                dwelling(p,name,job,district,w,d,roof,upper,porch)
                family(p,name,w,d,upper)
                if name in ('bellows','carver'):
                    loot(p,name+'_crate','explore',district,2,7,-3,'west')


def citadel(p,m,top):
    with p.here(70,m,-43):
        trade(p,'royal','artisans',12,9,'backed',True)
        shopfront(p,'royal',12,9)
    with p.here(-68,m,-43):
        common(p,'stonehall','gallery','guildhall',12,9,'lantern')
    with p.here(0,top,-117):
        high_hall(p)
        tower(p)
    with p.here(-48,top,-114):
        common(p,'archive','crown','archive',12,10,'vault')
        loot(p,'old_charter','explore','crown',2,7,4,'west')
    with p.here(48,top,-114):
        common(p,'guard_room','crown','barracks',13,9,'flat')
    p.guard('rock_patrol',2,(-125,m+1,-23),(125,m+1,-23),'gallery')
    p.guard('court_patrol',0,(-74,top+1,-86),(74,top+1,-86),'crown')
    p.mark('road','rock_walk',(0,m+1,-23),'foot',district='gallery')
    p.mark('sight','crown_view',(0,top+1,-81),'outlook',district='crown')


def workyard(p, district, timber):
    """Timber unloading to the west, grading yard and lifting frame to the east."""
    pad(p,-21,-11,21,12)
    way(p,0,18,0,north=True)
    for x in (-18,18):
        for z in (-10,10):
            beacon(p,x,z)
    for z in (-8,-3,3,8):
        v=bark('spruce','x') if timber else 'andesite'
        for j in range(3 if z<0 else 2):
            p.fill(-16+j,j+1,z-1,-6-j,j+1,z+1,v)
        if not timber:
            p.line(-15,2,z+1,-13,z+1,'iron_ore')
    crane(p,6,2,11 if timber else 16)
    for x in (4,9,14):
        p.post(x,-9,1,5,TIMBER)
        p.post(x,-4,1,5,TIMBER)
        p.line(x,6,-9,x,-4,bark('dark_oak','z'))
        p.set(x,5,-7,lamp())
    p.line(3,7,-8,15,-5,BOOT)
    for z in range(-10,-2):
        p.line(3,7+min(z+10,-3-z)//2,z,15,z,TILE)
    stock(p,6,-8,4,'stripped_spruce_wood' if timber else 'calcite')
    loot(p,district+'_stores','supply' if timber else 'local',district,12,1,-7)
    p.mark('landmark',district+'_yard',(0,1,7),'timber' if timber else 'stone',district=district)
    p.mark('delivery',district+'_goods',(2,1,3),'logs' if timber else 'iron',district=district)


def cooling(p):
    for s in (-1,1):
        p.line(3*s,1,-8,9*s,7,BRICK)
        p.line(4*s,1,-7,8*s,6,BLUE)
        p.line(5*s,1,-6,7*s,5,'light_blue_stained_glass')
        p.line(5*s,0,-6,7*s,5,'prismarine')
        for z in (-6,0,5):
            p.set(s*6,0,z,'sea_lantern')
        for z in (-8,7):
            p.post(s*9,z,2,6,RIB)
            p.line(-9,7,z,9,z,BRASS)
            p.set(s*4,6,z,lamp())
    p.mark('sight','cold_baths',(0,1,2),'cooling',district='furnace')


def expansion(p, x, phase):
    industry = phase==1
    district='east_yard' if industry else 'west_yard'
    use='industry' if industry else 'service'
    with p.here(x,0,67,2):
        # The foundation, survey pegs and access survive both phases.
        p.line(-9,0,-9,9,9,BRICK)
        p.line(-8,0,-8,8,8,ASH)
        for a in (-9,9):
            for b in (-9,9):
                beacon(p,a,b,3)
        p.mark('extension', use+'_reserve', (0,1,11), use, district=district)
        with p.extension(phase):
            for z in (-7,0,7):
                arch(p,0,z,0,5,6)
                drop(p,0,7,z,5)
            for a in (-7,7):
                p.line(a,1,-7,a,7,CUT)
                p.line(a,7,-8,a,8,bark('dark_oak','z'))
            for a in range(-8,9):
                y = 8+(8-abs(a))//3
                if y>8:
                    p.line(a,y-1,-8,a,8,CUT)
                p.line(a,y,-8,a,8,TILE if a%4 else BLUE)
            if industry:
                chimney(p,0,-4,15)
                p.line(-5,1,2,-3,2,RIB)
                p.set(-4,2,2,'raw_iron_block')
                p.line(3,1,2,5,2,BRASS)
                p.set(4,2,2,'crafting_table')
            else:
                for s in (-1,1):
                    stock(p,2 if s>0 else -5,-5,4,'hay_block')
                    p.line(2*s,1,3,5*s,3,stair('spruce','south'))
                    p.line(2*s,1,2,5*s,2,slab('dark_oak',True))
                    p.set(2*s,2,2,lamp(False))
            p.mark('delivery',use+'_unload',(0,1,6),use,district=district)


def stall(p, color, goods):
    for j in (-3,3):
        p.post(j,0,1,4,TIMBER)
        p.line(j,4,-1,j,2,bark('dark_oak','z'))
    p.line(-2,1,0,2,0,'dark_oak_planks')
    for x in range(-3,4):
        p.line(x,5,-1,x,1,color if x%2 else 'light_gray_wool')
        p.set(x,4,2,color if x%2 else 'white_wool')
    p.set(-2,2,0,goods)
    p.set(-1,2,0,goods)
    p.set(2,2,0,lamp(False))


def outskirts(p, variant):
    with p.here(-250,0,36,1):
        gatehouse(p,'west')
    with p.here(37,0,12):
        moulds(p)
    with p.here(73,0,13):
        furnace(p,38 if variant=='C' else 32)
    with p.here(151,0,14):
        cooling(p)
    with p.here(-220,0,14):
        workyard(p,'sawmill',True)
    with p.here(226,0,14):
        workyard(p,'quarry',False)
    for phase,x in enumerate((185,-185),1):
        expansion(p,x,phase)
    for x,z,r,color,item in [
        (37,115,0,'orange_wool','hay_block'), (24,115,0,'gray_wool','melon'),
        (-54,50,3,'yellow_wool','amethyst_block'), (54,50,1,'orange_wool','bookshelf'),
        (14,47,2,'red_wool','pumpkin'),(-14,47,2,'gray_wool','calcite'),
        (94,76,0,'brown_wool','blue_terracotta'),(-97,76,0,'orange_wool','white_wool'),
        (125,47,2,'gray_wool','stripped_spruce_wood'),(-148,47,2,'orange_wool','hay_block')
    ]:
        with p.here(x,0,z,r):
            stall(p,color,item)


def walks(p, m, top):
    def at(*names):
        return [p.markers[name].stand for name in names]

    p.route('market',*at('south_road','south'),(0,1,119),*at('scales'),(0,1,119),(0,1,99),
            *at('guild_hall','guild_desk','wheat','guild_hall'),(0,1,99),(0,1,62),
            *at('market_hall','market_desk','market_hall'),(0,1,62),(0,1,36),(69,1,36),
            *at('books_hall','books_desk','books_hall'),(69,1,36),(-69,1,36),
            *at('gems_hall','gems_desk','gems_hall'),(-69,1,36),(0,1,36),(0,1,62),
            *at('exchange_hall','exchange_desk','exchange_hall'),(0,1,62),(0,1,82),
            (-47,1,82),(-47,1,119),(-69,1,119),*at('mount','stable_hall','stable_desk','stable_hall'),
            (-69,1,119),(-47,1,119),(-47,1,82),(0,1,82),(0,1,99),
            *at('inn_hall','inn_desk','traveller','inn_hall'),(0,1,99),*at('south','south_road'))
    p.route('crown',*at('cross'),(114,1,36),*at('smith_hall','smith_desk','smith_hall'),
            (114,1,36),(73,1,36),*at('smelter','twins','intake'),(50,1,13),(50,1,36),
            (37,1,36),*at('moulds','castings'),(37,1,0),*at('inner'),(37,m+1,-23),(70,m+1,-23),
            *at('royal_hall','royal_desk','royal_hall'),(70,m+1,-23),(37,m+1,-23),
            (37,m+1,-39),*at('trestle'),(37,top+1,-86),(0,top+1,-86),
            *at('citadel','blackstone','audience','balcony','watch_0','watch_1','watch_2',
                'summit','blackstone'),(0,top+1,-86),(-37,top+1,-86),
            *at('return'),(-37,m+1,-39),(-37,m+1,-23),(-97,m+1,-23),*at('bellows'),
            (-97,m+1,-23),(-37,m+1,-23),*at('west_stair'),(-37,1,0),(-37,1,36),
            (-66,1,36),*at('baths'),(-66,1,36),(-47,1,36),(-47,1,82),(0,1,82),
            (0,1,99),*at('inn_hall'),(0,1,99),*at('cross'))
    p.route('haul',(-276,1,36),*at('west'),(-220,1,36),*at('sawmill_yard'),
            (-220,1,36),*at('cross'),(0,1,-9),(0,1,-23),*at('sample_room','sealed_assay','side_exit'),
            (22,1,-55),(22,1,-23),(22,1,36),*at('cross','west'),(-276,1,36))


def build(p, variant):
    m, top = LEVELS[variant]
    lowlands(p)
    ridge(p,variant)
    stairs(p,variant)
    haulway(p,variant)
    galleries(p,variant)
    bazaar(p)
    homes(p,m,top)
    citadel(p,m,top)
    outskirts(p,variant)
    streets(p,variant)
    walks(p,m,top)
