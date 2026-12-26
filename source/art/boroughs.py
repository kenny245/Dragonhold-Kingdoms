"""1.4 village and keep districts. Local north is the head of the market.
Use the project's CityPlan/Charter transforms, work markers and binary encoders.
Run python -B art/boroughs.py [--check] from source.
"""
import argparse
from collections import Counter
import json
from pathlib import Path
import tempfile

from cityplan import CityPlan, Markers, Mark, NATIONS, KINDS
from frontier import Charter, POST_PHASES
from marches import bark, front, stair, slab, full, lamp, jobs, rotate, step, seq
from livery import DATA, RES
from citycheck import check, flood, floor, block
from citypack import encode, catalogue, Writer

# wood, beam, base, trim, plaster, roof stair, ridge stair, heraldry, accent, glazing
PALETTES = (
    'oak spruce stone_bricks polished_andesite white_terracotta waxed_cut_copper deepslate_tile orange white orange',
    'spruce dark_oak stone_bricks polished_andesite light_gray_terracotta deepslate_tile spruce blue light_blue light_blue',
    'birch dark_oak calcite quartz_bricks white_terracotta purpur dark_oak purple magenta magenta',
    'oak spruce smooth_sandstone bricks white_terracotta brick spruce yellow white yellow',
    'dark_oak birch mossy_stone_bricks stone_bricks stripped_oak_wood mossy_stone_brick dark_oak green lime lime',
    'mangrove jungle sandstone prismarine_bricks white_terracotta waxed_oxidized_cut_copper prismarine_brick cyan white cyan',
    'acacia dark_oak smooth_sandstone cut_sandstone orange_terracotta smooth_red_sandstone smooth_sandstone red orange orange',
    'spruce dark_oak deepslate_bricks polished_blackstone_bricks gray_terracotta polished_blackstone_brick deepslate_tile black orange orange',
)
MARKET = json.loads((RES/'data/dragonkingdoms/market/goods.json').read_text('utf8'))


def style(p, h):
    (p.wood, p.beam, p.wall, p.stone, p.wattle, p.roof, p.rib,
     p.dye, p.accent, glass) = PALETTES[h].split()
    p.h=h
    p.plank=p.wood+'_planks'
    p.fence=p.wood+'_fence'
    p.flag=p.dye+'_wall_banner'
    p.pane=glass+'_stained_glass_pane'
    p.col=p.dye+'_wool'
    p.shutter=p.beam+'_trapdoor'
    p.walk=[p.wall]*5+[p.stone,'smooth_stone',p.wall]
    p.road='gravel' if h==7 else 'coarse_dirt'
    p.terrain='sandstone' if h in (5,6) else 'grass_block'
    p.market_changes=[]
    p.market_work=[]
    p.market_homes={}
    p.yards=MARKET['towns'][h][p.kind]


class MarketCharter(Markers,Charter):
    """Retain all six districts, six numbered households and five guard posts."""
    def __init__(self,h):
        super().__init__(h)
        self.markers={}


def border(p):
    return isinstance(p,MarketCharter)


def marker(p,kind,id,at,profile='',stand=None,district='market'):
    if not border(p) or kind in ('loot','shop','upgrade','sight'):
        p.mark(kind,id,at,profile,stand,district)


def improve(p,batch,at,replacement):
    # Embed an exact precondition, a rotated result and the existing phase.
    # A later edit must never become a free city-owned replacement.
    p.market_changes.append((p.at(*at),batch,p.rank,rotate(replacement,p.o[3])))


def resident(p,name,job,x):
    bed=p.dye+'_bed'
    p.set(x,1,-1,front(bed,'south','part=head'))
    p.set(x,1,-2,front(bed,'south','part=foot'))
    state=jobs[job]
    if job in ('butcher','armorer'):state=front(state,'south')
    p.set(x,1,1,state)
    feet=(0 if x<0 else 2,1,2)
    p.market_homes[name]=len(p.beds)
    if border(p):
        a,y,b=p.at(*feet)
        bx,_,bz=p.at(x,1,-1)
        jx,_,jz=p.at(x,1,1)
        p.beds.append((job,a,y-1,b,bx,bz,jx,jz))
        p.cabin.append(p.rank)
    else:
        p.home(name,job,feet,(x,1,-1),(x,1,1),'market')


def chest(p,name,at,profile='supply'):
    x,y,z=at
    p.set(x,y,z,front('chest','south'))
    marker(p,'loot',name,at,profile,(x,y,z+1))


def lantern_post(p,x,z):
    p.set(x,1,z,p.stone)
    p.post(x,z,2,3,p.fence)
    p.set(x,4,z,lamp(False))


