"""Fire-free curing and timber handling. Pegs, hooks and bundles are static blocks."""
from marches import bark, lamp, slab, stair
from .frames import ASHLAR, CHALK, OAK, STONE, pendulum
from .timber import BLUE, FACING, RAIL, SIDES, SILL, STAVE, TIE
from .wares import END, HONEY, INK, IVORY, RUST, UMBER, accounts, cubbies, drawer, strut


def curing_rail(p,z,lo,hi,base):
    """Double-sided frame. Short cuts hang above the drip sill, long ones between."""
    for x in (lo,hi):
        p.post(x,z,base+1,base+4,STAVE)
        p.set(x,base+1,z,ASHLAR)
        p.set(x,base+3,z+1,stair('spruce','north',True))
    p.line(lo,base+4,z,hi,z,TIE)
    p.line(lo+1,base+1,z,hi-1,z,slab('polished_andesite'))
    for i,x in enumerate(range(lo+1,hi)):
        if i%4==2:
            p.set(x,base+3,z,RAIL)
        else:
            p.set(x,base+3,z,'chain')
            p.set(x,base+2,z,(RUST,UMBER,IVORY,'red_wool')[i%4])
            if i%4==1:
                p.set(x,base+1,z,'brown_wool')
            if i%4==0:
                p.set(x,base+2,z+1,stair('brick','north',True))


def smoke(p):
    # Salt bed, cutting edge and suspension rail.
    for z in range(5,11):
        p.set(-7,1,z,OAK)
        p.set(-6,1,z,ASHLAR)
        p.set(-5,1,z,slab('spruce',True))
        if z in (5,10):
            p.line(-7,1,z,-4,z,TIE)
            p.set(-5,2,z,slab('smooth_sandstone'))
        else:
            p.set(-6,2,z,'white_carpet' if z==7 else RUST if z%2 else UMBER)
    p.line(-7,2,6,-7,9,'white_wool')
    curing_rail(p,4,-8,-4,0)
    for z in (6,9):
        p.post(-8,z,1,4,STAVE)
        p.set(-7,4,z,stair('spruce','west',True))
    p.line(-8,4,6,-8,9,SILL)
    # Opposite the table a hood on brick piers and a low tray of cut lengths.
    for x in (3,8):
        strut(p,x,7)
        p.set(x,2,7,'bricks')
        p.set(x,3,7,'bricks')
    p.line(3,4,7,8,7,'bricks')
    p.line(4,3,7,7,7,stair('stone_brick','north',True))
    p.set(5,2,7,'orange_stained_glass')
    p.set(6,2,7,'brown_stained_glass')
    p.line(3,1,9,7,9,SILL)
    for x in (3,5,7):
        p.set(x,2,9,END)
    p.line(2,0,5,2,11,'bricks')
    # The landing looks west. A clear lane between the two rows exposes both
    # sets of hanging goods, with a timber post and a smoke hood in the distance.
    for z in (-5,0,6):
        curing_rail(p,z,-4,4,5)
    for x in (-4,4):
        p.line(x,9,-5,x,6,SILL)
        for z in (-5,0,6):
            p.set(x,8,z,END)
    for x in (-3,3):
        pendulum(p,x,-2,10,2)
    # Raised stone drying cabinet. It is a recess with brick cheeks, not a furnace.
    p.fill(-3,6,-12,3,8,-12,STONE)
    p.line(-3,9,-12,3,-12,'bricks')
    for x in (-3,0,3):
        p.post(x,-11,6,9,'bricks')
    for x in (-2,-1,1,2):
        p.set(x,6,-11,ASHLAR)
        p.set(x,7,-11,'iron_bars')
        p.set(x,8,-11,stair('stone_brick','north',True))
        p.set(x,7,-12,RUST if x%2 else UMBER)
    for z in (-3,-2):
        p.line(-5,5,z,5,z,bark('stripped_spruce','x'))
    p.line(-6,6,10,3,10,TIE)
    for x in range(-5,3,2):
        p.set(x,7,10,'white_carpet')
        p.set(x+1,7,10,slab('brick'))


