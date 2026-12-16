"""The west street. Long ridge pairs leave narrow yards for different winter trades."""
from marches import bark, lamp, slab, stair
from . import household, stores
from .frames import (CHALK, WHITE, bedroom, chest, entry, frame, furnace, loft, logstack,
                     pendulum, sideboard, site, timber_marks)
from .timber import BLUE, BOARD, FACING, RAIL, SILL, TIE


def dwelling(p, key, district, w, d, job, *, upper=None, side=False, steep=False,
             skin=FACING, shingles='deepslate_tile', reward=None):
    """A family has one closed sleeping bay, a hearth and a bench facing the room.
    Leave the north work area and, in long houses, the southern screen to the household.
    """
    assert w>=5 and d>=7 and not (side and upper)
    frame(p,w,d,upper=bool(upper),skin=skin,steep=steep,ridge=shingles,side_entry=side)
    entry(p,key,district,job,w,d,side)
    bedroom(p,w,d,key,job,district,colour='light_blue' if side else 'blue')
    p.line(-w,5,0,w,0,TIE)
    pendulum(p,0,0)
    if upper:
        loft(p,key,district,w,d,upper,loot=reward)
        p.line(-w,10,0,w,0,TIE)
        pendulum(p,0,0,10)
    elif reward:
        chest(p,key+'_box',district,reward,2-w,d-2,'east')
    z = 3 if side else -4
    furnace(p,w-1,z,5 if upper else 8)
    sideboard(p,1-w,2,3,'potted_fern')
    table = d-4
    # Keep the centre path free in the smaller lodges.
    if d>=10:
        if side:
            p.line(1-w,1,table,-1,table,TIE)
            p.line(1-w,1,table+1,-1,table+1,stair('dark_oak','south'))
            p.set(-2,2,table,lamp(False))
        else:
            p.line(2,1,table,w-2,table,TIE)
            p.set(2,2,table,lamp(False))
            p.line(2,1,table+1,w-2,table+1,stair('spruce','south'))
    if d>=12 and not side:
        # A partition for boots, hooks and mittens shelters the leeward bench.
        p.fill(1-w,1,d-5,-2,3,d-5,BOARD)
        p.line(1-w,4,d-5,-2,d-5,TIE)
        for x in range(2-w,-1,2):
            p.set(x,3,d-4,stair('spruce','north',True))
            p.set(x,1,d-4,stair('dark_oak','north'))
    p.mark('sight',key+'_bench',(1,1,2),'living',district=district)


def house_rows(p):
    # South group. The netmaker's short ridge, steep weaver's roof and tanner's
    # upper gallery are deliberately different in a flagless silhouette.
    with site(p,-138,11,3):
        dwelling(p,'netter','longhouses',6,9,'fisherman',shingles='spruce',reward='supply')
        p.line(3,5,-8,3,-2,SILL)
        for z in (-7,-5,-3):
            p.post(3,z,2,4,RAIL)
            p.set(3,1,z,'light_gray_wool')
        household.nets(p)
    with site(p,-107,8):
        dwelling(p,'weaver','longhouses',8,15,'shepherd',steep=True,skin=WHITE)
        p.line(2,1,-12,5,-12,'light_blue_wool')
        for z in (-11,-9,-7):
            p.line(3,4,z,8,z,TIE)
            p.line(3,5,z,8,z,TIE)
            p.line(4,3,z,6,z,'blue_wool' if z==-9 else 'white_wool')
        p.line(-5,1,5,-2,7,'blue_carpet')
        sideboard(p,6,3,5,'flower_pot')
        household.loom(p)
    with site(p,-70,12):
        dwelling(p,'tanner','longhouses',9,14,'leatherworker',upper='drying')
        p.line(3,1,-11,6,-11,'brown_wool')
        p.line(6,1,-9,6,-6,slab('spruce',True))
        p.line(-6,1,5,-4,7,'brown_carpet')
        p.set(-2,1,5,stair('spruce','west'))
        p.set(-2,1,7,stair('spruce','west'))
        household.leather(p)

    # North row turns its entrances to two different lanes.
    with site(p,-138,-38):
        dwelling(p,'pitchman','longhouses',5,14,'fletcher',side=True,steep=True)
        logstack(p,3,-11,8,courses=2,axis='z')
        p.line(2,1,7,3,8,'black_terracotta')
        household.pitch(p)
    with site(p,-106,-39,2):
        dwelling(p,'copyist','longhouses',9,13,'librarian',upper='writing',skin=WHITE,reward='local')
        for x in (2,6):
            p.fill(x,1,-11,x,3,-7,'bookshelf')
        p.line(-7,1,5,-4,6,'white_carpet')
        p.set(-3,1,6,stair('spruce','south'))
        household.copyist(p)
    with site(p,-70,-38,1):
        dwelling(p,'cooper','longhouses',7,10,'toolsmith',shingles='spruce')
        p.line(2,1,-8,4,-7,bark('stripped_spruce','x'))
        p.line(2,1,2,2,5,SILL)
        p.set(2,2,4,'flower_pot')
        household.casks(p)
    # At the old wood yard a north-south ridge gives way to two crosswise stores.
    with site(p,-106,-119,3):
        dwelling(p,'sled_runner','longhouses',8,11,'fletcher',upper='woodpile',steep=True)
        logstack(p,4,-8,6,courses=2,peeled=True)
        p.line(-6,1,5,-3,5,stair('dark_oak','south'))
        household.sled(p)
    with site(p,-107,-89):
        dwelling(p,'glazier','longhouses',8,7,'mason',skin=WHITE)
        p.fill(2,1,-6,4,2,-5,'light_blue_stained_glass')
        p.line(3,1,1,3,4,slab('spruce',True))
        household.glazier(p)
    with site(p,-69,-154,1):
        dwelling(p,'old_cart','longhouses',6,12,'cartographer',steep=True,skin='stripped_birch_wood')
        p.line(3,1,-9,3,-6,'bookshelf')
        p.line(4,1,1,4,6,slab('spruce',True))
        household.route_board(p)
    with site(p,-73,123):
        dwelling(p,'cobbler','longhouses',7,9,'leatherworker',side=True,skin=WHITE)
        logstack(p,4,-8,6,courses=2,axis='z',peeled=True)
        sideboard(p,4,6,3,'flower_pot')
        household.cobbler(p)


def old_store(p):
    # At the second mark the merchant turns into the old winter store. A real stair,
    # a screened upper aisle and the third mark lead round the west stockpile.
    with site(p,-68,-118):
        dwelling(p,'old_store','longhouses',9,12,'fisherman',upper='trader',reward='rare')
        p.line(-7,1,4,-3,4,'hay_block')
        logstack(p,4,-9,5,peeled=True)
        p.fill(-3,6,-4,-3,9,7,FACING)
        p.line(-3,10,-4,-3,7,SILL)
        p.fill(-3,6,1,-3,8,3,None)
        p.line(-8,10,5,-3,5,TIE)
        pendulum(p,-5,5,10)
        p.line(-6,10,-1,-3,-1,TIE)
        pendulum(p,-4,-1,10)
        # Three pale end grains in the screen, visible from the landing.
        for z in (4,5,6):
            p.set(-3,7,z,CHALK)
            p.set(-3,8,z,BLUE)
        p.mark('sight','upper_screen',(-4,6,2),'birch_ends',district='longhouses')
        stores.merchant_store(p)
    with site(p,-47,-102):
        timber_marks(p,0,0,1)
    with site(p,-68,-102):
        timber_marks(p,-5,0,2)
    p.guard('west_patrol',0,(-120,1,40),(-56,1,40),'longhouses')
