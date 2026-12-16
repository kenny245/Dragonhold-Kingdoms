"""Hand-built shopfronts and workshop interiors for the two capital layouts.

All positions are local to the rooms in houses, yards and landmarks. The door
is on +Z. The copper till is at (-3,1,1), its service aisle is at z=0.
Material samples are static blocks, without entities, inventories or new jobs.
"""
from marches import bark, front, lamp, slab, stair
from .joinery import BEAM, SILL, TEAL, IVORY

OAK = 'stripped_oak_wood'
PINE = 'stripped_spruce_wood'
INK = 'polished_blackstone'
SEA = 'cyan_terracotta'
FOAM = 'white_wool'
INDIGO = 'blue_terracotta'


def leaf(wood='spruce', face='south'):
    """A thin upright wooden lip on the room side of a work surface."""
    return front(wood+'_trapdoor',face,'open=true half=bottom')


def relief(p,x,z,top,rows,key):
    """A small, individually drawn inlay. Spaces leave the support material visible."""
    for r,row in enumerate(rows):
        for i,c in enumerate(row):
            if c != ' ':
                p.set(x+i,top-r,z,key[c])


def beam_scale(p,x,z):
    """Static unequal balance. The two suspended pans sit at different heights."""
    p.line(x-3,5,z,x+3,z,bark(BEAM,'x'))
    p.set(x,4,z,'stripped_oak_log axis=z')
    p.line(x-2,4,z,x+2,z,'dark_oak_fence')
    p.set(x,4,z,PINE)
    for side,h in ((-1,2),(1,1)):
        a = x+side*2
        p.post(a,z,h+1,3,'chain')
        p.line(a-1,h,z,a+1,z,slab('smooth_sandstone',True))
        p.set(a+side,h+1,z,'calcite' if side<0 else 'polished_basalt')


def salt(p):
    # In front: sieve, lifted crust, dry sacks and a slatted packing board.
    # Pale specimens are legible against dark wood and the blue evaporation bed.
    p.fill(-10,1,-1,-3,3,-1,PINE)
    p.line(-10,1,-1,-3,-1,TEAL)
    for a in (-10,-7,-3):
        p.post(a,-1,1,5,bark(BEAM))
    p.line(-9,3,-1,-8,-1,'white_wool')
    p.line(-6,2,-1,-4,-1,'calcite')
    p.line(-6,3,-1,-4,-1,'light_gray_wool')
    for x in (-9,-7,-5):
        p.set(x,3,0,leaf('jungle'))
    p.line(-9,1,1,-4,1,'spruce_planks')
    for x in (-9,-8,-5,-4):
        p.set(x,2,1,'white_wool')
    for x in (-9,-5):
        p.set(x,3,1,'light_gray_wool')
    p.set(-6,2,1,'light_gray_carpet')
    p.line(-9,1,5,-4,5,'dark_oak_planks')
    for i,mat in enumerate(('spruce','cut_sandstone','cut_sandstone','smooth_sandstone')):
        p.set(-8+i,2,5,slab(mat))
    p.set(-9,2,5,PINE)
    p.set(-4,2,5,slab('spruce'))
    for x in (-8,-5):
        p.set(x,1,6,leaf('jungle'))
        p.post(x,5,3,4,'chain')
    p.line(-9,5,5,-4,5,bark('spruce','x'))
    # Chain ends on a second, slatted drying screen hanging above the low bench.
    p.line(-8,3,5,-5,5,'oak_trapdoor half=top')
    p.set(-7,2,5,'calcite')
    p.set(-6,2,5,'calcite')
    p.set(-9,3,5,lamp(False))
    p.line(4,1,5,9,5,'stripped_spruce_log axis=x')
    p.line(5,2,5,7,5,'calcite')
    p.set(6,3,5,'calcite')
    for x in (4,8,9):
        p.set(x,2,5,slab('spruce'))
    p.line(4,1,1,9,1,'cyan_stained_glass')
    for a in (4,9):
        p.set(a,1,1,TEAL)
    p.set(6,2,1,'calcite')
    p.set(7,2,1,'white_carpet')
    beam_scale(p,7,3)
    for z in range(1,8):
        p.set(-3,0,z,'stripped_spruce_log axis=z')
        p.set(3,0,z,'stripped_spruce_log axis=z')


def smith(p):
    # Recess the full tool board into the old shop partition. Preserve the
    # clerestory and an uninterrupted passage directly behind the merchant.
    p.fill(-10,1,-1,-3,3,-1,'bricks')
    p.line(-10,1,-1,-3,-1,'polished_blackstone_bricks')
    p.fill(-8,2,-1,-5,3,-1,'deepslate_tiles')
    for x in (-9,-4):
        p.post(x,-1,1,4,'polished_basalt')
        p.set(x,3,0,stair('brick','north',True))
    p.line(-9,4,0,-4,0,slab('brick',True))
    p.line(-8,4,0,-5,0,bark('spruce','x'))
    for x in (-8,-6,-5):
        p.set(x,3,0,'chain')
    p.line(-8,3,0,-7,0,slab('polished_blackstone',True))
    p.set(-6,3,0,'iron_bars')
    p.set(-10,3,0,lamp())
    p.set(-10,4,0,bark(BEAM,'z'))
    p.set(-3,3,-1,'shroomlight')
    p.set(-3,3,0,'iron_bars')
    # The stove and its hood are visible on the opposite side of the aisle.
    p.line(1,4,-5,6,-5,stair('polished_blackstone','north',True))
    p.line(2,5,-6,6,-6,'bricks')
    p.line(6,5,-6,8,-6,'polished_blackstone_bricks')
    p.set(8,5,-7,'bricks')
    for x in (1,6):
        p.post(x,-5,1,3,'polished_basalt')
        p.set(x,3,-4,leaf('dark_oak'))
    # Three cooled blanks of different lengths sit in cradles beside the die.
    for x in (1,4):
        p.set(x,1,1,'polished_basalt')
    p.set(2,2,1,'polished_blackstone_slab')
    p.line(-8,1,5,-6,5,'polished_blackstone_bricks')
    p.line(-8,2,5,-6,5,'chain axis=x')
    p.line(-8,3,5,-7,5,'chain axis=x')
    p.line(-8,4,5,-8,5,'polished_blackstone_slab')
    p.post(-9,5,1,4,bark('spruce'))
    p.line(-9,4,5,-6,5,bark('spruce','x'))
    p.set(-5,1,5,'stripped_spruce_wood')
    p.set(-5,2,5,lamp(False))
    for x in (2,4,6):
        p.line(x,0,-4,x,-2,'polished_andesite')
    # Spare nail patterns are pressed into the jamb upstairs.
    p.line(-3,9,-8,-3,-4,INK)
    p.line(-3,10,-8,-3,-4,'stripped_spruce_log axis=z')


