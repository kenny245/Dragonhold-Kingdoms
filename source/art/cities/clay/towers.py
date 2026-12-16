"""Gate houses, the water clock and the stepped royal terrace."""
from marches import bark, front, lamp, slab, stair
from .courts import EARTH, RUST, SEAL, LIME, TILE, PAVE, CUT, TIMBER, rim, jamb
from .fabric import (SHADE, GUILD, WATER, SUN, POST, BEAM, RED, LIT, ACCENT, CREAM,
                     ashlar, patio_floor, vault, frieze, stair_run, screen,
                     light, pendant, sitting, chest, bench, canopy, palm, portico)
from .streets import grade
from .houses import house


def tower(p,key,district,levels,goods,*,loot=None,clock=False):
    """Each storey is one block narrower on every face. The two stairwells
    alternate sides. A six-block landing across the room allows a return."""
    w=6+levels
    patio_floor(p,w,d=w)
    for n in range(levels):
        r=w-n
        with p.here(0,n*7,0):
            vault(p,r,r,7,EARTH if n%2==0 else RUST,
                  'light_blue' if clock else 'orange',n%2)
            if not n:
                jamb(p,0,r,0)
                jamb(p,0,-r,2)
                p.mark('door',key+'_door',(0,1,r),'clock' if clock else 'tower',district=district)
            for turn in range(4):
                with p.here(0,0,0,turn):
                    for a in (-r+1,r-1):
                        p.post(a,r,2,6,RUST)
                        p.set(a,5,r,CREAM)
                        p.set(a,6,r,LIME)
                    if n==levels-1:
                        for a in range(2-r,r-1,3):
                            p.set(a,8,r,CREAM)
                            p.set(a,9,r,TILE)
            for a in (-4,4):
                for b in (-5,5):
                    pendant(p,a,b,6,4)
            if n==0:
                bench(p,-r+1,-1,3,3,goods)
                p.line(-2,1,3,1,5,'orange_carpet')
            elif n%2:
                bench(p,0,1-r,0,2,'books' if clock else goods)
                p.line(-1,1,3,1,4,'yellow_carpet')
            else:
                bench(p,0,r-1,2,2,goods)
                p.line(-1,1,-4,1,-3,'red_carpet')
            # A vertical cistern in a continuous glazed case; no open pouring.
            if clock:
                for y in range(1,8):
                    p.set(0,y,0,'water' if y<7 else LIT)
                    for a,b in ((-1,0),(1,0),(0,-1),(0,1)):
                        p.set(a,y,b,'light_blue_stained_glass' if y%3 else 'cyan_stained_glass')
                for a in (-1,1):
                    p.post(a,1,1,7,TILE)
                    for t in (2,4,6):
                        p.set(a,t,1,LIME)
                p.set(0,0,0,LIT)
            else:
                p.post(0,0,1,6,POST)
                p.set(0,5,0,LIT)
                p.set(0,2,0,front(RED,'south'))
            s = -1 if n%2 else 1
            stair_run(p,s*4,s*5,n%2*2,7,material=TILE)
            p.set(0,0,-s*4,front(RED,'south'))
            # The clear cross-landing faces a slit overlooking the previous stop.
            p.mark('sight',key+'_landing_'+str(n+1),(0,8,-s*4),'tower_turn',district=district)
    with p.here(0,levels*7,0):
        for r in range(4):
            with p.here(0,0,0,r):
                p.fill(6,1,6,7,4,7,EARTH)
                p.line(6,4,6,7,7,CUT)
                p.set(7,5,7,TILE)
                p.set(7,6,7,lamp(False))
                p.set(6,5,6,lamp(False))
                if clock:
                    p.post(0,7,2,5,TILE)
                    p.set(0,6,7,LIT)
        if loot:
            chest(p,loot,district,0,1,-6,'rare' if district==SUN else 'explore')
        if clock:
            with p.here(0,0,0):
                canopy(p,2,2,6,'cyan',False)
            p.mark('landmark','drip_clock',(0,1,4),'water_clock',district=district)
        elif district==SUN and loot:
            p.mark('sight','west_palace_view',(0,1,5),'overlook',district=district)
        else:
            bench(p,3,6,2,1,goods)


def portal(p,key,district,half=4,depth=3,height=9):
    """Passage through a thick horizontal lintel. Both edges of the vault are lit."""
    p.line(-half-1,0,-depth,half+1,depth,PAVE)
    for z in (-depth,depth):
        for s,face in ((-1,'west'),(1,'east')):
            x=s*(half+1)
            p.post(x,z,1,height,CUT)
            p.set(x,1,z,SEAL)
            p.set(s*half,6,z,stair(PAVE,face,True))
            p.post(s*half,z,7,height,RUST)
            p.set(s*(half-1),7,z,stair(PAVE,face,True))
        p.fill(-half,8,z,half,height+2,z,EARTH)
        frieze(p,-half,half,z,height,4)
        p.set(0,height+2,z,LIT)
    p.line(-half-1,8,-depth,half+1,depth,bark(TIMBER,'z'))
    for z in range(-depth,depth+1,3):
        p.line(-half-1,8,z,half+1,z,BEAM)
    for x in (-half-1,half+1):
        p.fill(x,1,-depth,x,height,depth,ashlar(p))
    for x in (1-half,half-1):
        p.set(x,7,0,lamp())
    p.line(-half-1,height+2,-depth,half+1,depth,TILE)
    for z in (-depth,depth):
        for x in (-half,0,half):
            light(p,x,z,height+2)
    p.mark('gate',key,(0,1,0),'cart',district=district)


