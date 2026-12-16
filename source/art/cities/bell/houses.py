"""Courtyard houses and working lodgings, also used in the village and pass."""
from marches import bark, front, lamp, slab, stair
from .masonry import (COPPER, GOLD, GRILLE, INDIGO, KEEP, LAMP, POST, LIME, PINE, SIDES, STONE, VIOLET, WHITE,
                      WOOD, arch, cache, desk, door, flight, pendant, resident, screen, shell,
                      star)


def kitchen(p, x, z):
    p.line(x, 1, z, x+2, z, 'bricks')
    p.set(x+1, 1, z, front('furnace', 'south'))
    p.set(x, 2, z, 'flower_pot')
    p.set(x+2, 2, z, lamp(False))
    p.line(x, 3, z, x+2, z, slab('dark_oak', True))
    p.post(x+1, z, 4, 5, 'bricks')


def specimen(p, job, x, z, y=1):
    """Small material stores. No extra job blocks or reward containers."""
    a, b = {
        'librarian': ('bookshelf', 'bookshelf'),
        'cartographer': ('bookshelf', WHITE),
        'scribe': ('bookshelf', 'white_wool'),
        'cleric': ('amethyst_block', 'tinted_glass'),
        'leatherworker': ('brown_wool', 'orange_wool'),
        'mason': (STONE, WHITE),
        'shepherd': ('cyan_wool', 'purple_wool'),
        'toolsmith': (COPPER, 'polished_andesite'),
        'farmer': ('melon', 'hay_block'),
        'butcher': ('pumpkin', 'hay_block'),
        'fisherman': ('stripped_birch_log axis=x', 'white_wool'),
        'fletcher': ('oak_log axis=x', PINE),
        'armorer': ('polished_andesite', COPPER),
    }[job]
    p.line(x, y, z, x+2, z, a)
    p.set(x, y+1, z, b)
    p.set(x+1, y+1, z, b)
    p.line(x, y+2, z, x+2, z, slab('dark_oak', True))
    p.set(x+2, y+3, z, lamp(False))


