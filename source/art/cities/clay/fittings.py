"""Street-level fittings. The entry is on the south, the private room to the north.
Keep the right aisle open to both the tradesperson and the upper flight.
"""
from marches import bark, front, lamp, slab, stair
from .courts import EARTH, SEAL, LIME, CUT, PAVE, TILE
from .fabric import BEAM, POST, RED, CREAM, LIT, GUILD, SUN, WATER


def textiles(p,key):
    if key in ('harness_maker','post_saddler'):
        # Two saddle trees, with the leather hanging down over the legs.
        for z in (-1,1):
            for x in (-2,0):
                p.set(x,1,z,POST)
                p.set(x,2,z,stair('dark_oak','west' if x else 'east'))
            p.set(-1,2,z,'brown_wool')
            p.set(-1,3,z,'red_carpet')
        p.post(1,-1,1,3,POST)
        p.set(1,4,-1,lamp(False))
    elif key=='madder_picker':
        # Separate drying trays keep loose roots beside the woven samples.
        p.line(-2,1,-1,1,-1,BEAM)
        p.line(-2,1,1,0,1,BEAM)
        p.line(-2,2,-1,-1,-1,'red_wool')
        p.line(-2,2,1,-1,1,'orange_carpet')
        p.set(1,2,-1,lamp(False))
        p.set(0,2,1,'flower_pot')
    elif key=='silk_binder':
        for x in (-2,0):
            p.post(x,-1,1,4,POST)
        for y,hue in enumerate(('pink','orange','red'),1):
            p.line(-1,y,-1,-1,2-y,hue+'_wool')
        p.line(-2,4,-1,0,-1,BEAM)
        p.set(-2,1,1,'white_wool')
        p.set(-2,2,1,lamp(False))
    elif key=='well_tailor':
        p.line(-2,1,-1,0,1,'acacia_planks')
        p.line(-1,2,-1,-1,1,'red_carpet')
        p.line(-1,1,2,-1,2,'red_wool')
        p.set(-2,2,-1,lamp(False))
        p.set(0,2,-1,'white_wool')
        p.seat(1,1,0,'east')
    elif key=='warp_worker':
        # Long horizontal warp stretched between birch rollers.
        p.line(-2,1,-1,1,2,'acacia_planks')
        for x,hue in enumerate(('red','orange','yellow','white'),-2):
            p.line(x,2,0,x,1,hue+'_carpet')
        for z in (-1,2):
            p.line(-2,2,z,1,z,bark('birch','x'))
        p.set(-2,3,2,lamp(False))
    else:
        for x in (-2,1):
            p.post(x,0,1,4,POST)
        p.line(-2,4,0,1,0,BEAM)
        p.line(-1,1,0,0,0,bark('birch','x'))
        p.line(-1,3,0,0,3,'yellow_wool')
        p.line(-1,2,0,0,2,'red_wool')
        p.set(0,1,1,'red_carpet')
        p.set(1,1,1,CUT)
        p.set(1,2,1,lamp(False))
        p.seat(-1,1,2,'south')


def kitchen(p,key):
    if key=='tea_brewer':
        # The low benches leave the east side open to the well.
        p.line(-2,1,-1,-2,2,stair('acacia','west'))
        p.line(-1,1,-1,1,-1,stair('acacia','north'))
        p.line(-1,1,0,1,2,'yellow_carpet')
        p.line(0,1,1,1,1,slab('acacia',True))
        p.set(0,2,1,'flower_pot')
        p.set(1,2,1,lamp(False))
    elif key in ('well_baker','village_baker','post_cook'):
        # An unlit bread oven with a dark mouth and a kneading board.
        p.fill(-2,1,-1,0,2,0,'bricks')
        p.set(-1,2,0,'polished_blackstone')
        p.line(-2,3,0,0,0,slab('brick'))
        p.post(-1,-1,3,5,'bricks')
        p.line(-2,1,1,1,1,'acacia_planks')
        p.set(-1,2,1,'white_carpet')
        p.set(1,2,1,lamp(False))
    elif key=='date_packer':
        for z in (-1,1):
            p.line(-2,1,z,1,z,bark('acacia','x'))
            p.set(-2,2,z,'brown_wool')
            p.set(-1,2,z,'melon' if z<0 else 'pumpkin')
        p.set(0,2,-1,'hay_block')
        p.set(1,2,-1,lamp(False))
    else:
        # Serving nook faces the street. A second bench serves the roof cooks.
        p.line(-2,1,-1,1,-1,CUT)
        p.set(-2,2,-1,'hay_block')
        p.set(-1,2,-1,'pumpkin')
        p.set(1,2,-1,lamp(False))
        p.line(-2,1,0,-2,2,'acacia_planks')
        p.set(-2,2,1,'flower_pot')
        if key=='roof_cooks':
            p.line(0,1,1,1,1,'acacia_planks')
            p.set(0,2,1,'melon')
        else:
            p.line(-1,1,2,1,2,stair('acacia','south'))


