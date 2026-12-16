"""The arcaded Place des Trois Mesures, its market and inhabited street fronts."""
from marches import front, lamp, slab, stair
from .houses import tree, trough
from .joinery import (BOTH, BEAM, BRASS, CLOTH, DARK, FENCE, GILT, GLASS, LIGHT, LIME,
                      OAK, PLASTER, POST, STONE, TIE, arch, bed, counter, doorway, entry,
                      find, flight, flour, flue, frame, home, oven, pendant, pier, roof,
                      sheaf, stall, table, truss)


# Looking at the north side, then continuing clockwise around the square.
STREETS = (
    (('guild', 'cartographer'), ('exchange', 'leatherworker')),
    (('royal', 'mason'), ('gems', 'cleric')),
    (('inn', 'butcher'), ('bread', 'farmer')),
    (('smith', 'toolsmith'), ('books', 'librarian')),
)


# High enough to read over a crowd. Signs are made of ordinary blocks.
SIGNS = {
    'guild': ('red', ('..#..', '.###.', '#.#.#', '#####', '..#..')),
    'exchange': ('green', ('.###.', '#...#', '#.#.#', '#...#', '.###.')),
    'royal': ('blue', ('#.#.#', '#####', '.###.', '.###.', '#####')),
    'gems': ('purple', ('.###.', '#####', '#...#', '.#.#.', '..#..')),
    'inn': ('green', ('#....', '#.###', '#####', '#...#', '.....')),
    'bread': ('brown', ('.....', '.###.', '#####', '.###.', '.....')),
    'smith': ('gray', ('#####', '.###.', '..#..', '.###.', '#####')),
    'books': ('red', ('##.##', '#.#.#', '#.#.#', '##.##', '..#..')),
}


def sign(p, service):
    dye, rows = SIGNS[service]
    p.line(-10, 11, 15, -10, 17, TIE)
    p.line(-10, 10, 17, -10, 17, 'chain')
    for j, row in enumerate(rows):
        for i, char in enumerate(row):
            p.set(i-12, 9-j, 17, CLOTH if char == '#' else dye+'_terracotta')
    p.line(-12, 4, 17, -8, 17, slab('dark_oak', True))


def arcades(p, i):
    """The sidewalk is under the terrace. Join it to the rooms on the second floor."""
    for x in range(-15, 15, 6):
        arch(p, x, x+6, 15)
        p.line(x, 6, 10, x+6, 15, 'cut_sandstone')
        p.line(x, 7, 15, x+6, 15, FENCE)
        p.line(x, 5, 11, x, 14, TIE)
        pendant(p, x+3, 4, 13, 2)
        for end in (x, x+6):
            pier(p, end, 15, 10)
        p.line(x, 10, 15, x+6, 15, BEAM)
    for z in range(11, 17):
        p.line(-15, 13-(z-10)//2, z, 15, z,
               stair('brick', 'north') if z % 2 else 'bricks')
    p.fill(-2, 7, 10, 2, 10, 11, None)
    p.line(-2, 11, 10, 2, 10, BEAM)
    for s in BOTH:
        p.line(15*s, 7, 10, 15*s, 14, FENCE)
        p.set(s*3, 5, 16, front('yellow_wall_banner', 'south'))
        p.line(s*8, 7, 12, s*11, 12, 'grass_block')
        for x in range(8, 12):
            p.set(s*x, 8, 12, ('poppy', 'azure_bluet', 'cornflower')[(x+i) % 3])
    pendant(p, 0, 9, 13, 3)


