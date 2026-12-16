"""Winter household fittings. Stage work at eye height without closing the central aisle."""
from marches import bark, lamp, slab, stair
from .frames import ASHLAR, CHALK, KNOT, OAK, STONE
from .timber import BLUE, BOARD, FACING, RAIL, SIDES, SILL, STAVE, TIE
from .wares import (END, HONEY, INK, IVORY, RUST, UMBER, accounts, cubbies, drawer,
                    strut)


def panel(p,x,z,rows,palette,y=1):
    """Replace a boarded surface with a woven or painted pattern, top row first."""
    for h,row in enumerate(reversed(rows),y):
        for i,k in enumerate(row):
            if k!='.':
                p.set(x+i,h,z,palette[k])


def loom(p):
    # Warp-weighted loom on the near side, bolt and unwoven ends on the far side.
    for x in (-6,-2):
        strut(p,x,4)
        p.set(x,1,5,stair('spruce','north'))
        p.set(x,3,5,stair('dark_oak','north',True))
    p.line(-6,4,4,-2,4,TIE)
    panel(p,-5,4,('wbw','bwb','cwc'),
          {'b':'blue_wool','c':'light_blue_wool','w':'white_wool'})
    p.line(-5,1,5,-3,5,slab('spruce'))
    for x in (-5,-3):
        p.set(x,2,5,drawer())
    p.line(-5,1,7,-3,7,stair('dark_oak','south'))
    for x in (1,5):
        strut(p,x,-5)
        p.set(x,1,-4,stair('dark_oak','north'))
    p.line(1,4,-5,5,-5,CHALK)
    panel(p,2,-5,('cwb','wbc'),{'b':'blue_wool','c':'cyan_wool','w':'white_wool'},2)
    for x in (2,3,4):
        p.set(x,1,-5,RAIL)
    p.line(2,1,-3,4,-3,slab('spruce',True))
    for x in range(2,5):
        p.set(x,2,-3,('white','blue','light_blue')[x-2]+'_carpet')
    # The square of the rug is now a worked border with a white selvedge.
    for x in (-5,-2):
        p.line(x,1,5,x,6,'white_carpet')
    for z,c in zip((4,5,6),('blue','white','light_blue')):
        p.set(6,2,z,c+'_wool')
        p.set(6,3,z,slab('birch'))


def nets(p):
    # Wet blue cloth folds over an oak cradle. Suspended mesh still shows daylight.
    p.line(2,1,5,4,5,BOARD)
    for x in (2,4):
        strut(p,x,3)
        p.set(x,1,5,stair('spruce','west' if x==2 else 'east'))
        p.set(x,3,4,stair('dark_oak','north',True))
    p.set(3,1,5,'blue_wool')
    p.set(3,2,5,'light_blue_carpet')
    p.line(2,4,3,4,3,TIE)
    p.post(3,3,2,3,'iron_bars')
    p.set(3,1,3,HONEY)
    # A longer run of cork floats and a scalloped second drying net.
    p.line(-5,4,2,-1,2,TIE)
    for x in (-5,-1):
        strut(p,x,2)
    for x in range(-4,-1):
        p.set(x,3,2,'iron_bars')
        p.set(x,2,2,'iron_bars' if x==-3 else 'white_stained_glass_pane')
        p.set(x,1,2,HONEY if x==-3 else END)
    p.line(-4,1,4,-2,4,stair('dark_oak','south'))
    p.set(-3,1,5,'light_blue_carpet')
    p.line(-4,3,-2,-3,-2,END)


def leather(p):
    # A hide hung by its four corners; the pale shoulder falls away to short skirts.
    for x in (-7,-2):
        strut(p,x,4)
        p.set(x,1,5,stair('dark_oak','north'))
    p.line(-7,4,4,-2,4,TIE)
    panel(p,-6,4,('lool','obbo','.oo.'),
          {'l':END,'o':'orange_terracotta','b':UMBER})
    for x in (-6,-3):
        p.set(x,1,4,RAIL)
    p.line(-6,1,6,-4,6,'orange_carpet')
    # A shallow dry tanning trough, with the remains of a second skin on its edge.
    for z in range(6,9):
        p.set(2,1,z,stair('spruce','west'))
        p.set(5,1,z,stair('spruce','east'))
        for x in (3,4):
            p.set(x,1,z,'cyan_stained_glass' if z==7 else OAK)
    p.set(3,2,8,'brown_carpet')
    p.set(4,2,8,'orange_carpet')
    p.line(-7,2,-2,-4,-2,bark('stripped_spruce','z'))
    p.line(-7,3,-2,-4,-2,UMBER)
    # The upstairs hides are folded over timber horses after drying.
    for z in (5,9):
        for x in (-6,-2):
            p.post(x,z,6,7,STAVE)
        p.line(-6,8,z,-2,z,TIE)
        p.line(-5,7,z,-3,z,'brown_wool' if z==5 else 'orange_terracotta')
        p.line(-5,8,z+1,-3,z+1,stair('spruce','north',True))