def roof(p,kind):
    # Different silhouettes: bell-shaped high gables, a dry terrace with
    # a cornice, pronounced alpine braces, and shallow copper harbour roofs.
    if p.h==6:
        p.slabbox(-5,-4,5,4,6,'smooth_sandstone')
        for turn in range(4):
            with p.here(0,0,0,turn):
                w,d=(5,4) if turn%2==0 else (4,5)
                p.line(-w,6,d,w,d,stair('smooth_red_sandstone','north',True))
                p.line(1-w,7,d,w-1,d,slab('smooth_red_sandstone'))
                for x in (-w,0,w):
                    p.set(x,7,d,'chiseled_red_sandstone')
                    p.set(x,8,d,slab('smooth_sandstone'))
        if kind in ('inn','store'):
            for y,r in ((7,3),(8,2),(9,1)):
                p.slabbox(-r,-r,r,r,y,'red_sandstone')
                p.band(r,r,y,slab('smooth_red_sandstone',True))
            p.set(0,10,0,'waxed_cut_copper')
            p.set(0,11,0,'lightning_rod')
        return
    steep=p.h in (1,2,7)
    for x in range(-5,6):
        n=5-abs(x)
        rise=n if steep else n//2
        y=5+rise
        face='east' if x<0 else 'west'
        for z in range(-4,5):
            trim=abs(z)==4 or z==0 and p.h in (1,4)
            k=p.rib if trim else p.roof
            state=stair(k,face) if steep or n%2==0 else slab(k,True)
            if not x:state=full(p.rib)
            p.set(x,y,z,state)
            if y>5 and abs(z)==3:
                p.post(x,z,5,y-1,bark(p.beam) if x%3==0 else p.wattle)
        for sign in (-1,1):
            if abs(x)==5:p.set(x,4,sign*3,stair(p.beam,face,True))
            if abs(x)==2 and steep:
                p.set(x,6,sign*3,p.pane)
                p.set(x,5,sign*4,slab(p.wood,True))
    ridge=10 if steep else 7
    p.line(0,ridge+1,-4,0,4,slab(p.rib))
    for z in (-4,4):p.set(0,ridge+1,z,full(p.rib))
    p.set(0,6,4,front(p.flag,'south'))
    if p.h==2:
        p.set(0,10,0,'amethyst_block')
        p.set(0,11,0,'end_rod')
    if p.h==4:
        for x in (-4,-3,4):p.set(x,6,2,'azalea_leaves persistent=true distance=1')


def kitchen(p):
    # Keep the smith/inn's actual job-site untouched. These are independent
    # semantic decoration states resolved on both client and server.
    p.line(1,1,-2,3,-2,p.stone)
    p.set(2,1,-2,'dk_stove facing=south')
    p.set(2,2,-2,'dk_cooking_pot facing=south')
    p.set(3,2,-2,'dk_cutting_board facing=south')
    p.set(1,2,-2,'dk_basket facing=south')
    p.line(1,1,0,3,0,p.plank)
    p.set(1,2,0,'dk_roast_chicken_block facing=south')
    p.set(3,2,0,'dk_honey_glazed_ham_block facing=south')
    for x in (1,3):
        p.set(x,1,1,stair(p.wood,'south'))
    p.set(2,2,0,'dk_shepherds_pie_block facing=south')
    p.set(1,4,-2,front(p.shutter,'north','half=top open=false'))


