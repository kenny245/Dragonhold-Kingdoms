"""Occupation and family life in the capital. The cliff houses look out toward +Z.

Use the existing bedside partition, kitchen and west dining bay. Work in progress
hangs above the two-block clearance so no house loses its original turning space.
"""
from marches import bark, front, slab, stair
from .fittings import CAST, STONE, runner, tally
from .stone import ASH, CUT, RIB, TIMBER, WARM


def side_shelf(p, x, z, pieces):
    """A bracketed shelf on the west wall, immediately beside the supper table."""
    p.line(x, 3, z-2, x, z+2, slab('spruce', True))
    for a in (-2, 2):
        p.set(x, 3, z+a, stair('dark_oak', 'west', True))
    for i, piece in enumerate(pieces):
        p.set(x, 4, z+i-1, piece)


def family(p, name, w, d, upper):
    # x and s are the centre of the screen on the sleeping side. t is the table.
    x, s, t = 2-w, 4-d, d-3
    parcel = 'stripped_spruce_wood'
    if name in ('glazier', 'carver', 'quarrier', 'engineer'):
        p.line(x, 1, t, x+1, t, slab('polished_andesite', True))
    elif name in ('porter', 'paper', 'ink', 'weaver'):
        p.line(x, 1, t, x+1, t, slab('birch', True))
    elif name in ('smithy_row', 'wire', 'lampmaker'):
        p.line(x, 1, t, x+1, t, slab('polished_blackstone', True))
    if name == 'bellows':
        # A concertina of leather between two cheeks. A spare nozzle points down the bay.
        runner(p, 1, d-1, 'brown', 'orange', 'black')
        p.line(x-1, 4, t-2, x-1, t+2, bark('stripped_oak', 'z'))
        for j in (-2, 0, 2):
            p.set(x-1, 3, t+j, slab('dark_oak', True))
        for j in (-1, 1):
            p.set(x-1, 3, t+j, 'brown_terracotta')
        p.set(x, 3, t-1, 'polished_blackstone_wall')
        p.line(x-1, 1, s, x+1, s, bark('dark_oak', 'x'))
        p.line(x-1, 2, s, x+1, s, 'terracotta')
        p.line(x-1, 3, s, x+1, s, bark('stripped_oak', 'x'))
        for a in (x-1, x+1):
            p.set(a, 2, s+1, front('polished_blackstone_button', 'south', 'face=wall'))
        p.set(x+1, 2, t, slab('polished_blackstone'))
        parcel = 'brown_terracotta'
    elif name == 'glazier':
        # Coloured test panes flank the door. The amber centre uses the existing daylight.
        runner(p, 1, d-1, 'cyan', 'gray', 'orange', 'diamonds')
        for a in (-1, 1):
            p.line(a*2, 4, d-1, a*5, d-1, bark('dark_oak', 'x'))
            for i, pane in enumerate(('cyan', 'light_blue', 'yellow', 'orange')):
                p.set(a*(2+i), 3, d-1, pane+'_stained_glass')
        p.fill(x-1, 2, s, x+1, 3, s, 'light_blue_stained_glass')
        p.set(x, 3, s, WARM)
        p.set(x, 2, s, 'yellow_stained_glass')
        p.set(x+1, 2, t, 'cyan_stained_glass_pane')
        p.set(2, 2, 1-d, 'orange_stained_glass_pane')
    elif name == 'lampmaker':
        # Three cold housings hang above the bench. The only live lamp is the old table lamp.
        runner(p, 1, d-1, 'black', 'yellow', 'orange')
        p.line(x-1, 5, t-2, x-1, t+2, bark('dark_oak', 'z'))
        for i in (-2, 0, 2):
            p.set(x-1, 4, t+i, 'chain')
            p.set(x-1, 3, t+i, WARM if i else 'yellow_stained_glass')
        p.line(x-1, 2, s, x+1, s, 'polished_blackstone')
        p.set(x, 2, s, WARM)
        p.set(x, 3, s, 'chiseled_polished_blackstone')
        p.set(x+1, 2, t, 'polished_blackstone_wall')
        parcel = WARM
    elif name == 'ink':
        # Pigment, parchment and the room's small wall map above the family bench.
        runner(p, 1, d-1, 'blue', 'light_gray', 'cyan')
        p.fill(x-1, 2, s, x+1, 3, s, 'smooth_sandstone')
        for a, y in ((x-1, 3), (x, 3), (x, 2), (x+1, 2)):
            p.set(a, y, s, 'blue_terracotta')
        p.set(x+1, 2, s+1, front('acacia_button', 'south', 'face=wall'))
        side_shelf(p, x-1, t, ('potted_blue_orchid', 'flower_pot', 'potted_poppy'))
        p.set(x+1, 2, t, 'white_carpet')
        p.set(2, 2, 1-d, 'black_carpet')
    elif name == 'wire':
        # End-grain reels above three wall pins. A length of drawn wire spans the side bay.
        runner(p, 1, d-1, 'light_gray', 'gray', 'orange')
        for j in (-1, 0, 1):
            p.set(x+j, 3, s, bark('stripped_acacia' if j else 'stripped_birch', 'z'))
        tally(p, x, 2, s, CAST)
        for z in (t-2, t+2):
            p.post(x-1, z, 3, 4, bark('stripped_acacia', 'x'))
        p.line(x-1, 3, t-1, x-1, t+1, 'chain axis=z')
        p.line(x-1, 4, t-1, x-1, t+1, bark('dark_oak', 'z'))
        p.set(x+1, 2, t, 'polished_andesite_slab')
    elif name == 'tanner':
        # The hides on the high rail get lighter as they dry. A roll is ready for dispatch.
        runner(p, 1, d-1, 'brown', 'light_gray', 'white')
        p.line(x-1, 4, t-2, x-1, t+2, bark('spruce', 'z'))
        for j, hide in enumerate(('brown_wool', 'brown_terracotta', 'terracotta', 'white_terracotta')):
            p.set(x-1, 3, t+j-2, hide)
        for a in (x-1, x+1):
            p.post(a, s, 1, 3, TIMBER)
        p.set(x, 2, s, 'brown_wool')
        p.set(x, 3, s, 'white_terracotta')
        p.set(2, 2, 1-d, bark('stripped_spruce', 'x'))
        parcel = 'white_terracotta'
    elif name == 'carver':
        # From a plain block to incised mock-ups and a finished lintel for the meeting hall.
        runner(p, 1, d-1, 'white', 'gray', 'black')
        side_shelf(p, x-1, t, (ASH, 'chiseled_stone_bricks', 'chiseled_deepslate'))
        p.line(x-1, 1, s, x+1, s, CUT)
        for a in (x-1, x+1):
            p.set(a, 2, s, 'chiseled_stone_bricks')
        p.set(x, 2, s, 'chiseled_polished_blackstone')
        tally(p, x, 3, s, STONE)
        p.set(x+1, 2, t, slab('stone_brick'))
        parcel = 'chiseled_stone_bricks'
    elif name == 'weaver':
        # A half-woven pair of matching door hangings above the sill, with a ragged lower edge.
        runner(p, 1, d-1, 'red', 'cyan', 'white', 'checks')
        for a in (-1, 1):
            for j in (2, 4):
                p.set(a*j, 5, d-1, bark('spruce', 'x'))
            for j, color in enumerate(('red', 'white', 'cyan')):
                p.set(a*(j+2), 4, d-1, color+'_wool')
                if j != 1:
                    p.set(a*(j+2), 3, d-1, color+'_wool')
        p.line(x-1, 2, s, x+1, s, 'white_wool')
        p.set(x, 2, s, 'red_wool')
        p.set(x+1, 2, t, 'cyan_wool')
    elif name == 'dyer':
        # Coloured lengths over the drying rail, with the source flowers by the window.
        runner(p, 1, d-1, 'blue', 'purple', 'magenta', 'checks')
        p.line(x-1, 4, t-3, x-1, t+2, bark('stripped_spruce', 'z'))
        for j, color in enumerate(('blue', 'purple', 'magenta', 'pink', 'white')):
            p.set(x-1, 3, t-2+j, color+'_wool')
        p.set(x, 2, s, 'purple_wool')
        p.set(x-1, 2, s, 'magenta_wool')
        p.set(x+1, 2, s, 'blue_wool')
        p.set(x+1, 2, t, 'potted_allium')
        p.set(1, 2, 1-d, 'potted_blue_orchid')
        parcel = 'magenta_wool'
    elif name == 'leathers':
        # One hide in its stretching frame above the door-side bench, one still rolled.
        runner(p, 1, d-1, 'orange', 'brown', 'yellow')
        p.set(-6, 5, d-1, bark('dark_oak', 'x'))
        p.line(-4, 5, d-1, -2, d-1, bark('dark_oak', 'x'))
        for a in (-6, -2):
            p.post(a, d-1, 3, 4, 'spruce_fence')
        p.line(-5, 4, d-1, -3, d-1, 'terracotta')
        p.set(-4, 3, d-1, 'brown_wool')
        p.line(x-1, 2, s, x+1, s, bark('stripped_spruce', 'z'))
        p.set(x+1, 2, t, 'brown_carpet')
        p.set(2, 2, 1-d, bark('stripped_acacia', 'x'))
    elif name == 'quarrier':
        runner(p, 1, d-1, 'gray', 'brown', 'light_gray')
        side_shelf(p, x-1, t, ('tuff', 'granite', 'andesite'))
        p.line(x-1, 1, s, x+1, s, 'cobbled_deepslate')
        tally(p, x, 2, s, STONE)
        p.line(x-1, 3, s, x+1, s, 'polished_basalt axis=x')
        p.set(x+1, 2, t, 'cobblestone_wall')
        parcel = 'granite'
    elif name == 'apples':
        # Orchard cuttings, a sapling to pot on, and stacked wooden fruit trays.
        runner(p, 1, d-1, 'green', 'brown', 'red', 'checks')
        side_shelf(p, x-1, t, ('oak_leaves persistent=true distance=1', 'potted_oak_sapling',
                               'flowering_azalea_leaves persistent=true distance=1'))
        p.line(x-1, 1, s, x+1, s, bark('oak', 'z'))
        p.line(x-1, 2, s, x+1, s, 'red_terracotta')
        p.line(x-1, 3, s, x+1, s, slab('oak'))
        p.set(x+1, 2, t, 'potted_fern')
        p.set(2, 2, 1-d, 'red_carpet')
    elif name == 'paper':
        runner(p, 1, d-1, 'light_gray', 'white', 'blue')
        # A press between oak jambs, a sheet on the table, and folded folios drying.
        for a in (x-1, x+1):
            p.post(a, s, 1, 3, bark('stripped_oak'))
        p.set(x, 2, s, 'white_wool')
        p.set(x, 3, s, 'polished_basalt axis=x')
        p.set(x, 3, s+1, front('birch_button', 'south', 'face=wall'))
        side_shelf(p, x-1, t, (slab('birch'), 'white_wool', 'white_carpet'))
        p.set(x+1, 2, t, 'white_carpet')
        parcel = 'white_wool'
    elif name == 'smithy_row':
        runner(p, 1, d-1, 'gray', 'orange', 'black')
        # A suspended rack of tongs and punches, with a spare die on the table.
        p.line(-6, 4, d-1, -2, d-1, bark('dark_oak', 'x'))
        for a in (-6, -4, -2):
            p.set(a, 3, d-1, 'chain' if a == -4 else 'polished_blackstone_wall')
        with p.here(4, 0, d-1, 2):
            tally(p, 0, 3, 0, CAST)
        p.line(x-1, 2, s, x+1, s, 'chiseled_deepslate')
        p.set(x+1, 2, t, slab('polished_andesite'))
    elif name == 'wool':
        runner(p, 1, d-1, 'white', 'brown', 'light_gray')
        # Undyed fleeces await grading, apart from a finished sample on the rail.
        p.fill(x-1, 1, s, x+1, 2, s, 'white_wool')
        p.set(x, 2, s, 'light_gray_wool')
        p.line(x-1, 3, s, x+1, s, bark('spruce', 'x'))
        side_shelf(p, x-1, t, ('brown_wool', 'light_gray_wool', 'white_wool'))
        p.set(x+1, 2, t, 'brown_carpet')
        parcel = 'light_gray_wool'
    elif name == 'saddler':
        runner(p, 1, d-1, 'red', 'brown', 'orange')
        # A bent saddle tree and leather straps hanging from the end pegs.
        p.line(x-1, 4, t-2, x-1, t+2, bark('stripped_acacia', 'z'))
        for j in (-2, 2):
            p.set(x-1, 3, t+j, 'dark_oak_fence')
        p.set(x-1, 3, t+1, stair('spruce', 'south', True))
        p.set(x-1, 3, t-1, stair('spruce', 'north', True))
        p.set(x-1, 3, t, slab('spruce', True))
        p.line(x-1, 2, s, x+1, s, 'brown_terracotta')
        for a in (x-1, x+1):
            p.set(a, 2, s+1, front('birch_button', 'south', 'face=wall'))
        p.set(x+1, 2, t, 'red_carpet')
    elif name == 'porter':
        # The coach-house butcher wraps provisions next to a rail of clean aprons.
        runner(p, 1, d-1, 'brown', 'light_gray', 'red', 'checks')
        p.line(-4, 4, d-1, -2, d-1, bark('oak', 'x'))
        for a in (-4, -2):
            p.set(a, 3, d-1, 'white_wool')
        p.set(-3, 3, d-1, 'red_wool')
        p.line(2, 3, d-1, 4, d-1, slab('spruce', True))
        p.set(2, 4, d-1, 'red_terracotta')
        p.set(3, 4, d-1, 'white_wool')
        p.line(x-1, 1, s, x+1, s, 'bricks')
        p.set(x, 2, s, 'white_terracotta')
        p.set(x+1, 2, t, 'white_carpet')
        parcel = 'red_terracotta'
    elif name == 'engineer':
        # A shallow arch mock-up supported by the west wall and a gauge for the keystone.
        runner(p, 1, d-1, 'orange', 'white', 'gray')
        p.line(x-1, 4, t-2, x-1, t+2, 'stone_bricks')
        p.set(x-1, 4, t, 'chiseled_stone_bricks')
        for j, face in ((-2, 'north'), (2, 'south')):
            p.set(x-1, 3, t+j, RIB)
            p.set(x-1, 3, t+j//2, stair('stone_brick', face, True))
        tally(p, x, 3, s, STONE)
        p.set(x, 2, s, 'chiseled_stone_bricks')
        p.set(x+1, 2, t, slab('smooth_stone'))
        parcel = 'polished_andesite'
    else:
        assert name == 'chancellor'
        runner(p, 1, d-1, 'black', 'red', 'yellow', 'diamonds')
        # An inner audience drape and a lockable-looking writing cabinet, with no inventory.
        p.line(-4, 4, d-1, 4, d-1, bark('dark_oak', 'x'))
        for a in (-4, -3, 3, 4):
            p.set(a, 3, d-1, 'red_wool' if abs(a)==4 else 'yellow_wool')
        for a in (x-1, x+1):
            p.post(a, s, 1, 3, TIMBER)
            p.set(a, 2, s+1, front('birch_button', 'south', 'face=wall'))
        p.line(x, 1, t, x+1, t, slab('dark_oak', True))
        p.set(x+1, 2, t, 'cut_sandstone_slab')
        parcel = 'red_wool'

    if upper:
        # The two raised ends of the pallet still bound the same clear path to the landing.
        p.set(-2, 8, d-2, parcel)
        p.set(1, 8, d-2, parcel)
        p.set(x, 7, d-3, bark('stripped_spruce', 'x'))
