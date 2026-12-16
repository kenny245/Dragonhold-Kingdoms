"""Gardens and the shaded service spaces between inhabited courtyards.

The hillside planting is drawn on the actual stepped surface, before roads.
The low courts are freestanding, with openings toward the neighbouring trades.
"""
from marches import bark, lamp, slab, step
from .courts import EARTH, RUST, SEAL, LIME, CUT, TILE, PAVE, TIMBER, rim
from .fabric import (POST, BEAM, light, bench, sitting,
                     canopy, palm, screen, portico)
from .streets import grade, pool


def olive(p,x,z,h,turn):
    """Small, branching trees on slopes. No flat tree pads on the outer rim."""
    with p.here(x,h,z,turn):
        height=4+(x+z)%3
        p.set(0,0,0,'grass_block')
        p.post(0,0,1,height,bark('acacia'))
        p.line(0,height-1,0,2,0,bark('acacia','x'))
        p.post(2,0,height-1,height,bark('acacia'))
        p.line(-1,height,0,0,0,bark('acacia','x'))
        for a,b,r,y in ((-1,0,2,height+1),(2,0,1,height+1),(1,-1,1,height+2)):
            for u in range(a-r,a+r+1):
                for v in range(b-r,b+r+1):
                    if (u-a)**2+(v-b)**2 > r*r+1:
                        continue
                    leaf = ('azalea' if (x-u+z+v)%3 else 'flowering_azalea')
                    p.set(u,y,v,leaf+'_leaves persistent=true distance=1')
        p.set(-2,height,0,p.leaves)
        p.set(2,height,-1,p.leaves)


def terrace_garden(p,w,d,fruit):
    """Inward-facing orchard walls. Its lower bed is split by a closed rill."""
    p.line(-w,0,-d,w,d,'grass_block')
    rim(p,-w,-d,w,d,0,CUT)
    for b in (-d,d):
        for a in range(-w,w+1):
            if abs(a)>2:
                p.set(a,1,b,RUST if b<0 else slab(PAVE))
    for a in (-w,w):
        p.line(a,1,-d,a,d,EARTH)
        for b in (-d,0,d):
            p.set(a,2,b,CUT)
            p.set(a,3,b,lamp(False))
    for a in (4-w,w-4):
        palm(p,a,-2,7 if a>0 else 6,fruit=fruit if a>0 else not fruit)
        for b in (3,4):
            p.line(a-2,0,b,a+2,b,'grass_block')
            p.set(a+1,1,b,'flowering_azalea' if b==3 else 'azalea')
            p.set(a-1,1,b,'melon' if b==3 else 'pumpkin')
    pool(p,2-w,1,w-2,1)
    p.line(-2,0,-d,2,d,PAVE)
    p.line(1-w,0,0,w-1,0,TILE)
    for a in (-2,2):
        light(p,a,2)


