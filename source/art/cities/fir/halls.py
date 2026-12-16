"""Three eaves above a common room, and a separate stone court above the yard."""
from marches import lamp, slab, stair
from . import household
from .frames import (ASHLAR, CHALK, KNOT, OAK, STONE, WHITE, bed, bedroom, chest, door, entry,
                     frame, furnace, loft, pendulum, pier, sideboard, site)
from .timber import (BLUE, BOARD, FACING, RAIL, SIDES, SILL, STAVE, TIE, gallery, hall_frame,
                     hearth, roof)


def portal(p):
    """Full-height end screen at z=28. The lower three rows form a deep wind porch."""
    for x in range(-15,16):
        a = abs(x)
        h = 28+(11-a)*3//2 if a<=8 else 14+(18-a)
        p.post(x, 28, 1, h, STAVE if a in (0,4,8,12,15) else FACING)
        p.post(x, 28, 1, 2, STONE)
        if 8<a<15:
            p.post(x, 28, 7, 10, p.pane if a!=12 else STAVE)
        if 0<a<8 and a!=4:
            p.post(x, 28, 11, 24-a, p.pane)
            p.post(x, 28, 30, h-1, p.pane)
        for y in (6,14,17,25,28):
            if y<h:
                p.set(x, y, 28, TIE)
        p.set(x, h, 28, TIE)
    for s in SIDES:
        for a in (4,8,12):
            h = 26 if a<9 else 13
            pier(p, s*a, 29, h)
            p.set(s*a, h, 29, BLUE)
            p.set(s*a, 5, 30, TIE)
            pendulum(p, s*a, 30)
        # Carved fir boughs descend from the central mullion in three ranks.
        for y, extent in ((36,3),(30,5),(24,7)):
            for k in range(extent+1):
                p.post(s*k, 29, y-k-1, y-k, CHALK if k==extent else TIE)
                p.set(s*k, y-k-2, 29, BLUE)
        pier(p, s*5, 33, 8)
        p.line(s*5, 8, 28, s*5, 33, SILL)
        for a in range(7):
            p.fill(s*(6-a), 8+a, 29, s*(6-a), 9+a, 34, SILL)
            p.line(s*(6-a), 10+a, 29, s*(6-a), 34, stair('deepslate_tile', 'east' if s<0 else 'west'))
        p.set(s*4, 7, 33, stair('spruce', 'west' if s<0 else 'east', True))
        pendulum(p, s*5, 31, 8, 3)
    p.line(-5, 8, 33, 5, 33, TIE)
    p.line(-4, 7, 28, 4, 28, TIE)
    p.fill(-3, 1, 28, 3, 6, 28, None)
    p.post(0, 34, 16, 18, STAVE)
    p.set(0, 17, 34, BLUE)
    p.line(-3, 0, 26, 3, 34, ASHLAR)
    for x in (-3,3):
        p.line(x, 0, 26, x, 34, SILL)


