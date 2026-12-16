"""Ironspine's public rooms. All measurements are local to the original shop or hall.

Keep the customers' side and the two blocks above each walking surface free.
The inset seals are purely visual, with no labels, inventories or job sites.
"""
from marches import bark, front, slab, stair
from .stone import ASH, BOOT, BRICK, CUT, IRON, RIB, TIMBER


# The same pegged tally follows a consignment from one building to another.
STONE = ('light_gray_terracotta', 'polished_blackstone', (0,))
GRAIN = ('yellow_terracotta', 'birch', (-1, 1))
CAST = ('orange_terracotta', 'polished_blackstone', (-1, 0, 1))


def tally(p, x, y, z, lot):
    board, stud, holes = lot
    p.line(x-1, y, z, x+1, z, board)
    for dx in holes:
        p.set(x+dx, y, z+1, front(stud+'_button', 'south', 'face=wall'))


def runner(p, start, end, edge, middle, band, weave='border'):
    """Weave the existing three-wide strip. The step up onto the rug stays put."""
    for z in range(start, end+1):
        for x in (-1, 0, 1):
            if weave == 'checks':
                dye = band if z in (start, end) else edge if (x+z)%2 else middle
            elif weave == 'diamonds':
                a = (z-start)%4
                dye = band if abs(x) == abs(2-a) else edge if x else middle
            else:
                dye = band if z in (start+1, end-1) else edge if x else middle
            p.set(x, 1, z, dye+'_carpet')


def balance(p, x, z):
    """Beam, pivot and two suspended pans. Height three leaves the scale open below."""
    # The existing longitudinal beam is the pivot.
    for a in (x-2, x+1):
        p.line(a, 5, z, a+1, z, bark('stripped_spruce', 'x'))
    p.set(x, 4, z, 'polished_blackstone_wall')
    for a in (x-2, x+2):
        p.set(a, 4, z, 'chain')
        p.set(a, 3, z, slab('smooth_stone', True))


def customs(p, gate, side):
    """Right and left wings share a shell and their duty bunks, but handle different loads."""
    if gate == 'south' and side > 0:
        # Record inbound grain. The inspection bench sits under a small weighbeam.
        p.line(-6, 1, -6, -2, -6, bark('stripped_spruce', 'x'))
        p.line(-6, 2, -6, -2, -6, 'bookshelf')
        p.set(-6, 3, -6, TIMBER)
        p.set(-2, 3, -6, TIMBER)
        tally(p, -4, 3, -6, GRAIN)
        balance(p, -4, 1)
        p.line(-4, 1, 4, -2, 4, ASH)
        p.set(-3, 2, 4, 'yellow_carpet')
        p.set(-2, 2, 4, 'cut_sandstone_slab')
    elif gate == 'south':
        # Bread and blankets beside the existing relief chest. A red valance over the hatch.
        p.line(-6, 1, -6, -2, -6, 'spruce_planks')
        for i, parcel in enumerate(('brown_wool', 'white_wool', 'pumpkin', 'red_wool', 'white_wool')):
            p.set(i-6, 2, -6, parcel)
        p.line(-6, 3, -6, -2, -6, slab('dark_oak', True))
        p.set(-5, 4, -6, 'flower_pot')
        p.set(-3, 4, -6, 'potted_fern')
        p.line(-5, 4, 4, -2, 4, 'red_wool')
        p.line(-5, 4, 5, -2, 5, slab('spruce', True))
        for x in (-5, -2):
            p.set(x, 3, 4, 'white_wool')
            p.set(x, 5, 4, TIMBER)
        p.set(-3, 2, 4, 'red_carpet')
        p.set(-2, 2, 4, 'flower_pot')
    elif side > 0:
        # A sawyer's incoming timber, end grain turned toward the door, and measuring battens.
        for x in range(-6, -1):
            p.set(x, 1, -6, bark('spruce', 'z'))
            p.set(x, 2, -6, bark('stripped_oak' if x % 2 else 'dark_oak', 'z'))
        p.line(-5, 3, -6, -3, -6, bark('spruce', 'z'))
        p.line(-5, 1, 4, -2, 4, bark('stripped_birch', 'x'))
        p.line(-6, 4, -5, -6, 2, bark('spruce', 'z'))
        for z in (-4, -1, 1):
            p.set(-6, 3, z, 'spruce_fence')
        for x in (-4, -3, -2):
            p.set(x, 2, 4, front('dark_oak_button', 'south', 'face=floor'))
    else:
        # The return train takes graded stone. The first piece matches the quarry mason's.
        p.line(-6, 1, -6, -2, -6, CUT)
        for j, stone in enumerate(('tuff', 'andesite', ASH, 'stone_bricks', 'chiseled_stone_bricks')):
            p.set(-6+j, 2, -6, stone)
        tally(p, -4, 3, -6, STONE)
        p.line(-5, 1, 4, -2, 4, BRICK)
        p.set(-4, 2, 4, slab('andesite'))
        p.set(-3, 2, 4, 'polished_andesite')
        p.set(-2, 2, 4, 'stone_brick_wall')
        p.line(-6, 0, 3, -2, 3, ASH)


