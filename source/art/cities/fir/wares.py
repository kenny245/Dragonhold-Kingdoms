"""The working side of the winter shops. All positions are inside the room's own frame.
The common sales point at (-3,1,2) and the approach along z=3 are deliberately untouched.
"""
from marches import bark, front, lamp, slab, stair
from .frames import ASHLAR, CHALK, KNOT, OAK, STONE, pendulum
from .timber import BLUE, BOARD, FACING, RAIL, SIDES, SILL, STAVE, TIE

END=bark('stripped_birch','z')
SAND='smooth_sandstone'
UMBER='brown_terracotta'
RUST='red_terracotta'
HONEY='yellow_terracotta'
INK='polished_deepslate'
IVORY='white_terracotta'


def drawer(facing='south'):
    return front('spruce_trapdoor',facing,'open=true')


def strut(p,x,z,h=4):
    p.post(x,z,1,h,STAVE)
    p.set(x,1,z,bark('stripped_dark_oak'))


def till(p,left,right,trim):
    # Fit the flanks of the original counter. The stone itself remains clickable.
    p.set(-4,1,2,left)
    p.set(-2,1,2,right)
    p.line(-5,0,4,-2,4,trim)
    p.set(-1,0,4,left)
    p.set(-5,0,5,left)


def sample(p,material):
    """Raise the counter lamp onto the beam behind it. Keep the sales top bare."""
    p.set(-4,2,2,material)
    p.set(-4,4,1,STAVE)
    pendulum(p,-4,1,4)


def cubbies(p,x,z,n,material,y=1):
    """End-grain bundles and fitted drawers in a timber case, front facing south."""
    p.line(x,y,z,x+n-1,z,OAK)
    p.line(x,y+3,z,x+n-1,z,TIE)
    for i in range(n):
        p.set(x+i,y+1,z,material[i%len(material)])
        p.set(x+i,y+2,z,material[(i+2)%len(material)] if i%2 else FACING)
    for i in (x,x+n-1):
        p.post(i,z,y,y+3,STAVE)


def accounts(p,x,z,n,colour,y=1):
    """An inked ledger between two sheaves. No lectern or inventory."""
    p.line(x,y,z,x+n-1,z,TIE)
    p.set(x,y+1,z,slab('birch'))
    p.set(x+n-1,y+1,z,slab('spruce'))
    for i in range(1,n-1):
        p.set(x+i,y+1,z,colour+'_carpet' if i%3==2 else 'white_carpet')


def smithy(p):
    till(p,INK,'bricks','polished_basalt axis=y')
    sample(p,slab('polished_deepslate'))
    # Dark stamped blanks and hot-coloured strips behind the sales point.
    p.fill(-7,1,-2,-3,4,-2,'bricks')
    for x in (-7,-3):
        strut(p,x,-2)
    p.line(-6,1,-2,-4,-2,INK)
    p.line(-6,4,-2,-4,-2,TIE)
    for x in (-6,-5,-4):
        p.set(x,2,-2,ASHLAR)
        p.set(x,3,-2,INK if x!=-5 else 'orange_terracotta')
        p.set(x,3,-1,stair('polished_deepslate','north',True))
    # A low masonry hearth under a tapering hood. The light is behind amber glass.
    p.fill(-7,1,5,-6,1,9,INK)
    p.line(-5,1,5,-5,9,slab('stone_brick',True))
    for z in (5,9):
        p.post(-6,z,1,4,'bricks')
        p.set(-5,2,z,stair('stone_brick','west'))
    for z in (6,7,8):
        p.set(-7,2,z,lamp(False) if z==7 else RUST)
        p.set(-6,2,z,'orange_stained_glass')
        p.set(-5,2,z,'iron_bars')
    p.line(-7,3,5,-6,9,'bricks')
    p.line(-5,3,5,-5,9,stair('stone_brick','west',True))
    p.line(-7,4,6,-6,8,STONE)
    p.line(-6,5,6,-6,8,stair('polished_deepslate','west'))
    p.post(-7,7,5,7,INK)
    p.line(-4,0,5,-4,9,ASHLAR)
    p.line(-3,0,5,-3,9,'andesite')
    # A filing frame and suspended mill teeth opposite the glowing recess.
    for x in (3,6):
        strut(p,x,5)
        p.line(x,4,4,x,6,SILL)
    p.line(3,4,5,6,5,TIE)
    p.line(4,3,5,5,5,'iron_bars')
    p.set(4,2,5,stair('polished_deepslate','east',True))
    p.set(5,2,5,stair('polished_deepslate','west',True))
    p.line(3,1,6,6,6,bark('stripped_spruce','x'))
    p.set(3,2,6,slab('polished_andesite'))
    p.set(6,2,6,slab('polished_andesite'))
    for z in (-6,-4):
        p.post(6,z,1,3,'bricks')
        p.set(5,3,z,stair('polished_deepslate','east',True))
    p.line(6,4,-6,6,-4,INK)
    p.set(6,3,-5,KNOT)
    p.set(5,1,-5,slab('stone_brick',True))