def showcase(p, b, top):
    """East half of each shop, with a separate work or demonstration area."""
    if b in ('inn', 'bread', 'smith'):
        oven(p, 6, -6)
        flue(p, 6, -7, top)
        if b == 'inn':
            table(p, 3, 1, 6)
            table(p, 3, 6, 6, runner='green')
        elif b == 'bread':
            p.line(4, 1, 1, 7, 1, 'smooth_stone')
            flour(p, 4, 2, 1)
            p.line(6, 2, 1, 7, 1, 'brown_carpet')
            p.fill(7, 1, 6, 9, 2, 7, 'hay_block')
        else:
            p.line(4, 1, -2, 7, -2, 'polished_andesite')
            p.set(5, 2, -2, 'anvil')
            p.set(7, 2, -2, lamp(False))
            p.set(8, 1, 3, 'water_cauldron level=3')
            p.fill(9, 1, 5, 10, 2, 6, 'cobbled_deepslate')
    elif b in ('guild', 'books'):
        for x in (4, 8):
            p.fill(x, 1, -8, x, 3, -2, 'bookshelf')
            p.post(x, -1, 1, 4, POST)
            p.set(x, 2, 0, front('wall_torch', 'south'))
        table(p, 3, 5, 6, runner='blue')
        p.fill(11, 1, -9, 13, 2, -8, 'bookshelf')
    elif b == 'royal':
        p.fill(4, 1, -8, 8, 1, -7, 'cut_sandstone')
        arch(p, 3, 9, -6, 5)
        p.fill(4, 0, 3, 8, 0, 7, LIME)
        for i in range(5):
            p.set(6, 0, i+3, GILT)
            if i % 2 == 0:
                p.set(5, 0, i+3, BRASS)
                p.set(7, 0, i+3, BRASS)
        for x in range(4, 9, 2):
            p.set(x, 1, 0, stair('oak', 'north'))
            p.set(x, 2, 0, slab('dark_oak'))
    else:
        # A lapidary's case or a money changer's deep counter and shutters.
        for i, x in enumerate((4, 7, 10)):
            p.line(x, 1, -6, x, -4, 'polished_andesite')
            p.set(x, 2, -5, ('amethyst_block', BRASS, 'lapis_block')[i] if b == 'gems' else BRASS)
            p.set(x, 3, -5, 'glass')
            p.set(x, 2, -4, 'glass')
        p.line(4, 1, 5, 9, 5, 'dark_oak_planks')
        p.line(4, 2, 5, 9, 5, 'iron_bars')
        p.set(7, 2, 5, 'light_gray_carpet')


def bakehouse_cellar(p):
    """The rear aisle descends to a vaulted, dry provision cellar."""
    with p.here(0, -6, 0):
        p.line(-14, 0, -9, 6, 9, STONE)
        for z in (-9, 9):
            p.fill(-14, 1, z, 6, 5, z, 'cut_sandstone')
        for x in (-14, 6):
            p.fill(x, 1, -9, x, 5, 9, STONE)
        for z in (-3, 3):
            for x in (-8, -1):
                arch(p, x, x+7, z, 5)
                pendant(p, x+3, 3, z, 2)
        p.fill(-8, 1, -8, -2, 2, -7, 'hay_block axis=x')
        p.fill(-7, 1, 6, 1, 2, 8, OAK)
        for x in (-6, -3, 0):
            flour(p, x, 3, 7)
        p.line(-14, 5, 6, -8, 6, BEAM)
        pendant(p, -11, 3, 6, 2)
        flight(p, -12, 0)
        p.line(-10, 7, 0, -10, -1, FENCE)
        p.mark('sight', 'bread_vault', (-11, 1, 3), 'cellar', district='corners')
        find(p, 'preserves', 'local', 'corners', 3, 1, -7)


