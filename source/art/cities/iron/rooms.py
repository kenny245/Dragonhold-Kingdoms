"""Ironspine traders, homes, furnace and local landmarks."""
from marches import bark, lamp, slab, stair
from .fittings import civic, dies, inspection
from .stone import (BRICK, CUT, RIB, BOOT, CAP, SMOKE, LINING, WARM, BRASS, BLUE,
                    ASH, TIMBER, IRON, LIGHT, arch, drop, crest, loot, bunk, tenant, room)

# Merchant, sign material and interior display. No market inventory is kept in the building.
TRADERS = {
    'market': ('farmer', 'hay_block', 'melon'),
    'smith': ('toolsmith', 'iron_block', 'raw_iron_block'),
    'inn': ('butcher', 'red_wool', 'cake'),
    'stable': ('leatherworker', 'stripped_spruce_wood', 'hay_block'),
    'books': ('cartographer', 'bookshelf', 'bookshelf'),
    'guild': ('librarian', 'white_terracotta', 'hay_block'),
    'gems': ('mason', 'amethyst_block', 'calcite'),
    'royal': ('armorer', 'waxed_exposed_cut_copper', BRASS),
    'exchange': ('cleric', 'yellow_terracotta', BLUE),
}


def dining(p, x, y, z, length):
    p.line(x, y, z, x+length-1, z, slab('spruce', True))
    for j in range(length):
        p.set(x+j, y, z+1, stair('dark_oak', 'south'))
        p.set(x+j, y, z-1, stair('dark_oak', 'north'))
    p.set(x, y+1, z, lamp(False))
    p.set(x+length-1, y+1, z, 'flower_pot')


def hearth(p, x, z, y=1):
    """Glazing over a light source. No burning states, lava or ticking fire."""
    p.fill(x-1, y, z-1, x+1, y+3, z, BOOT)
    p.set(x, y+1, z-1, LIGHT)
    p.set(x, y+1, z, WARM)
    p.line(x-1, y+3, z, x+1, z, BRASS)
    p.set(x, y+4, z, RIB)


def stock(p, x, z, length, item, y=1):
    for j in range(length):
        p.set(x+j, y, z, item)
        if j%3 == 1:
            p.set(x+j, y+1, z, item)


def loft(p, w, d, use):
    """There is space between the landing and rear wall, even in the smallest house."""
    if use in ('inn', 'barracks', 'relay'):
        for z in (-3, 1):
            bunk(p, 2-w, z, 7, 'brown')
            p.set(2-w, 7, z+2, 'spruce_planks')
            p.set(2-w, 8, z+2, lamp(False))
        dining(p, -2, 7, 2, 3)
        p.line(-2, 7, -1, 1, 0, 'light_gray_carpet')
    elif use in ('guild', 'books', 'exchange', 'archive'):
        p.fill(1-w, 7, 2-d, 1-w, 9, d-2, 'bookshelf')
        p.fill(2-w, 7, 1-d, 0, 8, 1-d, 'bookshelf')
        dining(p, -3, 7, 1, 5)
        p.line(-2, 7, 3, 0, 4, 'orange_carpet')
        p.set(2, 7, 1-d, 'cartography_table' if use == 'books' else 'crafting_table')
    else:
        p.line(2-w, 7, 2-d, 2-w, d-2, 'dark_oak_planks')
        for z in range(2-d, d-1, 3):
            p.set(2-w, 8, z, 'flower_pot' if z%2 else lamp(False))
        stock(p, -3, d-2, 5, 'hay_block' if use=='market' else 'stripped_spruce_wood', 7)
        p.line(-2, 7, -1, 1, 1, 'gray_carpet')
        p.set(1, 7, 1-d, 'crafting_table')


def counter(p, profile, district, x=0, z=2):
    p.set(x, 1, z, 'polished_blackstone')
    p.mark('shop', profile+'_desk', (x, 1, z), profile, (x, 1, z+1), district)