def measure(p):
    # The three wood grades are read on end. The long ruler sits by the aisle.
    for x in range(-6,-1):
        p.set(x,1,5,CHALK if x%2 else OAK)
    for x,wood,height in ((-7,'spruce',3),(-5,'stripped_spruce',2),(-3,'stripped_birch',1)):
        p.fill(x,1,1,x+1,height,2,bark(wood,'z'))
        p.line(x,4,1,x+1,1,TIE)
    p.post(-7,1,1,4,STAVE)
    p.post(-2,1,1,4,STAVE)
    p.line(-7,4,1,-2,1,TIE)
    for x in (-6,-4,-2):
        p.set(x,3,1,drawer())
    p.line(-7,0,6,-2,6,'stripped_birch_log axis=x')
    for x in (-6,-4,-2):
        p.set(x,0,6,BLUE)
    accounts(p,2,7,5,'light_blue')
    p.line(2,3,7,6,7,slab('spruce',True))
    for x in (2,6):
        p.post(x,7,2,4,STAVE)
        p.set(x,3,7,END)


def drawknife(p):
    # A stock bed and two shaving horses at different stages of peeling.
    for x,material in ((-6,bark('spruce','z')),(-3,bark('stripped_spruce','z'))):
        for z in (3,6):
            p.set(x,1,z,stair('dark_oak','north' if z==3 else 'south',True))
        p.line(x,2,3,x,6,material)
        p.set(x,3,5,stair('spruce','north'))
        p.set(x,3,3,drawer())
    p.set(-3,1,4,TIE)
    p.set(-3,2,4,lamp(False))
    p.line(-5,1,4,-4,6,'light_gray_carpet')
    p.line(-6,4,2,-2,2,TIE)
    p.post(-2,2,1,4,STAVE)
    p.post(-6,2,3,4,FACING)
    for x in (-4,-3):
        p.set(x,3,2,END)


def mill(p):
    # A stacked spindle above the saw channel, with alternating tooth blanks.
    for z in (4,10):
        for x in (5,9):
            p.post(x,z,2,5,STAVE)
            p.set(x,3,z,END)
            p.post(x,z,6,8,RAIL)
        p.line(5,5,z,9,z,TIE)
        p.set(6,4,z,stair('spruce','west',True))
        p.set(8,4,z,stair('spruce','east',True))
        p.set(7,3,z,bark('stripped_spruce','z'))
        p.line(5,9,z,9,z,TIE)
    p.line(7,3,4,7,10,bark('stripped_spruce','z'))
    p.line(7,4,5,7,9,'iron_bars')
    for z in (5,7,9):
        p.set(6,3,z,stair('polished_deepslate','east',True))
    # Clear of the five-wide cart lane; the workers' bench faces the exposed ends.
    p.line(-6,1,4,-4,8,slab('spruce',True))
    for z in (4,8):
        p.line(-6,1,z,-4,z,TIE)
        p.line(-6,2,z,-4,z,bark('stripped_birch','x'))
    p.line(-5,2,5,-5,7,bark('spruce','z'))
    p.line(-4,0,3,-4,10,'coarse_dirt')


def wheels(p):
    # A second pair lies flat beside the upright blanks. Hub, rim and spoke
    # samples frame the bench from the street side of the room.
    for x in range(-7,-2):
        for z in range(5,10):
            d=(x+5)**2+(z-7)**2
            if 3<=d<=5:
                p.set(x,1,z,slab('dark_oak',True))
            elif x==-5 or z==7:
                p.set(x,1,z,slab('birch',True))
    p.post(-5,7,1,2,bark('stripped_spruce'))
    for x in (-7,-4):
        strut(p,x,2)
        p.set(x,3,3,stair('spruce','north',True))
    p.line(-7,4,2,-4,2,TIE)
    p.set(-5,3,2,END)
    p.set(-6,3,2,CHALK)
    # A short axle and pale radial spokes stand proud of the dark wheel rim.
    for z in (6,-5):
        p.line(4,3,z,6,z,CHALK)
        p.post(5,z,2,4,bark('stripped_birch'))
        p.set(5,3,z,END)
        p.set(5,3,z+1,SILL)
        p.set(4,1,z+1,stair('dark_oak','north'))
        p.set(6,1,z+1,stair('dark_oak','north'))
        p.set(4,1,z,INK)
        p.set(6,1,z,INK)
    p.set(-5,2,2,slab('dark_oak',True))