def assembly(p):
    p.line(-22, 0, -34, 22, 34, STONE)
    for dz in (-20,0,20):
        with p.here(0,0,dz):
            hall_frame(p)
            if dz:
                for s in SIDES:
                    p.fill(s*15,11,-7,s*15,13,-3,p.pane)
                    p.fill(s*15,1,7,s*15,4,9,FACING)
                # Lower lights keep both faces of the tables visible from the walk.
                for z in (-5,5):
                    p.line(-15, 8, z, 15, z, TIE)
                    for x in (-6,-2,2,6):
                        pendulum(p,x,z,8,3)
    # Continuous tile courses replace the sample's temporary end pieces.
    roof(p,22,16,5,34)
    roof(p,18,8,15,32)
    roof(p,11,0,29,31,steep=True)
    for turn in (0,2):
        with p.here(0,0,0,turn):
            portal(p)
    gallery(p)
    for s in SIDES:
        p.line(s*13,14,-10,s*13,-7,SILL)
        pendulum(p,s*13,-7,14)
    hearth(p,sample=False)
    p.mark('door','winter_hall',(0,1,28),'assembly',district='winter_hall')
    p.mark('sight','snow_rack',(-10,1,21),'vestibule',district='winter_hall')
    # A low equipment vestibule on either side of the front door.
    for s in SIDES:
        p.line(s*9, 6, 15, s*14, 27, BOARD)
        p.line(s*9, 1, 16, s*9, 20, stair('spruce', 'east' if s>0 else 'west'))
        p.line(s*14, 1, 16, s*14, 26, OAK)
        p.line(s*14, 4, 16, s*14, 26, SILL)
        for z in (16,19,22,25):
            p.post(s*14, z, 2, 3, CHALK if z%2 else FACING)
            p.set(s*13, 4, z, stair('spruce', 'east' if s>0 else 'west', True))
        pendulum(p,s*11,21,6,2)
        for z in (12,20):
            p.line(s*4, 1, z-2, s*4, z+2, slab('spruce',True))
            p.set(s*4, 1, z, TIE)
            p.set(s*4, 2, z, lamp(False))
            for offset in (-2,-1,1,2):
                p.set(s*5,1,z+offset,stair('dark_oak','west' if s<0 else 'east'))
        # The rear dais has a clear centre run and a side entry from each service bay.
        p.line(s*4, 1,-22, s*4,-13, OAK)
        for z in (-22,-18,-14):
            p.set(s*4,2,z,lamp(False))
        p.line(s*6,1,-22,s*6,-13,stair('spruce','west' if s<0 else 'east'))
        p.line(s*9,6,-27,s*14,-12,BOARD)
        p.fill(s*9,1,-27,s*9,5,-12,BOARD)
        p.fill(s*9,1,-18,s*9,3,-16,None)
        p.fill(s*9,1,-12,s*14,5,-12,FACING)
        p.fill(s*11,1,-12,s*12,3,-12,None)
        for z in (-22,-15):
            pendulum(p,s*11,z,6,2)
        for z in (8,-8):
            p.line(s*4,6,z,s*8,z,TIE)
            p.line(s*8,6,z,s*8,10 if z>0 else -10,SILL)
            pendulum(p,s*5,z,6,2)
    household.feast(p)
    p.fill(-14,1,-21,-10,5,-21,BOARD)
    door(p,-11,-21)
    bed(p,-13,-25)
    p.set(-13,1,-19,'lectern')
    p.home('caller','librarian',(-12,1,-19),(-13,1,-25),(-13,1,-19),'winter_hall')
    sideboard(p,-14,-17,4,'potted_fern')
    furnace(p,14,-24,6)
    sideboard(p,14,-20,6,'pumpkin')
    p.mark('sight','hall_kitchen',(11,1,-20),'kitchen',district='winter_hall')
    # A second exit to the yard for cooks, opening onto the outer covered walk.
    p.fill(15,1,-18,15,3,-16,None)
    p.mark('delivery','kitchen_side',(18,1,-17),'hall_kitchen',district='winter_hall')
    for sx in SIDES:
        for z in (-8,8):
            p.line(sx*11,9,z,sx*15,z,TIE)
            pendulum(p,sx*13,z,9,4)


def corner(p, height):
    """A faceted stone lookout. Open ground loggia below a steep blue lantern."""
    for x in range(-5,6):
        for z in range(-5,6):
            a,b = sorted((abs(x),abs(z)))
            if a+b>8:
                continue
            p.set(x,0,z,ASHLAR)
            if b==5 or a+b==8:
                p.post(x,z,1,height,STONE if a<3 else ASHLAR)
                for h in (4,9,height-2):
                    p.set(x,h,z,TIE if abs(z)>abs(x) else SILL)
                if a in (0,1):
                    p.post(x,z,6,8,p.pane)
                    p.post(x,z,12,height-3,p.pane)
            p.set(x,height,z,BOARD)
    for turn in range(4):
        with p.here(0,0,0,turn):
            p.fill(-1,1,5,1,3,5,None)
            p.line(-3,4,5,3,5,TIE)
            p.line(-3,5,4,3,4,TIE)
            pendulum(p,0,4)
            p.line(-4,height,6,4,6,stair('dark_prismarine','north'))
            p.line(-4,height,5,4,5,TIE)
    for k in range(6):
        r=5-k
        y=height+1+2*k
        p.fill(-r,y-1,-r,r,y+1,r,'dark_prismarine')
        for turn in range(4):
            with p.here(0,0,0,turn):
                p.line(-r,y+1,r,r,r,stair('dark_prismarine','north'))
    p.post(0,0,height+12,height+14,STAVE)
    p.line(-2,4,0,2,0,TIE)
    p.line(0,4,-5,0,5,SILL)
    pendulum(p,0,0,4)
    p.set(3,1,2,stair('spruce','east'))
    p.set(-3,1,2,stair('spruce','west'))