def copper(p):
    # Show the two actual products in the same sightline. A glazed test sash on
    # the front bench sits beside a contrasting section through the wave tile.
    p.line(-9,1,-1,-3,-1,TEAL)
    relief(p,-9,-1,3,('~O~~~O~','O~~OO~~'),{'~':'cyan_concrete','O':'white_concrete'})
    for x in (-9,-3):
        p.post(x,-1,1,4,'stripped_dark_oak_log axis=y')
    p.line(-8,4,0,-4,0,slab('dark_prismarine'))
    for x in (-7,-4):
        p.set(x,3,0,lamp())
    p.line(-7,1,4,-4,4,TEAL)
    p.set(-6,2,4,'light_blue_stained_glass_pane')
    p.set(-5,2,4,'cyan_stained_glass_pane')
    p.set(-6,3,4,'cyan_stained_glass_pane')
    p.set(-5,3,4,'light_blue_stained_glass_pane')
    # Reuse four copper jamb blocks from the rear sample. No new copper stock.
    for x,u in ((-7,1),(-4,5)):
        for y in (2,3):
            p.set(x,y,4,p.get(u,y,-5))
            p.set(u,y,-5,TEAL)
        p.set(x,4,4,stair('dark_prismarine','east' if x< -5 else 'west'))
    p.line(-6,4,4,-5,4,slab('dark_prismarine'))
    p.set(-3,2,4,'cyan_carpet')
    # The second sample is a leaded double, set into a splayed stone opening.
    p.post(3,-5,2,4,'dark_oak_fence')
    for x in (2,4):
        p.set(x,4,-5,'light_blue_stained_glass')
        p.set(x,2,-4,leaf('jungle'))
    p.line(1,1,-4,5,-4,slab('smooth_sandstone',True))
    for x in (1,5):
        p.set(x,2,-4,lamp(False))
    p.line(3,8,6,7,6,'cyan_stained_glass_pane')
    p.line(3,9,6,7,6,'light_blue_stained_glass_pane')
    p.line(3,10,6,7,6,slab('dark_prismarine',True))
    for x in (2,8):
        p.post(x,6,8,10,bark(BEAM))


def jeweller(p):
    # A sawtooth cut-stone border surrounds a large illuminated glass cabochon.
    # The cut pieces are coloured glass and terracotta, not tradeable gems.
    p.fill(-9,1,-1,-3,3,-1,'polished_blackstone_bricks')
    relief(p,-9,-1,4,('  vvv  ',' mpcpm ','  mpm  ','   v   '),
           {'v':'cyan_terracotta','m':'magenta_terracotta',
            'p':'purple_glazed_terracotta','c':'sea_lantern'})
    p.set(-6,3,0,'purple_stained_glass')
    for x in (-9,-3):
        p.post(x,-1,1,4,TEAL)
        p.set(x,4,0,TEAL)
        p.set(x,3,0,lamp())
    p.line(-8,5,0,-4,0,'stripped_dark_oak_log axis=x')
    p.set(-5,2,1,'purple_carpet')
    p.set(-4,2,1,'cyan_carpet')
    # Glass fronts on the sample cabinet, marquetry in the presentation desk.
    for x,c in ((1,'light_blue'),(3,'magenta'),(5,'green')):
        p.set(x,2,-3,c+'_stained_glass')
        p.set(x,3,-3,slab('dark_prismarine',True))
        p.set(x,1,-3,TEAL)
    p.line(1,4,-4,5,-4,slab('dark_prismarine'))
    for x in (2,4):
        p.fill(x,1,-4,x,3,-3,'stripped_dark_oak_wood')
    p.line(2,1,4,4,4,'polished_blackstone_bricks')
    p.set(3,2,4,'magenta_carpet')
    p.set(4,2,4,'purple_stained_glass_pane')
    p.set(4,3,4,'light_blue_stained_glass_pane')
    p.set(4,4,4,lamp())
    p.set(4,5,4,'chain')
    p.line(1,6,1,4,1,'cyan_terracotta')
    p.line(2,6,0,3,0,'light_blue_terracotta')


def chart_room(p):
    # An engraved coast with three marked landfalls. This is an ornamental
    # harbour section, deliberately independent of the world's live map.
    relief(p,-11,-1,4,
           ('gga...aaa','aag..yaag','..ay...ag','...aaa.ya'),
           {'a':'cut_sandstone','g':'green_terracotta','.':'cyan_concrete',
            'y':'yellow_terracotta'})
    for a in (-11,-3):
        p.post(a,-1,1,4,bark(BEAM))
    p.line(-10,4,0,-4,0,slab('spruce'))
    for a in (-9,-5):
        p.set(a,3,0,lamp())
    # The near bookcase serves as a chart stand. A shallow tilted reading edge
    # contrasts with the rows of upright books visible in the earlier view.
    p.line(-9,1,5,-4,5,'stripped_spruce_log axis=x')
    p.line(-8,2,5,-6,5,stair('birch','north'))
    p.set(-9,2,5,OAK)
    p.set(-9,3,5,lamp(False))
    p.set(-5,2,5,'white_carpet')
    p.set(-4,2,5,'light_blue_carpet')
    for x in (-8,-5):
        p.set(x,1,6,leaf('jungle'))
    # Raised survey table, with the north arrow following its own dark inlay.
    for a in range(-3,4):
        for b in range(-3,4):
            r = abs(a)+abs(b)
            if r == 3:
                p.set(a,0,b+6,TEAL)
            elif r < 3:
                p.set(a,0,b+6,'red_terracotta' if not a and b<=0 else 'birch_planks')
    for x in (3,6):
        p.line(x,4,-9,x,-4,slab('spruce',True))
        p.set(x,3,-3,leaf())
    p.line(-2,8,3,-1,3,'white_carpet')
    p.set(0,8,3,'cyan_carpet')
    p.set(1,8,3,'light_blue_carpet')
    p.set(2,8,3,'flower_pot')


