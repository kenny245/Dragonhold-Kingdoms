"""Small additions to the six fixed stages. Old columns and contracts stay intact."""
from marches import bark, lamp, seq, stair
from .canopy import antler
from .roundhouse import reward, ring, thatch


def tie(p,x,z,y):
    """Seat the old charter's pendant block and four short rafters on a tie."""
    for d in (-3,-2,-1,1,2,3):
        p.set(x,y,z+d,bark('dark_oak','z'))


def border(p):
    p.rank=1
    # Camp supplies look back down the central lane.
    reward(p,'track_bundle','supply','twig_camp',-8,1,0,'east')
    p.post(-8,-1,1,2,bark('oak'))
    p.set(-8,3,-1,lamp(False))
    p.set(-2,1,-6,'oak_fence')
    p.set(2,1,-6,'oak_fence')
    for x in (-2,2):
        p.set(x,2,-6,'stripped_oak_wood')
        p.set(x,3,-6,lamp(False))

    p.rank=2
    tie(p,-12,11,4)
    # The first circle rises over the path between the two working faces.
    # Its posts remain outside the worker's aisle at x=-2, z=7..15.
    for x in (-2,2):
        for z in (6,16):
            p.post(x,z,1,4,bark('oak'))
            p.set(x,1,z,'mossy_cobblestone')
            p.line(x,4,z,x,11,bark('oak','z'))
        p.set(x,3,11,lamp())
    for z in (7,15):
        p.line(-2,4,z,2,z,bark('oak','x'))
        p.set(0,3,z,lamp())

    p.rank=3
    tie(p,12,11,4)
    for x in range(-4,5):
        for z in range(7,16):
            if ring(x,z-11)==4:
                p.set(x,5,z,'stripped_oak_wood')
                if x%2==0:
                    p.set(x,6,z,p.leaves)
    for z in (7,15):
        p.line(-2,5,z,2,z,bark('dark_oak','x'))
    # Brace the quarry hoist above the working face, below the canopy.
    p.post(16,17,1,5,bark('oak'))
    p.line(13,5,17,15,17,bark('dark_oak','x'))
    p.set(14,4,17,lamp())

    p.rank=4
    for x in (-15,15):
        tie(p,x,-15,4)
        tie(p,x,-5,9)
    p.mark('shop','leaf_fair',(-7,1,3),'market',(-7,1,4),'leaf_fair')
    p.mark('shop','loom_fair',(7,1,3),'royal',(7,1,4),'leaf_fair')
    reward(p,'weavers_roll','local','leaf_fair',-6,1,5,'north')
    for x in (-9,-3,3,9):
        for z in (1,3):
            p.post(x,z,5,6,bark('oak'))
    for x in (-9,3):
        for z in (1,3):
            p.line(x,6,z,x+6,z,bark('oak','x'))
        p.set(x+2,5,1,lamp())

    p.rank=5
    # Join the two faces of each banner where the cloth folds back.
    for s in (-1,1):
        p.line(9*s,31,22,10*s,22,p.col)
    # The second circular court has an open centre until the look-out is added.
    for x in seq(-4,4):
        for z in seq(-1,7):
            if ring(x,z-3)==4 and p.get(x,6,z)=='air':
                p.set(x,6,z,'oak_wood')
    for z in (2,4,6):
        p.line(-3,6,z,3,z,bark('dark_oak','x'))
    for x in (-2,2):
        p.line(x,6,0,x,6,bark('oak','z'))
        p.set(x,5,5,lamp())
    antler(p,0,7,7)

    p.rank=6
    p.line(3,28,-14,4,-14,p.col)
    # A narrow stair starts beside the original west tent. No crown, crop or
    # stage-four counter is reused as a tread.
    for i in range(6):
        z=i-5
        p.set(-8,i+1,z,stair('oak','south'))
        if i and p.get(-8,i,z)=='air':
            p.set(-8,i,z,bark('oak','x'))
        if 2<=i<5:
            p.set(-9,i+1,z,bark('oak'))
            p.set(-9,i+2,z,p.fence)
    for x in seq(-9,-2):
        for z in seq(0,4):
            if p.get(x,6,z)=='air':
                p.set(x,6,z,p.plank)
        if x!=-8:
            p.set(x,7,0,p.fence)
        p.set(x,7,4,p.fence)
    p.line(-9,7,0,-9,4,p.fence)
    for x in seq(-4,4):
        for z in seq(-1,7):
            d=ring(x,z-3)
            if d<=4 and p.get(x,6,z)=='air':
                p.set(x,6,z,'oak_planks')
            if d==4 and not (x<0 and 1<=z<=4) and p.get(x,7,z)=='air':
                p.set(x,7,z,p.fence)
    for x in (-2,2):
        for z in (1,5):
            p.post(x,z,7,11,bark('oak'))
            p.set(x,10,z+1,lamp())
            p.set(x,11,z+1,bark('dark_oak','z'))
        p.line(x,11,1,x,5,bark('dark_oak','z'))
    with p.here(0,0,3):
        thatch(p,3,11,1)
    p.set(-8,8,4,lamp(False))
    reward(p,'bough_keepsake','explore','leaf_fair',2,7,3,'west')
