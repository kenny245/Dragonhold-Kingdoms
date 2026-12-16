"""Inhabited arc of each roundhouse. Rooms face the street in their own frame."""
from marches import bark, front, jobs, lamp, stair
from .roundhouse import bedside, loft_room, pendant, reward, shell


# profession, roof course, upper storey, reward, materials on the workbench.
# The eight shops are separate rooms. The ninth, books, is the herbarium.
ROOMS = {
    'market': ('farmer',0,False,'local','melon','pumpkin'),
    'guild': ('scribe',3,True,'explore','bookshelf','stripped_oak_wood'),
    'exchange': ('librarian',1,False,None,'smooth_stone','waxed_cut_copper'),
    'smith': ('toolsmith',4,True,None,'polished_andesite','iron_block'),
    'stable': ('leatherworker',2,False,'supply','hay_block','brown_wool'),
    'inn': ('butcher',1,True,None,'oak_planks','white_wool'),
    'royal': ('shepherd',3,True,'local','dark_oak_wood','honeycomb_block'),
    'gems': ('mason',2,False,None,'calcite','amethyst_block'),
    'honey': ('farmer',0,False,'local','honeycomb_block','yellow_wool'),
    'drying': ('cleric',2,False,None,'moss_block','green_wool'),
    'infirmary': ('cleric',3,True,None,'white_wool','red_wool'),
    'archive': ('librarian',1,True,'explore','bookshelf','white_wool'),
    'council': ('scribe',4,True,None,'oak_planks','bookshelf'),
    'traveller': ('fletcher',2,False,'supply','hay_block','white_wool'),
    'wayhouse': ('cartographer',1,True,None,'bookshelf','hay_block'),
    'waystore': ('fisherman',0,False,'supply','spruce_planks','melon'),
    'reed': ('fletcher',1,False,None,'stripped_birch_wood','hay_block'),
    'basket': ('shepherd',0,True,'local','stripped_oak_wood','yellow_wool'),
    'clay': ('mason',4,False,None,'clay','terracotta'),
    'weaver': ('shepherd',3,False,None,'green_wool','orange_wool'),
    'hide': ('leatherworker',2,False,'local','cauldron','brown_wool'),
    'choir': ('librarian',2,True,None,'note_block','bookshelf'),
    'scribe': ('scribe',1,False,None,'bookshelf','smooth_stone'),
    'splitter': ('toolsmith',0,False,None,'oak_wood','stripped_oak_wood'),
    'resin': ('shepherd',3,True,'explore','honeycomb_block','orange_stained_glass'),
    'binder': ('fletcher',2,False,None,'stripped_oak_wood','dark_oak_wood'),
    'joiner': ('fletcher',1,False,None,'oak_planks','stripped_birch_wood'),
    'stool': ('farmer',4,False,None,'moss_block','oak_wood'),
    'racks': (None,2,False,'local','stripped_birch_wood','stripped_oak_wood'),
    'charcoal': ('armorer',1,False,None,'coal_block','stripped_dark_oak_wood'),
    'seed': ('farmer',0,True,None,'hay_block','melon'),
    'graft': ('farmer',3,False,'local','oak_wood','moss_block'),
    'basket_shed': (None,1,False,None,'stripped_oak_wood','hay_block'),
    'potter': ('mason',4,True,None,'terracotta','green_terracotta'),
}


def occupation(p,name,job,w,district):
    """A floor-height walk round the end of a screen connects the two work faces."""
    bedside(p,-1,-w+2)
    p.line(0,1,-w+2,1,-w+2,'oak_planks')
    p.set(0,2,-w+2,lamp(False))
    p.set(1,2,-w+2,'potted_fern')
    p.line(-2,1,-w+4,0,-w+4,p.plank)
    p.line(-2,2,-w+4,0,-w+4,'oak_fence')
    p.set(-2,3,-w+4,bark('oak','x'))
    p.line(-1,3,-w+4,0,-w+4,bark('oak','x'))
    p.set(-4,1,0,jobs[job])
    p.home('house_'+name,job,(-3,1,0),(-1,1,-w+2),(-4,1,0),district)
    # Closed wood cabinets take the place of ubiquitous loot chests.
    p.set(-4,1,2,'oak_planks')
    p.set(-4,2,2,'potted_azure_bluet')
    if w>=8:
        p.fill(-w+2,1,-1,-w+2,2,1,'bookshelf' if job in ('scribe','librarian') else p.plank)
        p.set(-w+2,3,-1,lamp(False))
        p.set(-w+2,3,1,'potted_oak_sapling')


def counter(p, name, district, service, w):
    p.line(-2,1,1,-2,3,'stripped_oak_wood')
    p.set(-2,1,2,'waxed_cut_copper' if service in ('exchange','gems') else 'stripped_birch_wood')
    p.set(-2,2,3,lamp(False))
    p.mark('shop','desk_'+name,(-2,1,2),service,(-1,1,2),district)
    if service=='inn':
        # The guest has a private alcove accessible through the break on the east.
        bedside(p,1,-4,'yellow')
        p.line(0,1,-4,0,-3,'bookshelf')
        p.line(0,2,-4,0,-3,p.fence)
        p.set(0,3,-4,lamp(False))
        p.mark('guest','fern_room',(1,1,-4),'fern_room',(2,1,-4),district)
    elif service=='stable':
        p.line(-2,0,4,2,w+2,'polished_andesite')
        p.mark('paddock','antler_paddock',(0,1,7),'antler_paddock',district=district)
    elif service=='market':
        p.mark('delivery','forest_bales',(0,1,6),'forest_bales',district=district)
    elif service=='guild':
        p.mark('relief','almoner',(0,1,3),'oak_alms',district=district)