def trade(p, profile, district, w, d, roof, upper=False):
    job, emblem, item = TRADERS[profile]
    room(p, profile+'_hall', district, profile, w, d, roof, upper,
         field=LINING if profile in ('inn', 'market', 'stable') else SMOKE)
    if upper:
        loft(p, w, d, profile)
    # A screen separates the beds from the shop. The merchant enters the
    # working side of the counter at x=-3. The common aisle passes at x=-4.
    tenant(p, profile, job, district)
    p.fill(1-w, 1, -1, -4, 3, -1, 'spruce_planks')
    p.line(1-w, 4, -1, -1, -1, bark('dark_oak','x'))
    p.line(-2, 1, 2, 2, 2, 'dark_oak_planks')
    counter(p, profile, district)
    p.set(-2, 2, 2, lamp(False))
    p.set(2, 2, 2, item)
    p.line(-1, 1, 4, 1, d-1, 'gray_carpet')
    p.line(-1, 5, d+2, 1, d+2, BOOT)
    p.set(0, 5, d+2, emblem)
    p.set(0, 4, d+2, lamp())
    p.line(-2, 0, 3, 2, 3, BRASS)
    if profile == 'inn':
        bunk(p, 3, -4, color='yellow')
        p.set(4, 1, -4, 'spruce_planks')
        p.set(4, 2, -4, lamp(False))
        p.fill(2, 1, -1, 4, 3, -1, 'bookshelf')
        p.mark('guest', 'traveller', (3, 1, -4), 'bed', (2, 1, -4), district)
        dining(p, 2-w, 1, 4, 3)
        hearth(p, 3-w, 2-d)
    elif profile == 'stable':
        stock(p, 2, 1-d, w-3, 'hay_block')
        for x in (1-w, w-1):
            p.line(x, 1, 1, x, d-2, 'spruce_planks')
            p.line(x, 2, 1, x, d-2, 'blue_stained_glass')
        for x in (-3, 3):
            p.line(x, 1, d+3, x, d+8, RIB)
            p.set(x, 2, d+8, lamp(False))
        p.mark('paddock', 'mount', (0, 1, d+4), 'horse', district=district)
    elif profile in ('books', 'guild'):
        p.fill(1, 1, 1-d, w-2, 3, 1-d, 'bookshelf')
        if profile == 'books':
            p.fill(1-w, 1, 1, 1-w, 3, d-2, 'bookshelf')
        p.line(2, 1, 2-d, 4, 2-d, 'dark_oak_planks')
        p.set(2, 2, 2-d, 'potted_fern')
        if profile == 'guild':
            p.mark('delivery', 'wheat', (1, 1, 3), 'grain', district=district)
            stock(p, 3-w, d-3, 3, 'hay_block')
        else:
            p.mark('road', 'itinerary', (-3, 1, 3), 'map', district=district)
    elif profile in ('royal', 'smith'):
        hearth(p, 3, 2-d)
        p.line(1-w, 1, 1, 1-w, d-2, BOOT)
        for i in range(2, d-2, 3):
            p.set(1-w, 2, i, item)
        if profile == 'royal':
            p.line(2-w, 1, 1, -4, 1, CUT)
            p.line(2-w, 2, 1, -4, 1, IRON)
            for x in (-4, 2):
                p.set(x, 5, 5, bark('dark_oak', 'x'))
                drop(p, x, 5, 5, 3)
        else:
            p.line(-5, 1, d-2, -3, d-2, BLUE)
            p.line(-5, 2, d-2, -3, d-2, 'light_blue_stained_glass')
    elif profile == 'market':
        stock(p, 2, 1-d, w-3, 'hay_block')
        for x in (1-w, w-1):
            stock(p, x if x<0 else x-2, d-2, 3, 'pumpkin' if x<0 else 'melon')
    else:
        p.line(1, 1, 1-d, w-2, 1-d, BRICK)
        for x in range(1, w-1, 2):
            p.set(x, 2, 1-d, emblem if x%4==1 else item)
            p.set(x, 3, 1-d, 'glass')
        p.fill(1-w, 1, 1, 1-w, 2, d-2, BOOT)
        p.set(1-w, 3, 3, lamp(False))
        p.set(1-w, 3, 5, item)