def fittings(p, service):
    """Work at the public end of the counter, out of the seller's path."""
    # The rear wall and the two ends of the long table are visible from
    # the arcade. Leave its copper touch point and customer aisle bare.
    if service in ('books', 'guild'):
        p.fill(-9,1,-7,-5,3,-7,'bookshelf')
    else:
        p.fill(-9,1,-7,-5,3,-7,PLASTER)
        p.line(-9,4,-7,-5,-7,BEAM)
    if service == 'smith':
        for x in (-9,-3):
            p.post(x,2,2,5,'polished_basalt')
        p.line(-9,5,2,-3,2,'polished_blackstone_bricks')
        p.post(-4,2,3,4,'chain')
        p.set(-4,2,2,'polished_andesite_slab')
        p.line(-8,1,8,-5,8,STONE)
        p.line(-8,2,8,-7,8,stair('polished_blackstone','west'))
        p.set(-5,2,8,'polished_basalt')
        p.line(-8,3,-7,-6,-7,'iron_bars')
    elif service == 'exchange':
        # A grille with a central opening for counted coins.
        for x in (-9,-8,-4,-3):
            p.post(x,2,3,4,'iron_bars')
        p.line(-9,5,2,-3,2,BEAM)
        p.set(-8,2,2,'polished_blackstone')
        p.set(-4,2,2,'polished_blackstone')
        p.set(-5,2,2,'light_weighted_pressure_plate')
        for x in (-8,-6,-4):
            p.set(x,1,8,STONE)
            p.set(x,2,8,'heavy_weighted_pressure_plate')
    elif service == 'gems':
        for x,tint in ((-9,'purple'),(-8,'light_blue'),(-4,'pink'),(-3,'red')):
            p.set(x,2,2,tint+'_stained_glass')
            p.set(x,3,2,slab('dark_oak'))
        p.line(-9,5,2,-3,2,BEAM)
        p.line(-6,2,-7,-5,-7,'purple_terracotta')
        for x in (-8,-5):
            p.set(x,1,8,DARK)
            p.set(x,2,8,'purple_stained_glass')
    elif service == 'royal':
        # Carved lintel and two demonstration capitals.
        arch(p,-9,-3,2,5,y=2)
        for x in (-8,-6,-4):
            p.set(x,5,2,GILT)
            p.set(x,1,8,'cut_sandstone')
            p.set(x,2,8,'chiseled_sandstone')
        p.line(-9,3,-7,-5,-7,'chiseled_sandstone')
        p.set(-6,3,8,slab('sandstone'))
    elif service == 'guild':
        # Weighing beam over the far half of the table.
        p.post(-9,2,2,5,POST)
        p.line(-9,5,2,-5,2,BEAM)
        p.post(-8,2,3,4,'chain')
        p.set(-8,2,2,slab('polished_andesite'))
        p.set(-4,2,2,'white_carpet')
        p.line(-8,1,8,-6,8,LIGHT)
        p.set(-7,2,8,'white_carpet')
        p.set(-6,2,8,'flower_pot')
    elif service == 'books':
        p.fill(-9,2,2,-8,3,2,'bookshelf')
        p.line(-6,2,8,-4,8,'bookshelf')
        p.set(-4,2,2,'flower_pot')
        p.set(-5,2,2,'white_carpet')
    elif service == 'inn':
        for x in (-9,-4):
            p.post(x,2,2,4,POST)
        p.line(-9,4,2,-4,2,slab('spruce',True))
        for x in (-8,-6,-4):
            p.set(x,5,2,'flower_pot')
        p.set(-5,2,2,'cake')
        p.line(-8,2,8,-5,8,'red_carpet')
    else: # bakehouse
        for x in (-8,-6,-4):
            flour(p,x,2,8)
        p.line(-9,4,2,-3,2,slab('spruce',True))
        for x in (-9,-3):
            p.post(x,2,2,3,FENCE)


def shop(p, service, job, i):
    frame(p, 14, 10, 13, levels=2, variant=i, tone=(PLASTER, LIME, 'terracotta', 'sandstone')[i % 4])
    dormers = (((1, -5), (1, 5)), ((-1, 0),), (), ((1, 0), (-1, -5), (-1, 5)))[i % 4]
    top = roof(p, 14, 10, 13, variant=i, tile='spruce' if i in (2, 5) else 'brick',
               dormers=dormers)
    entry(p, 10, half=2, canopy=False)
    with p.here(0, 0, 0, 2):
        entry(p, 10, half=1)
    arcades(p, i)
    sign(p, service)
    doorway(p, service, service, 'corners', (0, 1, 9))
    home(p, service, job, 'corners', -8, -5)
    p.fill(-10, 1, -8, -10, 4, -2, OAK)
    p.fill(-4, 1, -7, -4, 4, -4, OAK)
    p.line(-9, 1, -2, -8, -2, OAK)
    p.set(-9, 2, -2, lamp(False))
    p.line(-9, 1, 2, -3, 2, DARK)
    if service == 'bread':
        p.set(-4, 2, 2, 'cake')
        flour(p, -8, 2, 2)
    else:
        counter(p, service, service, 'corners', -6, 2)
    if service in ('inn','bread','books'):
        p.line(-8, 1, 5, -4, 5, stair('oak', 'south'))
    else:
        # Two short benches leave a direct approach to the counter.
        for x in (-9,-4):
            p.line(x,1,6,x+1,6,stair('dark_oak','south'))
    p.line(-9, 1, 8, -4, 8, slab('oak', True))
    p.set(-9, 1, 8, OAK)
    p.set(-9, 2, 8, lamp(False))
    if service == 'inn':
        p.fill(-10, 1, -1, -10, 4, 4, PLASTER)
        p.fill(-13, 1, 4, -11, 4, 4, PLASTER)
        p.fill(-12, 1, 4, -12, 2, 4, None)
        bed(p, -12, 0, color='white')
        p.mark('guest', 'guest_bed', (-12, 1, 0), 'inn', (-11, 1, 0), 'corners')
        p.set(-13, 1, 0, OAK)
        p.set(-13, 2, 0, lamp(False))
    else:
        p.line(-13, 1, -7, -13, 7, 'bookshelf' if i % 2 else LIGHT)
        p.set(-13, 2, 1, lamp(False))
        p.set(-13, 2, 6, 'potted_fern')
    flight(p, 11, 3)
    fittings(p, service)
    showcase(p, service, top)
    # Public upstairs reading, factoring, and dining rooms.
    p.line(-3, 7, -6, -3, 5, 'bookshelf')
    p.fill(-13, 7, -9, -5, 9, -9, 'bookshelf')
    p.line(-13, 7, -3, -13, 7, stair('spruce', 'west'))
    table(p, -11, 3, 6, 7, 'red' if i % 2 else 'green')
    if service in ('guild', 'exchange', 'books', 'inn'):
        table(p, 2, -2, 6, 7)
        table(p, 2, 4, 6, 7)
    else:
        for x in (3, 7):
            p.fill(x, 7, -5, x+1, 8, 2, 'bookshelf' if i % 2 else 'hay_block')
            p.set(x, 9, 2, lamp(False))
            p.set(x, 9, -5, 'potted_fern')
    for x in (-10, 0, 8):
        p.line(x, 12, -10, x, 10, TIE)
        for z in (-5, 5):
            pendant(p, x, 4, z, 2)
            pendant(p, x, 10, z, 2)
    p.mark('sight', 'loggia_'+service, (0, 7, 13), 'terrace', district='corners')
    if service == 'bread':
        bakehouse_cellar(p)
    if service in ('books', 'inn', 'bread'):
        find(p, service, 'explore' if service == 'books' else 'local', 'corners', -9, 7, -7)


