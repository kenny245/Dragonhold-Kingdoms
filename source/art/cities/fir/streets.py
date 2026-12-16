"""The winter road, lifted gate walk, west porch and the dry eastern drain."""
from marches import bark, lamp, stair
from .frames import ASHLAR, KNOT, STONE, pendulum, pier, site
from .timber import BLUE, BOARD, FACING, RAIL, SIDES, SILL, STAVE, TIE, level, roof, winter_road

# x, north, south, half-width. A one-block verge lies outside the clear passage.
LONGITUDINAL = (
    (-32,-274,42,3), (-87,-244,42,3), (-122,-140,42,2), (-151,-58,42,2),
    (-52,-140,42,2), (32,-58,42,3), (80,-90,42,3),
    (-20,42,137,2), (-34,62,137,1), (-59,62,137,1), (-88,62,137,2),
    (-130,42,62,2), (88,42,230,3), (-65,137,230,2),
    (-61,230,272,2), (44,-103,-90,3),
)
# z, west, east, half-width.
TRANSVERSE = (
    (42,-178,144,3), (62,-130,88,2), (101,-88,88,2), (137,-88,88,3),
    (153,-65,88,2), (185,-65,0,2), (194,0,45,2),
    (230,-65,88,3), (272,-61,0,2), (253,0,23,2),
    (-18,-151,-32,2), (-58,-151,37,3), (-98,-122,-32,2),
    (-140,-122,-32,2), (-90,-32,129,3), (-4,32,144,3),
    (-59,80,98,2), (-24,80,110,2), (18,80,105,2), (8,18,32,2),
    (-17,18,32,1), (-183,-105,22,2), (-212,-87,-32,2), (-236,-98,-32,3),
    (-244,-32,-19,2), (-253,-75,-32,2), (-269,-90,-32,2),
)


def walk(p,x,z,a,b,r=1):
    """Lay the crossfall and real stair treads in sloping streets only."""
    assert x==a or z==b
    for t in range(min(z,b)-(z==b)*r,max(z,b)+(z==b)*r+1):
        h=level(p.variant,t)
        rise=h>level(p.variant,t+1)
        for u in range(min(x,a)-(x==a)*r,max(x,a)+(x==a)*r+1):
            if rise:
                p.set(u,h-1,t,STONE)
                p.set(u,h,t,stair('stone_brick','north'))
            else:
                p.set(u,h,t,ASHLAR if (u%11==0 if z==b else t%11==0) else STONE)


def streets(p):
    for x,n,s,r in LONGITUDINAL:
        walk(p,x,n,x,s,r+1)
        for edge in (x-r-1,x+r+1):
            for z in range(n,s+1):
                h=level(p.variant,z)
                if h==level(p.variant,z+1):
                    p.set(edge,h,z,SILL)
    for z,w,e,r in TRANSVERSE:
        walk(p,w,z,e,z,r+1)
        for edge in (z-r-1,z+r+1):
            h=level(p.variant,edge)
            if h==level(p.variant,edge+1):
                p.line(w,h,edge,e,edge,TIE)
    winter_road(p,277,28)
    # Short hand-drawn connections. Every path actually enters a door or a yard.
    for x,n,s,r in ((-106,27,42,2),(-70,25,42,2),(-106,-58,-52,2),(-70,-58,-50,2),
                    (-68,-107,-98,2),(60,-49,-28,2),(-32,230,239,3),(68,230,237,2),
                    (-48,-194,-183,2),(-69,-191,-183,2),(20,62,101,2),(46,62,101,2),
                    (71,62,101,2),(24,101,137,2),(65,101,137,3),(-14,-246,-226,2),
                    (-87,-269,-261,2),(-104,-269,-236,2),(-151,-58,-30,2)):
        walk(p,x,n,x,s,r)
    for z,w,e,r in ((11,-133,-122,2),(-38,-133,-122,2),(-89,-97,-87,2),(-119,-96,-87,2),
                    (-154,-87,-80,2),(121,-37,-29,2),(124,-37,-20,1),(84,-39,-30,1),
                    (87,-40,-20,1),(83,-64,-58,2),(114,-75,-59,1),(-30,-52,-32,1),
                    (-36,32,38,2),(-18,-32,-19,2),(26,32,39,2),(123,76,88,2),
                    (-247,-104,-99,2),(-210,-32,-10,2),(-183,-14,0,2)):
        walk(p,w,z,e,z,r)
    # The stage waiting yard, entrance court and the two upper stair landings.
    for x,z,a,b in ((-25,155,25,175),(-18,35,18,45),(-38,132,-6,143),
                    (-76,-240,-65,-235),(-96,-246,-76,-235),(35,-97,53,-88),
                    (73,-64,95,-51),(-40,-275,-25,-265),(-24,-215,-7,-183)):
        for k in range(z,b+1):
            walk(p,x,k,a,k,0)
    for key,x,z,area in (('south_road',0,277,'fir_logging'),('fork',0,137,'winter_arcade'),
                         ('west_road',-178,42,'longhouses'),('north_road',-32,-274,'resin_depot'),
                         ('yard_turn',32,8,'timber_yard'),('hall_turn',0,42,'winter_hall'),
                         ('pine_lane',-87,-98,'longhouses')):
        p.mark('road',key,(x,level(p.variant,z)+1,z),'cart',district=area)