def house(p,x,z,turn,name,job=None,partner=None,loot=None):
    with p.here(x,0,z,turn):
        p.slabbox(-4,-3,4,3,0,p.plank)
        for r in range(4):
            with p.here(0,0,0,r):
                w,d=(4,3) if r%2==0 else (3,4)
                p.fill(-w,1,d,w,4,d,p.wattle)
                p.line(-w,1,d,w,d,p.wall)
                p.line(-w,4,d,w,d,bark(p.beam,'x'))
                for a in (-w,0,w):
                    p.post(a,d,1,4,bark(p.beam))
                    p.set(a,1,d,p.stone)
                for a in (-2,2):
                    p.post(a,d,2,3,p.pane)
                    if min(map(abs,(p.at(a,1,d+1)[0],p.at(a,1,d+1)[2])))<=1:continue
                    p.set(a,1,d+1,slab(p.beam,True))
                    p.set(a+(1 if a<0 else -1),2,d+1,front(p.shutter,'south','open=true'))
        # Front porch and door, sill, corbels, trade sign and a lantern.
        p.slabbox(-2,4,2,5,0,p.stone)
        for y,half in ((1,'lower'),(2,'upper')):
            p.set(0,y,3,front(p.wood+'_door','south','half='+half))
        for a in (-2,2):
            p.post(a,4,1,3,p.fence)
            p.set(a,1,4,p.stone)
            p.set(a,3,5,stair(p.wood,'north',True))
        p.line(-2,4,4,2,4,bark(p.beam,'x'))
        p.line(-2,4,5,2,5,slab(p.rib))
        p.set(-2,2,5,front(p.wood+'_wall_sign','south'))
        p.set(1,3,4,lamp())
        p.set(-1,3,4,front(p.flag,'south'))
        marker(p,'door',name+'_entry',(0,1,3),'',(0,1,4))
        roof(p,name)
        p.slabbox(-3,-2,3,2,5,p.plank)
        for ax in (-2,2):p.line(ax,4,-2,ax,2,bark(p.beam,'z'))
        p.set(0,4,0,lamp())
        p.set(-2,1,-2,'bookshelf')
        p.set(-2,2,-2,lamp(False))
        p.set(-1,1,0,p.dye+'_carpet')
        if job:resident(p,name+'_master',job,-3)
        if partner:resident(p,name+'_hand',partner,3)
        if loot:chest(p,name+'_chest',(-1,1,-2),loot)
        if name=='inn':
            kitchen(p)
            p.set(-2,1,1,p.dye+'_carpet')
        elif name=='smith':
            p.set(1,1,-2,front('blast_furnace','south'))
            p.set(2,1,-2,'anvil')
            p.set(1,2,-2,'iron_bars')
        elif name=='store':
            p.set(2,1,-2,'dk_carrot_crate')
            p.set(2,2,-2,'dk_potato_crate')
            p.set(2,1,-1,'dk_cabbage_crate')
            p.set(3,1,-1,'dk_basket')
            marker(p,'delivery','public_yard',(0,1,-1),'supply',(0,1,1))
        elif name=='yard':
            p.line(1,1,-2,2,-2,bark(p.wood,'x'))
            p.set(2,2,-2,'stone_bricks')
        if name in ('inn','smith') or name.startswith('lane'):
            p.post(3,-3,1,10,'bricks' if p.h not in (6,7) else p.stone)
            p.set(3,10,-3,p.stone)
            p.set(3,11,-3,slab(p.rib))
        cornice(p,name)
        if name in ('inn','smith','yard','store'):
            for a in (-3,3):
                p.set(a,1,3,p.plank)
                improve(p,5,(a,1,3),p.stone)

def stall(p,x,z,turn,name,service,batch):
    with p.here(x,0,z,turn):
        p.slabbox(-2,-2,2,1,0,p.walk)
        for a in (-2,2):
            p.post(a,-1,1,3,p.fence)
            p.post(a,1,1,3,p.fence)
            p.set(a,1,0,p.stone)
        p.line(-1,1,0,1,0,p.plank)
        p.line(-2,4,-1,2,-1,bark(p.beam,'x'))
        p.line(-2,4,1,2,1,bark(p.beam,'x'))
        p.set(-1,3,1,lamp())
        p.set(1,3,1,lamp())
        for a in range(-2,3):
            cloth=p.col if a%2==0 else p.accent+'_wool'
            p.set(a,4,0,cloth)
            p.set(a,4,2,slab(p.wood))
            # A shallow cloth sunshade can be rebuilt into a raised rain roof.
            for b in (-1,0,1):improve(p,batch,(a,6 if b==0 else 5,b),cloth if b else slab(p.rib))
        if name=='ore':
            p.set(-1,2,0,'anvil')
            p.set(1,2,0,'raw_iron_block')
        elif name=='stone':
            p.set(-1,2,0,'bricks')
            p.set(1,2,0,bark(p.wood,'x'))
        elif name=='supper':
            p.set(1,1,0,'dk_stove facing=south')
            p.set(1,2,0,'dk_cooking_pot facing=south')
            p.set(-1,2,0,'dk_cutting_board facing=south')
        else:
            p.set(-1,2,0,'dk_tomato_crate')
            p.set(1,2,0,'dk_onion_crate')
            p.set(2,2,0,'dk_basket facing=west')
        marker(p,'shop','stall_'+name,(0,1,0),service,(0,1,-1),'square')


def well(p,z):
    with p.here(0,0,z):
        p.slabbox(-2,-2,2,2,0,p.stone)
        p.band(1,1,1,p.wall)
        p.set(0,1,0,'water')
        for a in (-1,1):
            p.post(a,0,2,4,p.fence)
            p.set(a,4,0,bark(p.beam,'x'))
            p.set(a,3,1,front(p.flag,'south'))
        p.set(0,4,0,bark(p.beam,'x'))
        p.set(0,3,0,'chain')
        p.line(-1,5,0,1,0,bark(p.beam,'x'))
        p.set(0,6,0,bark(p.beam))
        for a in (-2,-1,0,1,2):
            r=5+2-abs(a)
            p.line(a,r,-1,a,1,stair(p.roof,'east' if a<0 else 'west') if a else full(p.rib))
        for k in (-1,1):p.set(k,4,1,lamp())
        finial(p)
        marker(p,'landmark','well',(0,1,0),'well',(0,1,2),'square')