def clock(p):
    # A five-high dial framed by the sounding staffs. Pendulum and weights are
    # completely static, so daylight and distant simulation never diverge.
    relief(p,-3,-9,5,
           ('  ddd  ',' dplpd ','dppccpd',' dpwpd ','  ddd  '),
           {'d':TEAL,'p':'smooth_sandstone','c':'orange_terracotta',
            'l':'shroomlight','w':'blue_terracotta'})
    p.set(0,3,-8,'stripped_oak_log axis=z')
    p.set(0,2,-8,'chain')
    p.set(0,1,-8,'polished_basalt')
    for a in (-3,3):
        p.post(a,-9,1,5,bark(BEAM))
        p.post(a,-8,3,4,'chain')
        p.set(a,2,-8,lamp())
    # Each white datum carries the mark of the corresponding sounding.
    for i,z in enumerate((-5,-2,1)):
        p.post(3,z,1,2+i,TEAL)
        p.set(3,2+i,z,IVORY)
        p.set(3,2+i,z+1,leaf('birch'))
        p.line(1,0,z,2,z,'cyan_concrete')
        p.line(-2,2,z,-1,z,'white_carpet')
        p.line(-4,1,z,-1,z,'stripped_oak_log axis=x')
    p.line(-8,5,6,-3,6,bark('spruce','x'))
    p.post(-8,6,1,4,bark(BEAM))
    p.post(-3,6,1,4,bark(BEAM))
    p.line(-7,4,6,-4,6,'chain axis=x')
    p.set(-5,3,6,lamp())
    p.line(-8,0,4,-3,4,'stripped_spruce_log axis=x')


def school(p):
    # Tiles marking the four winds sit between the reading stools, not above
    # the desks where they might conceal the windows behind them.
    for x in range(-4,5):
        for z in range(-4,5):
            if abs(x)+abs(z) <= 4:
                mat = 'birch_planks'
                if abs(x)+abs(z)==4:
                    mat = TEAL
                elif not x:
                    mat = 'red_terracotta' if z<0 else 'cyan_concrete'
                elif not z:
                    mat = 'orange_terracotta'
                p.set(x,0,z,mat)
    relief(p,-1,-9,5,('iippppii','ippppppi','ipbppbpi','ipbbbbpi','iiiiiiii'),
           {'p':SILL,'b':INDIGO,'i':TEAL})
    p.line(-1,5,-8,6,-8,bark('spruce','x'))
    for x in (-1,6):
        p.set(x,4,-8,lamp())
    for i,z in enumerate((0,4,8)):
        for x in (-6,5):
            p.set(x,2,z,'white_carpet')
            p.set(x-1,2,z,'light_blue_carpet' if i%2 else 'cyan_carpet')
            if (x<0) == (i%2==0):
                p.set(x-2,2,z,'flower_pot')
    # A length of signal cloth hangs over the class.
    p.line(-8,5,5,-4,5,bark(BEAM,'x'))
    for x in range(-8,-3):
        p.set(x,4,5,'white_wool' if x%2 else 'cyan_wool')
    p.line(-7,3,5,-6,5,'cyan_wool')


def copyists(p):
    # Scroll pigeonholes, a shallow tray of blanks and the house archivist's ink.
    p.fill(-9,1,-1,-3,3,-1,'stripped_birch_log axis=z')
    for x in (-9,-6,-3):
        p.post(x,-1,1,4,bark('spruce'))
    p.line(-8,2,-1,-4,-1,bark('spruce','x'))
    p.set(-7,3,-1,'cyan_wool')
    p.set(-4,1,-1,'blue_wool')
    for x in (2,6):
        for z in (-5,2):
            p.set(x,2,z,'white_carpet')
            p.set(x+1,2,z,'flower_pot')
    p.line(-8,4,2,-8,6,slab('spruce'))
    p.post(-8,2,1,3,bark('spruce'))
    p.post(-8,6,1,3,bark('spruce'))
    p.set(-8,3,4,lamp())


def weaving(p):
    # Bolts point out of wall cubbies. Vary the roll depth and the exposed ends.
    p.fill(-10,1,-1,-3,3,-1,'stripped_birch_log axis=z')
    for x in (-10,-6,-3):
        p.post(x,-1,1,4,bark(BEAM))
    p.line(-9,2,-1,-4,-1,'stripped_spruce_log axis=x')
    for x,col in ((-9,'blue'),(-7,'light_blue'),(-5,'cyan'),(-4,'white')):
        p.set(x,3,-1,col+'_wool')
        p.set(x,3,0,leaf('jungle'))
    # A part-sewn sail hangs from the long gaff. The lower leech is stepped.
    p.line(2,4,-4,6,-4,bark('spruce','x'))
    for x in range(2,7):
        for y in range(1,4):
            if x-2 <= y:
                p.set(x,y,-4,'cyan_wool' if y==x-2 else FOAM)
            else:
                p.set(x,y,-4,None)
    p.line(2,5,3,8,3,bark(BEAM,'x'))
    for x in (3,5,7):
        p.set(x,3,3,'light_blue_wool')
        p.set(x,2,3,'cyan_wool' if x==5 else FOAM)
    p.line(-7,2,1,-6,1,'stripped_birch_log axis=z')
    p.line(-8,1,1,-5,1,'blue_wool')
    p.set(-5,2,1,'cyan_carpet')
    p.set(-8,2,1,'white_carpet')
    p.line(-8,5,1,-4,1,bark('spruce','x'))
    p.set(-6,4,1,lamp())