def high_gardens(p):
    # The wings stay low. Trees follow the shoulder instead of a rectangular
    # perimeter, and no block at the edge rests on air or a column of leaves.
    a,b,c,r=p.o
    heights={step(x-a,z-c,-r):y-b for x,y,z in p.cells if y>b}
    for i,(x,z) in enumerate((
            (-151,-48),(-155,-64),(-145,-81),(-132,-88),(-129,-95),
            (-137,-116),(-123,-103),(-121,-119),(-114,-125),(-105,-139),
            (-92,-145),(-82,-137),(-72,-148),(-62,-159),(-65,-179),
            (-57,-167),(-48,-202),(-61,-215),(-52,-230),(-35,-252),
            (-22,-260),(-8,-275),(11,-273),(38,-271),(55,-267),(62,-257),
            (70,-258),(83,-239),(91,-233),(97,-210),(86,-201),(102,-190),
            (121,-191),(127,-177),(120,-153),(131,-147),(120,-125),
            (129,-100),(116,-94),(124,-83),(113,-64),(120,-52),
            (94,-45),(98,-62),(32,-49),(21,-66),(47,-63),
            (-67,-127),(-91,-86),(-80,-89),(-49,-89),(-53,-99),
            (12,-118),(4,-119),(66,-90),(74,-99),(91,-94))):
        if all((x+a,z+b) in heights for a in range(-3,4) for b in range(-3,4)):
            olive(p,x,z,heights[x,z],i%4)
    # Follow staggered ledges of the rising ground. The retaining lip drops
    # away where a stair, low channel or lookout crosses the planting bed.
    for i,(x,X,z) in enumerate((
            (-128,-105,-84),(-116,-94,-89),(-103,-80,-95),(-96,-85,-101),
            (-64,-47,-97),(-61,-47,-94),(-20,2,-84),(-12,8,-88),(-16,13,-93),
            (-8,20,-98),(28,49,-90),(32,52,-95),(47,61,-101),
            (-54,-27,-142),(-45,-15,-147),(-35,-19,-150),(44,62,-138),
            (57,77,-142),(64,94,-147),(-28,-12,-185),(-36,-16,-190),
            (41,61,-186),(47,64,-181),(69,88,-39),(-116,-90,-37))):
        for a in range(x,X+1):
            h=heights.get((a,z))
            if h is None:
                continue
            p.set(a,h,z,CUT if i%3 else TILE)
            if a in (x,X):
                light(p,a,z,h)
            else:
                p.set(a,h+1,z,slab(PAVE if i%3 else TILE))
            rear = heights.get((a,z-1))
            if rear is None:
                continue
            p.set(a,rear,z-1,'grass_block')
            if (a+2*i)%5!=0:
                p.set(a,rear+1,z-1,('flowering_azalea','azalea','grass','azalea')[(a+i)%4])
    for x,z,w,fruit in ((-93,-122,14,True),(76,-122,15,False),(89,-158,10,True)):
        with p.here(x,grade(p.variant,z),z):
            terrace_garden(p,w,7,fruit)
    with p.here(-92,grade(p.variant,-108),-108):
        p.line(-17,0,-3,23,3,CUT)
        p.line(-1,0,-7,1,3,PAVE)
        portico(p,-15,-5,0,2,-3,5)
        bench(p,-10,-2,0,2,'fruit')
    for x,z in ((-31,-160),(93,-125),(68,-166),(-25,-227),(66,-230),
                (9,-129),(95,-55),(8,-49),(26,-54)):
        with p.here(x,grade(p.variant,z),z):
            palm(p,0,0,7,fruit=(x%2==0))
    light(p,-33,-168,grade(p.variant,-168))
    # A shallow terrace around the top of the return stair, with a framed
    # outlook over the working court below.
    with p.here(95,grade(p.variant,-171),-166):
        portico(p,-9,8,0,1,-3,5,material=RUST)
        bench(p,-4,-2,0,2,'jars')
        light(p,6,0)


def wall(p,a,b,z,y=4):
    p.line(a,0,z,b,z,CUT)
    for x in range(a,b+1):
        rib = (x-a)%6==0 or x==b
        h=y+int(rib)
        p.post(x,z,1,h,RUST if rib else EARTH)
        p.set(x,h,z,CUT)
        if not rib and y>3:
            p.set(x,y-1,z,LIME if x%2 else SEAL)
            if x%3:
                p.set(x,2,z,None)
        elif rib and x%2==0:
            p.set(x,h+1,z,lamp(False))


def washing_lines(p,shade):
    """The cloth hangs at alternating lengths, with a clear alley underneath."""
    p.line(-9,0,-6,9,6,CUT)
    for x in (-8,0,8):
        for z in (-5,5):
            p.post(x,z,1,7,POST)
            p.set(x,1,z,EARTH)
            p.set(x,8,z,lamp(False))
        p.line(x,7,-5,x,5,bark(TIMBER,'z'))
    for n,z in enumerate((-4,0,4)):
        p.line(-8,7,z,8,z,BEAM)
        for x in (-7,-3,1,5):
            p.line(x,6,z,x+2,z,shade[n]+'_wool')
            p.line(x,5,z,x+1,z,shade[n]+'_wool')
            p.set(x,4,z,'white_wool')
    for x in (-6,6):
        p.set(x,1,2,'water_cauldron level=3')
        p.set(x,1,-2,'water_cauldron level=2')


