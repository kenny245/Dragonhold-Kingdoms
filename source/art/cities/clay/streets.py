"""Terrace contours, cart lanes and closed irrigation reaches of House 6."""
from functools import lru_cache
from marches import bark, front, lamp, stair
from .courts import SEAL, CUT, PAVE, TILE, TIMBER, rim
from .fabric import (SHADE, HOMES, WATER, SUN, KILNS, CREAM, WALL, LIT, BEAM,
                     ashlar, light, pendant, chest, bench, stair_run, canopy)

# The four rises are separated by level streets. Endpoints are block elevations.
@lru_cache(None)
def grade(v,z):
    steps = sum(max(0,min(n,(-z-start+1)//2)) for start,n in
                ((30,6),(82,10),(134,8),(178,6)))
    return steps if v=='A' else steps//2


def shoulder(p):
    """A separate slope for each shelf. Intermediate hummocks merge by height,
    so the empty northwest corner returns to native terrain. No band texture."""
    from math import sin, cos, hypot
    dry = p.variant=='A'
    shelves = (
        (-151,-79,115,-31,6), (-112,-132,115,-83,16),
        (-42,-178,114,-135,24), (-38,-245,84,-179,30),
        (-12,-266,54,-245,30))
    # A shoulder of lower soil protrudes round orchards. The two terrain cases
    # share the walkable ledges and return to different outer limits.
    for z in range(-291,-29):
        growth=cos(z*.083)*4+sin(z*.19)*1.5
        for x in range(-182,166):
            ledge=grade(p.variant,z)
            # Break the strict horizontal slope between the paved staircases.
            if -101<=z<=-83 or -150<=z<=-135 or -190<=z<=-179 or -41<=z<=-31:
                distance = min(abs(x-a) for a in (-141,-69,-40,-31,18,23,75,108))
                bend = int((sin(.088*x+1.7)+cos(.19*x)) * min(2,max(0,distance-6)/5))
                if bend:
                    north,south = ((-42,-30) if z>=-42 else (-102,-82) if z>=-102
                                   else (-150,-134) if z>=-150 else (-190,-178))
                    ledge=grade(p.variant,max(north,min(south,z+bend)))
            if not ledge:
                continue
            wave=growth+sin(.079*x+.039*z)*3+cos(.135*x-.027*z)*2
            y=0
            for a,b,A,B,h in shelves:
                dx=max(0,a-x,x-A)
                dz=max(0,b-z,z-B)
                if not dx and not dz:
                    y=ledge
                    break
                d=hypot(dx,dz)
                height = (h if dry else h/2)-(d*.61 if dry else d*.48)
                y=max(y,min(ledge,round(height+wave*min(1,d/16))))
            y=min(y,(z+292)*6//5)
            if y<1:
                continue
            soil=sin(x*.142+cos(.061*z)*2)+cos(z*.167+.06*x)+sin(.46*x+.33*z)*.34
            if dry:
                tile = ('red_sandstone' if soil>1.6 else 'terracotta' if soil>1.18
                        else 'smooth_sandstone' if soil<-1.39 else 'sandstone')
            else:
                tile = 'coarse_dirt' if soil>1.08 else 'stone' if soil<-1.22 else 'grass_block'
            p.set(x,y,z,tile)


def ground(p):
    dry = p.variant=='A'
    shoulder(p)
    # Forecourts leave interstitial ground untouched. No rectangular city pad.
    for x,z,X,Z in ((-77,174,19,232),(-77,235,-8,265),(-119,33,-43,106),
                    (-27,10,27,117),(33,8,122,75),(34,104,137,184),
                    (-188,-27,-92,32),(-264,72,-171,167),(166,12,259,103),
                    (217,-28,257,10),(-132,209,-117,224),(224,54,239,69)):
        p.line(x,0,z,X,Z,'sandstone' if dry else 'coarse_dirt')
        rim(p,x,z,X,Z,0,ashlar(p))
    for x,z,X,Z in ((-75,178,16,225),(-118,35,-44,103),(-26,12,25,115),
                    (37,11,119,72),(38,107,132,181),(-185,-24,-96,28),
                    (171,15,254,101),(-132,209,-117,224),(224,54,239,69),
                    (-145,-72,-80,-45),(-62,-71,14,-45),(53,-70,81,-43),
                    (-70,-133,-5,-104),(27,-133,56,-105),(-33,-176,14,-151),(29,-176,74,-152),
                    (-37,-244,83,-192),(-12,-266,54,-245)):
        h = grade(p.variant,z)
        assert h==grade(p.variant,Z)
        p.line(x,h,z,X,Z,CUT)
        rim(p,x,z,X,Z,h,TILE)


# x0,z0,x1,z1,half-width. Axes rather than box lengths make it possible to
# scan the same lines for obstructions when elevations or house fronts change.
CART = ((-31,278,-31,221,4),(-31,221,-14,221,4),(-14,221,-14,182,4),
        (-14,182,-31,182,4),(-31,182,-31,-110,3),(-31,-110,23,-110,4),
        (23,-110,23,-211,4),(-31,-5,278,-5,4))
LANES = ((-40,171,-40,-106,2),(-31,232,-125,232,3),(-125,232,-125,223,3),
         (-31,232,78,232,3),(78,232,78,146,3),(-14,177,30,177,2),(30,177,30,182,2),(30,182,78,182,3),
         (-31,130,28,130,3),(28,130,28,140,3),(28,140,78,140,3),(-248,110,28,110,3),(28,97,151,97,3),(28,97,28,130,3),(-141,137,-141,31,3),
         (-141,31,-31,31,3),(-141,31,-141,-76,2),(-69,110,-69,-76,3),
         (-111,68,-31,68,2),(-31,51,96,51,3),(78,51,78,130,3),
         (151,-5,151,146,4),(151,146,130,146,3),(130,146,130,130,3),(78,130,130,130,2),
         (120,42,151,42,3),(151,51,255,51,3),
         (181,-5,181,17,3),(224,-5,224,17,3),(196,73,196,51,3),
         (-141,-74,108,-74,3),(108,-5,108,-172,4),
         (108,-172,75,-172,4),(75,-172,75,-244,4),
         (75,-195,23,-195,3),(75,-244,23,-244,3),
         (23,-244,23,-265,3),(108,-110,23,-110,4),
         (-69,-110,-31,-110,3),(-69,-74,-69,-110,3),
         (-39,-176,75,-176,2),(-245,134,-141,134,2),
         (-125,110,-125,209,3),(-125,200,-71,200,2))


def lane(p, x,z,X,Z,w):
    assert x==X or z==Z
    if z==Z:
        with p.here(min(x,X),grade(p.variant,z),z):
            span=abs(x-X)
            p.line(-w,0,-w,span+w,w,PAVE)
            for side in (-w,w):
                p.line(-w,0,side,span+w,side,TILE)
                for i in range(0,span+1,11):
                    p.set(i,0,side,LIT)
                    p.set(i+1,0,side,CREAM)
        return
    for b in range(min(z,Z)-w,max(z,Z)+w+1):
        y=grade(p.variant,b)
        rising = grade(p.variant,b+1)<y
        p.line(x-w,y,b,x+w,b,stair(PAVE,'north') if rising else PAVE)
        for dx in (-w,w):
            p.set(x+dx,y,b,stair(TILE,'north') if rising else LIT if b%11==0 else TILE)
        if rising:
            # Full contact below the lower tread, even at the valley floor.
            p.line(x-w,y-1,b,x+w,b,ashlar(p))
    # The end stretches are already paved. Lamps beside open slopes are newel caps.
    if min(z,Z)<=-42:
        for b in (-40,-88,-98,-142,-186):
            if min(z,Z)<b<max(z,Z):
                for a in (x-w-1,x+w+1):
                    p.set(a,grade(p.variant,b),b,CUT)
                    light(p,a,b,grade(p.variant,b))


def roads(p):
    for stretch in LANES+CART:
        lane(p,*stretch)
    p.mark('road','saffron_road',(-31,1,278),'cart',district=SHADE)
    p.mark('road','clay_caravans',(278,1,-5),'cart',district=KILNS)
    p.mark('road','well_road',(-141,1,31),'local',district=HOMES)
    p.mark('road','north_weir',(23,grade(p.variant,-265)+1,-265),'water',district=SUN)


def pool(p,x,z,X,Z):
    """Each wet column has its own bottom and four closed neighbours. A and B
    share only the rim level. The B return step is always above the water."""
    wl = -1 if p.variant=='A' else -2
    p.fill(x-1,wl-1,z-1,X+1,-1,Z+1,ashlar(p))
    p.fill(x,wl+1,z,X,0,Z,None)
    p.line(x,wl-1,z,X,Z,'cyan_terracotta')
    p.line(x,wl,z,X,Z,'water')
    rim(p,x-1,z-1,X+1,Z+1,0,TILE)


def reach(p,n,bridges,exits=()):
    """Local z = 0 and n are solid stoplogs, even next to another reach."""
    pool(p,-1,1,1,n-1)
    for a,face in ((-2,'west'),(2,'east')):
        for b in range(1,n):
            if any(abs(c-b)<=w for c,w in bridges):
                continue
            if b in exits:
                p.set(a,0,b,stair(PAVE,face))
                if p.variant=='B':
                    p.set(a//2,-1,b,stair(PAVE,face))
            elif b%9==2:
                light(p,a,b)
            else:
                p.set(a,1,b,WALL)
    for center,width in bridges:
        for b in range(center-width,center+width+1):
            p.line(-2,0,b,2,b,BEAM if abs(b-center)==width else PAVE)
        for a in (-2,2):
            for b in (center-width-1,center+width+1):
                if 0<b<n and b not in exits:
                    light(p,a,b)


def basin(p, north):
    w,d = (29,9) if north else (17,7)
    pool(p,1-w,1-d,w-1,d-1)
    for x in range(-w,w+1):
        for z,face in ((-d,'north'), (d,'south')):
            if abs(x)<4:
                p.line(x,0,-d,x,d,TILE if abs(x)==3 else PAVE)
            elif abs(x)==w-4:
                p.set(x,0,z,stair(PAVE,face))
                if p.variant=='B':
                    p.set(x,-1,z-(1 if z>0 else -1),stair(PAVE,face))
            else:
                p.set(x,1,z,WALL)
    for x in (-w,w):
        p.line(x,1,-d,x,d,WALL)
    for x in (-w,-w//2,-4,4,w//2,w):
        for z in (-d,d):
            light(p,x,z)
    for x in (-4,4):
        p.set(x,0,0,TILE)
        light(p,x,0)
    # Short piers with alternating pale and dark level marks.
    for x in (6-w,w-6):
        p.post(x,0,1,5,CUT)
        p.set(x,0,0,SEAL)
        p.set(x,2,0,SEAL)
        p.set(x,4,0,SEAL)
        p.set(x,6,0,lamp(False))
        p.line(x,0,-d,x,0,TILE)


def channels(p):
    # The workshop module owns the water from z = 71 through 105.
    for begin,end,bridges,exits in (
            (106,171,((110,3),(130,3),(157,3)),(118,144,166)),
            (-29,70,((-5,4),(31,3),(51,3),(67,2)),(-22,8,23,41,60)),
            (-81,-43,((-74,3),(-52,3)),(-80,-63,-46)),
            (-116,-103,((-110,3),),(-115,-105))):
        with p.here(-36,grade(p.variant,begin),begin):
            reach(p,end-begin,tuple((z-begin,w) for z,w in bridges),
                  tuple(z-begin for z in exits))
    for x,start,end,cross in ((-249,-249,-43,(-221,-181,-141,-125,-69)),
                              (-163,-163,-43,(-141,-125,-69))):
        z = 122 if start==-249 else 5
        with p.here(x,0,z,3):
            reach(p,end-start,tuple((a-x,3) for a in cross),
                  tuple(a-x for a in range(start+7,end-2,16) if all(abs(a-c)>4 for c in cross)))
    for x,start,end,cross in ((18,-178,-151,(-176,)),(18,-133,-116,()),
                              (18,-211,-191,(-195,))):
        with p.here(x,grade(p.variant,start),start):
            reach(p,end-start,tuple((z-start,2 if z==-176 else 3) for z in cross),(end-start-3,))
    for x,z,w in ((-36,-42,12),(-36,-102,20),(18,-150,16),(18,-190,12)):
        for b in range(z,z+w):
            h=grade(p.variant,b)
            p.line(x-2,h,b,x+2,b,CUT)
            p.line(x-1,h,b,x+1,b,'light_blue_terracotta')
            for dx in (-2,2):
                p.set(x+dx,h+1,b,WALL)
                if b%5==0:
                    light(p,x+dx,b,h)
    with p.here(-36,grade(p.variant,-125),-125):
        basin(p,False)
    with p.here(23,grade(p.variant,-257),-257):
        basin(p,True)


def vault_walk(p):
    """Lozenge-marked dry inspection passage below the divided water court."""
    h=grade(p.variant,-125)
    with p.here(-36,h-8,-125):
        p.line(-28,0,-8,28,9,'stone_bricks')
        for y in range(1,8):
            rim(p,-28,-8,28,9,y,ashlar(p))
        for a in (-24,24):
            stair_run(p,a,-2,2,8,side='bricks')
            p.line(a-1,8,7,a+1,9,PAVE)
            light(p,a-2,7,8)
            light(p,a+2,7,8)
            p.set(a,7,-5,BEAM)
            pendant(p,a,-5,6,4)
        for x in range(-20,21,5):
            for z in (-5,2):
                p.post(x,z,1,4,CUT)
                p.set(x,1,z,TILE)
                p.set(x,4,z,SEAL)
                for dx,face in ((-1,'east'),(1,'west')):
                    p.set(x+dx,4,z,stair(PAVE,face,True))
            p.line(x,5,-7,x,7,bark(TIMBER,'z'))
            p.set(x,4,-2,lamp())
            p.set(x,4,6,lamp())
            p.set(x,0,-2,front('cyan_glazed_terracotta','south'))
        # View of a sealed, lower channel behind transparent service panels.
        p.fill(-19,1,4,19,3,6,'bricks')
        p.line(-18,1,5,18,5,'water')
        p.line(-18,1,4,18,4,'cyan_stained_glass')
        bench(p,0,-7,0,3,'jars')
        chest(p,'gauge_records',WATER,18,1,3,'explore',2)
        p.mark('sight','underflow',(0,1,-2),'cistern',district=WATER)
        p.mark('door','inspection_vault',(-24,9,7),'reservoir',district=WATER)
        p.mark('sight','level_staff',(24,9,7),'gauge',district=WATER)
    with p.here(-36,h,-125):
        for x in (-24,24):
            with p.here(x,0,0):
                canopy(p,4,7,6,'orange')
        p.mark('landmark','split_cistern',(0,1,0),'reservoir',district=WATER)
        p.mark('sight','weir_drop',(0,1,8),'locks',district=WATER)