def shopfront(p, name, w, d):
    """Fit the nine capital traders, retaining the counter centre, sample and lamp."""
    if name == 'guild':
        # Replace the rows of books at the receiving door with bale cribs and the weigh beam.
        runner(p, 4, d-1, 'brown', 'yellow', 'white')
        p.line(1-w, 1, 1, 1-w, d-2, bark('stripped_spruce', 'z'))
        p.line(1-w, 2, 1, 1-w, d-2, 'yellow_terracotta')
        p.line(1-w, 3, 1, 1-w, d-2, slab('dark_oak', True))
        for z in (1, 4, d-2):
            p.post(1-w, z, 1, 4, TIMBER)
        for z in (2, 6):
            p.set(1-w, 2, z, bark('stripped_birch', 'x'))
        balance(p, -6, 3)
        tally(p, -6, 2, -1, GRAIN)
        p.line(-8, 3, -1, -4, -1, bark('dark_oak', 'x'))
        p.set(-4, 2, -1, 'bookshelf')
        p.set(-1, 2, 2, 'white_carpet')
        p.line(-2, 1, 2, -1, 2, ASH)
    elif name == 'books':
        # The itineraries occupy an alcove with a stepped route inlay and loose sheets.
        runner(p, 4, d-1, 'cyan', 'light_gray', 'blue')
        for x in (-7, -4):
            p.post(x, -1, 1, 3, TIMBER)
        p.fill(-6, 1, -1, -5, 3, -1, 'smooth_sandstone')
        for x, y in ((-6, 1), (-6, 2), (-5, 2), (-5, 3)):
            p.set(x, y, -1, 'cyan_terracotta')
        p.line(1-w, 2, 3, 1-w, 4, 'stripped_birch_wood')
        p.line(2-w, 3, 1, 2-w, d-2, slab('spruce', True))
        p.line(-2, 1, 2, -1, 2, bark('stripped_birch', 'x'))
        p.set(1, 1, 2, 'birch_planks')
        p.set(1, 2, 2, 'white_carpet')
        p.line(-2, 4, 2, 2, 2, slab('dark_oak', True))
        for x in (-2, 2):
            p.set(x, 5, 2, TIMBER)
            p.set(x, 3, 2, 'spruce_fence')
    elif name == 'market':
        # Cloth stall with a scalloped fringe and a pair of slatted produce crates.
        runner(p, 4, d-1, 'green', 'brown', 'yellow', 'checks')
        for x in range(-3, 4):
            cloth = 'green_wool' if x % 2 else 'white_wool'
            p.line(x, 4, 1, x, 3, cloth)
            if x % 2:
                p.set(x, 3, 3, cloth)
        for x in (-3, 3):
            p.set(x, 5, 1, TIMBER)
        for x in (2-w, w-2):
            p.line(x-1, 3, d-2, x+1, d-2, slab('spruce', True))
            for a in (x-1, x+1):
                p.set(a, 2, d-2, 'spruce_fence')
        p.line(-2, 1, 2, -1, 2, 'oak_planks')
        p.set(1, 2, 2, 'green_carpet')
    elif name == 'exchange':
        # The clerk sees the queue through a barred counting window, open at the middle.
        runner(p, 4, d-1, 'black', 'yellow', 'light_gray')
        for x in (-2, -1, 1, 2):
            p.set(x, 1, 2, 'chiseled_polished_blackstone' if abs(x)==2 else CUT)
            p.set(x, 3, 2, IRON)
            p.set(x, 4, 2, BOOT)
        p.set(0, 4, 2, 'yellow_terracotta')
        for x in (-2, 2):
            p.set(x, 5, 2, RIB)
        p.set(-1, 2, 2, 'yellow_carpet')
        p.set(1, 2, 2, 'light_gray_carpet')
        for z in (1, 2, 4, 6, 7):
            p.set(1-w, 2, z, 'chiseled_polished_blackstone')
            p.set(2-w, 2, z, front('birch_button', 'east', 'face=wall'))
    elif name == 'gems':
        runner(p, 4, d-1, 'purple', 'black', 'white', 'diamonds')
        # The shop's existing mineral samples are enclosed in a lilac-glass vitrine.
        for z in (1, 2, 4):
            p.set(1-w, 3, z, 'purple_stained_glass')
        p.line(1-w, 4, 1, 1-w, d-2, slab('dark_oak'))
        for x in (-2, -1, 1, 2):
            p.set(x, 1, 2, 'polished_diorite')
        p.set(2, 3, 2, 'magenta_stained_glass')
        p.set(1, 2, 2, 'purple_carpet')
    elif name == 'inn':
        runner(p, 4, d-1, 'red', 'brown', 'white', 'checks')
        # Dishes on the serving shelf and an upholstered booth around the guest bay.
        p.line(2, 3, -1, 4, -1, 'red_wool')
        p.set(3, 2, -1, 'white_wool')
        p.line(2-w, 4, 3, 4-w, 3, slab('dark_oak', True))
        for x in (2-w, 4-w):
            p.set(x, 5, 3, TIMBER)
            p.set(x, 3, 3, 'spruce_fence')
        p.set(1, 2, 2, 'white_carpet')
        p.set(-1, 2, 2, 'flower_pot')
        p.line(-8, 2, -1, -6, -1, 'red_terracotta')
        p.line(-8, 3, 0, -6, 0, slab('spruce', True))
        for x in (-8, -6):
            p.set(x, 4, 0, 'flower_pot')
    elif name == 'stable':
        runner(p, 4, d-1, 'brown', 'light_gray', 'orange')
        # Rail above each trough. Leave the approach to the paddock open.
        for s in (-1, 1):
            a = s*(w-1)
            p.line(a, 4, 1, a, d-2, bark('spruce', 'z'))
            for z in (1, 4, d-2):
                p.set(a, 1, z, TIMBER)
                p.set(a, 2, z, bark('stripped_oak'))
                p.set(a, 3, z, 'dark_oak_fence')
            p.set(a, 3, 3, 'brown_wool')
        p.set(1, 2, 2, 'brown_carpet')
        p.set(-1, 2, 2, 'orange_carpet')
        p.line(-2, 1, 2, -1, 2, bark('stripped_oak', 'x'))
        p.line(-7, 3, -1, -4, -1, bark('stripped_oak', 'x'))
        p.set(-6, 2, -1, 'orange_terracotta')
        p.set(-5, 2, -1, 'brown_terracotta')
    elif name == 'smith':
        runner(p, 4, d-1, 'black', 'gray', 'orange')
        tally(p, -6, 2, -1, CAST)
        p.line(-7, 3, -1, -5, -1, 'polished_basalt axis=x')
        p.line(-5, 4, d-2, -3, d-2, bark('dark_oak', 'x'))
        for x in (-5, -3):
            p.set(x, 5, d-2, TIMBER)
            p.set(x, 3, d-2, 'chain')
        p.set(1, 2, 2, slab('polished_andesite'))
        p.set(1, 1, 2, CUT)
        p.set(-1, 1, 2, CUT)
    else:
        assert name == 'royal'
        runner(p, 4, d-1, 'black', 'orange', 'white', 'diamonds')
        # Short and tall trial panels on the commission wall beside the hanging lamps.
        for x in (-10, -7, -4):
            p.set(x, 2, 1, RIB)
            if x != -4:
                p.set(x, 3, 1, 'chiseled_polished_blackstone')
        tally(p, -5, 3, 1, CAST)
        p.line(-9, 3, 1, -8, 1, IRON)
        p.line(-10, 4, 1, -7, 1, slab('polished_blackstone'))
        p.line(-7, 4, 2, -4, 2, bark('dark_oak', 'x'))
        for x in (-7, -4):
            p.set(x, 5, 2, TIMBER)
        p.set(-1, 2, 2, 'orange_carpet')
        p.set(1, 2, 2, 'polished_blackstone_wall')


