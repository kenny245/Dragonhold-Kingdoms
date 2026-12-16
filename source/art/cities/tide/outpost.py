"""Add a loading bay, canal sheds and a copper loggia to the six inherited stages."""
from marches import bark, lamp, stair
from .joinery import BEAM, BRONZE, COPPER, IVORY, SILL, TEAL, VERDIGRIS, chest


def drying_bridge(p, side):
    """Roof over the existing channel. Both crosswalks and the crop rows stay free."""
    for a in (10,17):
        x = side*a
        for z in (1,5):
            p.post(x,z,1,4,bark(BEAM))
            p.set(x,1,z,IVORY)
        p.line(x,4,1,x,5,bark(BEAM,'z'))
    for z in range(1,6):
        h = 7-abs(z-3)
        p.line(10*side,h,z,17*side,z,VERDIGRIS if h == 5 else 'bricks')
        if h > 5:
            p.line(10*side,h-1,z,17*side,z,bark(BEAM,'x'))
    p.line(10*side,4,3,17*side,3,bark(BEAM,'x'))
    for a in (12,13,14):
        p.set(side*a,3,3,'iron_bars' if side < 0 else 'light_blue_wool')
    for x in (10*side,17*side):
        p.set(x,3,3,lamp())


def arcade(p, side):
    # The uninterrupted aisle under the eaves stays open through phase six,
    # including the join to the later castle gallery.
    p.line(9*side,4,-8,9*side,-1,bark(BEAM,'z'))
    p.line(9*side,5,-8,9*side,-1,VERDIGRIS)
    for z in range(-17,0):
        if p.get(side*10,4,z) == 'air':
            p.set(side*10,4,z,BRONZE if z%3 else SILL)
    for z in (-6,-3):
        p.set(9*side,3,z,lamp())
    for z in (-12,-16):
        p.set(9*side,4,z,COPPER)
        p.set(9*side,3,z,lamp())


def border(p):
    p.rank = 1
    # The gable has three old cargo strokes. It never relies on the later farm.
    for z in (-4,-2):
        p.post(-8,z,1,4,bark(BEAM))
    p.line(-8,4,-5,-8,-1,SILL)
    for z in (-5,-3,-1):
        p.set(-8,4,z,BRONZE)
    p.set(-8,3,-3,lamp())
    chest(p,'first_load','supply','landing',-8,1,-1)

    p.rank = 2
    drying_bridge(p,-1)
    # Join the back of the hay store on authored stone, before the wall ring is built.
    p.line(-18,0,6,-18,16,SILL)
    p.slabbox(-18,17,-9,18,0,SILL)
    p.rank = 3
    drying_bridge(p,1)
    # The return from the working face of the quarry stays open after the gate towers rise.
    p.line(18,0,6,18,18,SILL)
    chest(p,'twine','local','fisher',16,1,5,'north')

    p.rank = 4
    for side in (-1,1):
        arcade(p,side)
    # The actual till is an original, unoccupied plank on the east stall.
    p.mark('shop','canal_weigh',(7,1,3),'market',(7,1,4),'canal')

    p.rank = 5
    for side in (-1,1):
        p.fill(side*3,5,25,side*3,8,26,IVORY)
        p.set(side*3,6,26,'sea_lantern')
        p.set(side*2,6,26,stair(IVORY,'east' if side > 0 else 'west',True))
    p.line(-3,7,26,3,26,VERDIGRIS)
    p.line(-2,8,26,2,26,BRONZE)
    p.set(0,7,26,'sea_lantern')

    p.rank = 6
    # A copper lantern above the main doors, projecting from the existing cornice.
    p.slabbox(-4,-7,4,-6,9,TEAL)
    for x in (-4,-2,2,4):
        p.post(x,-7,10,14,IVORY)
        p.set(x,13,-7,BRONZE)
    for x in (-3,0,3):
        p.post(x,-7,11,13,'sea_lantern')
    p.slabbox(-4,-7,4,-6,14,COPPER)
    p.line(-3,15,-7,3,-7,VERDIGRIS)
    p.line(-1,16,-7,1,-7,BRONZE)
    chest(p,'keeper_records','explore','lookout',-4,1,-10,'east')