def dwelling(p, name, job, district, w, d, roof, upper=False, porch=False):
    """Stone-cut family homes, workshop, divided sleeping bay and a kitchen."""
    field = LINING if porch else 'gray_terracotta' if upper else 'andesite'
    room(p, name, district, job, w, d, roof, upper, True, field)
    tenant(p, name, job, district, 2-w, 2-d)
    p.fill(1-w, 1, 4-d, 3-w, 3, 4-d, 'spruce_planks')
    p.set(2-w, 2, 4-d, 'bookshelf')
    p.fill(-1, 1, 1-d, -1, 3, 3-d, 'dark_oak_planks')
    p.line(0, 1, 1-d, w-2, 1-d, 'spruce_planks')
    p.set(1, 2, 1-d, 'potted_fern')
    p.set(w-3, 2, 1-d, lamp(False))
    p.line(-1, 1, 1, 1, d-1, 'orange_carpet' if porch else 'gray_carpet')
    dining(p, 2-w, 1, d-3, 2)
    if upper:
        loft(p, w, d, 'crafts')
    else:
        hearth(p, w-2, 1)
        p.post(w-2, 1, 5, 10 if roof=='ridge' else 8, 'bricks')
    if porch:
        p.line(-3, 4, d+2, 3, d+3, slab('dark_oak'))
        for x in (-3, 3):
            p.post(x, d+3, 1, 3, TIMBER)
            p.set(x, 1, d+3, ASH)
            p.set(x, 4, d+3, BRASS)
            p.set(x, 0, d+2, 'moss_block')
            p.set(x, 1, d+2, 'flowering_azalea')


def common(p, name, district, use, w, d, roof, upper=True):
    room(p, name, district, use, w, d, roof, upper)
    if upper:
        loft(p, w, d, use)
    for s in (-1, 1):
        for z in (-d+3, d-3):
            x = s*(w-4)
            p.post(x, z, 1, 5, RIB)
            p.set(x, 1, z, CUT)
            p.set(x, 4, z, BRASS)
    if use in ('archive', 'guildhall'):
        for z in range(1-d, -1, 4):
            p.fill(1-w, 1, z, -3, 3, z, 'bookshelf')
        p.line(-1, 1, 0, 1, d-1, 'red_carpet')
        dining(p, 2, 1, -3, 3)
        dining(p, -6, 1, 3, 3)
        p.line(1, 1, 1-d, w-2, 1-d, RIB)
        for x in (1, 3, 5):
            p.set(x, 2, 1-d, BLUE if use=='archive' else 'chiseled_stone_bricks')
    elif use == 'baths':
        for s in (-1, 1):
            p.line(2*s, 1, -4, (w-3)*s, 3, ASH)
            p.line(3*s, 1, -3, (w-4)*s, 2, 'light_blue_stained_glass')
            p.line(3*s, 0, -3, (w-4)*s, 2, 'prismarine_bricks')
            p.set(3*s, 0, -2, 'sea_lantern')
            p.line(2*s, 1, d-2, (w-2)*s, d-2, stair('spruce', 'south'))
        hearth(p, 0, 2-d)
    elif use == 'barracks':
        for x in (2-w, 4-w, 6-w):
            bunk(p, x, 2-d, color='black')
        dining(p, 1-w, 1, 0, 5)
        dining(p, 2, 1, -3, 4)
        crest(p, 0, 5, 1-d)
    else:
        for z in range(2-d, d-1, 4):
            stock(p, 2-w, z, 4, 'hay_block' if use=='granary' else 'stripped_spruce_wood')
        for x in range(3, w-2, 2):
            p.post(x, 2-d, 1, 3, TIMBER)
            p.set(x, 2, 3-d, BRASS)
        p.line(2, 1, 4, w-4, 4, CUT)
        p.set(2, 2, 4, lamp(False))
    civic(p, use, w, d)


def moulds(p):
    """The dry through passage lines up with the stone staircase behind it."""
    room(p, 'moulds', 'furnace', 'moulds', 10, 10, 'vault')
    p.fill(-3, 1, -11, 3, 5, 11, None)
    arch(p, 0, -10, span=3)
    arch(p, 0, 10, span=3)
    p.line(-2, 0, -10, 2, 10, ASH)
    for s in (-1, 1):
        p.line(3*s, 0, -10, 3*s, 10, BRASS)
        for z in (-7, 0, 7):
            p.post(5*s, z, 1, 5, RIB)
            p.set(5*s, 3, z, BRASS)
            p.line(6*s, 1, z, 9*s, z, CUT)
            p.line(6*s, 3, z, 9*s, z, slab('dark_oak', True))
            for x in (6*s, 8*s):
                p.set(x, 2, z, 'chiseled_stone_bricks')
                p.set(x, 4, z, BRASS if z else BLUE)
        for z in (-4, 4):
            p.set(5*s, 1, z, 'crafting_table')
            p.set(5*s, 2, z, lamp(False))
        dies(p, s)
    p.mark('landmark', 'castings', (0, 1, 2), 'vault', district='furnace')