def merchant_store(p):
    # The moving aisle is at x=0 downstairs, x=-4 upstairs. Load from the sides.
    for x in (-7,-3):
        strut(p,x,4)
        p.line(x,4,3,x,6,SILL)
        p.set(x,3,5,stair('spruce','north',True))
    p.line(-7,4,4,-3,4,TIE)
    for x in range(-6,-3):
        p.set(x,2,4,'white_wool' if x%2 else UMBER)
        p.set(x,3,4,slab('spruce',True))
    for z in (2,6):
        p.line(-7,1,z,-4,z,bark('stripped_spruce','x'))
        p.line(-7,2,z,-6,z,'hay_block')
    p.line(-7,6,4,-6,7,OAK)
    for z in (4,7):
        p.post(-7,z,6,9,STAVE)
        p.line(-7,9,z,-4,z,TIE)
        p.set(-6,7,z,END)
    p.line(-7,7,5,-7,6,'light_gray_wool')
    p.set(-6,7,5,'blue_wool')
    p.set(-6,8,5,slab('dark_oak'))
    p.line(-8,6,11,-5,11,'hay_block')
    p.post(-8,10,6,8,STAVE)
    p.post(-5,10,6,8,STAVE)
    p.line(-8,9,10,-5,10,TIE)
    p.set(-7,8,10,END)
    p.set(-6,8,10,END)


def fuel(p):
    # Graduated bays for brush, split wood and full rounds under the loft.
    p.line(-6,4,4,-2,4,TIE)
    for x in (-6,-2):
        strut(p,x,4)
        p.set(x,3,3,stair('spruce','south',True))
    for x in range(-5,-2):
        p.line(x,1,4,x,5,bark('spruce','z'))
        p.line(x,2,4,x,5,bark('stripped_spruce','z'))
        if x==-4:
            p.set(x,3,4,END)
    p.line(-4,0,2,-2,2,'coarse_dirt')
    cubbies(p,-6,-2,4,(SILL,END,UMBER))


def forester(p):
    # Bundled cut poles by the window. A tally of debarked ends crosses the bench.
    for x in (-5,-3):
        p.post(x,3,1,3,FACING)
        p.set(x,2,3,BLUE)
        p.set(x,4,3,END)
    p.line(-5,1,4,-3,4,bark('stripped_spruce','x'))
    p.line(-4,2,4,-3,4,CHALK)
    p.line(-6,4,3,-2,3,TIE)
    p.fill(-5,1,6,-3,1,6,bark('spruce','z'))
    p.set(-4,2,6,bark('stripped_spruce','z'))
    p.set(-3,2,6,END)
    p.set(2,2,8,lamp(False))


def packs(p):
    # A set of pack frames is being loaded.
    for z in (-11,-6):
        for x in (2,4):
            strut(p,x,z)
        p.line(2,4,z,4,z,TIE)
        p.line(2,2,z,4,z,bark('stripped_spruce','x'))
        p.set(3,1,z,'hay_block')
        p.set(3,3,z,UMBER)
    p.line(2,3,-10,2,-8,SILL)
    p.line(4,4,-10,4,-7,SILL)
    p.line(2,1,-9,4,-9,'hay_block')
    p.set(3,2,-9,'white_wool')
    p.line(2,1,-10,2,-7,bark('stripped_spruce','z'))
    p.set(3,3,-9,'blue_carpet')
    for z in (8,11):
        for x in (2,4):
            p.set(x,1,z,stair('dark_oak','north'))
            p.set(x,2,z,'light_blue_wool')
            p.set(x,3,z,'white_carpet')
        p.set(3,1,z,OAK)
        p.set(3,2,z,END)
    cubbies(p,-5,-2,3,(END,'white_wool',BLUE))


def resin(p):
    # Resin pots and sealed bung ends under a low shelf leave the cellar stair
    # and the main sample aisle completely clear.
    for x in (-11,-4):
        strut(p,x,4)
    p.line(-11,4,4,-4,4,TIE)
    for x in (-10,-8,-6):
        p.set(x,3,4,slab('spruce'))
        p.set(x+1,2,4,HONEY)
    for z in (4,7):
        p.line(8,1,z,11,z,TIE)
        p.line(8,2,z,10,z,bark('stripped_spruce','z'))
        p.set(9,3,z,'orange_stained_glass')
    for s in SIDES:
        p.line(-7,-2,3*s,-1,3*s,TIE)
        for x in (-7,-5,-3,-1):
            p.post(x,3*s,-4,-2,STAVE)
            p.set(x,-3,s*3,END)
        for x in (-6,-4,-2):
            p.set(x,-3,s*3,slab('spruce'))