def south_gate(p, district='winter_relay'):
    """Two stair houses support a continuous lookout across a freight entrance."""
    p.line(-25,0,-8,25,8,STONE)
    p.line(-4,0,-8,4,8,ASHLAR)
    for s in SIDES:
        with p.here(s*14,0,0):
            p.line(-8,0,-7,8,7,BOARD)
            for t in SIDES:
                p.fill(t*8,1,-7,t*8,14,7,STONE)
                p.fill(-8,1,t*7,8,14,t*7,STONE)
                p.line(t*8,8,-7,t*8,7,SILL)
                p.line(-8,8,t*7,8,t*7,TIE)
                for x in range(-6,7,4):
                    for y in (3,10):
                        p.fill(x,y,t*7,x+1,y+2,t*7,p.pane)
                        p.set(x,y-1,t*7,KNOT)
                for x in (-8,-4,0,4,8):
                    pier(p,x,t*7,14)
                    p.set(x,12,t*7,BLUE)
                    p.set(x,6,t*8,TIE)
                    pendulum(p,x,t*8,6,2)
                for z in (-6,-3,3,6):
                    p.post(t*8,z,9,13,FACING)
                    p.post(t*8,z,10,12,p.pane)
                p.line(-8,14,t*7,8,t*7,TIE)
                p.line(t*8,14,-8,t*8,8,SILL)
                for x in range(-8,9):
                    p.post(x,t*7,15,16+8-abs(x),FACING if x%3 else STAVE)
                    if abs(x)<4:
                        p.post(x,t*7,16,19,p.pane if x else STAVE)
            roof(p,10,0,15,8)
            p.line(-7,8,-6,7,6,BOARD)
            p.fill(-8*s,1,-2,-8*s,5,2,None)
            p.fill(-8*s,9,-3,-8*s,12,3,None)
            p.line(-8,14,0,8,0,TIE)
            pendulum(p,0,0,14,3)
            for z in (-5,5):
                p.line(-6,8,z,6,z,TIE)
                pendulum(p,0,z,8,4)
                p.line(-4,1,z,3,z,stair('dark_oak','south' if z>0 else 'north'))
            p.line(4*s,9,-5,6*s,-5,TIE)
            p.set(5*s,10,-5,lamp(False))
        pendulum(p,s*6,0,6)
        p.fill(8*s,8,0,15*s,8,2,None)
        for k in range(8):
            x=s*(8+k)
            p.fill(x,1,0,x,k+1,2,BOARD)
            p.line(x,k+1,0,x,2,stair('spruce','west' if s<0 else 'east'))
        for z in (-1,3):
            p.line(s*8,9,z,s*15,z,RAIL)
        p.line(s*7,9,0,s*7,2,RAIL)
        for z in (-4,4):
            pier(p,s*5,z,13)
            p.line(s*4,8,z,s*7,z,TIE)
            p.set(s*4,7,z,stair('spruce','west' if s<0 else 'east',True))
        p.line(s*5,13,-4,s*5,4,SILL)
        p.line(-5,8,s*4,5,s*4,TIE)
        p.line(-5,9,s*4,5,s*4,RAIL)
        p.line(-6,13,s*4,6,s*4,TIE)
        for n in range(6):
            z=s*(5-n)
            p.line(-6,13+n,z,6,z,TIE)
            p.line(-6,14+n,z,6,z,stair('deepslate_tile','south' if s<0 else 'north'))
    p.line(-6,8,-3,6,3,BOARD)
    for z in (-4,4):
        pendulum(p,0,z,8,2)
    p.line(-6,13,0,6,0,TIE)
    pendulum(p,0,0,13,2)
    p.mark('gate','south',(0,1,0),'winter_road',district=district)
    p.mark('sight','gate_walk',(0,9,-2),'lookout',district=district)
    p.guard('gate_patrol',1,(2,1,-9),(2,1,9),district)