def glass(p,key):
    # Backlit test pieces, with the samples facing the aisle.
    if key=='stone_polisher':
        p.line(-2,1,-1,1,-1,'polished_blackstone')
        for x,h in ((-2,2),(-1,3),(0,4)):
            p.post(x,-1,2,h,'cyan_stained_glass')
            p.set(x,h,-1,'lime_stained_glass')
        p.line(-1,1,1,1,1,'polished_blackstone')
        p.set(-1,2,1,'amethyst_block')
        p.set(0,2,1,'purple_stained_glass')
    elif key=='glass_blower':
        # Finished pieces cool by the window, opposite the brick furnace.
        p.line(-2,1,-1,1,-1,'bricks')
        for x in (-2,1):
            p.post(x,-1,2,4,POST)
        p.line(-2,4,-1,1,-1,BEAM)
        p.line(-1,2,-1,0,-1,'orange_stained_glass')
        p.line(-1,3,-1,0,-1,'chain')
        p.line(-2,1,1,1,1,slab('acacia',True))
        p.set(-2,2,1,'yellow_stained_glass')
        p.set(-1,2,1,'cyan_stained_glass')
    else:
        p.line(-2,1,-1,-2,2,TILE)
        p.line(-2,4,-1,-2,2,bark('acacia','z'))
        for z,hue in enumerate(('cyan','light_blue','yellow','orange'),-1):
            p.post(-2,z,2,3,hue+'_stained_glass')
        p.line(-1,1,0,1,0,'acacia_planks')
        p.set(-1,2,0,'orange_stained_glass')
        p.set(1,1,1,CUT)
    p.set(1,2,1,lamp(False))


def earthenware(p,key):
    if key in ('jar_family','village_jars','water_carrier'):
        # Paired jars on a yoke for the carrier, staggered pieces in the potter's room.
        for x,z in ((-2,-1),(0,-1 if key=='water_carrier' else 1)):
            p.set(x,1,z,EARTH)
            p.set(x,2,z,front('orange_glazed_terracotta','south'))
            p.set(x,3,z,'red_sandstone_wall')
        if key=='water_carrier':
            p.line(-2,4,-1,0,-1,BEAM)
            p.set(-1,3,-1,'chain')
        p.set(1,1,-1,CUT)
        p.set(1,2,-1,lamp(False))
    elif key=='kiln_loader':
        p.line(-2,1,-1,1,1,'bricks')
        for z in (-1,1):
            p.line(-2,2,z,-1,z,'clay')
            p.set(-2,3,z,slab(TILE))
        p.set(0,2,1,'flower_pot')
        p.set(1,2,-1,lamp(False))
    else:
        # A framed tile panel in the seal shop and a low drying rack at the market.
        for x in (-2,1):
            p.post(x,-1,1,4,POST)
        p.line(-2,4,-1,1,-1,BEAM)
        for h in (1,3):
            p.line(-1,h,-1,0,-1,slab('acacia',True))
        if key=='seal_cutter':
            for x in (-1,0):
                for h in (2,3):
                    p.set(x,h,-1,front(RED,('south','west','north','east')[x*2+h]))
            p.line(-1,1,1,1,1,CUT)
            p.set(-1,2,1,CREAM)
        else:
            p.set(-1,2,-1,'flower_pot')
            p.set(0,2,-1,TILE)
            p.line(-2,1,1,1,1,slab('acacia',True))
            p.set(-2,2,1,'clay')
        p.set(1,2,1,lamp(False))


def channel_table(p,registry):
    # Glazed channels represent the measured branches. The actual canal stays outside.
    if registry:
        p.fill(-2,1,-1,-2,3,2,'bookshelf')
        p.line(-2,4,-1,-2,2,slab('acacia'))
    else:
        for z in (-1,1):
            p.post(-2,z,1,4,TILE)
            p.set(-2,3,z,LIME)
        p.line(-2,4,-1,-2,1,bark('acacia','z'))
    p.line(-1,1,-1,1,1,CUT)
    p.line(0,1,-1,0,1,'light_blue_terracotta')
    p.set(-1,1,0,'cyan_terracotta')
    p.set(1,1,0,front('light_blue_glazed_terracotta','south'))
    p.set(1,2,-1,lamp(False))
    p.set(-1,2,1,slab(PAVE))


