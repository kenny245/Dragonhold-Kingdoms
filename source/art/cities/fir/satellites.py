"""Opposed longhouses at the resin village. A two-stair gate at the snowline."""
from marches import lamp, stair
from .frames import ASHLAR, KNOT, STONE, SUN, WHITE, chest, entry, frame, logstack, pendulum, pier, sideboard
from .homes import dwelling
from .streets import south_gate, spruce, walk
from .timber import BLUE, BOARD, SIDES, SILL, TIE, roof, winter_road
from .trade import shopfront


def lintel(p, z, key, district):
    with p.here(0,0,z):
        p.line(-6,0,-2,6,2,STONE)
        for s in SIDES:
            pier(p,s*5,0,7)
            p.set(s*5,6,1,SILL)
            p.set(s*5,6,-1,SILL)
            for a in (-1,1):
                pendulum(p,s*5,a,6,2)
            p.set(s*4,6,0,stair('spruce','east' if s>0 else 'west',True))
        p.line(-6,7,0,6,0,TIE)
        p.line(-6,8,0,6,0,BLUE)
        p.line(-6,9,0,6,0,TIE)
        p.mark('gate',key,(0,1,0),'waypost',district=district)


def provisioner(p, key, district, w, d, job):
    frame(p,w,d,steep=True,skin=WHITE)
    entry(p,key,district,'market',w,d)
    shopfront(p,key,'market',district,job,w,d)
    sideboard(p,w-2,2,5,'pumpkin')
    p.line(2,1,-d+2,w-2,-d+3,'hay_block')
    p.line(2,1,-d+5,w-2,-d+5,stair('spruce','south'))
    p.line(2-w,1,d-2,-2,d-2,BOARD)
    p.set(2-w,2,d-2,lamp(False))


def village(p):
    for x in (-34,34):
        walk(p,x,-30,x,30,1)
    for z in (-30,0,30):
        walk(p,-34,z,34,z,2)
    for x,z in ((-20,14),(-20,-16),(20,-14),(20,15)):
        walk(p,0,z,x,z,2)
    winter_road(p,37,-37)
    lintel(p,32,'south','pine_pitch')
    lintel(p,-32,'north','pitch_lodges')
    with p.here(-20,0,14,3):
        provisioner(p,'resin_market','pine_pitch',7,10,'butcher')
        chest(p,'ration_box','pine_pitch','supply',4,-3,'west')
    with p.here(-20,0,-16,3):
        dwelling(p,'tapper','pitch_lodges',7,10,'fletcher',upper='woodpile',reward='local')
        logstack(p,4,-8,5,courses=2,axis='z')
    with p.here(20,0,-14,1):
        dwelling(p,'village_curer','pitch_lodges',7,10,'leatherworker',upper='drying',
                 skin=WHITE,reward='explore')
        p.line(3,1,-8,5,-8,'brown_wool')
        p.line(-6,10,1,-2,1,TIE)
        p.line(-6,10,-7,-2,-7,TIE)
    with p.here(20,0,15,1):
        dwelling(p,'woodlands','pine_pitch',7,9,'shepherd',steep=True,shingles='spruce')
        p.line(3,1,-6,5,-6,'blue_wool')
        p.line(2,1,1,5,1,'white_wool')
        chest(p,'loom_box','pine_pitch','local',-4,6,'east')
    with p.here(20,0,0,1):
        p.line(-4,0,-11,4,11,BOARD)
        for s in SIDES:
            p.line(s*3,5,-11,s*3,11,SILL)
            for z in (-9,0,9):
                pier(p,s*3,z,5)
                p.line(-3,5,z,3,z,TIE)
                pendulum(p,0,z,5)
            for z in (-6,-3,3,6):
                p.set(s*3,1,z,SUN)
                p.set(s*3,2,z,'orange_stained_glass')
        roof(p,4,0,6,11)
        p.mark('delivery','pitch_sale',(0,1,0),'resin',district='pine_pitch')
    for x,z in ((-19,30),(-21,-30),(21,30),(21,-30)):
        p.line(x-8,0,z-3,x+8,z+3,'coarse_dirt')
        sign=1 if z>0 else -1
        p.line(x-7,0,z+3*sign,x+5,z+7*sign,BOARD)
        logstack(p,x-6,z+5*sign,10,courses=2,peeled=x>0)
    for x,z in ((-9,-34),(10,-34),(10,34),(-9,34)):
        spruce(p,x,z,11)
    for x,z in ((-5,18),(5,-19),(-5,-20),(5,19),(-5,4),(5,-4)):
        p.set(x,0,z,ASHLAR)
        p.set(x,1,z,KNOT)
        p.set(x,2,z,lamp(False))
    for s in SIDES:
        for t in SIDES:
            for a,b in ((34,6),(34,20),(34,30),(19,30),(2,11),(2,26)):
                p.set(a*s,0,b*t,'sea_lantern')
    for key,x,z,a,b in (('pitch_in',2,21,2,34),('pitch_out',-2,-32,-2,-17),
                        ('log_street',-31,0,-7,0),('east_lean',7,0,31,0)):
        p.guard(key,0,(x,1,z),(a,1,b),'pine_pitch' if z>=0 else 'pitch_lodges')
    p.route('pitch',(0,1,32),(0,1,14),(-17,1,14),(-17,1,17),(-17,1,14),
            (0,1,14),(0,1,0),(20,1,0),(34,1,0),(34,1,30),
            (12,1,30),(0,1,30),(0,1,32))


def keep(p):
    winter_road(p,28,-28)
    for z in (-21,4):
        walk(p,-25,z,25,z,2)
    walk(p,-23,-7,23,-7,2)
    for x in (-25,25):
        walk(p,x,-21,x,5,1)
    with p.here(0,0,15):
        south_gate(p,'snow_pass')
    lintel(p,-25,'ridge','snow_watch')
    with p.here(-17,0,-7,3):
        provisioner(p,'supply','snow_pass',7,9,'fletcher')
        chest(p,'gate_pack','snow_pass','supply',-4,5,'east')
    with p.here(17,0,-7,1):
        dwelling(p,'snow_gear','snow_watch',8,9,'leatherworker',upper='stores',reward='explore')
        p.line(4,1,-7,6,-7,'light_gray_wool')
        p.line(-5,1,5,-3,5,stair('dark_oak','south'))
    for x,z in ((-5,-9),(5,-8),(-5,3),(5,3),(-6,-20),(6,-20)):
        p.set(x,0,z,ASHLAR)
        p.set(x,1,z,KNOT)
        p.post(x,z,2,3,SILL)
        p.set(x,4,z,lamp(False))
    p.mark('road','pass',(0,1,-25),'cart',district='snow_watch')
    p.guard('north_scout',1,(-2,1,-25),(-2,1,-3),'snow_watch')
    p.guard('sled_watch',0,(-15,1,4),(14,1,4),'snow_pass')
    p.guard('ridge_patrol',2,(3,1,-21),(21,1,-21),'snow_watch')
    p.route('ridge',(0,1,15),(-7,1,15),(-17,9,15),(-17,9,13),(0,9,13),
            (17,9,13),(17,9,15),(7,1,15),(0,1,15),(0,1,-7),
            (-14,1,-7),(-14,1,-4),(-14,1,-7),(0,1,-7),(0,1,15))
