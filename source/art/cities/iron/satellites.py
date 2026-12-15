"""The two permanent sites and the additive six phases on the frontier."""
from marches import bark, lamp, slab, stair
from .ridge import pad, way, flight
from .rooms import trade, dwelling, chimney, stock
from .stone import (BRICK, CUT, RIB, BOOT, CAP, BRASS, ASH, TIMBER, LIGHT, beacon,
                    loot, arch, crest, crane, drop)


def terrace(p, w, back, lip, h):
    for z in range(back, lip+1):
        a = w - max(0, 5+back-z)
        p.line(-a,h,z,a,z,ASH if z%4 else CUT)
        if z==lip:
            p.fill(-a,1,z,a,h,z,BRICK)
            for i in range(-a+1,a,5):
                p.post(i,z,1,h,RIB)
                p.set(i,h-1,z,BRASS)


def village(p, variant):
    """Low furnace yard, twin stairs, upper houses overlooking both shops."""
    h = {'A': 8,'B': 7,'C': 6}[variant]
    pad(p,-34,-9,34,30)
    pad(p,-13,31,13,36)
    terrace(p,34,-36,-10,h)
    for x in (-33,33):
        p.line(x,h,-34,x,-32,BRICK)
    way(p,0,36,-3,north=True)
    way(p,-29,9,29)
    way(p,-28,-14,28,h)
    for s in (-1,1):
        flight(p,8*s,-2,0,h,10)
        for z in (4,16,27):
            beacon(p,5*s,z)
        p.guard('heights' if s>0 else 'shelf',1,(s*4,h+1,-14),(s*27,h+1,-14),'ridge')
        p.guard('approach' if s>0 else 'yard',2,(s*2,1,31),(s*2,1,4),'furnace')
    with p.here(20,0,9,1):
        trade(p,'smith','furnace',8,8,'vault')
        loot(p,'apprentice','local','furnace',2,1,-2,'west')
    with p.here(-20,0,9,3):
        trade(p,'market','market',8,7,'ridge',True)
        loot(p,'cornloft','explore','market',2,7,-3,'west')
    for id,job,x,w,d,roof,upper in [
        ('charcoal','butcher',-26,6,6,'flat',False),
        ('dyer','shepherd',-9,7,7,'backed',True),
        ('porter','leatherworker',9,7,6,'ridge',False),
        ('quarrier','mason',26,6,7,'flat',True)
    ]:
        with p.here(x,h,-26):
            dwelling(p,id,job,'ridge',w,d,roof,upper,not upper)
            if id=='quarrier':
                loot(p,'workers_lunch','local','ridge',2,7,-3,'west')
    chimney(p,18,24,20)
    crane(p,-22,24)
    stock(p,-14,24,5,'raw_iron_block')
    arch(p,0,31,0,4,7)
    crest(p,0,11,31)
    loot(p,'wayfood','supply','market',-8,1,29,'east')
    p.mark('gate','south',(0,1,31),'cart',district='market')
    p.mark('road','to_capital',(0,1,35),'capital',district='market')
    p.mark('delivery','ore',(13,1,26),'ore',district='furnace')
    p.mark('landmark','stack',(18,1,29),'furnace',district='furnace')
    p.route('circuit',(0,1,35),(0,1,9),p.markers['market_desk'].stand,
            (-8,1,-2),(-8,h+1,-14),(8,h+1,-14),(8,1,-2),
            p.markers['smith_desk'].stand,(0,1,9),(0,1,35))


def keep(p, variant):
    """Repeated covered arches and two lateral stairs up the black rock."""
    h = {'A': 9,'B': 8,'C': 7}[variant]
    pad(p,-26,-3,26,23)
    pad(p,-9,24,9,28)
    terrace(p,26,-27,-4,h)
    way(p,0,28,13,north=True)
    way(p,-21,15,21)
    way(p,-22,-7,22,h)
    for s in (-1,1):
        flight(p,20*s,9,0,h,14)
        way(p,s*20,15,9,north=True)
        for z in (13,21):
            beacon(p,s*23,z,5)
        with p.here(11*s,h,-18):
            dwelling(p,'guide' if s<0 else 'porter','cartographer' if s<0 else 'toolsmith',
                     'watch',7,6,'ridge' if s<0 else 'flat',True,s<0)
            if s>0:
                loot(p,'keepers_log','explore','watch',2,7,-3,'west')
        p.guard('east' if s>0 else 'west',2,(s*19,1,15),(s*2,1,15),'pass')
        p.guard('lookout' if s>0 else 'return',1,(s*19,h+1,-7),(s*2,h+1,-7),'watch')
    with p.here(0,0,6):
        trade(p,'market','pass',8,6,'flat')
    for x in (-16,-8,0,8,16):
        for z in (18,22):
            arch(p,x,z,0,3,7)
        p.line(x-4,8,18,x+4,22,BOOT)
        p.line(x-3,9,18,x+3,22,BRICK)
        drop(p,x,8,20,6)
    crest(p,0,11,22)
    p.post(0,-17,h+1,h+6,TIMBER)
    p.blockflag(0,h+11,-17)
    p.line(3,h+10,-17,4,-17,'black_wool')
    loot(p,'pass_rations','supply','pass',13,1,19,'west')
    p.mark('gate','south',(0,1,22),'cart',district='pass')
    p.mark('road','directions',(8,1,16),'capital',district='pass')
    p.mark('sight','watch_view',(0,h+1,-7),'view',district='watch')
    p.route('patrol',(0,1,27),(0,1,15),p.markers['market_desk'].stand,(0,1,15),
            (20,1,15),(20,h+1,-7),(-20,h+1,-7),(-20,1,15),(0,1,15),(0,1,27))