def work_bay(p, job, district):
    """Keep the west bed and the path from the door to the stairs clear."""
    if job == 'cartographer':
        # A survey table. Coastal charts in the capital, a river at the pass.
        p.line(-4, 1, -2, -2, 2, PINE)
        for i, shore in enumerate((1, 2, 2, 3, 2)):
            z = i-2
            for x in range(3):
                water = x == shore%3 if district == KEEP else x >= shore
                p.set(x-4, 2, z, ('light_blue' if water else 'white')+'_carpet')
        p.set(-4, 2, -2, lamp(False))
        p.set(-3, 2, 1, 'yellow_carpet')
        p.line(-4, 1, 3, -3, 3, stair('spruce', 'south'))
    elif job == 'librarian':
        # A private reader's carrel, flanked by the books in current use.
        p.fill(-3, 1, -2, -3, 3, 2, 'bookshelf')
        p.line(-3, 4, -2, -3, 2, slab('spruce'))
        p.line(-2, 1, -1, -2, 1, slab('dark_oak', True))
        p.set(-2, 2, -1, lamp(False))
        p.set(-2, 2, 1, 'white_carpet')
        p.set(-1, 1, 0, stair('spruce', 'east'))
    elif job == 'scribe':
        # Press, paper stack and the next unbound volume.
        for z in (-2, 2):
            p.post(-3, z, 1, 4, bark('spruce'))
        p.line(-3, 4, -1, -3, 1, bark('spruce', 'z'))
        p.line(-3, 1, -1, -3, 1, WOOD)
        p.set(-3, 3, 0, 'dark_oak_fence')
        p.set(-3, 2, 0, slab('spruce', True))
        p.set(-3, 2, -1, 'white_wool')
        p.set(-3, 2, 1, 'red_carpet')
    elif job in ('shepherd', 'leatherworker'):
        # Low rolling frame. Hides have a different cut from lengths of cloth.
        cloth = job == 'shepherd'
        for z in (-2, 2):
            p.post(-3, z, 1, 4, bark('dark_oak'))
        for y in (1, 4):
            p.line(-3, y, -1, -3, 1, bark('birch', 'z'))
        for z in (-1, 0, 1):
            hue = ('cyan', 'white', 'purple')[z+1] if cloth else 'brown'
            p.post(-3, z, 2 if cloth or not z else 3, 3, hue+'_wool')
        p.line(-2, 1, -1, -2, 1, slab('spruce'))
    elif job == 'cleric':
        # An ink maker dries the flowers under the hanging shelf.
        p.line(-3, 1, -2, -3, 2, WOOD)
        p.line(-3, 4, -2, -3, 2, bark('spruce', 'z'))
        for z, sample in enumerate(('potted_allium', 'potted_poppy', 'flower_pot',
                                    'amethyst_block', 'potted_cornflower'), -2):
            p.set(-3, 2, z, sample)
        for z in (-2, 2):
            p.set(-3, 5, z, 'chain')
        p.set(-3, 3, 0, lamp())
    elif job in ('mason', 'toolsmith'):
        # A cut-glass panel under test, or a set of copper height standards.
        p.line(-4, 1, -2, -3, 2, STONE)
        for z in range(-2, 3):
            if job == 'mason':
                p.post(-4, z, 2, 4, 'light_blue_stained_glass')
                p.set(-4, 3, z, LAMP if not z else 'magenta_stained_glass')
                p.set(-3, 2, z, slab('quartz'))
            else:
                p.post(-4, z, 2, 4-abs(z), COPPER)
                p.set(-3, 2, z, 'lightning_rod' if z%2 else slab('waxed_cut_copper'))
    elif job == 'fletcher':
        for z in (-2, 2):
            p.post(-3, z, 1, 3, bark('spruce'))
        p.line(-3, 3, -1, -3, 1, bark('dark_oak', 'z'))
        p.line(-3, 1, -1, -3, 1, PINE)
        if district == POST:
            p.line(-3, 2, -1, -3, 1, 'white_wool')
            p.set(-3, 2, 0, 'brown_wool')
        else:
            p.line(-3, 2, -1, -3, 1, 'stripped_birch_log axis=z')
            p.line(-2, 1, -1, -2, 1, slab('dark_oak'))
    else:
        # Produce sorting. No additional containers or job sites.
        p.line(-3, 1, -2, -3, 2, PINE)
        for z in (-2, -1, 1):
            p.set(-3, 2, z, 'pumpkin' if z%2 else 'melon')
        p.set(-3, 2, 2, lamp(False))