def hall(p):
    """High nave with low, open aisles. The grain seller lives in a closed west booth."""
    p.line(-17, 0, -25, 17, 25, 'smooth_stone')
    for x in (-16, -9, -4, 4, 9, 16):
        p.line(x, 0, -25, x, 25, 'cut_sandstone')
    for z in range(-24, 25, 8):
        for s in BOTH:
            pier(p, s*16, z, 9)
            pier(p, s*9, z, 14)
            p.line(s*16, 9, z, s*9, z, BEAM)
            for x in (9, 16):
                for sign, face in ((-1, 'south'), (1, 'north')):
                    h = 8 if x == 16 else 13
                    p.set(s*x, h, z+sign, stair('dark_oak', face, True))
                    p.set(s*x, h+1, z+sign, TIE)
            for k in range(1, 4):
                for x in (9+k, 16-k):
                    p.post(s*x, z, 6+k, 7+k, BEAM)
        truss(p, 9, z, 14, 7)
        if abs(z) < 24:
            for x in (-13, 13):
                pendant(p, x, 6, z, 3)
            p.line(-9, 10, z, 9, z, BEAM)
            for x in (-5, 5):
                pendant(p, x, 7, z, 3)
    for s in BOTH:
        p.line(s*16, 9, -25, s*16, 25, TIE)
        p.line(s*9, 14, -25, s*9, 25, TIE)
        for k in range(10):
            h = 9+k//2
            p.line(s*(18-k), h+1, -26, s*(18-k), 26,
                   stair('brick', 'east' if s < 0 else 'west') if k % 2 else 'bricks')
            p.line(s*(18-k), h, -25, s*(18-k), 25, TIE)
        for z in range(-23, 24):
            p.post(s*9, z, 15, 16, POST if z % 2 == 0 else GLASS)
        for z in (-24, 24):
            p.post(s*9, z, 15, 17, POST)
        p.fill(-3, 12, s*24, 3, 18, s*24, DARK)
        sheaf(p, 0, 12, s*25)
        for x in (-5, 5):
            pendant(p, x, 9, s*24, 5)
    roof(p, 9, 25, 17, open_ends=True)
    # A valance of yellow and cream faces the dry lane on either side of the hall.
    for s in BOTH:
        for z in range(-23, 24):
            cloth = 'white_wool' if z % 4 < 2 else CLOTH
            p.set(18*s, 8, z, cloth)
            if z % 8 in (3, 4, 5):
                p.set(18*s, 7, z, cloth)
        for z, dye, goods in ((-18, 'green', 'melon'), (-8, 'orange', 'pumpkin'),
                              (8, 'red', 'cake'), (18, 'yellow', 'hay_block')):
            stall(p, 26*s, z, 1 if s > 0 else 3, dye, goods)
    for z in (-20, -12, -4, 4, 20):
        for s in BOTH:
            if z == 20 and s == 1:
                continue
            p.line(s*11, 1, z, s*15, z, DARK)
            p.set(s*11, 2, z, lamp(False))
            if z > 0:
                p.set(s*14, 2, z, 'hay_block')
            else:
                p.set(s*13, 2, z, 'melon' if s > 0 else 'pumpkin')
                p.set(s*14, 2, z, 'cake')
    p.line(10, 1, 12, 15, 12, 'cut_sandstone')
    for x in (10, 12, 14):
        p.set(x, 2, 12, 'cauldron')
        p.line(x, 0, 13, x, 13+(x-10)//2, BRASS)
    p.fill(-15, 1, 6, -10, 4, 6, PLASTER)
    p.fill(-15, 1, 7, -15, 4, 11, OAK)
    p.fill(-10, 1, 7, -10, 4, 8, OAK)
    p.line(-15, 5, 6, -10, 11, DARK)
    p.set(-10, 3, 7, GLASS)
    home(p, 'measure', 'farmer', 'halle', -14, 8)
    pendant(p, -12, 4, 9)
    p.line(-15, 1, 12, -8, 12, OAK)
    counter(p, 'grain', 'market', 'halle', -6, 12, 'chiseled_sandstone')
    flour(p, -10, 2, 12)
    doorway(p, 'halle', 'market', 'halle', (0, 1, 24))
    p.mark('landmark', 'three_measures', (0, 1, 13), 'market', district='halle')
    p.mark('sight', 'measures', (12, 1, 14), 'scales', district='halle')
    p.mark('delivery', 'market_dock', (-6, 1, 16), 'grain', district='halle')
    p.guard('market_patrol', 1, (4, 1, 21), (4, 1, -21), 'halle')


def corner(p, side):
    """Beyond the elbow of each arcade, a well or a small cart court."""
    for k in range(38, 66):
        p.line(k-3, 0, -k, k+3, -k, 'polished_andesite')
    with p.here(55, 0, -46):
        if side % 2:
            for i in BOTH:
                p.line(i*2, 1, -3, i*2, 3, TIE)
                for z in (-2, 2):
                    p.set(i*3, 1, z, POST)
                p.line(i, 1, 4, i, 6, FENCE)
            p.line(-1, 1, -3, 1, 3, OAK)
            p.fill(-1, 2, -2, 1, 3, 2, 'hay_block axis=x')
            flour(p, 0, 2, 3)
        else:
            p.line(-3, 1, -3, 3, 3, 'cut_sandstone')
            p.line(-2, 1, -2, 2, 2, 'water')
            for i in BOTH:
                p.post(3*i, 0, 2, 6, POST)
            p.line(-3, 6, 0, 3, 0, BEAM)
            p.post(0, 0, 3, 5, 'chain')
            p.set(0, 2, 0, 'cauldron')
            with p.here(0, 0, 0, 1):
                roof(p, 2, 3, 7, open_ends=True)
    p.line(43, 0, -62, 50, -53, 'grass_block')
    tree(p, 46, -58, side)
    trough(p, 45, -53, 4)
    p.mark('sight', 'outer_corner_'+str(side), (52, 1, -51),
           'cart' if side % 2 else 'well', district='corners')


def market(p):
    p.line(-66, 0, -66, 66, 66, STONE)
    p.line(-37, 0, -37, 37, 37, LIME)
    for s in BOTH:
        for i in (30, 33):
            p.line(s*i, 0, -35, s*i, 35, GILT)
            p.line(-35, 0, s*i, 35, s*i, GILT)
    hall(p)
    for side, pair in enumerate(STREETS):
        with p.here(0, 0, 0, side):
            for j, (service, job) in enumerate(pair):
                with p.here(42*j-21, 0, -52):
                    shop(p, service, job, 2*side+j)
            # Cut the corner diagonally. Two arches meet at a common capital.
            arch(p, 30, 37, -37, 6)
            with p.here(37, 0, -37, 1):
                arch(p, 0, 7, 0, 6)
            for k in range(8):
                p.line(30+k, 6, -37-k, 37+k, -37-k, LIME)
            pier(p, 44, -44, 6, False)
            p.line(37, 6, -44, 44, -44, BEAM)
            p.line(44, 6, -44, 44, -37, TIE)
            p.set(37, 7, -39, lamp(False))
            pendant(p, 37, 4, -41, 2)
            corner(p, side)
            p.mark('road', 'corner_'+str(side), (35, 1, -35), 'diagonal', district='corners')
            for s in BOTH:
                with p.here(6*s, 0, -38):
                    p.post(0, 0, 1, 7, LIME)
            p.line(-6, 8, -38, 6, -38, BEAM)
            for x in (-5, 5):
                pendant(p, x, 6, -38, 2)