def tower(p,x,z,sign):
    with p.here(x,0,z,0 if sign<0 else 2):
        p.slabbox(-3,-3,3,3,0,p.stone)
        for turn in range(4):
            with p.here(0,0,0,turn):
                p.fill(-2,1,2,2,7,2,p.wall)
                p.post(-2,2,1,7,bark(p.beam))
                p.post(0,2,3,4,'iron_bars')
                p.line(-2,6,2,2,2,p.stone)
                for a in (-2,2):p.set(a,7,3,stair(p.rib,'north',True))
                p.set(0,5,3,front(p.flag,'south'))
        p.fill(0,1,2,0,2,2,None)
        p.slabbox(-3,-3,3,3,8,p.plank)
        p.band(3,3,9,p.fence)
        p.post(0,-1,1,8,front('ladder','south'))
        for a in (-2,2):
            for b in (-2,2):
                p.post(a,b,9,11,bark(p.beam))
                p.set(a,10,b+(1 if b>0 else -1),lamp())
        for r in range(4,0,-1):
            y=15-r
            p.band(r,r,y,slab(p.rib,True))
            p.band(r-1,r-1,y,full(p.roof) if p.h!=2 else 'purpur_block')
        p.post(0,0,15,18,p.fence)
        p.set(0,17,1,front(p.flag,'south'))
        p.set(0,19,0,'lightning_rod')
        p.post(0,0,6,7,'chain')
        p.set(0,5,0,lamp())
        p.set(1,1,0,'barrel')
        p.set(1,2,0,lamp(False))


def industry(p,x,z):
    with p.here(x,0,z):
        p.slabbox(-3,-3,3,3,0,p.walk)
        p.line(-3,1,-3,3,-3,p.fence)
        p.line(-3,1,-3,-3,1,p.fence)
        lantern_post(p,-3,2)
        if p.yards=='MINING':
            p.post(-2,0,1,5,bark(p.beam))
            p.line(-2,5,0,2,0,bark(p.beam,'x'))
            p.post(1,0,3,4,'chain')
            p.set(1,2,0,'raw_iron_block')
            p.line(-1,1,-2,2,-2,'iron_ore')
            p.set(-1,2,-2,'copper_ore')
            p.set(0,1,1,'cauldron')
            p.line(0,1,2,3,2,'rail shape=east_west')
        elif p.yards=='AGRICULTURE':
            p.set(0,0,0,'water')
            for a in (-2,-1,1,2):
                for b in range(-2,2):
                    p.set(a,0,b,'farmland moisture=7')
                    p.set(a,1,b,'wheat age=7' if a<0 else 'carrots age=7')
            p.line(0,1,2,2,2,'hay_block')
            p.set(0,2,2,'dk_carrot_crate')
        elif p.yards=='FISHERY_RIVER':
            p.slabbox(-2,-2,2,2,0,p.plank)
            p.fill(-1,1,-1,1,1,1,p.stone)
            p.set(0,1,0,'water')
            p.post(-2,-2,1,4,p.fence)
            p.post(2,-2,1,4,p.fence)
            p.line(-2,4,-2,2,-2,bark(p.wood,'x'))
            p.line(-1,3,-2,1,-2,'cobweb')
            p.set(2,1,2,'dk_basket')
            p.set(1,1,2,'barrel')
        elif p.yards=='FRONTIER_GARRISON':
            for a in (-2,0,2):
                p.set(a,1,-1,p.fence)
                p.set(a,2,-1,'target')
                p.set(a,3,-1,slab(p.wood))
            p.set(2,1,2,'grindstone')
            p.set(-2,1,2,'hay_block')
        else:
            for k in (-1,0,1):
                p.line(-2,1,k,2,k,bark(p.wood,'x'))
            p.line(-2,2,0,2,0,bark(p.wood,'x'))
            p.set(2,1,2,'stonecutter')
            p.set(0,1,2,p.stone)
            p.set(1,1,2,p.wall)