def stable_court(p):
    """Inward-staggered rest stops between the caravanserai and outer gate."""
    p.line(23,0,190,69,226,CUT)
    p.line(38,0,183,44,231,PAVE)
    p.line(18,0,202,78,206,PAVE)
    with p.here(34,0,212):
        wall(p,-11,2,13)
        wall(p,14,35,13)
        wall(p,-11,1,-22,5)
        wall(p,15,35,-22,5)
    with p.here(32,0,216,2):
        portico(p,-5,7,0,5,-5,6)
        p.fill(-4,1,-4,-2,2,-3,'hay_block')
        bench(p,2,-3,0,2,'jars')
        sitting(p,0,0)
    with p.here(55,0,216):
        terrace_garden(p,11,6,False)
    for x in (29,52,64):
        palm(p,x,197,8,fruit=x==29)
        light(p,x-3,200)
    for x in (27,58):
        with p.here(x,0,208):
            p.line(-3,0,-1,3,1,EARTH)
            p.line(-3,1,-1,3,-1,CUT)
            for a in (-2,0,2):
                p.set(a,2,-1,'water_cauldron level=3')


def low_gardens(p):
    stable_court(p)
    # Dyed cloth and date presses occupy the middle distance after the bend.
    p.line(-24,0,134,26,173,CUT)
    p.line(-14,0,134,-10,177,PAVE)
    with p.here(8,0,160):
        washing_lines(p,('red','yellow','orange'))
    with p.here(4,0,144):
        pool(p,-11,-2,12,2)
        for x in (-10,-6,6,10):
            light(p,x,3)
    for x,z in ((-19,140),(-19,165),(22,151),(23,167),(-7,167)):
        palm(p,x,z,7,fruit=x==23)
    wall(p,-6,17,171)
    with p.here(-95,0,217):
        terrace_garden(p,17,8,False)
    # Almond press behind the dyers' wall, overlooking a smaller irrigated bed.
    p.line(-169,0,42,-123,104,'sandstone' if p.variant=='A' else 'coarse_dirt')
    with p.here(-154,0,84):
        terrace_garden(p,11,7,True)
    with p.here(-155,0,57):
        washing_lines(p,('yellow','pink','red'))
        wall(p,-12,7,-8)
    for x,z in ((-132,57),(-128,78),(-134,95),(-156,101),(-161,69),(-127,43)):
        palm(p,x,z,7,fruit=x%3==0)
    # An offset textile hall opens out toward the rear of the guesthouse.
    p.line(36,0,76,131,93,CUT)
    with p.here(53,0,85):
        washing_lines(p,('orange','red','red'))
    with p.here(106,0,84):
        portico(p,-17,19,0,5,-4,6,RUST)
        wall(p,-17,19,-5)
        for x in (-14,-8,6,15):
            bench(p,x,-3,0,1,'cloth')
        sitting(p,0,0)
    for x,z in ((39,82),(69,88),(84,85),(133,82)):
        palm(p,x,z,7)
    # Looking in from the east, shade first, then the clock through the gap.
    p.line(-25,0,-28,103,-11,CUT)
    p.line(116,0,-25,209,-11,'sandstone' if p.variant=='A' else 'coarse_dirt')
    with p.here(7,0,-20):
        terrace_garden(p,16,7,True)
    with p.here(51,0,-20):
        portico(p,-17,17,0,5,-6,7)
        wall(p,-17,16,-7,5)
        for a in (-12,11):
            bench(p,a,-4,0,2,'books')
        bench(p,0,-3,0,3,'glass')
    for x,z in ((-19,-18),(78,-15),(96,-21),(119,-16),(136,-18),(166,-20),(194,-17)):
        palm(p,x,z,8,fruit=x%2==0)
        light(p,x+3,z+3)
    with p.here(152,0,-17):
        canopy(p,7,4,6,'orange')
        screen(p,-7,7,1,-4,RUST)
        bench(p,0,-3,0,4,'jars')
    for x,z in ((-138,60),(-40,185),(25,69),(30,80),(49,40),(75,80),(168,74)):
        light(p,x,z)
    for x in (178,201):
        p.fill(x,1,-20,x+3,2,-18,'clay')
        p.line(x+1,3,-20,x+2,-18,EARTH)
        light(p,x,-17)