def dies(p, side):
    """Turn the mould faces toward the centre aisle, clear of the original four benches."""
    # Local +Z now faces the visitor. Each cross-beam bears a separate series of dies.
    with p.here(side*7, 0, 0, 1 if side > 0 else 3):
        for a in (-7, 0, 7):
            p.set(a, 2, 0, 'chiseled_deepslate' if side > 0 else 'chiseled_polished_blackstone')
            p.set(a, 2, -2, 'polished_basalt axis=z')
        for c in (-4, 4):
            p.line(c-2, 5, 0, c+2, 0, bark('dark_oak', 'x'))
            p.line(c-2, 4, 0, c+2, 0, 'brown_terracotta' if side > 0 else ASH)
            # Pilots, hollow rings, and narrow channel moulds below the header.
            for x in (c-2, c+2):
                p.set(x, 3, 0, 'polished_blackstone_wall')
            if side < 0:
                p.line(c-1, 3, 0, c+1, 0, 'chiseled_stone_bricks')
                p.set(c, 3, 0, 'chiseled_deepslate')
                tally(p, c, 4, 0, CAST)
            else:
                p.set(c, 4, 0, bark('stripped_birch', 'z'))
                p.set(c, 3, 0, 'chain')
                for x in (c-1, c+1):
                    p.set(x, 3, 0, stair('polished_andesite', 'north', True))
        # Locating pins on the ends of the existing cross racks.
        for a in (-7, 0, 7):
            p.set(a-1 if a > 0 else a+1, 2, 1,
                  front('stone_button', 'west' if a > 0 else 'east', 'face=wall'))