def kiln(p, w, fuel):
    """A sealed cold forge keeps the orange hearth light off the timber."""
    wall = 'polished_blackstone_bricks' if fuel=='coal_block' else 'bricks'
    for z in (-2,0):
        p.fill(w-4,1,z,w-2,3,z,wall)
    p.fill(w-2,1,-1,w-2,4,-1,wall)
    p.line(w-4,4,-2,w-2,0,wall)
    p.set(w-3,1,-1,'shroomlight')
    p.set(w-4,1,-1,'orange_stained_glass')
    p.set(w-3,2,-1,'iron_bars')
    p.set(w-4,3,-1,stair('stone_brick','east',True))
    p.line(w-4,1,2,w-3,2,fuel)


def workbench(p, w, name, style, loft, wares):
    """Windows overlook specific stages rather than a duplicate villager POI."""
    right = w-3
    if name in ('smith','charcoal','potter'):
        kiln(p,w,'coal_block' if name!='potter' else 'terracotta')
    elif name in ('market','stable'):
        # Lowered pen rails around the side bays and a through-width cart entrance.
        for j in (-1,1):
            for z in (-5,4,7):
                p.line(j*5,1,z,j*(w-3),z,'oak_fence')
            p.line(j*6,1,5,j*(w-4),6,wares[0])
            p.set(j*6,2,5,wares[1])
            p.line(j*5,3,4,j*5,7,bark('oak','z'))
            for z in (4,7):
                p.set(j*5,2,z,bark('oak'))
            p.set(j*5,2,6,lamp())
        p.line(4,1,-4,4,1,'stripped_oak_wood')
        for z in (-3,-1,1):
            p.set(4,2,z,wares[z%3//2])
    elif name in ('weaver','royal','basket','resin','binder','joiner','reed'):
        # A real woven sample on a peg frame. The lamp workshop has a lit lens.
        for z in (-2,2):
            p.post(right,z,1,4,bark('oak'))
        p.line(right,4,-2,right,2,bark('oak','z'))
        for z in range(-1,2):
            for y in range(1,4):
                p.set(right,y,z,wares[(z+y)%2])
        if name in ('royal','resin'):
            p.set(right,2,0,'shroomlight')
            p.set(right-1,2,0,'orange_stained_glass')
    elif name in ('honey','graft','seed','drying','infirmary','stool'):
        # Herb samples face the side aisle. Keep the two ends of the hive clear.
        for z in (3,-3):
            p.line(1,1,z,right, z, 'oak_slab type=top')
            for x in range(1,right+1):
                p.set(x,2,z,('potted_fern','potted_azure_bluet','potted_oak_sapling',
                               'potted_dandelion')[(x+z)%4])
            p.set(right,1,z,wares[0])
            p.set(right,2,z,lamp(False))
    else:
        # Book cases, sale samples, and a low dining or work table.
        p.line(right,1,-2,right,2,wares[0])
        p.line(right,2,-1,right,0,wares[1])
        p.set(right,2,2,lamp(False))
        if name in ('exchange','gems'):
            p.set(right,3,0,'yellow_stained_glass')
            p.set(right,2,0,'amethyst_block' if name=='gems' else 'waxed_cut_copper')
        if not loft:
            p.line(1,1,-1,2,-1,'spruce_slab type=top')
            p.set(2,2,-1,'potted_fern')
            p.set(2,1,1,stair('oak','south'))
    if w>=8:
        # A common eating nook just inside the porch but outside of both lanes.
        p.line(-5,1,w-5,-4,w-5,'oak_slab type=top')
        p.set(-5,2,w-5,'potted_fern')
        p.set(-4,1,w-4,stair('spruce','south'))
        if style%2 and not loft:
            p.set(-4,2,w-5,lamp(False))
    elif not name=='honey':
        p.set(1,1,3,stair('spruce','east'))
    p.set(0,0,0,'shroomlight')
    if name not in ('stable','market','honey'):
        p.set(0,1,0,'orange_stained_glass')
    for x,z in ((-2,3),(2,-2)):
        pendant(p,x,4,z)
    if w>=9:
        for x,z in ((-5,4),(0,-w+3),(4,5)):
            if p.get(x,4,z)=='air':
                pendant(p,x,4,z)


def roundhouse(p, name, district, radius, *, trade=None, details=None):
    job, style, loft, prize, first, second = details or ROOMS[name]
    w = radius-3
    cart = name in ('stable','market','racks','basket_shed')
    shell(p,w,style,loft,cart,name in ('honey','racks','resin','splitter'))
    p.mark('door','door_'+name,(0,1,w),name,district=district)
    if job:
        occupation(p,name,job,w,district)
    if trade:
        counter(p,name,district,trade,w)
    workbench(p,w,name,style,loft,(first,second))
    if loft:
        loft_room(p,w,style,name,district,(first,second),prize)
    elif prize:
        reward(p,'stash_'+name,prize,district,1,1,-2,'west')
    if name=='infirmary':
        p.mark('relief','balm',(0,1,3),'herb_balm',district=district)
    if name in ('splitter','resin','stool','honey','graft'):
        p.mark('delivery',name+'_batches',(0,1,2),name+'_batches',district=district)