def amber(p):
    till(p,'chiseled_sandstone',HONEY,'orange_terracotta')
    sample(p,'orange_stained_glass')
    p.set(-4,3,2,slab('smooth_sandstone'))
    # A stepped lozenge on the back wall and a pair of shallow glass side cases.
    for x in range(-5,-2):
        for y in range(1,5):
            distance=abs(x+4)+abs(y-3)
            p.set(x,y,-2,(HONEY if not distance else SAND if distance==1 else 'cyan_terracotta'))
    p.line(-5,4,-1,-3,-1,slab('smooth_sandstone',True))
    for x in (-5,-3):
        p.set(x,3,-1,stair('smooth_sandstone','north',True))
    # The amber rail is offset from the service block. Both faces can be viewed.
    p.line(-4,1,5,-4,10,SAND)
    p.line(-4,4,5,-4,10,SILL)
    for z in (5,10):
        p.post(-4,z,1,4,'cut_sandstone')
        p.set(-4,2,z,'chiseled_sandstone')
        p.set(-3,4,z,stair('smooth_sandstone','west',True))
    for z,glass in enumerate(('orange','yellow','white','orange'),6):
        p.set(-4,2,z,glass+'_stained_glass')
        p.set(-4,3,z,'orange_stained_glass_pane' if z%2 else 'yellow_stained_glass_pane')
        p.set(-4,1,z,stair('smooth_sandstone','west',True))
    p.set(-5,1,7,SAND)
    p.set(-5,2,7,lamp(False))
    p.set(-5,1,9,SAND)
    p.set(-5,2,9,lamp(False))
    p.line(-2,0,5,-2,10,'white_terracotta')
    # A blue and amber suspension over the sample tables, tied to the roof truss.
    p.line(2,5,3,2,9,SILL)
    p.line(2,5,3,6,3,TIE)
    for z in (3,7):
        p.line(2,4,z,4,z,TIE)
        p.post(3,z,4,5,'chiseled_sandstone')
        p.set(3,3,z,'yellow_stained_glass')
        p.set(2,2,z,'orange_stained_glass')
        p.set(3,1,z,HONEY)
    for z in range(5,11):
        p.set(1,0,z,'cyan_terracotta' if z%2 else 'white_terracotta')


def carving(p):
    till(p,END,BLUE,'stripped_spruce_log axis=x')
    sample(p,stair('dark_prismarine','north'))
    # A half-scale portal on two low horse stands. Burls in the rail echo the
    # exposed ends in the winter hall, with a separate uncarved length below.
    for z in (4,8):
        strut(p,-5,z)
        p.set(-4,1,z,stair('spruce','west'))
        p.set(-6,1,z,stair('spruce','east'))
        p.set(-5,2,z,CHALK)
    p.line(-5,4,4,-5,8,SILL)
    p.set(-5,3,5,stair('spruce','north',True))
    p.set(-5,3,7,stair('spruce','south',True))
    p.set(-5,4,6,BLUE)
    p.set(-5,3,6,CHALK)
    p.line(-5,1,5,-5,7,bark('stripped_spruce','z'))
    for z in (4,6,8):
        p.set(-4,4,z,stair('dark_prismarine','west'))
    for x in (2,5):
        strut(p,x,-3)
        p.set(x,3,-4,stair('spruce','south',True))
    p.line(2,4,-3,5,-3,TIE)
    p.set(3,3,-3,END)
    p.set(4,3,-3,BLUE)
    p.set(3,2,-3,BLUE)
    p.set(4,2,-3,END)
    # The joinery display is a series of fitted ends, not a timber stockpile.
    for x in range(-7,-2):
        p.set(x,1,-2,BLUE if x%2 else END)
        p.set(x,2,-2,END if x%2 else FACING)
        p.set(x,3,-2,BLUE if x%2 else END)
        p.set(x,4,-2,TIE)
    for x in (-7,-4):
        p.set(x,3,-1,stair('dark_oak','north',True))
    p.line(-7,4,-1,-4,-1,TIE)
    for x in (2,5):
        p.post(x,9,2,4,STAVE)
        p.set(x,3,8,stair('spruce','south',True))
    p.line(2,4,9,5,9,TIE)
    p.line(2,3,7,5,7,stair('dark_prismarine','south'))
    p.line(2,3,8,5,8,BOARD)
    p.line(2,4,8,5,8,stair('dark_prismarine','south'))
    p.line(1,0,6,1,10,bark('stripped_spruce','z'))