def inspection(p, x):
    """A rough and a finished piece on either side of the dry quench bath."""
    if x < 0:
        # Raw charge: broken stone, intact blank and thin test cut.
        p.set(x-1, 2, 4, 'cobbled_deepslate_wall')
        p.set(x, 2, 4, 'tuff')
        p.set(x+1, 2, 4, slab('andesite'))
        p.line(x-2, 1, 6, x+2, 6, bark('stripped_spruce', 'x'))
        p.set(x-1, 2, 6, front('stone_button', 'east', 'face=floor'))
        p.set(x, 2, 6, 'polished_blackstone_wall')
    else:
        # A fixed throat gauge on the back bench, sized coupons on the front bench.
        for a in (x-2, x+2):
            p.post(a, 4, 2, 3, RIB)
        tally(p, x, 3, 4, CAST)
        p.set(x, 2, 4, 'chiseled_stone_bricks')
        p.set(x-1, 2, 6, slab('polished_andesite'))
        p.set(x, 2, 6, 'polished_blackstone_wall')
        p.set(x+1, 2, 6, front('polished_blackstone_button', 'east', 'face=floor'))
        p.set(x+2, 2, 6, 'orange_carpet')


def civic(p, use, w, d):
    if use == 'granary':
        # Deep, individually labelled bays divide the existing bales.
        for z in range(2-d, d-1, 4):
            p.line(2-w, 3, z, 5-w, z, slab('spruce', True))
            for x in (2-w, 5-w):
                p.set(x, 2, z, TIMBER)
                p.post(x, z, 4, 5, TIMBER)
        tally(p, 4, 1, 4, GRAIN)
        p.line(2-w, 4, d-4, 5-w, d-4, bark('stripped_spruce', 'x'))
        p.line(2, 0, 3, w-4, 3, ASH)
        for x in (3, 5, 7):
            p.set(x, 2, 4, front('stone_button', 'south', 'face=floor'))
    elif use == 'guildhall':
        # Stonemasons meet opposite the archive. Their tables face sample courses and an arch.
        runner(p, 0, d-1, 'gray', 'light_gray', 'orange')
        z = 1-d+4
        p.line(1-w, 1, z, -3, z, BRICK)
        p.line(1-w, 2, z, -3, z, ASH)
        p.line(1-w, 3, z, -3, z, slab('polished_andesite', True))
        for x in (-10, -4):
            p.post(x, z, 2, 4, RIB)
            p.set(x, 5, z, 'chiseled_stone_bricks')
        tally(p, -7, 2, z, STONE)
        # Preserve the beam at -6 above the right springer.
        p.line(-9, 5, z, -7, z, BRICK)
        p.set(-5, 5, z, BRICK)
        for x, facing in ((-9, 'west'), (-5, 'east')):
            p.set(x, 4, z, stair('stone_brick', facing, True))
        p.set(-7, 5, z, 'chiseled_deepslate')
        p.set(-5, 2, 3, slab('smooth_stone'))
    elif use == 'archive':
        # Closed charter presses and a reading table with a pale sheet under a red seal.
        runner(p, 0, d-1, 'red', 'red', 'white')
        for z in range(1-d, -1, 4):
            for x in (1-w, -7, -3):
                p.post(x, z, 1, 3, TIMBER)
                p.set(x, 2, z+1, front('birch_button', 'south', 'face=wall'))
            p.line(1-w, 4, z, -3, z, slab('spruce'))
        p.set(-5, 2, 3, 'white_carpet')
        p.set(-4, 2, 3, 'potted_poppy')
    elif use == 'barracks':
        # Duty colours and folded linen flank the central crest.
        p.line(-8, 3, 1-d, -4, 1-d, slab('spruce', True))
        p.line(-7, 4, 1-d, -6, 1-d, 'white_wool')
        for x in (-3, 3):
            p.line(x, 4, 1-d, x, 2-d, bark('dark_oak', 'z'))
            p.set(x, 3, 2-d, 'black_wool')
            p.set(x, 3, 1-d, 'orange_wool')
        p.set(3, 2, -3, 'white_carpet')
        p.set(4, 2, -3, slab('polished_blackstone'))
    elif use == 'baths':
        # Folded towels on the dry side of each bath, clear of the recessed hearth.
        for s in (-1, 1):
            p.line(s*3, 3, 1-d, s*6, 1-d, slab('spruce', True))
            p.set(s*4, 4, 1-d, 'white_wool')
            p.set(s*5, 4, 1-d, 'light_blue_wool')