def copyist(p):
    # A standing scroll press, paired with a sloping manuscript board and stool.
    cubbies(p,-7,-2,5,(END,IVORY,END,BLUE))
    for x in (-7,-3):
        strut(p,x,2)
        p.line(x,4,2,x,3,SILL)
    p.line(-7,4,2,-3,2,TIE)
    p.post(-5,2,2,3,RAIL)
    p.line(-6,2,2,-4,2,slab('birch',True))
    p.line(-6,1,2,-4,2,BOARD)
    accounts(p,-7,4,5,'blue')
    for x in (-6,-4):
        p.set(x,1,6,stair('dark_oak','south'))
        p.set(x,1,5,'light_blue_carpet')
    p.line(-7,1,8,-4,8,slab('spruce',True))
    p.set(-7,2,8,slab('birch'))
    p.set(-5,2,8,'white_carpet')
    # The same shelf stock is split between the scribes and the rear catalogue.
    for x in (2,6):
        p.set(x,3,-11,FACING)
    p.set(-6,1,3,'bookshelf')
    p.set(-4,1,3,'bookshelf')


def route_board(p):
    """A painted relief map of the crossing and the wood line, with roll pins."""
    panel(p,-5,-2,('lww','lsw','bbs','wls'),
          {'l':'green_terracotta','w':IVORY,'s':HONEY,'b':'light_blue_terracotta'})
    p.line(-5,4,-1,-3,-1,TIE)
    for x in (-5,-3):
        p.set(x,3,-1,stair('spruce','north',True))
    p.line(-4,1,4,-2,4,TIE)
    p.set(-4,2,4,slab('birch'))
    p.set(-3,2,4,'white_carpet')
    p.set(-2,2,4,'light_blue_carpet')
    p.set(-3,1,5,stair('dark_oak','south'))
    p.line(-4,1,6,-2,6,'white_carpet')
    p.line(2,1,5,4,5,bark('stripped_birch','x'))
    p.set(3,2,5,'light_blue_carpet')


def casks(p):
    # Split staves bent around the dark hoop. End-grain discs face the work aisle.
    for x,z in ((-5,3),(-3,5)):
        p.set(x,1,z,FACING)
        p.set(x,2,z,OAK)
        p.set(x,3,z,bark('stripped_spruce'))
        p.set(x,4,z,slab('spruce'))
        for s in SIDES:
            p.set(x+s,1,z,stair('spruce','west' if s>0 else 'east'))
            p.set(x+s,2,z,stair('dark_oak','west' if s>0 else 'east',True))
    for x in (4,5):
        p.set(x,2,6,END if x==4 else UMBER)
        p.set(x,3,6,slab('dark_oak'))
    p.line(2,4,4,6,4,TIE)
    for x in (3,6):
        p.post(x,4,1,4,STAVE)
        p.set(x,2,4,END)
    p.line(4,3,4,5,4,bark('stripped_spruce','x'))
    for z in (1,2,3):
        p.set(4,1,z,stair('spruce','west',True))
        p.set(5,1,z,stair('spruce','east',True))
    p.line(4,2,1,5,3,bark('stripped_spruce','z'))
    for x in (4,5):
        p.set(x,2,2,OAK)


def pitch(p):
    # Two sealed tar pots and a pouring spout opposite the peeled resin staves.
    p.line(-4,1,2,-2,4,STONE)
    for z in (2,4):
        p.set(-3,2,z,INK)
        p.set(-3,3,z,slab('polished_deepslate'))
        p.set(-2,2,z,stair('spruce','west',True))
    p.line(-4,4,2,-4,5,SILL)
    p.post(-4,3,2,4,FACING)
    p.set(-3,4,3,stair('spruce','west',True))
    p.set(-3,3,3,'orange_stained_glass')
    for x in (2,3):
        p.set(x,2,8,bark('stripped_spruce'))
        p.set(x,3,8,slab('dark_oak'))


def cobbler(p):
    # A pair of boot lasts on a low bench above the leather offcuts.
    p.line(-5,1,3,-2,3,BOARD)
    p.set(-4,2,3,stair('dark_oak','north'))
    p.set(-3,2,3,stair('spruce','north'))
    p.set(-4,1,4,'brown_carpet')
    p.set(-3,1,4,'red_carpet')
    p.set(-2,1,2,stair('dark_oak','west'))
    p.line(-5,4,3,-2,3,TIE)
    for x in (-5,-2):
        strut(p,x,3)
    cubbies(p,-6,-2,4,(UMBER,HONEY,END))
    p.line(-5,1,6,-3,6,TIE)
    p.line(-5,2,6,-3,6,'brown_carpet')
    p.set(-3,2,6,slab('birch'))


def glazier(p):
    # Leaded sample light in the west bay, with small loose panes on the cutting rest.
    for z in (1,5):
        strut(p,-4,z)
    p.line(-4,4,1,-4,5,SILL)
    p.line(-4,1,1,-4,5,BOARD)
    for z,c in zip((2,3,4),('light_blue','orange','blue')):
        p.set(-4,2,z,c+'_stained_glass')
        p.set(-4,3,z,('white' if z!=3 else 'yellow')+'_stained_glass')
    p.line(-3,1,2,-3,4,slab('spruce',True))
    p.set(-3,2,2,'light_blue_carpet')
    p.set(-3,2,4,'white_carpet')
    for z in (1,3):
        p.set(3,2,z,'orange_stained_glass_pane')
        p.set(3,2,z+1,'light_blue_stained_glass_pane')