def net_loft(p):
    # Bottom weights, contrasting floats and two loose strands describe the
    # net even when the approach is parallel to its fine iron mesh.
    for x in (-7,-5,-3):
        p.set(x,3,-5,'jungle_fence')
        p.set(x,2,-5,'iron_bars')
        p.set(x,1,-5,'polished_blackstone_slab')
    for x in (-6,-4):
        p.set(x,1,-5,'oak_fence')
        p.set(x,2,-5,'iron_bars')
    p.line(-8,4,0,-3,0,bark(BEAM,'x'))
    p.post(-8,0,2,4,bark('spruce'))
    p.post(-3,0,1,4,'spruce_fence')
    p.line(-7,3,0,-4,0,'iron_bars')
    p.set(-7,2,0,'stripped_birch_log axis=z')
    p.set(-6,2,0,'stripped_oak_log axis=z')
    p.set(-5,2,0,'light_blue_wool')
    p.set(-4,2,0,'white_carpet')
    p.line(-8,0,3,-8,6,'cyan_terracotta')
    for x in (2,4):
        p.set(x,2,-6,'flower_pot')
    p.line(2,8,-6,3,-6,FOAM)
    p.line(2,9,-6,3,-6,'light_blue_wool')
    p.line(-5,10,5,1,5,bark(BEAM,'x'))
    for x in (-4,-2,0):
        p.set(x,9,5,FOAM)
        p.set(x,8,5,'cyan_wool')


def sun_house(p):
    # Rope loop and bleaching cloth in the ground-floor drying yard.
    p.line(-8,3,-5,-4,-5,'iron_bars')
    for x in (-8,-4):
        p.post(x,-5,1,2,'jungle_fence')
        p.set(x,1,-5,PINE)
    p.line(2,4,-6,8,-6,bark(BEAM,'x'))
    for x in (2,8):
        p.post(x,-6,2,3,bark('spruce'))
    for x in (3,5,7):
        p.set(x,3,-6,'white_wool')
        p.set(x,2,-6,'cyan_wool' if x!=7 else 'light_blue_wool')
    p.line(2,5,4,6,4,bark('spruce','x'))
    p.line(2,4,4,6,4,'white_wool')
    p.line(4,3,4,6,4,'light_blue_wool')
    p.line(-3,0,4,-1,4,TEAL)


def inn(p):
    # The guest room has its own lintel and a lit bedside wash niche.
    p.line(1,1,-1,2,-1,bark('spruce','x'))
    p.line(4,1,-1,6,-1,bark('spruce','x'))
    for x in (2,4):
        p.post(x,-1,1,4,bark(BEAM))
    p.line(2,3,-1,4,-1,'stripped_spruce_log axis=x')
    p.line(2,4,-1,4,-1,'cyan_terracotta')
    p.set(3,4,0,lamp())
    p.set(3,5,0,bark(BEAM,'z'))
    p.set(5,1,-6,OAK)
    p.set(5,2,-6,'flower_pot')
    # Dark oak dresser with blue and ivory ceramics under the old clerestory.
    p.fill(-10,1,-1,-3,3,-1,'stripped_spruce_wood')
    for x in (-10,-7,-3):
        p.post(x,-1,1,4,bark(BEAM))
    p.line(-9,2,-1,-4,-1,bark(BEAM,'x'))
    p.line(-9,3,0,-4,0,slab('spruce',True))
    for x in (-9,-7,-5):
        p.set(x,4,0,'flower_pot')
    p.set(-8,4,0,'potted_cornflower')
    p.set(-4,4,0,lamp(False))
    p.set(-8,3,-1,'cyan_terracotta')
    p.set(-5,3,-1,'white_concrete')
    # Gallery-facing brick hearth. Diffuse light behind a grate, never a fire.
    p.fill(-10,1,1,-10,4,6,'bricks')
    p.line(-10,2,3,-10,4,'shroomlight')
    p.line(-9,2,3,-9,4,'iron_bars')
    for z in (2,5):
        p.post(-9,z,2,4,'bricks')
    p.line(-9,4,2,-9,5,stair('brick','west',True))
    p.line(-9,5,3,-9,4,'bricks')
    p.set(-9,2,6,'potted_red_tulip')
    for x in (-5,4):
        p.set(x,2,5,'white_carpet')
        p.set(x,4,5,lamp())
        p.set(x,5,5,'chain')
    for z in range(1,9):
        for x in (-1,1):
            p.set(x,0,z,'stripped_dark_oak_log axis=z')
        p.set(0,0,z,'cyan_terracotta' if z%3 else 'light_blue_terracotta')
    p.line(-9,7,3,-9,7,stair('spruce','west'))
    p.line(-8,7,3,-8,6,'cyan_carpet')