def finial(p):
    """A silhouette recognizable over the eaves, independent of banner colour."""
    if p.h==1:
        for side in (-1,1):
            for i in range(3):
                p.set(side*(2-i),6+i,0,stair('spruce','east' if side<0 else 'west'))
                p.set(side*(2-i),7+i,0,'snow layers=3')
        p.post(0,0,8,10,'spruce_fence')
        p.set(0,11,0,'soul_lantern')
    elif p.h==2:
        for a in (-1,1):
            p.post(a,0,6,10,'quartz_pillar')
        p.line(-1,10,0,1,0,'chiseled_quartz_block')
        p.set(0,9,0,'bell attachment=ceiling facing=south')
        for r in (2,1):
            p.slabbox(-r,-r,r,r,12-r,'purpur_block')
            p.band(r,r,12-r,slab('purpur',True))
        p.set(0,12,0,'amethyst_block')
        p.set(0,13,0,'end_rod')
    elif p.h in (0,3):
        p.post(0,0,7,10,bark(p.beam))
        p.line(0,10,0,0,2,bark(p.beam,'z'))
        p.set(0,10,2,'chiseled_stone_bricks')
        # Four canvas vanes with a half-turned leading edge.
        for r in range(4):
            for d in range(1,5):
                x,y=step(0,d,r)
                p.set(x,10+y,2,bark(p.wood,'x' if x else 'y'))
                if d>1:
                    x,y=step(1,d,r)
                    p.set(x,10+y,2,'white_wool' if d<4 else p.col)
    elif p.h==4:
        p.post(0,0,6,10,bark('dark_oak'))
        for side in (-1,1):
            p.line(0,9,0,2*side,0,bark('dark_oak','x'))
            p.post(2*side,0,9,10,bark('dark_oak'))
            p.set(2*side,8,0,lamp())
        for x in range(-3,4):
            for z in range(-3,4):
                if x*x+z*z<=10:
                    p.set(x,11,z,p.leaves)
                    if x*x+z*z<6:p.set(x,12,z,'flowering_azalea_leaves persistent=true distance=1')
    elif p.h==5:
        p.post(0,0,7,14,bark('jungle'))
        for y in range(8,14):
            for x in range(1,15-y):
                p.set(x,y,0,'white_wool' if x<14-y else p.col)
        p.line(-1,8,0,5,0,bark('jungle','x'))
        p.set(0,15,0,'lightning_rod')
    elif p.h==6:
        p.set(0,7,0,'chiseled_sandstone')
        p.post(0,0,8,10,'red_sandstone_wall')
        p.band(1,1,8,slab('smooth_sandstone',True))
        p.set(0,11,0,'shroomlight')
        p.set(0,12,0,slab('smooth_red_sandstone'))
    else:
        p.fill(-1,6,0,1,8,0,'polished_blackstone_bricks')
        p.set(0,7,0,'shroomlight')
        for a in (-1,1):
            p.post(a,0,9,11,'deepslate_tiles')
            p.set(a,10,0,'cut_copper')
            p.set(a,12,0,'iron_bars')
            p.set(a,13,0,'lightning_rod')


def cornice(p,kind):
    if kind=='smith':
        for a in (2,3):
            top=12 if a==2 else 10
            p.post(a,-3,5,top,p.wall)
            p.set(a,top-1,-3,'cut_copper')
            p.set(a,top,-3,slab(p.rib))
        p.set(3,1,2,'cauldron')
    if kind=='inn' and p.h!=6:
        # Lantern dormer above the shared table.
        y=8 if p.h in (1,2,7) else 7
        for side in (-1,1):
            p.line(side,y-1,2,side,4,bark(p.beam,'z'))
            p.line(2*side,y,2,2*side,4,stair(p.rib,'west' if side>0 else 'east'))
            p.line(side,y+1,2,side,4,stair(p.roof,'west' if side>0 else 'east'))
        p.set(0,y-1,4,'glowstone')
        p.set(0,y,4,p.pane)
        p.line(0,y+2,2,0,4,slab(p.rib))
        p.line(-1,y-2,4,1,4,p.plank)
    if kind=='store':
        p.post(0,0,7,12,bark(p.wood))
        for side in (-1,1):
            p.set(side,11,0,p.col)
            p.set(side,10,0,p.accent+'_wool')
        p.set(0,13,0,'lightning_rod')
    if kind=='yard':
        p.line(-3,5,4,3,4,bark(p.wood,'x'))
        for a in (-3,3):
            p.post(a,4,1,4,bark(p.wood))
            p.set(a,1,4,p.wall)
            p.set(a,3,5,front(p.flag,'south'))


def gatehouse(p,r):
    with p.here(0,0,r):
        for side in (-1,1):
            x=side*4
            p.fill(x-1,1,-1,x+1,6,1,p.wall)
            p.slabbox(x-1,-1,x+1,1,7,p.stone)
            p.post(x,2,3,5,front(p.flag,'south'))
            p.set(x,1,2,p.stone)
            p.set(x,2,2,lamp(False))
            for a in (-1,1):
                p.set(x+a,8,0,p.wall)
                p.set(x+a,9,0,slab(p.rib))
        p.line(-4,5,0,4,0,bark(p.beam,'x'))
        p.line(-3,6,0,3,0,p.stone)
        p.set(0,4,0,lamp())
        for a in (-1,1):
            p.line(-3,6,a,3,a,stair(p.roof,'south' if a<0 else 'north'))
            p.set(2*a,4,0,stair(p.beam,'east' if a<0 else 'west',True))
        p.line(-3,7,0,3,0,slab(p.rib))
        marker(p,'gate','south',(0,1,0),'main')


