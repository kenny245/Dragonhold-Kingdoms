"""Small work courts at the ends of the longhouses, below the roof ridges."""
from marches import bark, lamp, slab, stair
from .frames import (ASHLAR, CHALK, KNOT, OAK, STONE, SUN, logstack, pendulum, pier,
                     sideboard, site)
from .streets import spruce, walk
from .timber import BLUE, BOARD, FACING, RAIL, SIDES, SILL, STAVE, TIE, level, roof


def infill(p, west, north, east, south, *, stone=False):
    """Join the small strips between eaves and the road at their actual grade.
    A courtyard is not allowed to flatten an already drawn hillside or doorway.
    """
    for z in range(north,south+1):
        h=level(p.variant,z)
        rising=h>level(p.variant,z+1)
        for x in range(west,east+1):
            if p.get(x,h,z)!='air':
                continue
            if rising:
                p.set(x,h-1,z,STONE)
                p.set(x,h,z,stair('stone_brick','north'))
            elif stone:
                p.set(x,h,z,('andesite','cobblestone',ASHLAR)[(x//3+z//4)%3])
            else:
                # Ragged changes of surface follow cart marks and damp ground.
                band=((x+z//3)//7+(z-x//4)//5)%7
                p.set(x,h,z,('podzol','grass_block','grass_block','coarse_dirt',
                              'coarse_dirt','coarse_dirt','cobblestone')[band])


def shed(p,w,stock):
    """A short cross-ridge covers work in the yard. Keep its open side walkable."""
    p.line(-w,0,-3,w,3,STONE)
    p.line(-w+1,0,-2,w-1,2,BOARD)
    for s in SIDES:
        p.line(-w,4,s*2,w,s*2,TIE)
        for x in (1-w,w-1):
            pier(p,x,s*2,4)
            p.line(x,4,-2,x,2,SILL)
    with p.here(0,0,0,1):
        roof(p,3,0,5,w,tile='spruce' if stock=='cloth' else 'deepslate_tile')
    p.line(-w,4,0,w,0,TIE)
    for x in (2-w,w-2):
        pendulum(p,x,0,4)
    if stock=='wood':
        logstack(p,2-w,-1,w*2-3,courses=2)
    elif stock=='nets':
        p.line(-w+2,4,-1,w-2,-1,TIE)
        for x in range(2-w,w-1):
            p.set(x,3,-1,'iron_bars')
            if x%3:
                p.set(x,2,-1,'iron_bars')
        p.line(-w+2,1,-1,w-2,-1,'light_gray_wool')
    elif stock=='hides':
        p.line(-w+2,4,-1,w-2,-1,TIE)
        for x in range(2-w,w-1,3):
            p.fill(x,2,-1,x+1,3,-1,'brown_wool' if x%2 else 'orange_terracotta')
    elif stock=='cloth':
        for s in SIDES:
            p.line(2*s,1,-1,(w-2)*s,-1,BOARD)
            for x in range(2,w-1):
                p.set(x*s,2,-1,'blue_wool' if x%3 else 'light_blue_wool')


def oriel(p,key,district):
    """Push a window-room through a high side wall. Its sill is a real loft floor."""
    p.line(-4,0,1,4,5,STONE)
    for s in SIDES:
        pier(p,3*s,4,5)
        p.line(3*s,5,0,3*s,5,SILL)
        p.fill(3*s,6,1,3*s,9,4,FACING)
        p.fill(3*s,7,2,3*s,8,3,p.pane)
        p.line(3*s,9,0,3*s,4,SILL)
        p.post(3*s,4,6,10,STAVE)
    p.line(-3,5,1,3,4,BOARD)
    p.fill(-3,6,4,3,9,4,FACING)
    p.fill(-2,7,4,2,9,4,p.pane)
    p.post(0,4,6,9,STAVE)
    p.line(-3,10,4,3,4,TIE)
    p.fill(-1,6,0,1,8,1,None)
    p.line(-1,5,0,1,1,BOARD)
    p.line(-2,9,0,2,0,TIE)
    p.line(-3,10,2,3,2,TIE)
    with p.here(0,0,2):
        roof(p,4,0,10,3,tile='dark_prismarine')
    # Back course rides on the main roof. A full timber and glass end faces outward.
    for x in range(-2,3):
        p.post(x,4,11,13-abs(x),CHALK if x==0 else BLUE)
    p.line(-2,6,3,2,3,stair('spruce','south'))
    p.set(2,6,2,OAK)
    p.set(2,7,2,'flower_pot')
    pendulum(p,0,2,10)
    p.mark('sight',key,(0,6,2),'oriel',district=district)


def chimney(p, x, z, start, end):
    """Stepped stone flue terminating in a rain hood, with no simulated flame."""
    p.post(x,z,start,end,STONE)
    p.post(x,z-1,start,end-2,'cobblestone')
    p.set(x,end-2,z,KNOT)
    p.set(x,end-1,z,'polished_deepslate')
    p.set(x,end,z,'polished_deepslate')
    p.set(x,end+1,z,slab('stone_brick'))
    for s in SIDES:
        p.set(x+s,end,z,stair('stone_brick','east' if s<0 else 'west',True))


def frontage(p):
    # Keep public stairs and the winter road on stone. Fill the small private gaps only.
    for rect in ((-148,-54,-36,37),(-120,-139,-36,-61),(-84,-162,-54,-141),
                 (-88,65,-33,136),(-134,46,-32,61),(6,103,85,134)):
        infill(p,*rect)
    for rect in ((-58,66,-32,134),(6,64,85,100),(-33,62,-6,135),
                 (-31,-37,31,36),(-149,33,-52,38)):
        infill(p,*rect,stone=True)
    # Lanes over the first low shoulder, rather than a sharp cut across the west view.
    for x in (-122,-87,-52):
        walk(p,x,42,x,62,2)
    for x in (-70,-107):
        walk(p,x,-98,x,-61,2)
    walk(p,-107,22,-107,42,2)
    walk(p,-87,-38,-80,-38,2)
    walk(p,-66,123,-59,123,2)
    for x,z,n in ((-118,50,8),(-103,52,10),(-79,51,9),(-68,50,7),(-46,52,6),
                  (-117,-74,6),(-101,-74,7),(-80,-74,6),(-65,-74,7)):
        with site(p,x,z):
            for i in range(n):
                p.set(i,0,0,STONE)
                p.set(i,1,0,KNOT if i in (0,n-1) else ASHLAR)
                p.set(i,2,0,slab('stone_brick'))
                if 0<i<n-1:
                    p.set(i,1,1,'mossy_cobblestone')
            for i in (0,n-1):
                p.set(i,2,0,TIE)
                p.set(i,3,0,lamp(False))


def west_courts(p):
    with site(p,-138,-7):
        shed(p,8,'nets')
    with site(p,-107,30):
        shed(p,8,'cloth')
        p.mark('sight','wool_bolts',(0,1,1),'textiles',district='longhouses')
    with site(p,-70,-10):
        shed(p,9,'hides')
    with site(p,-70,-89):
        shed(p,10,'wood')
        pendulum(p,0,0,4)
        p.mark('sight','stockyard',(0,1,2),'firewood',district='longhouses')
    with site(p,-97,-34,3):
        oriel(p,'scribe_window','longhouses')
    with site(p,-107,8):
        chimney(p,7,-4,3,14)
    with site(p,-138,-38):
        chimney(p,4,3,3,14)
        # An asymmetric tar shed sits lower than the pitched roof and shares its sill.
        p.line(-10,0,-11,-6,7,STONE)
        for z in (-10,-2,6):
            pier(p,-9,z,4)
            p.line(-9,4,z,-5,z,TIE)
        for n in range(5):
            p.line(-10+n,4+n,-11,-10+n,7,SILL)
            p.line(-10+n,5+n,-11,-10+n,7,stair('spruce','east'))
        for z in (-8,-5,1,4):
            p.set(-8,1,z,'black_terracotta')
            p.set(-8,2,z,'flower_pot')
        pendulum(p,-7,-2,4)
    # Round cask ends on the cooper's windbreak and a line of outdoor glazing samples.
    for a in range(-78,-61,4):
        p.line(a,0,-50,a+2,-48,STONE)
        p.line(a,1,-50,a+2,-48,bark('stripped_spruce','z'))
        p.line(a+1,2,-50,a+1,-48,bark('spruce','z'))
    with site(p,-114,-101):
        p.line(-3,0,-2,6,1,STONE)
        p.line(-3,1,-1,6,-1,TIE)
        for x in range(-3,7):
            p.set(x,2,-1,'light_blue_stained_glass' if x%3 else 'orange_stained_glass')
        p.set(-3,2,-1,lamp(False))
    # Fir strips break up the gaps beside the main hall and lead back to the west gate.
    for i,(x,z) in enumerate(((-44,-47),(-40,-38),(-45,-7),(-40,1),(-43,18),(-40,30),
                              (-93,32),(-130,29),(-142,33),(-111,-68),(-79,-66),
                              (-113,55),(-76,55),(-63,55),(-38,55))):
        spruce(p,x,z,10+(i*3)%7)
    for x,z in ((-45,-12),(-45,8),(-46,27),(-141,24),(-126,31),(-113,36),(-74,34)):
        with site(p,x,z):
            p.line(-2,0,0,2,0,STONE)
            p.line(-1,1,0,1,0,stair('dark_oak','north'))
            for t in SIDES:
                p.set(t*2,1,0,OAK)
                p.set(t*2,2,0,lamp(False))


def merchant_courts(p):
    with site(p,-52,112,2):
        oriel(p,'ledger_window','winter_arcade')
    with site(p,-73,108):
        shed(p,7,'hides')
    with site(p,-47,70):
        shed(p,7,'cloth')
    with site(p,20,81,2):
        chimney(p,7,-5,4,19)
    with site(p,24,118,2):
        chimney(p,10,-7,5,22)
    with site(p,110,-59,1):
        chimney(p,9,-6,5,23)
        chimney(p,9,-9,3,20)
        p.line(9,3,-9,9,-6,STONE)
    # Raised plank roof between the hostelry and the horse court. Clear through-route.
    with site(p,44,117):
        p.line(-5,0,-9,5,9,STONE)
        for s in SIDES:
            p.line(4*s,6,-9,4*s,9,SILL)
            for z in (-8,0,8):
                pier(p,4*s,z,6)
                p.line(-4,6,z,4,z,TIE)
                pendulum(p,2*s,z,6,2)
        roof(p,5,0,7,9,tile='spruce')
        logstack(p,-3,-6,5,courses=2,axis='z')
        sideboard(p,3,2,5,'potted_fern')
        p.mark('sight','covered_change',(0,1,0),'relay',district='winter_relay')
    # Project the guild's deep eave above its narrow back lane without sealing it.
    with site(p,-36,121,3):
        for s in SIDES:
            pier(p,s*5,0,6)
            p.line(s*5,6,-1,s*5,3,SILL)
            p.line(s*5,7,-1,s*5,3,SILL)
            p.line(-5,6,3,5,3,TIE)
            pendulum(p,s*5,2,6,2)
        for k in range(5):
            p.line(-6,6+k,3-k,6,3-k,TIE)
            p.line(-6,7+k,3-k,6,3-k,stair('spruce','north'))
    # Small planted basins, below both adjacent eaves, leave the joinery alleys open.
    for x,z in ((34,72),(57,86),(34,91),(8,127),(81,128)):
        with site(p,x,z):
            p.line(-1,0,-2,1,2,'podzol')
            for dx in SIDES:
                p.line(dx,1,-2,dx,2,slab('stone_brick'))
            for dz in SIDES:
                p.set(0,1,2*dz,ASHLAR)
            p.set(0,1,-1,'poppy')
            p.set(0,1,1,'cornflower')
            p.set(0,1,0,STAVE)
            p.set(0,2,0,lamp(False))