def sled(p):
    # A half-built runner pair tied to a narrower transverse seat.
    for z in (2,4):
        p.line(-6,1,z,-3,z,slab('dark_oak',True))
        p.set(-2,1,z,stair('spruce','east'))
        p.set(-2,2,z,slab('spruce'))
        p.set(-6,1,z,stair('dark_oak','west'))
    for x in (-6,-4):
        p.line(x,2,2,x,4,bark('stripped_spruce','z'))
    p.line(-5,1,2,-5,4,BOARD)
    p.set(-5,2,3,'blue_carpet')
    p.set(-4,3,3,'white_carpet')
    p.line(-6,3,-2,-3,-2,END)
    p.line(-6,2,-2,-3,-2,UMBER)


def courier(p):
    cubbies(p,-5,2,4,(END,BLUE,IVORY))
    accounts(p,-5,4,4,'blue')
    for x in (-4,-2):
        p.set(x,1,5,stair('dark_oak','south'))
        p.set(x,2,6,'white_carpet')
    p.line(-4,4,2,-2,2,TIE)
    for x in (-4,-3,-2):
        p.set(x,3,3,drawer())


def palace_wing(p,writing):
    if writing:
        # The clerk can sort rolls while visitors see the colours of both dispatch banks.
        cubbies(p,-7,2,6,(END,IVORY,BLUE,END,RUST))
        p.line(-7,4,3,-2,3,TIE)
        accounts(p,-6,5,5,'red')
        for x in (-5,-3):
            p.set(x,1,6,stair('dark_oak','south'))
            p.set(x,2,3,slab('birch'))
            p.set(x,1,3,'bookshelf')
        p.set(3,3,-9,FACING)
        p.set(6,3,-9,FACING)
        p.line(-5,1,8,-2,8,'blue_carpet')
        p.line(-5,1,9,-2,9,'white_carpet')
    else:
        # Winter cloaks and a dry bench. The register and guard rooms share only a shell.
        p.line(-7,4,3,-2,3,TIE)
        p.line(-7,1,3,-2,3,BOARD)
        for x in (-7,-2):
            strut(p,x,3)
        for x in range(-6,-2):
            p.set(x,3,3,'blue_wool' if x%2 else 'light_gray_wool')
            p.set(x,2,3,UMBER if x%2 else BLUE)
        p.line(-5,1,5,-2,5,stair('spruce','north'))
        p.line(-5,1,7,-2,7,OAK)
        p.set(-4,2,7,'white_carpet')
        p.set(-2,2,7,slab('spruce'))
        p.line(-5,1,8,-2,8,stair('dark_oak','south'))
        p.line(-6,2,-2,-4,-2,KNOT)


def feast(p):
    # The two front benches carry shared dishes and alternating cloth runners,
    # with a serving rail in each aisle beyond the nave's posts.
    for s in SIDES:
        for z in (12,20):
            for k in (-2,-1,1,2):
                p.set(4*s,1,z+k,TIE if k%2 else OAK)
                p.set(4*s,2,z+k,slab('birch') if k%2 else 'blue_carpet')
            p.line(3*s,1,z-2,3*s,z+2,'light_gray_carpet')
        p.line(6*s,1,17,6*s,23,'blue_carpet')
        p.line(7*s,1,17,7*s,23,'light_blue_carpet')
        p.line(9*s,1,23,13*s,23,TIE)
        p.set(10*s,2,23,slab('spruce'))
        p.set(11*s,2,23,'white_carpet')
        p.set(12*s,2,23,slab('birch'))
        p.line(9*s,4,23,13*s,23,TIE)
        p.post(9*s,23,1,4,STAVE)
        p.post(13*s,23,1,4,STAVE)

def audience(p):
    """Raised fir pattern behind the chair, well beyond the open council floor."""
    for s in SIDES:
        p.line(3*s,1,-10,5*s,-10,KNOT)
        p.post(5*s,-10,2,4,STAVE)
        p.post(4*s,-10,2,4,'blue_wool')
        p.post(3*s,-10,2,4,'light_blue_wool')
        p.set(4*s,3,-10,END)
        p.set(2*s,3,-10,CHALK)
        p.set(s,4,-10,BLUE)
        p.line(2*s,4,-9,5*s,-9,TIE)
        p.set(5*s,3,-9,stair('dark_oak','north',True))
        p.set(4*s,2,-9,lamp(False))
        p.set(4*s,1,-9,ASHLAR)
        p.set(6*s,1,-6,BOARD)
        p.set(6*s,2,-6,'white_carpet')
        p.set(6*s,1,-4,BOARD)
        p.set(6*s,2,-4,'light_blue_carpet')