def market(p):
    # Keep the through roads and vendor access clear of the 5x5 well.
    p.slabbox(-12,-12,12,12,0,p.walk)
    p.band(12,12,0,p.stone)
    for n in range(-11,12):
        for a in (-1,0,1):
            p.set(a,0,n,p.road)
            p.set(n,0,a,p.road)
    for z in range(4,12):
        for a in (-1,0,1):
            improve(p,0,(a,0,z),'stone_slab type=double')
    well(p,-5 if border(p) else 0)
    stall(p,-6,-8,0,'ore','smith',1)
    stall(p,6,-8,0,'supper','inn',2)
    stall(p,-6,8,2,'stone','royal',3)
    if p.kind==1 or border(p):stall(p,6,8,2,'produce','market',4)
    else:
        p.slabbox(4,6,8,10,0,p.stone)
        p.line(4,1,8,8,8,p.fence)
        p.line(4,2,8,8,8,slab(p.wood))
        p.set(5,2,8,'dk_carrot_crate')
        p.set(7,2,8,'dk_basket')
    for a in (-1,1):
        for b in (-1,1):
            lantern_post(p,10*a,10*b)
            p.set(9*a,1,10*b,'flowering_azalea_leaves persistent=true distance=1')
            p.set(10*a,1,9*b,'flower_pot')
            # A 3x3 noticeboard, benches and hitching rail.
            with p.here(10*a,0,4*b,1 if a>0 else 3):
                p.line(-1,1,0,1,0,p.fence)
                if b<0:
                    p.line(-1,2,0,1,0,p.plank)
                    p.set(0,2,1,front(p.wood+'_wall_sign','south'))
                    p.line(-1,3,0,1,0,slab(p.rib))
                else:
                    p.set(0,1,0,'hay_block')
                    p.set(0,2,0,'dk_potato_crate')
    for x in (-4,4):
        for z in (-3,3):
            p.set(x,1,z,stair(p.wood,'north' if z<0 else 'south'))

def finish_changes(p):
    # A column must always start on solid ground, including corner towers,
    # protruding sign boards and the eaves of an outer cottage.
    for x,y,z in sorted(p.cells):
        if y<=0 or (x,0,z) in p.cells:continue
        if border(p):p.rank=p.log[x,y,z]
        p.set(x,0,z,p.terrain)
    targets=set()
    for i,(at,batch,phase,next_state) in enumerate(p.market_changes):
        before=p.cells.get(at,'air')
        if at in targets or before==next_state:
            raise ValueError(('duplicate work',p.h,at))
        targets.add(at)
        # A shared bill cannot be issued before its last foundation exists.
        p.rank=4 if border(p) and batch==5 else phase
        # The position and precondition are in the same rotated local space.
        marker(p,'upgrade','finish_'+str(i),at,before+'>'+next_state,(0,1,5),'batch_'+str(batch))
    p.rank=0


def core(p):
    house(p,-6,-17,0,'smith','toolsmith',None if border(p) else 'armorer','local')
    house(p,6,-17,0,'inn','butcher',None,'supply')
    house(p,-6,17,2,'yard','mason',None if border(p) else 'fletcher','explore')
    house(p,6,17,2,'store','farmer')
    # The guest bed is deliberately separate from both the family and kitchen.
    with p.here(6,0,-17):
        for z,part in ((2,'head'),(1,'foot')):
            p.set(-1,1,z,front('white_bed','south','part='+part))
        marker(p,'guest','inn_room',(-1,1,2),'inn',(0,1,2))


def walls(p):
    for i in range(4):
        with p.here(0,0,0,i):
            for a in range(-24,25):
                if abs(a)<=3:continue
                p.post(a,24,1,3,p.wall)
                p.set(a,3,24,p.stone)
                if a%3!=0:p.set(a,4,24,p.wall)
                if a%6==0:
                    p.post(a,23,1,4,bark(p.beam))
                    p.set(a,5,23,lamp(False))
    gatehouse(p,24)