def stable(p):
    # High tack rail, three different leather blankets and the head of a saddle
    # tree just to the left of the unobstructed ride-out.
    p.fill(-11,1,-1,-3,3,-1,'stripped_oak_wood')
    p.line(-11,1,-1,-3,-1,bark(BEAM,'x'))
    p.line(-10,4,0,-4,0,bark(BEAM,'x'))
    for a,colour in ((-10,'red'),(-7,'cyan'),(-4,'yellow')):
        p.set(a,3,0,'dark_oak_fence')
        p.set(a,2,-1,colour+'_terracotta')
        p.set(a,3,-1,colour+'_wool')
        p.set(a+1,3,0,leaf('spruce'))
    p.set(-8,3,0,lamp())
    p.line(-6,1,6,-4,6,'stripped_dark_oak_log axis=x')
    p.set(-6,2,6,stair('spruce','east'))
    p.set(-5,2,6,'brown_wool')
    p.set(-4,2,6,stair('spruce','west'))
    p.set(-5,2,7,leaf('spruce'))
    p.set(-5,3,6,'orange_carpet')
    # Trussed roof over the straw racks, and glazed troughs inside both stalls.
    for x in (2,6,10):
        p.line(x,5,-8,x,-3,bark(BEAM,'z'))
    for x in (4,8):
        p.set(x,4,-3,lamp())
        p.line(x-1,1,-5,x,-5,'blue_stained_glass')
        p.line(x-1,1,-4,x,-4,leaf('spruce'))
    p.line(7,3,6,9,6,slab('spruce'))
    for x in (6,10):
        p.post(x,6,1,4,bark(BEAM))
    p.line(6,4,6,10,6,bark(BEAM,'x'))
    p.set(6,3,7,leaf('jungle'))
    p.set(9,3,6,lamp(False))


def fish(p):
    # The catch sign is flush with the merchant partition. Pale belly, darker
    # back, forked tail and a contrasting eye remain readable from the door.
    relief(p,-11,-1,4,
           ('~~~~bbb~~','~wwwwwww~','w~owww~ww','~~~~bbb~~'),
           {'~':'cyan_concrete','b':'blue_terracotta','w':'white_concrete','o':INK})
    for a in (-11,-3):
        p.post(a,-1,1,4,bark(BEAM))
    p.line(-10,5,0,-4,0,bark('spruce','x'))
    for a in (-9,-5):
        p.post(a,0,4,4,'chain')
        p.set(a,3,0,lamp())
    # The three ice banks carry sorted, hanging lots. The heavy side and the
    # counterweight of the front balance rest above a drained collection tray.
    for z,colour in ((-7,'light_gray'),(0,'cyan'),(6,'orange')):
        p.line(5,4,z,8,z,'chain axis=x')
        p.set(5,3,z,colour+'_wool')
        p.set(6,3,z,'light_gray_wool')
        p.set(7,3,z,colour+'_wool')
        p.set(5,2,z,slab('smooth_sandstone'))
        p.set(6,2,z,'white_carpet')
        p.set(7,2,z,'light_blue_carpet')
        for x in (5,7):
            p.set(x,1,z+1,leaf('spruce'))
    # Warm canopy on the produce side. Leave the central five columns entirely dry.
    p.line(-10,5,5,-4,5,bark('spruce','x'))
    for x in range(-10,-4):
        p.set(x,4,5,'white_wool' if x%2 else 'cyan_wool')
    p.set(-10,3,5,lamp())
    p.set(-5,3,5,lamp())
    p.set(-9,2,5,'orange_carpet')
    p.set(-7,2,5,'green_carpet')
    p.set(-5,2,5,'white_carpet')
    p.line(-10,1,5,-5,5,'stripped_spruce_log axis=x')
    for x in (-10,-7,-5):
        p.set(x,1,4,leaf('jungle','north'))
    p.line(-5,1,-1,-4,-1,'light_blue_concrete')
    # Facing the first ice table, use a short striped awning and two hanging
    # pans. Their silhouette reads across the open door and the five-wide aisle.
    p.line(4,5,3,9,3,bark('spruce','x'))
    for x in range(4,10):
        p.set(x,5,4,'cyan_wool' if x%2 else FOAM)
        p.set(x,4,5,'light_blue_wool' if x%2 else FOAM)
        p.set(x,5,5,bark('spruce','z'))
        p.set(x,0,4,TEAL if x%2 else SILL)
    for x in (5,8):
        p.post(x,3,3,4,'chain')
        p.line(x-1,2,3,x+1,3,slab('spruce',True))
    p.set(4,3,3,'orange_wool')
    p.set(9,3,3,'light_gray_wool')
    p.set(4,2,6,'stripped_spruce_log axis=y')
    p.set(4,3,6,'stripped_spruce_log axis=y')
    p.set(4,4,6,TEAL)
    p.set(4,1,6,TEAL)
    p.set(4,4,3,bark('spruce','z'))
    p.set(4,3,4,lamp())
    p.set(4,4,4,bark('spruce','z'))


def ice(p):
    # A sliding cradle, a suspended ice tong and the diagonal tally of cut slabs.
    p.line(-8,5,3,-3,3,bark(BEAM,'x'))
    p.post(-8,3,1,5,bark(BEAM))
    for x in (-6,-4):
        p.set(x,4,3,'chain')
        p.set(x,3,3,'iron_bars')
    p.set(-5,3,3,'chain axis=x')
    p.set(-5,2,3,'light_blue_stained_glass')
    p.set(-3,2,3,'white_carpet')
    p.fill(-9,1,-1,-3,3,-1,'light_blue_terracotta')
    for a in (-8,-6,-4):
        p.post(a,-1,1,3,bark('spruce'))
        p.set(a+1,2,-1,'white_concrete')
    p.line(-9,4,0,-4,0,slab('spruce'))
    p.set(-7,3,0,lamp())
    # Ice ricks continue below. Keep the staircase and both landings clear.
    p.line(-7,-2,-6,-2,-6,bark('spruce','x'))
    p.post(-7,-6,-4,-2,bark('spruce'))
    p.post(-2,-6,-4,-2,bark('spruce'))


def brining(p):
    p.fill(-9,1,-1,-3,3,-1,'stripped_jungle_log axis=z')
    p.line(-9,2,-1,-3,-1,'stripped_spruce_log axis=x')
    for x in (-9,-6,-3):
        p.post(x,-1,1,4,bark(BEAM))
    for x in (2,4,6):
        p.set(x,3,-3,'stripped_oak_log axis=z')
        p.set(x,2,-3,'orange_wool' if x != 4 else 'light_gray_wool')
        p.set(x,1,-3,slab('smooth_sandstone'))
    for a in (2,8):
        p.post(a,2,2,4,bark('spruce'))
    p.line(2,4,2,8,2,bark('spruce','x'))
    p.line(3,3,2,5,2,'iron_bars')
    p.set(7,3,2,lamp())
    p.set(7,2,2,'calcite')
    for x in (-8,-7):
        p.set(x,3,2,'calcite' if x==-7 else slab('spruce'))