def west_gate(p):
    # One tall windward pier and a low guard porch. The south shoulder stops
    # just before the first descent of the B profile.
    p.line(-17,0,-6,5,6,STONE)
    p.line(-3,0,-6,3,6,ASHLAR)
    for s in SIDES:
        for z in (-4,4):
            pier(p,s*4,z,9)
            p.set(s*4,7,z+s,SILL)
            pendulum(p,s*4,z+s,7,2)
        p.line(s*4,9,-5,s*4,5,SILL)
        p.line(-4,8,s*4,4,s*4,TIE)
    roof(p,5,0,10,6,steep=True)
    p.line(-4,8,0,4,0,TIE)
    pendulum(p,0,0,8,2)
    with p.here(-11,0,0):
        p.line(-4,0,-4,4,4,BOARD)
        for s in SIDES:
            for z in (-4,0,4):
                pier(p,4*s,z,7)
                p.line(-5,7,z,5,z,TIE)
            p.line(4*s,7,-6,4*s,6,SILL)
            p.line(-4,1,4*s,4,4*s,FACING)
        roof(p,6,0,8,6)
        pendulum(p,0,0,7,3)
        p.line(-2,1,-2,2,-2,TIE)
        p.set(0,2,-2,lamp(False))
    p.mark('gate','west',(0,1,0),'woodroad',district='longhouses')
    p.guard('west_watch',2,(-1,1,-4),(-1,1,6),'longhouses')

def drain(p):
    """A dry, shallow, stone-lined drain. No free-flowing water can enter the road."""
    def centre(z):
        return 140-min(20,max(0,z-58))-min(19,max(0,z-151))
    for z in range(-55,218):
        x=centre(z)
        y=level(p.variant,z)
        # Two masonry lips, a gravel-coloured bed and a board crossing at each road.
        p.line(x-3,y-1,z,x+3,z,'polished_andesite')
        p.line(x-1,y-1,z,x+1,z,'cyan_terracotta')
        for s in SIDES:
            p.line(x+s*2,y,z,x+s*3,z,STONE)
        if any(abs(z-k)<=4 for k in (-4,42,101,184)) or z==-55:
            p.line(x-3,y,z,x+3,z,TIE)
        elif z%17==0:
            p.line(x-2,y,z,x+2,z,stair('stone_brick','west'))
    with site(p,101,227):
        for x in range(-10,11):
            for z in range(-10,11):
                r=x*x+z*z
                if r>109:
                    continue
                p.set(x,-1,z,'cyan_terracotta' if r%5 else 'polished_andesite')
                if 64<=r and (z>-7 or abs(x)>1):
                    p.set(x,0,z,STONE)
        p.line(-9,0,-2,-7,2,stair('stone_brick','west'))
        p.line(-13,0,3,-6,5,BOARD)
        for z in (2,6):
            p.line(-13,0,z,-6,z,TIE)
            p.line(-10,1,z,-6,z,RAIL)
            p.set(-6,2,z,lamp(False))
        p.mark('sight','settling_bed',(-7,1,4),'drain',district='fir_logging')