def field(p,x,z):
    with p.here(x,0,z):
        p.slabbox(-4,-3,4,3,0,'grass_block')
        p.band(4,3,1,p.fence)
        p.set(0,1,3,front(p.wood+'_fence_gate','south'))
        for a in range(-3,4):
            for b in range(-2,3):
                if not a and not b:
                    p.set(0,0,0,'water')
                else:
                    p.set(a,0,b,'farmland moisture=7')
                    p.set(a,1,b,['wheat age=7','carrots age=7','potatoes age=7'][(a+3)//3])


def build(p):
    style(p,p.h)
    village=p.kind==1
    edge=30 if village else 25
    for x in seq(-edge,edge):
        for z in seq(-edge,edge):
            if abs(x)+abs(z)>edge*2-7:continue
            on_lane=(min(abs(x),abs(z))<=1 or abs(x) in (11,12,22,23) or abs(z) in (11,12,22,23))
            p.set(x,0,z,p.walk if on_lane else p.terrain)
    for r in range(4):
        with p.here(0,0,0,r):
            p.slabbox(-2,21,2,edge+1,0,p.walk)
            p.line(-3,1,21,-3,22,p.fence)
            p.line(3,1,21,3,22,p.fence)
    market(p)
    core(p)
    for x,turn in ((-17,3),(17,1)):
        west=x<0
        house(p,x,-6,turn,'lane_map' if west else 'lane_loom','cartographer' if west else 'shepherd',
              'librarian' if west else 'leatherworker')
        house(p,x,6,turn,'lane_fish' if west else 'lane_smelt','fisherman' if west else 'weaponsmith',
              'farmer' if west else 'toolsmith')
    tower(p,-17,-17,-1)
    industry(p,17,-17)
    if village:
        gatehouse(p,26)
        field(p,-17,17)
        field(p,17,17)
        for side in (-1,1):
            house(p,27*side,-6,1 if side>0 else 3,'croft_'+('east' if side>0 else 'west'),'farmer',None)
            for z in (-17,6,17):
                field(p,27*side,z)
            for z in (-27,27):
                field(p,side*10,z)
                p.smalltree(side*19,z,4)
    else:
        walls(p)
        tower(p,17,17,1)
        field(p,-17,17)
    for x,z in ((-11,-11),(11,11),(-11,11),(11,-11)):
        for a in (4,5,6):p.set(x+(a if x>0 else -a),1,z,p.fence)
        p.set(x+(5 if x>0 else -5),2,z,p.leaves)
    marker(p,'gate','north',(0,1,-edge),'main')
    marker(p,'road','east_lane',(11,1,0),'square')
    marker(p,'road','west_lane',(-11,1,0),'square')
    p.guard('captain',0,(2,1,21),(2,1,12),'square')
    p.guard('gate_west',1,(-2,1,23),(-2,1,13),'square')
    p.guard('gate_east',2,(11,1,-2),(11,1,8),'square')
    p.guard('high_road',1,(-11,1,-4),(-11,1,6),'square')
    if not village:p.guard('north_wall',2,(1,1,-22),(1,1,-12),'square')
    p.route('market',(0,1,24),(0,1,11),(0,1,4),(3,1,0),(0,1,-4),(0,1,-12),(0,1,-22))
    finish_changes(p)
    return p


def frontier(h):
    p=MarketCharter(h);style(p,h)
    p.rank=1
    p.slabbox(-5,-2,5,6,0,p.walk)
    p.posts=[(0,1,0,1,1,5)]
    p.post(-5,1,1,5,p.fence)
    p.set(-5,4,2,front(p.flag,'south'))
    p.set(-5,6,1,lamp(False))
    p.rank=2
    p.slabbox(-21,1,21,21,0,p.walk)
    house(p,6,17,2,'store','farmer')
    # Every target belongs to a real production marker, never to set dressing.
    for x in (-20,-18,-16):
        for z in range(14,20):
            p.set(x,0,z,'farmland moisture=7');p.set(x,1,z,'wheat age=7')
            p.market_work.append(((x,1,z),'crop',2))
    for z in range(14,20):p.set(-19,0,z,'water')
    p.rank=3
    p.slabbox(-21,-21,21,0,0,p.walk)
    house(p,-6,-17,0,'smith','toolsmith',None,'local')
    for z in (13,15,17,19):
        p.post(16,z,1,3,bark(p.wood))
        p.set(16,4,z,p.leaves)
        p.market_work.append(((16,3,z),'log',3))
    for x in range(18,22):
        p.set(x,1,19,'sandstone' if p.terr else 'cobblestone')
        p.market_work.append(((x,1,19),'quarry',3))
    p.rank=4
    market(p)
    house(p,6,-17,0,'inn','butcher',None,'supply')
    house(p,-6,17,2,'yard','mason',None,'explore')
    house(p,-17,-6,3,'lane_hide','leatherworker')
    house(p,17,6,1,'lane_fish','fisherman')
    p.posts.extend([(1,0,0,10,0,17),(2,11,0,1,11,-5)])
    p.rank=5
    for r in range(4):
        with p.here(0,0,0,r):p.slabbox(-24,22,24,24,0,p.walk)
    p.slabbox(-2,24,2,27,0,p.walk)
    walls(p)
    p.posts.extend([(1,-1,0,24,-1,18),(2,1,0,24,1,18)])
    p.rank=6
    tower(p,-17,-17,-1)
    industry(p,17,-17)
    # Reserve the same four plot coordinates in every industrial variant.
    # Runtime chooses the stack from the town's actual founding survey.
    p.line(15,1,-7,19,-7,p.plank)
    for x in (15,16,18,19):p.set(x,2,-7,'dk_specialty')
    # A dedicated banquet table in the last phase.
    p.line(-18,1,5,-14,5,p.plank)
    for x,dish in zip((-18,-16,-14),('roast_chicken_block','honey_glazed_ham_block','shepherds_pie_block')):
        p.set(x,2,5,'dk_'+dish+' facing=south')
    finish_changes(p)
    return p

def validate(p):
    if not border(p):
        check(p)
        assert len(p.beds)==(16 if p.kind==1 else 14)
    else:
        p.sanity()
        assert len(p.beds)==6 and len(p.posts)==5
        assert Counter(k for pos,k,r in p.market_work)=={'crop':18,'log':4,'quarry':4}
        for phase in range(1,7):
            cells={k:v for k,v in p.cells.items() if p.log[k]<=phase}
            seen=flood(cells,(0,1,1))
            targets=[(0,1,6 if phase==1 else 19 if phase<5 else 27)]
            for rank,(_,x,y,z,bx,bz,jx,jz) in zip(p.cabin,p.beds):
                if rank<=phase:
                    targets.append((x,y+1,z))
                    for a,b in ((bx,bz),(jx,jz)):
                        assert any((a+dx,y+1,b+dz) in seen for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)))
            for rank,(_,x,y,z,a,b) in zip(POST_PHASES,p.posts):
                if rank<=phase:targets.extend([(x,y+1,z),(a,y+1,b)])
            for m in p.markers.values():
                if m.phase<=phase and m.kind in ('shop','loot'):
                    assert p.log[m.at]==m.phase
                    targets.append(m.stand)
            for (x,y,z),kind,rank in p.market_work:
                if rank<=phase:
                    assert p.log[x,y,z]==rank
                    assert any((x+dx,1,z+dz) in seen for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)))
            for pos in targets:
                if pos not in seen:raise ValueError((p.h,'phase',phase,'unreachable',pos))
    market=[m for m in p.markers.values() if m.id.startswith('stall_')]
    assert 3<=len(market)<=4
    assigned=set()
    for m in market:
        def distance(i):
            _,x,y,z,*_=p.beds[i]
            return sum((a-b)**2 for a,b in zip((x,y+1,z),m.at))
        keeper=min(range(len(p.beds)),key=distance)
        assert keeper not in assigned and distance(keeper)<=100
        assigned.add(keeper)
    expected=['dk_'+n for n in ('stove','cooking_pot','cutting_board','basket','carrot_crate',
        'potato_crate','cabbage_crate','roast_chicken_block','honey_glazed_ham_block','shepherds_pie_block')]
    assert set(expected).issubset({block(s) for s in p.cells.values()})
    for (x,y,z),s in p.cells.items():
        if y>0 and (x,0,z) not in p.cells:raise ValueError(('missing foundation',p.h,x,y,z,s))
    for m in p.markers.values():
        if m.kind=='upgrade':
            before,after=m.profile.split('>')
            assert p.cells.get(m.at,'air')==before and before!=after
    return p