def audience(p):
    """A high council room with two real side walks, reached from independent stairs."""
    frame(p,14,13,upper=True,skin=STONE,stone=True,ridge='dark_prismarine')
    # Preserve the end galleries and side aisles and open the middle to the rafters.
    p.fill(-8,5,-8,8,5,8,None)
    for s in SIDES:
        p.line(s*9,6,-9,s*9,9,RAIL)
        p.line(-9,6,s*9,9,s*9,RAIL)
        for z in (-8,-3,3,8):
            pier(p,s*8,z,10)
            p.line(s*8,10,z,s*14,z,TIE)
            p.set(s*8,9,z,BLUE)
            p.line(s*5,7,z,s*8,z,TIE)
            pendulum(p,s*5,z,7,3)
        p.fill(s*10,5,1,s*12,5,5,None)
        for k in range(1,6):
            p.fill(s*10,1,6-k,s*12,k,6-k,BOARD)
            p.line(s*10,k,6-k,s*12,6-k,stair('spruce','north'))
        p.line(s*10,6,6,s*12,6,RAIL)
        for z in (-10,-4,4,10):
            p.line(s*9,10,z,s*14,z,TIE)
            pendulum(p,s*11,z,10)
            if abs(z)==10:
                pendulum(p,s*10,z)
        p.line(s*6,1,-8,s*6,-1,slab('dark_oak',True))
        for z in (-8,-5,-2):
            p.set(s*6,1,z,BOARD)
            p.set(s*6,2,z,lamp(False) if z!=-5 else 'flower_pot')
        p.line(s*7,1,-7,s*7,-2,stair('spruce','east' if s>0 else 'west'))
        p.line(s*3,0,-7,s*3,12,'polished_diorite')
        p.line(s*5,6,-11,s*7,-11,'bookshelf')
        p.line(s*3,6,11,s*7,11,stair('spruce','south'))
        sideboard(p,s*12,-9,5,'potted_fern')
    p.line(-3,0,-10,3,10,STONE)
    p.line(-2,0,-8,2,10,ASHLAR)
    p.line(-2,1,-10,2,-8,STONE)
    p.line(-2,1,-7,2,-7,stair('stone_brick','north'))
    p.fill(-2,2,-10,2,4,-10,STAVE)
    p.post(0,-10,2,4,BLUE)
    p.set(0,2,-9,stair('spruce','north'))
    p.line(-2,10,0,2,0,TIE)
    p.line(0,10,-10,0,10,SILL)
    for x in (-2,0,2):
        pendulum(p,x,0,10,4)
    household.audience(p)
    p.mark('court','pine_seat',(0,1,2),'audience',district='blue_keep')
    p.mark('door','stone_council',(0,1,13),'audience',district='blue_keep')
    p.mark('sight','royal_gallery',(11,6,-1),'balcony',district='blue_keep')
    chest(p,'gallery_seal','blue_keep','explore',-11,-11,'south',6)