def frames(p):
    # An actual cutaway above the keel bench. The ribs rise on either side
    # of a pegged centreline. Inland workshops show a wheel pattern instead.
    if p.variant == 'A':
        for z in (2,4):
            for i in range(7):
                x = i-10
                h = max(1,abs(i-3))
                p.set(x,h,z,'stripped_oak_log axis=x')
                if h > 1:
                    p.set(x,h-1,z,'spruce_fence' if x == -4 else bark('spruce'))
                if h==3:
                    p.set(x,4,z,'dark_oak_fence')
            p.set(-7,2,z,TEAL)
        p.line(-7,2,2,-7,4,'stripped_spruce_log axis=z')
        for a in (-10,-4):
            p.line(a,4,1,a,5,bark('spruce','z'))
            p.set(a,5,3,'chain')
        p.set(-7,5,3,bark(BEAM))
        p.set(-7,4,3,lamp())
    else:
        # Two spoked wheels are laid upright and held by axle blocks.
        for z in (2,4):
            relief(p,-9,z,5,(' sss ','s f s','sfhfs','s f s',' sss '),
                   {'s':PINE,'f':'jungle_fence','h':'stripped_oak_log axis=z'})
        p.line(-7,3,2,-7,4,bark('oak','z'))
    # Finished fastener stock at the business end, with a single hanging chain.
    p.post(4,-5,2,4,bark(BEAM))
    p.post(7,-5,2,4,bark(BEAM))
    p.line(4,4,-5,7,-5,bark(BEAM,'x'))
    p.line(5,3,-5,6,-5,'chain axis=x')
    p.line(4,1,5,7,5,slab('spruce',True))
    p.line(4,2,5,6,5,slab('oak'))
    p.set(7,2,5,lamp(False))


def winch(p):
    # Twin drums with contrasting collars, small radial grips and chain
    # returning over the eye in the ceiling. The centre aisle remains five wide.
    p.line(3,2,-6,8,-6,bark(BEAM,'x'))
    for a in (3,5,8):
        p.post(a,-6,1,4,bark('spruce'))
        p.set(a,3,-6,'stripped_oak_log axis=z')
    for a in (4,6,7):
        p.post(a,-6,2,3,'stripped_birch_log axis=x')
    p.line(3,4,-6,8,-6,'chain axis=x')
    p.line(3,5,-6,8,-6,bark(BEAM,'x'))
    p.line(7,5,-6,7,4,bark(BEAM,'z'))
    p.post(7,-2,2,4,'chain')
    p.set(5,2,-2,'stripped_spruce_log axis=z')
    p.set(8,2,-2,slab('dark_oak'))
    # An order rack can be seen across the original empty side of the room.
    p.fill(-11,1,-1,-3,3,-1,'stripped_oak_wood')
    for a in (-10,-7,-4):
        p.post(a,-1,1,4,bark(BEAM))
        p.line(a+1,2,-1,a+1,-1,'stripped_birch_log axis=z')
        p.set(a+1,3,0,leaf('jungle'))
    p.line(-10,4,0,-4,0,'stripped_spruce_log axis=x')
    for x in (-9,-5):
        p.set(x,3,0,lamp())
    p.line(-9,0,1,-3,1,'polished_andesite')


def oars(p):
    # Rough stock, half-shaped blanks and finished blades stand in that order.
    for x in (-8,-6,-4):
        p.set(x,1,-1,'stripped_oak_log axis=z')
        p.set(x,1,4,'stripped_oak_log axis=z')
        if x != -8:
            p.line(x,2,-4,x,3,'spruce_fence')
            p.line(x,2,4,x,5,slab('birch'))
    # Drying rack visible above the benches from the threshold.
    p.line(-9,3,-6,-3,-6,bark(BEAM,'x'))
    for x in (-9,-3):
        p.post(x,-6,1,5,bark('spruce'))
    for x,col in ((-8,'cyan'),(-6,'white'),(-4,'blue')):
        p.post(x,-6,2,4,'oak_fence')
        p.set(x,1,-6,col+'_wool')
        p.set(x,2,-6,col+'_terracotta')
    p.line(-8,5,-6,-4,-6,bark('spruce','x'))
    p.line(-9,5,4,-3,4,bark(BEAM,'x'))
    for a in (-7,-5):
        p.set(a,4,4,'chain')
        p.set(a,3,4,lamp())
    p.line(-8,8,5,-5,5,'stripped_birch_log axis=x')
    p.line(-8,7,5,-5,5,slab('spruce',True))


def guild(p):
    # Account drawers in the wall. Ivory and blue bindings follow vessel lots.
    p.fill(-12,1,-1,-3,3,-1,'stripped_spruce_wood')
    for a in (-12,-9,-6,-3):
        p.post(a,-1,1,4,bark(BEAM))
    for i,x in enumerate((-11,-10,-8,-7,-5,-4)):
        p.set(x,3,-1,'bookshelf' if i%2 else 'cyan_wool')
        p.set(x,2,-1,'stripped_oak_log axis=z')
        p.set(x,2,0,leaf('jungle'))
    p.line(-11,4,0,-4,0,slab('spruce'))
    p.set(-9,3,0,lamp())
    p.set(-5,3,0,lamp())
    # Flags denote the three filing rows. The view across the till stays open.
    for x,col in ((-10,'blue'),(-6,'cyan'),(-2,'light_blue')):
        p.line(x,4,5,x,8,'stripped_dark_oak_log axis=z')
        p.set(x,5,8,col+'_wool')
        p.set(x,4,8,FOAM)
        p.set(x,3,8,col+'_wool')
    for z in (-7,-3,3,7):
        p.set(6,2,z,'white_carpet')
    p.line(-2,8,3,1,3,'white_carpet')
    p.set(2,8,3,'flower_pot')