def pack_border(p):
    out=Writer()
    p.write(out,b'DKF3')
    points=list(p.markers.values())
    for i,(at,kind,rank) in enumerate(p.market_work):
        points.append(Mark('work','yield_'+str(i),at,kind,at,'industry',rank))
    out.put('H',len(points))
    for m in points:
        for s in (m.kind,m.id,m.profile,m.district):out.text(s)
        out.put('6hB',*m.at,*m.stand,m.phase)
    return out.getvalue()


def compile_all(verify,geometry):
    import streetmaps
    with tempfile.TemporaryDirectory() as name:
        tmp=Path(name)
        folder=tmp if verify else DATA/'cities'
        for h in range(8):
            plan=validate(frontier(h))
            data=pack_border(plan)
            path=DATA/'border'/f'{h}-2.dkf'
            if not geometry:
                if verify:assert path.read_bytes()==data,path
                else:path.write_bytes(data)
            if h==0:continue
            manifest=DATA/'cities'/f'{h}.json'
            records=[r for r in json.loads(manifest.read_bytes()) if r['site']=='capital' or r['variant']=='A']
            for k in ('village','keep'):
                p=validate(build(CityPlan(h,k,'B')))
                if geometry:continue
                meta=encode(p,folder)
                records.append(meta)
                for f in meta['files']:
                    if verify:assert (tmp/f).read_bytes()==(DATA/'cities'/f).read_bytes(),f
                streetmaps.compile_sheet(f'{h}-{p.kind}-B',verify)
            if not geometry:
                records.sort(key=lambda r:(KINDS.index(r['site']),r['variant']))
                raw=(json.dumps(records,indent=2,sort_keys=True)+'\n').encode()
                if verify:assert manifest.read_bytes()==raw,manifest
                else:manifest.write_bytes(raw)
        if not verify and not geometry:catalogue(folder)
    print('Verified 14 market squares and 8 six-stage border charters')


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check',action='store_true')
    parser.add_argument('--geometry',action='store_true')
    args=parser.parse_args()
    compile_all(args.check,args.geometry)