def lights(p):
    """Set down verge lights only on clear shoulders. Crossings keep their own axes."""
    def lantern(x,z):
        h=level(p.variant,z)
        if p.get(x,h,z) not in (TIE,SILL,'coarse_dirt'):
            return
        if any(p.get(x,h+k,z)!='air' for k in range(1,6)):
            return
        if any(n<=z<=s and abs(x-u)<=r for u,n,s,r in LONGITUDINAL):
            return
        if any(w<=x<=e and abs(z-v)<=r for v,w,e,r in TRANSVERSE):
            return
        if abs(x)<=4 and z>=28:
            return
        p.set(x,h,z,ASHLAR)
        p.set(x,h+1,z,KNOT)
        p.post(x,z,h+2,h+3,STAVE)
        p.set(x,h+4,z,lamp(False))
    for x,n,s,r in (*LONGITUDINAL,(0,35,277,4)):
        for i,z in enumerate(range(n+2,s+1,9)):
            lantern(x+SIDES[i%2]*(r+1),z)
    for z,w,e,r in TRANSVERSE:
        for i,x in enumerate(range(w+3,e+1,9)):
            lantern(x,z+SIDES[i%2]*(r+1))


    for x,z in ((4,277),(-35,-273),(5,141),(-5,46),(40,-108),(48,-108),(-36,234),(-51,-191)):
        with site(p,x,z):
            p.set(0,0,0,ASHLAR)
            p.set(0,1,0,KNOT)
            p.post(0,0,2,3,STAVE)
            p.set(0,4,0,lamp(False))
    for x,z in ((5,141),(-5,46)):
        with site(p,x,z):
            arm=1 if x<0 else -1
            p.line(0,4,0,arm,0,TIE)
            pendulum(p,arm,0,4)


def spruce(p, x, z, height):
    """Sporadic managed trees. The surrounding forest is not painted over."""
    with site(p,x,z):
        for a in range(-3,4):
            for b in range(-3,4):
                if a*a+b*b<=10:
                    p.set(a,0,b,'podzol')
        for k in range(height-7,height+2):
            r=(3,2,2,3,2,1,2,1,0)[k-height+7]
            for a in range(-r,r+1):
                for b in range(-r,r+1):
                    if a*a+b*b<=r*r+1:
                        p.set(a,k,b,p.leaves)
        p.post(0,0,1,height-1,bark('spruce'))


def edge(p):
    # Tall managed trees leave two straight and unequal corridors, unlike a ring of crowns.
    for i,(x,z) in enumerate(((-12,270),(-19,279),(12,265),(21,271),(52,268),(62,259),
                              (-63,278),(-69,262),(-73,234),(-74,219),(61,195),(73,186),
                              (54,180),(-50,181),(-53,196),(-78,168),(80,158),
                              (-110,62),(-104,83),(-97,94),(-153,-84),(-147,-90),
                              (-101,-163),(-97,-175),(-94,-186),(-96,-217),(-115,-252),
                              (-108,-274),(-68,-278),(-50,-277),(-23,-274),(-15,-266),
                              (13,-178),(22,-203),(117,-97),(133,-70),(146,-22),
                              (151,17),(126,87),(105,128),(103,138),(93,186))):
        spruce(p,x,z,11+((i*7)%8))
    with site(p,0,165):
        south_gate(p)
        for s in SIDES:
            for a in range(25,61):
                p.set(s*a,0,0,STONE)
                p.post(s*a,0,1,4+(a%5==0),STAVE if a%5==0 else FACING)
                p.set(s*a,4,0,TIE)
                if a%10==0:
                    p.set(s*a,6,0,lamp(False))
    with site(p,-160,42,1):
        west_gate(p)
    drain(p)

def crossing_lights(p):
    """A cold pair of flush inlays marks changes of direction in the snow.
    They stay outside the centre, nested in stone, and never replace a stair.
    """
    for x,z,along_x in (
            (0,153,0),(-3,137,1),(70,101,1),(88,154,0),(-41,272,1),
            (26,8,1),(80,-7,0),(-32,-20,0),(-121,42,1),(-88,42,1),(-32,-209,0),
            (-16,137,1),(-59,94,0),(88,62,0),(88,135,0),(0,62,0),
            (46,230,1),(28,230,1),(-21,272,1),(0,269,0),
            (-13,42,1),(-24,42,1),(-34,42,1),(-131,42,1),(0,37,0),
            (80,-25,0),(80,-53,0),(80,-61,0),(80,-81,0),(44,-92,0),
            (-32,-56,0),(-87,-16,0),(-87,-165,0),(-87,-174,0),
            (-87,-228,0),(-78,-236,1),(-32,-236,1),(-32,-184,0)):
        for s in SIDES:
            a,b=(x,z+2*s) if along_x else (x+2*s,z)
            h=level(p.variant,b)
            if p.get(a,h+1,b)!='air' or p.get(a,h,b)=='air' or h!=level(p.variant,b+1):
                continue
            p.set(a,h,b,'sea_lantern')
            for k in SIDES:
                u,v=(a+k,b) if along_x else (a,b+k)
                if p.get(u,h,v) in (STONE,ASHLAR,SILL,TIE):
                    p.set(u,h,v,'dark_prismarine')