def city_gate(p,key,district):
    left,right = ((3,2) if key=='south' else (2,3))
    for s,n in ((-1,left),(1,right)):
        with p.here(s*(11+n),0,0):
            tower(p,key+('_west' if s<0 else '_east'),district,n,
                  'jars' if s<0 else 'cloth',loot='gate_silk' if n==3 and key=='south' else None)
    portal(p,key,district)
    p.mark('landmark','bent_gate' if key=='south' else 'clay_gate',
           (0,1,9),'sun_gate' if key=='south' else 'clay_gate',district=district)
    for s in (-1,1):
        # Transverse shading ribs shelter the outer queue while keeping the
        # sightline and the seven-wide entrance clear.
        for i in range(4):
            x=s*(5+i)
            p.line(x,0,8,x,13,CUT)
            p.fill(x,1,9,x,9-i,12-i,RUST)
            p.line(x,10-i,9,x,12-i,CUT)
        light(p,s*6,13)


def dial(p):
    """An open sun disc carried on two feet. Rays are masonry, not banners."""
    for s in (-1,1):
        for layer in range(9):
            inset=layer//3
            p.line(s*6-2+inset,1+layer,-2,s*6+2-inset,2,EARTH if layer<6 else CUT)
            p.set(s*6,1+layer,2,SEAL if layer%3 else CREAM)
        p.fill(s*3,5,-1,s*8,7,1,SEAL)
    for x in range(-15,16):
        for dy in range(-15,16):
            r2=x*x+dy*dy
            if 66<=r2<=130:
                material = (CREAM if r2>=105 else LIT if r2<79 else
                            (SEAL if (x+dy)%3 else ACCENT))
            elif 130<r2<=225 and (min(abs(x),abs(dy))<=1 or abs(abs(x)-abs(dy))<=1):
                material = TILE if r2<189 else ACCENT
            elif 0<=r2<=20:
                material = LIT if r2<9 else ACCENT
            elif r2<66 and (not x or not dy):
                material = SEAL
            else:
                continue
            y=16+dy
            p.line(x,y,-1,x,1,material)
            if 88<=r2<=105:
                p.set(x,y,2,front('yellow_glazed_terracotta','south'))
                p.set(x,y,-2,front('orange_glazed_terracotta','north'))