def dwelling(p, key, district, job, w=7, d=6, form='flat', upper=False,
             partner=None, find=None, porch=0, public=False):
    """A screened sleeping cell, work niche, communal food table and optional upper room."""
    levels = 2 if upper else 1
    shell(p, w, d, levels, form, 'white_terracotta' if form == 'vault' else LIME)
    door(p, key, job+'_house', district, 0, d, 1 if public else 0, not public)
    if porch:
        # The entrance recess is framed by a second arch or an asymmetric seat arcade.
        for x in range(-3, 4):
            p.line(x, 0, d+1, x, d+porch, STONE)
        p.line(-3, 6, d+1, 3, d+porch, INDIGO)
        arch(p, 0, d+porch, 3, 6, trim=VIOLET)
        pendant(p, 0, 6, d+1, 2)
        if porch > 2:
            p.line(3, 1, d+1, 3, d+porch-1, stair('spruce', 'east'))
    resident(p, key+'_tenant', district, job, (1-w, 1-d), (1-w, 1), (2-w, 1),
             'cyan' if upper else 'purple')
    screen(p, 1-w, 3-d, 3 if w < 7 else 4)
    p.set(1-w, 1, d-1, WOOD)
    p.set(1-w, 2, d-1, lamp(False))
    work_bay(p, job, district)
    if job in ('mason', 'toolsmith', 'fletcher'):
        p.line(0, 0, 2-d, 0, d-3, STONE)
        for z in (-2, 2):
            p.set(0, 0, z, COPPER)
    elif job in ('scribe', 'librarian', 'cartographer'):
        star(p, 0, 0, size=2)
        pendant(p, 0, 6, 0, 2)
    else:
        for x in (-1, 0, 1):
            p.line(x, 1, -2, x, 2, 'purple_carpet' if form == 'vault' else 'cyan_carpet')
            for z in (-2, 2):
                p.set(x, 1, z, 'yellow_carpet' if not x else 'white_carpet')
    kitchen(p, -1, 1-d)
    specimen(p, job, 2-w, d-1)
    p.set(2, 1, 2, stair('dark_oak', 'east'))
    # Families use the window to the right of the cooking niche for their trade.
    # The working sample stays clear of the narrow stair landing behind it.
    if job in ('scribe', 'cartographer', 'librarian'):
        p.fill(2, 1, 1-d, w-2, 3, 1-d, 'bookshelf')
        p.set(2, 4, 1-d, WHITE)
    elif job in ('shepherd', 'leatherworker'):
        p.line(2, 4, 2-d, w-1, 2-d, bark('spruce', 'x'))
        for x in range(2, w-1):
            p.post(x, 2-d, 2, 3, ('purple_wool', 'white_wool', 'cyan_wool')[x%3])
        p.post(2, 2-d, 1, 4, bark('spruce'))
    elif job in ('fletcher', 'mason', 'toolsmith'):
        p.line(2, 1, 1-d, w-1, 1-d, STONE)
        for x in range(2, w-1, 2):
            p.set(x, 2, 1-d, COPPER if job != 'fletcher' else bark('birch', 'z'))
    else:
        p.line(2, 1, 1-d, w-1, 1-d, WOOD)
        for x in range(2, w-1, 2):
            p.set(x, 2, 1-d, 'potted_azure_bluet' if job == 'cleric' else 'melon')
    if upper:
        flight(p, w-2, 0, 3)
        desk(p, -2, -1, 7, 5)
        p.line(2-w, 7, d-1, w-1, d-1, stair('dark_oak', 'south'))
        if partner:
            resident_upstairs(p, key, district, partner, w, d)
        else:
            specimen(p, job, 1-w, 1-d, 7)
            p.fill(1-w, 7, -1, 1-w, 9, 2, 'bookshelf')
        if find:
            cache(p, key+'_locker', district, find, 1, 7, 1-d)
        p.mark('sight', key+'_loft', (0, 7, 2), district=district)
        for x in (-2, 2):
            p.set(x, 6, d, GOLD)
            p.set(x, 6, d+1, slab('quartz', True))
        if porch >= 2:
            p.line(-1, 7, d-1, 1, d-1, None)
            p.fill(-1, 7, d, 1, 9, d, None)
            p.set(0, 10, d, LAMP)
            for s in SIDES:
                p.line(s*3, 7, d+1, s*3, d+porch, GRILLE)
                p.set(s*2, 7, d+1, stair('spruce', 'west' if s < 0 else 'east'))
            p.mark('sight', key+'_balcony', (0, 7, d+1), district=district)
    else:
        desk(p, w-3, 0)
        if find:
            cache(p, key+'_locker', district, find, w-1, 1, 1-d)
    star(p, 0, d-2)


def resident_upstairs(p, key, district, job, w, d):
    with p.here(0, 6, 0):
        resident(p, key+'_family', district, job, (1-w, 1-d), (1-w, 1), (2-w, 1), 'magenta')
        screen(p, 1-w, 3-d, 3)
        specimen(p, job, 2-w, d-2)