def archive(p,key):
    p.fill(-2,1,-1,0,2,-1,'bookshelf')
    p.line(-2,3,-1,0,-1,slab('acacia',True))
    p.line(-2,1,1,1,1,'acacia_planks')
    p.set(-2,2,1,lamp(False))
    p.set(-1,2,1,'white_carpet')
    if key=='canal_atlas':
        p.line(-2,4,-1,-1,-1,'bookshelf')
        p.set(0,2,1,'light_blue_carpet')
        p.set(1,2,1,'cyan_carpet')
    elif key=='petition_reader':
        p.line(-2,1,2,0,2,stair('acacia','south'))
        p.set(1,2,1,'flower_pot')
    else:
        p.fill(-2,1,0,-2,3,0,'bookshelf')
        p.seat(0,1,0,'north')
        p.set(1,2,1,'brown_wool')


def fitting(p,key,goods):
    """A four-wide bay, independent of the actual bed, job block and counter."""
    if key in ('tea_brewer','post_cook') or goods=='fruit':
        kitchen(p,key)
    elif key in ('irrigator','water_registry'):
        channel_table(p,key=='water_registry')
    elif key=='money_weigher':
        p.line(-2,1,-1,-2,2,stair('acacia','west'))
        p.line(-1,1,-1,0,2,'acacia_planks')
        for z in (-1,1):
            p.set(-1,2,z,'cut_copper_slab')
            p.set(0,2,z,slab(PAVE))
        p.set(0,2,2,lamp(False))
        p.seat(1,1,0,'east')
    elif key=='kiln_smith':
        p.line(-2,1,0,1,0,'polished_blackstone')
        for x in (-2,1):
            p.post(x,0,2,4,POST)
        p.line(-1,4,0,0,0,BEAM)
        p.set(-1,3,0,'chain')
        p.set(-1,2,0,'cut_copper')
        p.set(0,2,0,'polished_andesite')
        p.set(1,1,1,TILE)
        p.set(1,2,1,lamp(False))
    elif goods=='glass':
        glass(p,key)
    elif goods=='books':
        archive(p,key)
    elif goods=='cloth':
        textiles(p,key)
    else:
        earthenware(p,key)


def tower_hall(p,district,goods):
    """The public hall uses the west bay. Keep both entrances and the stair landing clear."""
    cloth=goods=='cloth'
    with p.here(-4,0,1):
        if district==WATER:
            # Light and dark ticks line up with the bands on the clock.
            p.line(-1,1,-3,-1,2,CUT)
            for z in range(-3,3):
                p.set(-1,2,z,'cyan_stained_glass' if z%2 else 'light_blue_stained_glass')
                p.post(-2,z,1,3 if z%2 else 2,TILE)
                p.set(-2,3 if z%2 else 2,z,CREAM)
            p.set(-1,1,0,LIT)
        elif district==SUN and not cloth:
            p.fill(-2,1,-2,-2,4,2,'bookshelf')
            p.set(-2,3,0,LIT)
            p.line(-1,1,-1,0,1,CUT)
            p.set(0,1,0,front('yellow_glazed_terracotta','east'))
            for z in (-1,1):
                p.seat(1,1,z,'east')
        elif district==GUILD and not cloth:
            for x in (-2,0):
                p.post(x,0,1,4,POST)
            p.line(-2,4,0,0,0,BEAM)
            p.line(-1,1,-1,-1,1,'acacia_planks')
            p.set(-1,2,-1,'brown_wool')
            p.set(-1,2,1,'orange_wool')
            p.set(-1,3,0,'chain')
            p.set(-1,2,0,'cut_copper_slab type=top')
        elif cloth:
            # Bolt storage at the trade gate, hanging livery at the palace.
            for z in (-2,2):
                p.post(-1,z,1,5,POST)
            p.line(-1,5,-2,-1,2,bark('acacia','z'))
            for z,hue in enumerate(('red','yellow','red'),-1):
                if district==GUILD:
                    p.line(-1,1,z,0,z,hue+'_wool')
                    p.set(-1,2,z,'white_wool')
                else:
                    p.post(-1,z,2 if z else 3,4,hue+'_wool')
            if district==SUN:
                p.line(0,1,-1,0,1,TILE)
                p.set(0,2,0,front(RED,'east'))
            elif district!=GUILD:
                p.line(0,1,-1,0,1,stair('acacia','west'))
        else:
            p.line(-1,1,-2,-1,2,stair(PAVE,'west'))
            p.line(0,1,-2,1,2,'orange_carpet')
            for z in (-2,2):
                p.set(0,1,z,SEAL)
                p.set(0,2,z,CREAM)
                p.set(0,3,z,slab(TILE))

    # Preserve the low pile underfoot on the full turn onto the first flight.
    for x in (-2,-1,0,1):
        for z in (3,4,5):
            if district==WATER:
                hue='cyan' if x==-2 or z==5 else 'light_blue'
            elif district==SUN:
                hue='yellow' if abs(x)+abs(z-4)==1 else 'red'
            elif district==GUILD:
                hue='orange' if (x+z)%3 else 'white'
            else:
                hue='yellow' if z==4 else 'red'
            p.set(x,1,z,hue+'_carpet')