def exchange(p):
    till(p,'chiseled_stone_bricks',SAND,'light_gray_terracotta')
    sample(p,slab('smooth_sandstone'))
    # Balance bar and two shallow pans suspended from a stone frame.
    for x in (-6,-3):
        p.post(x,-2,1,4,ASHLAR)
    p.fill(-5,1,-2,-4,4,-2,'yellow_terracotta')
    p.line(-6,4,-1,-3,-1,TIE)
    for x in (-6,-4):
        p.set(x,3,-1,RAIL)
        p.set(x,2,-1,slab('smooth_sandstone'))
    p.set(-5,3,-1,stair('dark_oak','north',True))
    # Low chequered counting slab with a single recessed edge for the customer.
    p.line(-6,1,4,-6,7,ASHLAR)
    for z in (4,6):
        p.set(-6,2,z,slab('smooth_sandstone'))
        p.set(-6,2,z+1,slab('polished_andesite'))
    p.line(-5,4,6,-3,6,TIE)
    p.post(-5,6,2,4,STAVE)
    p.post(-3,6,2,4,STAVE)
    p.set(-4,3,6,'yellow_stained_glass')
    p.set(-4,4,6,KNOT)
    for z in (2,4,6):
        p.set(2,1,z,stair('dark_oak','east'))
        p.line(3,1,z,4,z,slab('smooth_sandstone',True))


def guild(p):
    till(p,bark('stripped_spruce'),KNOT,'brown_terracotta')
    cubbies(p,-7,-2,5,(END,UMBER,END,BLUE))
    p.line(-6,4,-1,-3,-1,slab('spruce',True))
    # Bills folded over the sloping catch of the freight desk and tied bundles.
    accounts(p,-7,5,4,'blue')
    p.line(-7,1,7,-4,7,stair('dark_oak','south'))
    for x in (-7,-4):
        p.set(x,1,4,STAVE)
        p.post(x,4,2,4,RAIL)
    p.line(-7,4,4,-4,4,TIE)
    p.line(-6,3,4,-5,4,'white_wool')
    p.set(-6,3,4,'light_blue_wool')
    for z in (5,8):
        p.set(-8,2,z,END)
        p.set(-8,3,z,UMBER)
    p.line(-8,3,6,-8,7,'hay_block')
    p.line(-8,2,6,-8,7,bark('stripped_spruce','z'))


def bookshop(p):
    till(p,END,OAK,'light_blue_terracotta')
    sample(p,'white_carpet')
    # Open and rolled charts flank a wall map of the road along the timber islands.
    for x,row in enumerate(('bsls','wlls','wlss','wsls','bbsl')):
        for y,ink in enumerate(row):
            p.set(x-7,4-y,-2,{'b':BLUE,'s':SAND,'w':'light_blue_terracotta','l':'green_terracotta'}[ink])
    p.line(-7,4,-1,-3,-1,TIE)
    p.set(-7,3,-1,stair('spruce','north',True))
    p.set(-3,3,-1,stair('spruce','north',True))
    cubbies(p,-7,7,5,(END,END,BLUE,'stripped_spruce_log axis=z'))
    accounts(p,-6,6,4,'light_blue')
    p.set(-4,1,5,stair('dark_oak','north'))
    p.line(-7,1,4,-6,4,'bookshelf')
    # Reuse existing bookshelves from the rear bank at the front.
    p.set(2,3,-8,BOARD)
    p.set(6,3,-8,BOARD)
    p.set(-6,2,4,slab('birch'))