def exchange(p):
    # Two under-lit drawers and a mechanical scale stand against blue slate.
    p.fill(-8,1,-1,-3,3,-1,'polished_blackstone_bricks')
    p.line(-8,3,-1,-3,-1,'stripped_spruce_log axis=x')
    for x in (-7,-4):
        p.set(x,2,-1,'shroomlight')
        p.set(x,2,0,leaf('jungle'))
    p.line(-8,4,0,-3,0,slab('spruce',True))
    for x in (-8,-5,-3):
        p.set(x,3,0,'iron_bars')
    p.line(2,4,0,6,0,bark('dark_oak','x'))
    for x in (2,6):
        p.post(x,0,2,4,bark('spruce'))
    for x in (3,5):
        p.set(x,3,0,'chain')
        p.set(x,2,0,slab('polished_blackstone'))
    p.set(4,3,0,'stripped_birch_log axis=z')
    p.set(4,5,0,'chain')
    p.line(2,1,0,6,0,INK)
    for x in (2,6):
        p.set(x+1,2,4,'white_carpet')
    # Cushion over the reading bench, above the eye line from the west approach.
    p.line(-7,5,5,-3,5,bark('spruce','x'))
    p.set(-6,4,5,lamp())
    p.set(-3,4,5,lamp())


def seal(p):
    # A screw press on the west table, with two stamp blanks ready for checking.
    for a in (-8,-4):
        p.post(a,1,2,4,bark(BEAM))
    p.line(-8,4,1,-4,1,bark('spruce','x'))
    p.post(-6,1,2,3,'dark_oak_fence')
    p.set(-6,2,1,INK)
    p.set(-7,2,1,'red_carpet')
    p.set(-3,2,1,'white_carpet')
    for a in (-6,0,4):
        p.set(a+1,2,-4,'flower_pot')
    p.fill(-9,1,-5,-9,3,-1,'bookshelf')
    p.line(-9,4,-5,-9,-1,slab('spruce',True))
    p.line(-8,5,4,-3,4,bark('spruce','x'))
    for a in (-8,-3):
        p.set(a,4,4,lamp())
    p.line(-2,8,3,1,3,'white_carpet')
    p.set(2,8,3,'red_carpet')


def packing(p):
    # Two baskets being laced, one complete salt parcel. Woven lips are thin
    # trapdoors mounted against the work surface and leave the walkable aisle.
    p.fill(-7,1,-1,-3,3,-1,'stripped_oak_log axis=z')
    p.line(-7,2,-1,-3,-1,bark('spruce','x'))
    for x in (-7,-3):
        p.post(x,-1,1,4,bark(BEAM))
    p.line(2,4,-2,5,-2,'stripped_spruce_log axis=x')
    for x in (2,5):
        p.post(x,-2,2,3,'oak_fence')
    p.line(3,2,-2,4,-2,'calcite')
    p.set(3,3,-2,'chain')
    p.set(4,3,-2,lamp())
    for x in (2,4):
        p.set(x,1,-1,leaf('jungle'))
    p.line(4,4,6,6,6,bark('spruce','x'))
    p.post(4,6,3,5,'oak_fence')
    p.post(6,6,3,5,'oak_fence')
    p.set(5,4,6,'chain')
    p.set(5,3,6,lamp())
    for a in (3,5):
        p.set(a,2,8,leaf('jungle'))


def measure(p):
    # Suspended plumb-bob in a graduated testing frame. Inlaid yard sticks
    # cross the table whose exposed brass plates indicate the reading.
    for x in (-7,-3,3,7):
        p.post(x,4,2,5,bark('spruce'))
        p.set(x,3,4,'stripped_birch_log axis=z')
    for x in (-5,5):
        p.line(x-2,5,4,x+2,4,bark(BEAM,'x'))
        p.post(x,4,3,4,'chain')
        p.set(x,2,4,'polished_blackstone_slab type=top')
        p.set(x+1,2,4,'white_carpet')
        p.set(x-1,2,4,'cyan_carpet')
    p.fill(-9,1,-1,-3,3,-1,'stripped_spruce_log axis=x')
    p.line(-8,2,-1,-4,-1,'stripped_birch_log axis=x')
    for x in (-8,-6,-4):
        p.set(x,2,-1,TEAL)
        p.set(x,3,0,leaf('oak'))


def lumber(p):
    # Graded timber in two cradles. A long beam carries the vertical lifting
    # chains outside the through lane, with a colour tag per timber length.
    for lo,hi,tag in ((-8,-3,'light_blue'),(3,7,'cyan')):
        for z in (0,5):
            p.line(lo,5,z,hi,z,bark(BEAM,'x'))
            for x in (lo,hi):
                p.post(x,z,3,4,'chain')
                p.set(x,2,z,bark('spruce'))
                p.set(x,1,z,bark('spruce'))
            p.line(lo,3,z,hi,z,bark('spruce','x'))
            p.set(lo+1,4,z,tag+'_wool')
            p.set(hi-1,4,z,lamp())
        p.line(lo+1,2,5,hi-1,5,'stripped_oak_log axis=x')


def post(p):
    # Sorting pigeonholes have a single missing packet at the forward desk.
    p.fill(-7,1,-1,-3,3,-1,'stripped_birch_log axis=z')
    for x in (-7,-5,-3):
        p.post(x,-1,1,4,bark('spruce'))
    p.set(-6,3,-1,'cyan_wool')
    p.set(-4,1,-1,'blue_wool')
    p.line(-4,2,2,-3,2,'white_carpet')
    p.set(-2,2,2,'flower_pot')
    p.line(4,4,-2,4,1,slab('spruce'))
    p.post(4,-2,1,3,bark(BEAM))
    p.post(4,1,1,3,bark(BEAM))
    p.set(4,3,0,lamp())