def chimney(p, x, z, h):
    """A continuous dark shaft with a recessed luminous opening and copper collar."""
    for y in range(1, h+1):
        a = 3 if y < 8 else 2
        stone = BRASS if y in (5, 10, h-4) else BOOT if y in (h, h-1) else 'bricks'
        p.line(x-a, y, z-a, x+a, z+a, stone)
        p.line(x-a+1, y, z-a+1, x+a-1, z+a-1, None)
        if y in (8, 15, h-5, h):
            for s in (-1,1):
                p.line(x-2, y, z+s*3, x+2, z+s*3, CUT)
                p.line(x+s*3, y, z-2, x+s*3, z+2, CUT)
    p.line(x-2, 3, z-2, x+2, z+2, LIGHT)
    p.fill(x-1, 2, z+2, x+1, 4, z+2, LIGHT)
    p.fill(x-1, 2, z+3, x+1, 4, z+3, WARM)
    p.line(x-2, 5, z+4, x+2, z+4, stair(CAP, 'north', True))
    for a in (-2, 2):
        p.post(x+a, z+4, 1, 4, RIB)
        p.set(x+a, 3, z+4, BRASS)
    p.line(x-1, h-2, z-1, x+1, z+1, LIGHT)
    p.line(x-1, h-1, z-1, x+1, z+1, IRON)


def furnace(p, height):
    """Twin flues, receiving and shipping doors, quality benches and a dry cooling bath."""
    w, d = 17, 11
    p.line(-w, 0, -d, w, d, BRICK)
    p.line(-w+1, 0, -d+1, w-1, d-1, CUT)
    from .stone import crown, facade
    for i in range(4):
        with p.here(0, 0, 0, i):
            a, b = (d, w) if i%2 else (w, d)
            facade(p, a, b, 0, 7, SMOKE)
            facade(p, a, b, 7, 6, BRICK)
            if i != 2:
                p.fill(-3, 1, b, 3, 7, b+1, None)
                arch(p, 0, b, span=3, rise=7)
                p.line(-2, 0, b-3, 2, b+2, ASH)
                p.line(-4, 8, b+1, 4, b+2, slab(CAP))
                for x in (-3, 3):
                    p.set(x, 8, b+2, BOOT)
                    p.set(x, 7, b+2, lamp())
    crown(p, w, d, 13, 'vault')
    for x in (-13, 0, 13):
        p.line(x, 12, 1-d, x, d-1, bark('dark_oak', 'z'))
        for z in (-8, 0, 8):
            drop(p, x, 12, z, 6)
    for x in (-8, 8):
        chimney(p, x, -6, height+(4 if x>0 else 0))
        p.line(x-3, 1, 4, x+3, 4, BOOT)
        p.line(x-3, 1, 6, x+3, 6, 'dark_oak_planks')
        for a in (-3, 3):
            p.set(x+a, 2, 6, lamp(False))
            p.set(x+a, 2, 4, 'raw_iron_block' if x<0 else 'polished_andesite')
        if x<0:
            stock(p, x-2, 8, 4, 'coal_block')
        else:
            p.line(x-2, 1, 8, x+2, 9, BLUE)
            p.line(x-1, 2, 8, x+1, 8, 'light_blue_stained_glass')
        inspection(p, x)
    crest(p, 0, 12, d+1)
    p.line(-2, 0, 0, 2, d, ASH)
    p.line(-w, 0, 0, w, 0, BRASS)
    p.mark('door', 'smelter', (0, 1, d), 'foundry', district='furnace')
    p.mark('delivery', 'intake', (-w, 1, 0), 'ore', district='furnace')
    p.mark('delivery', 'output', (w, 1, 0), 'metal', district='furnace')
    p.mark('landmark', 'twins', (0, 1, 3), 'chimneys', district='furnace')
    loot(p, 'assay', 'local', 'furnace', 14, 1, 8, 'west')