def court(p):
    with site(p,44,-128):
        p.line(-46,0,-33,46,33,STONE)
        p.line(-37,0,-24,37,25,'andesite')
        p.line(-5,0,4,5,32,ASHLAR)
        p.line(-32,0,21,32,25,STONE)
        for s in SIDES:
            p.line(s*4,0,4,s*4,32,SILL)
            # A low screen behind the keep, with no collision in the open court.
            p.fill(s*40,1,-22,s*40,7,22,STONE)
            p.line(s*40,7,-22,s*40,22,SILL)
            for x in (39,41):
                p.line(s*x,7,-22,s*x,22,stair('deepslate_tile','west' if (x==41)==(s>0) else 'east'))
            for z in range(-20,21,5):
                p.post(s*40,z,1,7,ASHLAR)
                p.post(s*39,z,1,3,STAVE)
                p.set(s*39,4,z,lamp(False))
            for end in SIDES:
                with p.here(s*40,0,end*27):
                    corner(p,16 if end>0 else 20)
            p.fill(s*6,1,27,s*35,6,27,STONE)
            p.line(s*6,7,27,s*35,27,TIE)
            for z in (26,28):
                p.line(s*6,6,z,s*35,z,stair('dark_prismarine','north' if z==28 else 'south'))
            for x in (6,12,18,24,30):
                pier(p,s*x,26,6)
                p.post(s*x,28,1,6,ASHLAR)
                p.set(s*x,4,28,KNOT)
                p.line(s*x,6,25,s*x,29,SILL)
                pendulum(p,s*x,29,6,2)
                pendulum(p,s*x,25,6,2)
            p.line(s*12,1,15,s*12,19,stair('dark_oak','east' if s>0 else 'west'))
            p.post(s*12,14,1,3,STAVE)
            p.set(s*12,4,14,lamp(False))
        p.fill(-35,1,-29,35,7,-29,STONE)
        p.line(-35,7,-29,35,-29,TIE)
        for x in range(-32,33,8):
            p.post(x,-28,1,5,ASHLAR)
            p.set(x,6,-28,lamp(False))
        # The house of the guard and the chancery face a shared parade, not the wall.
        for s, key, profession, use in ((-1,'guard_lodge','armorer','stores'),
                                        (1,'chancery','librarian','library')):
            with p.here(s*27,0,5):
                frame(p,8,14,upper=True,skin=WHITE,ridge='dark_prismarine')
                entry(p,key,'blue_keep',use,8,14)
                bedroom(p,8,14,key,profession,'blue_keep')
                loft(p,key,'blue_keep',8,14,use)
                sideboard(p,-6,4,6,'potted_fern')
                p.line(2,1,-12,6,-12,'bookshelf' if s>0 else 'iron_bars')
                p.line(2,1,8,6,8,stair('spruce','north'))
                if s>0:
                    p.fill(3,1,-9,3,3,-5,'bookshelf')
                    p.fill(6,1,-9,6,3,-5,'bookshelf')
                else:
                    furnace(p,7,-7,5)
                    p.line(2,1,-9,2,-5,ASHLAR)
                household.palace_wing(p,s>0)
                p.line(-8,10,0,8,0,TIE)
                pendulum(p,0,0)
                pendulum(p,0,0,10)
        with p.here(0,0,-9):
            audience(p)
        p.mark('landmark','blue_keep',(0,1,20),'blue_keep',district='blue_keep')
        p.mark('relief','winter_alms',(-9,1,17),'shelter',district='blue_keep')
        p.mark('gate','north',(0,1,27),'council',district='blue_keep')
        p.guard('crown_patrol',2,(-5,1,23),(12,1,23),'blue_keep')
        p.line(-11,1,16,-8,16,BOARD)
        p.set(-10,2,16,lamp(False))
        for x in (-6,6):
            pier(p,x,27,10)
        p.line(-6,9,27,6,27,TIE)
        p.line(-6,9,28,6,28,TIE)
        for k in range(7):
            for s in SIDES:
                x=s*(6-k)
                p.fill(x,9+k,26,x,10+k,29,SILL)
                p.line(x,11+k,26,x,29,stair('dark_prismarine','east' if s<0 else 'west'))
        for x in (-4,4):
            pendulum(p,x,27,9,2)