def inn(p):
    till(p,'bricks',END,'red_terracotta')
    sample(p,'red_carpet')
    # Keys and folded blankets behind the host, a curtained guest-room window opposite.
    cubbies(p,-7,-2,5,(UMBER,'white_wool','light_blue_wool',END))
    p.line(-7,4,-1,-3,-1,TIE)
    for x in (-7,-5,-3):
        p.set(x,3,-1,RAIL)
        p.set(x,2,-1,drawer())
    p.set(-5,2,-1,slab('birch',True))
    p.fill(2,2,2,5,3,2,'light_blue_stained_glass')
    p.line(2,4,2,5,2,TIE)
    for x in (2,5):
        p.post(x,2,2,3,'blue_wool')
        p.set(x,1,2,END)
    # A screened stone warming bench. Its amber light is the existing hand lamp.
    p.fill(-10,1,3,-9,1,6,STONE)
    for z in (3,6):
        p.post(-9,z,1,4,'bricks')
        p.set(-8,3,z,stair('stone_brick','west',True))
    p.line(-9,3,3,-9,6,ASHLAR)
    p.line(-9,4,3,-9,6,STONE)
    for z in (4,5):
        p.set(-10,2,z,lamp(False) if z==5 else RUST)
        p.set(-9,2,z,'orange_stained_glass')
        p.set(-8,1,z,stair('stone_brick','west'))
    # Two full table settings, with a cupboard above the serving end of the hall.
    for s in SIDES:
        for x in range(3,9):
            p.set(s*x,0,7,'brown_terracotta')
            if x==6:
                continue
            p.set(s*x,2,6,('white_carpet' if x%2 else 'red_carpet'))
        for x in (4,8):
            p.set(s*x,1,5,stair('spruce','north'))
        p.line(3*s,4,6,8*s,6,bark('stripped_spruce','x'))
        p.set(4*s,3,6,slab('dark_oak',True))
        p.set(7*s,3,6,slab('dark_oak',True))
    p.line(-7,1,9,-4,9,'light_gray_carpet')
    p.line(-7,1,10,-4,10,'blue_carpet')
    # Each bunk gets a folded cover, a pillow and a backboard rather than an extra bed.
    for x,colour in zip((4,7,10),('blue','cyan','light_blue')):
        p.set(x,6,-9,END)
        p.set(x,7,-9,'white_carpet')
        p.line(x,7,-8,x,-7,colour+'_carpet')
        p.set(x,6,-6,colour+'_wool')
        p.set(x,8,-9,slab('spruce',True))
        p.set(x-1,8,-9,slab('spruce',True))
    for x,c in ((2,'blue'),(5,'light_blue'),(8,'blue')):
        p.post(x,-5,6,9,STAVE)
        p.set(x,8,-5,c+'_wool')
        p.set(x,7,-5,END)
        p.line(x,9,-5,x+2,-5,TIE)
        p.set(x+1,9,-5,IVORY)
        p.line(x+1,6,-4,x+2,-4,c+'_carpet')
    p.line(2,6,-3,7,-3,'light_gray_carpet')
    p.line(-5,6,5,-2,5,stair('dark_oak','north'))
    accounts(p,-5,6,4,'blue',6)
    p.line(-4,6,8,-2,8,stair('spruce','south'))


def stable(p):
    till(p,bark('stripped_dark_oak'),END,UMBER)
    p.set(-4,2,2,None)
    p.set(-2,2,2,lamp(False))
    # Saddle trees on the left, narrow tack pegs along the clerk's wall.
    for x in (-7,-5,-3):
        p.set(x,1,-2,OAK)
        p.set(x,2,-2,UMBER)
        p.set(x,3,-2,END)
        p.set(x,3,-1,stair('spruce','north',True))
    p.line(-7,4,-1,-3,-1,TIE)
    for x in (-7,-5):
        p.set(x,1,6,STAVE)
        p.set(x,2,6,'brown_wool')
        p.set(x,2,5,stair('spruce','south'))
        p.set(x,2,7,stair('dark_oak','north'))
        p.set(x,3,6,'red_carpet' if x==-7 else 'light_gray_carpet')
        p.line(x,0,4,x,7,'coarse_dirt')
    p.post(-9,5,1,4,STAVE)
    p.post(-9,8,1,4,STAVE)
    p.line(-9,4,5,-9,8,SILL)
    for z in (6,7):
        p.set(-9,3,z,RAIL)
        p.set(-9,2,z,drawer('east'))
    # A hay feeding rack and different coloured numnahs on each stall partition.
    for z,colour in zip((-8,-4,0,4,8),('brown','white','blue','light_blue','red')):
        p.line(8,2,z,9,z,colour+'_wool')
        p.line(8,3,z,9,z,slab('spruce'))
        p.set(10,2,z+1,stair('spruce','east'))
        p.set(8,1,z+1,'hay_block')
        p.set(8,0,z+1,'coarse_dirt')
    p.line(-6,1,8,-4,9,'hay_block')
    p.set(-5,2,9,bark('stripped_spruce','x'))

def winter_market(p):
    """Low produce bins behind the market rail. The marked block is at x=-5,z=23."""
    for z in (22,24):
        p.set(-5,1,z,OAK)
        p.set(-5,2,z,slab('birch'))
    p.set(-8,1,25,BOARD)
    p.set(-6,1,25,BOARD)
    p.set(-8,2,25,'pumpkin')
    p.set(-6,2,25,'melon')
    p.line(-9,3,25,-7,25,slab('spruce',True))
    p.line(-9,4,25,-6,25,TIE)
    p.post(-9,25,1,4,STAVE)
    p.set(-6,4,25,END)
    p.line(-9,1,22,-9,23,bark('stripped_spruce','z'))
    p.set(-9,2,22,'white_wool')
    p.set(-9,2,23,'hay_block')
    for z in (19,21,25):
        p.set(-5,4,z,stair('dark_oak','west',True))