def border(p):
    """Keep the Charter's six addresses, crop rows, logs, quarry and five patrols.
    A furnace deck over the third phase workroom is reached by its own side stair.
    """
    # Continuous joists support the inherited short beam ends and hanging lights.
    for phase,x,z,h in [(2,-12,11,4),(4,-15,-15,4),(4,15,-15,4),(4,-15,-5,9),(4,15,-5,9)]:
        p.rank=phase
        for a in range(-3,4):
            for b in ((-2,0,2) if h==4 else (0,)):
                if p.get(x+a,h,z+b)=='air':
                    p.set(x+a,h,z+b,bark('dark_oak','x'))
    p.rank=1
    loot(p,'camp_food','supply','camp',-4,1,-3)
    for x in (-7,7):
        p.set(x,1,-3,RIB)
        p.set(x,2,-3,BRASS)

    p.rank=2
    # Dressed stone granary ledge at the edge of the original field.
    p.line(-16,0,17,-8,17,CUT)
    p.line(-16,0,18,-8,18,ASH)
    for x in (-16,-9):
        p.post(x,17,1,4,RIB)
        p.set(x,3,17,BRASS)
    p.line(-16,5,17,-9,17,bark('dark_oak','x'))
    p.line(-16,5,18,-9,18,slab(CAP))
    loot(p,'farm_meal','local','farm',-11,1,17,'south')

    p.rank=3
    # Only the new workshop's gable changes. The lower floor, bed and desk are preserved.
    for (x,y,z),stage in tuple(p.log.items()):
        if stage==3 and 7<=x<=17 and 6<=z<=16 and y>=5:
            p.set(x,y,z,None)
    p.line(18,0,5,19,16,ASH)
    p.line(7,5,6,19,16,CUT)
    for z in (11,16):
        p.post(19,z,1,4,RIB)
        p.set(19,2,z,BRASS)
    for a in range(5):
        p.line(18,1+a,6+a,19,6+a,stair('deepslate_brick','south'))
        if a<4:
            p.fill(18,2+a,6+a,19,5,6+a,None)
        if a:
            p.line(18,a,6+a,19,6+a,BRICK)
    p.line(7,6,6,17,6,BRICK)
    p.line(7,6,16,19,16,BRICK)
    p.line(7,6,6,7,16,BRICK)
    p.line(19,6,11,19,16,BRICK)
    p.set(19,6,11,None)
    for x in (8,16):
        p.set(x,7,6,lamp(False))
        p.set(x,7,16,lamp(False))
    # Copper furnace on a nonflammable shelf.
    p.fill(9,6,8,11,9,10,BOOT)
    p.set(10,7,9,LIGHT)
    p.set(10,7,10,'orange_stained_glass')
    p.post(10,9,10,15,'bricks')
    p.set(10,14,9,BRASS)
    p.set(10,16,9,slab(CAP))
    stock(p,10,14,4,'raw_iron_block',6)
    loot(p,'deck_samples','explore','yard',15,6,9)

    p.rank=4
    # Old attic chests were set dressing. No second set of claimable containers.
    for pos,state in tuple(p.cells.items()):
        if p.log[pos]==4 and state.startswith('chest'):
            p.set(*pos,'bookshelf')
    for x,use in [(-8,'market'),(8,'smith')]:
        p.set(x,1,3,BOOT)
        p.set(x,2,3,'hay_block' if x<0 else 'raw_iron_block')
        p.mark('shop',use+'_stall',(x,1,3),use,(x,1,4),'exchange')

    p.rank=5
    p.line(-18,0,18,-17,18,ASH)
    for s in (-1,1):
        p.line(9*s,15,22,10*s,22,'black_wool')
    p.line(-4,0,26,4,26,CUT)
    arch(p,0,26,span=3,rise=6)
    for x in (-3,3):
        p.set(x,7,26,BRASS)
    drop(p,0,7,26,6)

    p.rank=6
    p.line(-5,13,-12,5,-12,BRICK)
    p.line(-5,14,-12,5,-12,BRASS)
    p.post(0,-12,10,13,RIB)
    crest(p,0,14,-11)
    for x in (-4,4):
        drop(p,x,13,-12,11)