def warehouse(p):
    # Reinforce the old three-stroke cargo trail on the lashings of the bales.
    # Nothing protrudes into z=-2..2, including at beam height.
    for a in (-8,-6,-4):
        p.post(a,-6,1,3,bark('spruce'))
        p.set(a,2,-6,TEAL)
        p.set(a,2,-5,leaf('jungle'))
    p.line(-8,4,-6,-3,-6,'stripped_spruce_log axis=x')
    p.post(-7,-6,4,5,'chain')
    p.post(-4,-6,4,5,'chain')
    p.set(-3,3,-6,lamp())
    p.line(3,4,-4,6,-4,bark(BEAM,'x'))
    for x in (3,6):
        p.post(x,-4,1,4,'jungle_fence')
    p.line(4,3,-4,5,-4,'iron_bars')
    p.set(4,2,-3,'white_carpet')
    p.set(6,2,-3,lamp(False))


def bonded(p):
    # Locking bar and sealed tally strips, over the already fenced cargo.
    p.line(-8,4,0,-3,0,bark(BEAM,'x'))
    for x in (-8,-3):
        p.post(x,0,1,5,bark(BEAM))
    for x in (-7,-5):
        p.post(x,0,2,3,'iron_bars')
        p.set(x,2,1,leaf('dark_oak'))
    p.set(-4,3,0,lamp())
    for x in (-7,-4,4,8):
        p.set(x,3,3,'cyan_wool')
        p.set(x,3,4,'white_wool')
        p.set(x,2,5,leaf('spruce'))


def corner(p):
    # A pair of sloping crate caps, a suspended lot and the hook on the return.
    p.line(-8,5,2,-4,2,bark(BEAM,'x'))
    p.post(-7,2,3,4,'chain')
    p.post(-5,2,3,4,'chain')
    p.line(-8,3,2,-5,2,bark('spruce','x'))
    p.set(-4,4,2,lamp())
    for x in (-8,-6):
        p.set(x,2,4,leaf('jungle'))
    p.line(3,4,-6,7,-6,bark(BEAM,'x'))
    p.post(3,-6,3,5,'chain')
    p.post(7,-6,3,5,'chain')
    p.line(4,3,-6,6,-6,'iron_bars')
    p.line(4,2,-6,6,-6,slab('spruce',True))
    p.set(5,1,-6,PINE)
    # Keep the two right-angle freight approaches open around the forward pallet.
    p.line(3,5,1,6,1,bark(BEAM,'x'))
    for a in (3,6):
        p.post(a,1,2,4,'chain')
        p.set(a,1,1,PINE)
    p.line(4,1,1,5,1,'stripped_spruce_log axis=x')
    p.set(4,2,1,'cyan_wool')
    p.set(5,2,1,'white_wool')
    p.line(4,3,1,5,1,slab('spruce'))


def lenses(p):
    # Cold glass, tinted glass and a fitted lamp along the sample rows.
    # The existing copper plinths and lamp count stay in use.
    for x,tint in ((-7,'light_blue'),(-3,'yellow'),(1,'cyan')):
        p.line(x,5,-5,x,1,bark('spruce','z'))
        for z in (-5,-2,1):
            p.set(x,4,z,tint+'_stained_glass')
            p.set(x,3,z+1,tint+'_stained_glass_pane')
        p.set(x,2,2,leaf('jungle'))
    p.line(-7,5,1,1,1,bark(BEAM,'x'))
    p.set(-5,4,1,'chain')
    p.set(-5,3,1,lamp())
    p.line(3,1,5,5,5,slab('spruce',True))
    p.set(4,2,5,'cyan_stained_glass_pane')
    p.set(4,3,5,'yellow_stained_glass_pane')


def signals(p):
    # The flag code is hung in rows over the duty table, without banner entities.
    p.fill(-8,1,-1,-3,3,-1,'stripped_dark_oak_wood')
    p.line(-7,4,2,-4,2,bark('spruce','x'))
    for x in (-7,-4):
        p.set(x,5,2,'chain')
    for x,col in ((-7,'blue'),(-6,'white'),(-5,'cyan'),(-4,'light_blue')):
        p.set(x,3,2,col+'_wool')
    p.line(2,2,1,4,1,'white_carpet')
    p.set(5,2,1,'cyan_carpet')
    relief(p,-7,-1,3,('wwcc','ccww','wccw'),{'w':FOAM,'c':'blue_wool'})
    p.set(-3,3,0,lamp())
    p.set(-3,4,0,bark('spruce','z'))
    p.line(2,5,-1,7,-1,bark('spruce','x'))
    for x,col in ((2,'blue'),(4,'cyan'),(6,'light_blue')):
        p.line(x,4,-1,x+1,-1,col+'_wool')
        p.set(x,3,-1,FOAM)
        p.set(x+1,3,-1,col+'_wool')
    p.set(7,2,1,lamp(False))
    p.set(7,1,1,OAK)


def parlour(p):
    # A curtain on the reading nook, a tiled hob, table linens and bread board.
    p.line(-4,4,-6,-4,-1,bark(BEAM,'z'))
    p.line(-4,3,-6,-4,-3,'cyan_wool')
    p.line(-4,2,-6,-4,-5,'light_blue_wool')
    p.set(-4,3,-1,lamp())
    p.line(2,3,-6,4,-6,bark(BEAM,'x'))
    p.post(2,-6,2,4,'bricks')
    p.post(4,-6,2,4,'bricks')
    p.set(3,2,-6,'shroomlight')
    p.set(3,2,-5,'iron_bars')
    for x in (-7,2):
        p.set(x,2,2,'white_carpet')
    p.set(-3,8,2,'cyan_carpet')
    p.set(5,7,6,'light_blue_carpet')
    p.line(-9,5,-7,-5,-7,bark('spruce','x'))
    p.line(-9,4,-7,-5,-7,slab('spruce'))
    p.set(-7,3,-7,lamp())
    p.set(-6,2,-5,'potted_cornflower')