def throne(p):
    """A double-height central aisle, flanked by public galleries with two
    full stair paths to the roof and an open rear exit to the north reservoir."""
    w,d=14,13
    patio_floor(p,w,d,SEAL)
    vault(p,w,d,14,RUST,'orange',1)
    for r in (0,2):
        with p.here(0,0,0,r):
            jamb(p,0,d,0,3)
            p.fill(-2,4,d,2,7,d,None)
            for x in (-5,5):
                p.post(x,d,1,13,CUT)
                p.set(x,9,d,LIT)
                p.set(x,11,d,front(RED,'south'))
            for a in (-10,0,10):
                p.fill(a-2,9,d,a+2,11,d,'orange_stained_glass')
                p.set(a,10,d,'red_stained_glass')
            p.line(-6,8,d,6,d,BEAM)
            for a in (-4,4):
                p.set(a,7,d,stair(PAVE,'west' if a<0 else 'east',True))
    p.mark('door','sun_pavilion',(0,1,d),'audience_hall',district=SUN)
    # Clerestory, arcades and two galleries: one for the scribes, one for the
    # stewards. The central floor remains uncarpeted where candidates stand.
    for s in (-1,1):
        p.line(s*7,7,1-d,s*13,d-1,TILE)
        p.line(s*7,8,1-d,s*7,d-1,CUT)
        for z in (-11,-5,1,7,11):
            p.post(s*7,z,1,13,EARTH)
            p.post(s*7,z,1,2,CUT)
            p.set(s*7,6,z,SEAL)
            p.set(s*7,9,z,SEAL)
            p.line(s*7,6,z,s*13,z,BEAM)
            p.line(-7,12,z,7,z,BEAM)
            for dz,face in ((-1,'south'),(1,'north')):
                p.set(s*7,6,z+dz,stair(PAVE,face,True))
            p.set(s*7,10,z,LIT)
            pendant(p,s*5,z,12,7)
        for z in (-9,-3,5):
            p.post(s*w,z,9,11,'yellow_stained_glass')
        for x in (8,12):
            pendant(p,s*x,10,6,4)
            pendant(p,s*x,-9,6,4)
        p.line(s*4,1,-4,s*4,9,'red_carpet')
        for z in (-3,3,8):
            p.line(s*5,1,z,s*6,z,stair('acacia','east' if s>0 else 'west'))
            p.set(s*5,0,z,CREAM)
        # North flight to the open gallery, then back up the opposite incline.
        stair_run(p,s*10,8,0,7,material=PAVE)
        with p.here(0,7,0):
            stair_run(p,s*10,-10,2,7,material=TILE)
            bench(p,s*10,11,2,2,'books' if s<0 else 'jars')
            pendant(p,s*10,0,6,4)
            p.mark('sight','western_script' if s<0 else 'eastern_loge',
                   (s*10,1,0),'royal_gallery',district=SUN)
        bench(p,s*10,-11,0,2,'books' if s<0 else 'pots')
        sitting(p,s*10,-5)
        for z in (-9,-3,5,10):
            p.line(s*7,13,z,s*13,z,BEAM)
            pendant(p,s*10,z,13,11)
    for z in (-9,1,11):
        pendant(p,0,z,13,7)
    # Offset throne dais. A distinct through-aisle lies to its west.
    p.line(1,1,-11,6,-7,SEAL)
    p.line(2,1,-6,5,-6,stair(PAVE,'north'))
    p.line(2,2,-11,5,-9,TILE)
    p.line(2,2,-8,5,-8,stair(TILE,'north'))
    p.line(3,3,-10,4,-10,stair('acacia','north'))
    p.fill(2,3,-11,5,6,-11,SEAL)
    p.line(3,6,-11,4,-11,ACCENT)
    for x in (2,5):
        light(p,x,-10,2)
    p.line(-3,0,-4,3,4,'smooth_sandstone')
    rim(p,-3,-4,3,4,0,SEAL)
    for x in (-3,3):
        for z in (-4,4):
            p.set(x,0,z,front(RED,'south'))
    p.mark('court','sun_hearing',(0,1,0),'audience',district=SUN)
    with p.here(0,14,0):
        dial(p)
        p.mark('landmark','sun_wheel',(0,1,6),'sun_disc',district=SUN)
        for x in (-13,-7,0,7,13):
            for z in (-11,11):
                light(p,x,z)
        for x in (-7,7):
            for z in (-6,6):
                light(p,x,z)


def palace(p):
    h=grade(p.variant,-225)
    low=grade(p.variant,-161)
    with p.here(-9,low,-163):
        house(p,'seal_cutter',SUN,'mason',13,11,'pots','royal','salon')
    with p.here(54,low,-163):
        house(p,'petition_reader',SUN,'librarian',11,10,'books','','loggia')
    with p.here(23,h,-225):
        throne(p)
    with p.here(-4,h,-225):
        tower(p,'sun_watch',SUN,5,'books',loot='sun_fragment')
    with p.here(53,h,-225):
        tower(p,'royal_stewards',SUN,3,'cloth')
    # Side bridges on the palace roof. The west one leads to the upper cache.
    for x,X,face in ((5,9,3),(37,46,1)):
        p.line(x,h+14,-220,X,-216,TILE)
        for z in (-220,-216):
            p.line(x,h+15,z,X,z,CUT)
            p.line(x,h+13,z,X,z,BEAM)
        p.line(x,h+15,-219,X,-217,None)
        p.line(x,h+16,-219,X,-217,None)
        with p.here(x if face==3 else X,h+14,-218):
            jamb(p,0,0,face)
        light(p,(x+X)//2,-216,h+15)
    for x in (-27,68):
        for z in (-237,-214,-199):
            with p.here(x,h,z):
                palm(p,0,0,8,fruit=(z==-237))
    # Offset garden walls and pools of shade frame the open palace stairs.
    with p.here(23,h,-196):
        p.line(-42,0,-14,45,4,CUT)
        p.line(-2,0,-14,2,4,PAVE)
        for x in (-31,-13,13,31):
            palm(p,x,-6,9)
            for d in (-4,4):
                light(p,x+d,-3)
        for x in (-30,28):
            with p.here(x,0,-10):
                portico(p,-9,9,0,2,-3,6)
                bench(p,0,0,0,2,'jars')
        p.mark('sight','terrace_approach',(0,1,0),'processional',district=SUN)


def public_works(p):
    h=grade(p.variant,-57)
    with p.here(67,h,-57):
        tower(p,'water_keeper',WATER,4,'jars',clock=True)
    with p.here(-9,h,-58,3):
        house(p,'canal_atlas',WATER,'cartographer',12,11,'books','books','loggia')
    with p.here(41,grade(p.variant,-123),-123,1):
        house(p,'water_registry',WATER,'librarian',10,11,'jars','','shed')
    for x in (15,32,49,86):
        with p.here(x,h,-59):
            palm(p,0,0,8,fruit=x%2==0)
            light(p,-4,0)
            light(p,4,0)
