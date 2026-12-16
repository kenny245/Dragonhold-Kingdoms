"""The masonry library for Dragonhold Kingdoms. Coordinates are local to a gate facing south.
One column plan per settlement. A scribe desk resolves to a vanilla lectern if Ice & Fire is absent."""
from livery import *
import collections as co
from functools import lru_cache
from contextlib import contextmanager
import math,random,struct,sys
from pathlib import Path
import io

# wall field, ashlar, timber, beam, infill, roof, rib, crest, glazing
STYLE=[
 '',
 'stone_bricks polished_andesite spruce dark_oak light_gray_terracotta deepslate_tiles spruce blue light_blue',
 'calcite quartz_bricks dark_oak spruce white_terracotta deepslate_tiles dark_oak purple magenta',
 'stone_bricks smooth_sandstone oak dark_oak white_terracotta brick spruce yellow yellow',
 'mossy_stone_bricks stone_bricks spruce dark_oak stripped_birch_wood mossy_stone_brick dark_oak green lime',
 'sandstone smooth_sandstone jungle dark_oak white_terracotta waxed_oxidized_cut_copper prismarine_brick cyan cyan',
 'smooth_sandstone cut_sandstone acacia dark_oak terracotta red_sandstone smooth_sandstone red orange',
 'deepslate_bricks polished_basalt spruce dark_oak gray_terracotta polished_blackstone_brick deepslate_tile black orange',
 'stone_bricks quartz_bricks spruce dark_oak diorite dark_prismarine stone_brick white yellow',
 'sandstone cut_sandstone jungle spruce white_terracotta brick sandstone light_blue blue',
 'cobbled_deepslate cobblestone spruce dark_oak spruce_planks spruce dark_oak brown red']
DIR=['south','west','north','east']
def flip(f,n=2):return DIR[(DIR.index(f)+n)%4]
FULL={'stone_brick':'stone_bricks','mossy_stone_brick':'mossy_stone_bricks','deepslate_tile':'deepslate_tiles',
      'deepslate_tiles':'deepslate_tiles','prismarine_brick':'prismarine_bricks',
      'polished_blackstone_brick':'polished_blackstone_bricks','brick':'bricks'}
def full(k):
    if k in 'oak birch spruce dark_oak acacia jungle'.split():return k+'_planks'
    return FULL.get(k,k)
def front(k,f='north',s=''):return k+' facing='+f+(' '+s if s else '')
def stair(k,f='north',up=False):return front(k.removesuffix('s')+'_stairs',f,'half=top' if up else '')
def slab(k,up=False):return k.removesuffix('s')+'_slab'+(' type=top' if up else '')
def bark(k,d='y'):return k+'_log axis='+d
def gate(wood,f='south'):return front(wood+'_fence_gate',f)
def lamp(on=True):return 'lantern hanging=true' if on else 'lantern'
def roofed(k):return k.replace('deepslate_tiles','deepslate_tile')
jobs=dict(scribe='scribal_desk',armorer='blast_furnace',butcher='smoker',cartographer='cartography_table',cleric='brewing_stand',
    farmer='composter',fisherman='barrel',fletcher='fletching_table',leatherworker='cauldron',librarian='lectern',
    mason='stonecutter',shepherd='loom',toolsmith='smithing_table',weaponsmith='grindstone')
@lru_cache(None)
def rotate(key,r):
    if not r or ' ' not in key:return key
    block,*props=key.split()
    for i,s in enumerate(props):
        k,v=s.split('=')
        if k=='facing' and v in DIR:v=flip(v,r)
        elif k in DIR:k=flip(k,r)
        elif k=='rotation':v=str((int(v)+r*4)%16)
        elif k=='axis' and r%2 and v in ('x','z'):v='z' if v=='x' else 'x'
        props[i]=k+'='+v
    return ' '.join([block]+props)
def seq(a,b):
    return range(min(a,b),max(a,b)+1)
def corner(x,z,r):return max(abs(x),abs(z))<=r and abs(x)+abs(z)<=2*r-max(2,r//3)
def step(x,z,r):
    return ((x,z),(-z,x),(-x,-z),(z,-x))[r%4]
class Plan:
    def __init__(self,h,kind):
        self.h,self.kind=h,kind
        self.wall,self.stone,self.wood,self.beam,self.wattle,self.roof,self.rib,self.dye,self.glass=STYLE[h].split()
        self.r=45 if h>7 else [60,39,30][kind]
        self.edge=self.r-9
        self.terr=self.h in (5,6,9)
        self.cells={};self.beds=[];self.posts=[]
        self.rng=random.Random(148409*h+kind)
        self.col=self.dye+'_wool';self.trim='yellow_wool' if h not in (3,5,6) else 'white_wool'
        self.o=(0,0,0,0)
        self.fence=self.wood+'_fence'
        self.plank=full(self.wood)
        self.slab=slab(self.wood)
        self.rock='sandstone' if self.terr else 'deepslate_brick' if h==7 else 'stone_brick'
        self.shutter=self.beam+'_trapdoor'
        self.flag=self.dye+'_wall_banner'
        self.pane=self.glass+'_stained_glass'
        self.leaves=('birch' if h in (3,9) else 'spruce' if h in (1,7) else 'acacia' if self.terr else 'oak')+'_leaves persistent=true distance=1'
        self.walk=(['smooth_sandstone']*7+['sandstone','cut_sandstone','smooth_red_sandstone'] if self.terr
            else ['stone_bricks']*5+['polished_andesite','andesite','stone','cobblestone','cracked_stone_bricks'] if h!=7
            else ['polished_deepslate']*5+['deepslate_bricks','tuff','stone_bricks'])
        self.pick=self.rng.choice
        self.turf=(['sand']*5+['sandstone','smooth_sandstone'] if self.terr else
                   ['grass_block']*11+['coarse_dirt'] if self.h!=7 else ['gravel','stone','grass_block','coarse_dirt'])
        self.masons=[self.wall]*12+(['chiseled_sandstone','sandstone','smooth_sandstone'] if self.terr else
                     ['cracked_deepslate_bricks','deepslate_tiles'] if h==7 else ['stone_bricks','andesite','cracked_stone_bricks'] if h not in (2,8) else ['polished_diorite','calcite'])
        self.overlay()
    @contextmanager
    def here(self,x,y,z,r=0):
        old=self.o
        self.o=(*self.at(x,y,z),(old[3]+r)%4)
        try:yield self
        finally:self.o=old
    def at(self,x,y,z):
        a,b,c,r=self.o
        if not r:return a+x,b+y,c+z
        dx,dz=step(x,z,r)
        return a+dx,b+y,c+dz
    def set(self,x,y,z,v):
        pos=self.at(x,y,z)
        if not v:self.cells.pop(pos,None)
        else:self.cells[pos]=rotate(self.pick(v) if type(v)==list else v,self.o[3])
    def get(self,x,y,z):return self.cells.get(self.at(x,y,z),'air')
    def fill(self,x,y,z,X,Y,Z,v):
        for i in seq(x,X):
            for j in seq(z,Z):
                for k in seq(y,Y):self.set(i,k,j,v)
    def slabbox(self,x,z,X,Z,y,v):self.fill(x,y,z,X,y,Z,v)
    def line(self,x,y,z,X,Z,v):
        self.fill(x,y,z,X,y,Z,v)
    def post(self,x,z,n,m,v):self.fill(x,n,z,x,m,z,v)
    def band(self,r,s,y,v):
        self.line(-r,y,-s,r,-s,v);self.line(-r,y,s,r,s,v)
        self.line(-r,y,-s,-r,s,v);self.line(r,y,-s,r,s,v)
    def ground(self,x,z,X,Z):self.slabbox(x,z,X,Z,0,self.walk)
    def overlay(self):
        for x in seq(-self.r,self.r):
            for z in seq(-self.r,self.r):
                a=max(abs(x),abs(z));b=abs(x)+abs(z)
                if a<=self.r and b<=2*self.r-7:
                    self.set(x,0,z,self.pick(self.turf))
        self.ground(-2,-self.edge+4,2,self.edge)
        self.ground(3-self.edge,-1,self.edge-3,1)
    def blockflag(self,x,y,z,dx=1):
        for j in range(6):
            for b in range(3+(j%2) if j<5 else 2):
                self.set(x+dx*(j+1),y-b-(j//4),z+(1 if 2<=j<=3 else 0),
                    self.trim if (j in (1,2) and b==1 or b==2 and j==2) else self.col)
        self.post(x,z,y-5,y+1,self.fence)
        self.set(x,y+1,z,'lightning_rod')
    def ironlamp(self,x,z,y=1):
        self.post(x,z,y,y+1,self.stone)
        self.post(x,z,y+1,y+2,self.fence);self.set(x,y+3,z,lamp(False))
    def smalltree(self,x,z,l=4):
        p=self.set
        wood='acacia' if self.terr else 'spruce' if self.h in (1,7) else 'oak'
        for dx in range(-2,3):
            for dz in range(-2,3):
                if dx*dx+dz*dz<6:p(x+dx,0,z+dz,'grass_block')
        if self.terr:
            self.post(x,z,1,l,bark(wood))
            for a,b in [(0,1),(0,-1),(1,0),(-1,0),(1,1),(1,-1),(-1,-1),(-1,1)]:
                for j in range(1,4 if not a*b else 3):p(x+a*j,l+2-j//2,z+b*j,self.leaves)
                p(x+a*3,l-1,z+b*3,self.leaves)
            self.post(x,z,l+1,l+2,self.leaves)
        else:
            for h,r in ((l-1,2),(l,3),(l+1,2),(l+2,2),(l+3,1)):
                for dx in seq(-r,r):
                    for dz in seq(-r,r):
                        if dx*dx+dz*dz<=(r+.15)**2 and self.rng.random()<.94:p(x+dx,h,z+dz,self.leaves)
            self.post(x,z,1,l+1,bark(wood))
    def plants(self,x,z,X,Z):
        for i in seq(x,X):
            for j in seq(z,Z):
                self.set(i,0,j,'grass_block')
                self.set(i,1,j,self.pick(['grass','poppy','azure_bluet','dandelion','flowering_azalea','oxeye_daisy']))
    def plot(self,x,z,w,d):
        for a in range(w):
            for b in range(d):
                v=self.pick(['wheat']*3+['carrots','potatoes'])+' age=7'
                if a in (0,w-1) or b in (0,d-1):self.set(x+a,0,z+b,bark(self.beam,'x' if b in (0,d-1) else 'z'))
                elif a%7==3:self.set(x+a,0,z+b,'water')
                else:
                    self.set(x+a,0,z+b,'farmland moisture=7');self.set(x+a,1,z+b,v)
    def stall(self,x,z,r,n):
        with self.here(x,0,z,r):
            color=[self.dye,'orange','green','red','light_blue','yellow','purple'][n%7]
            self.ground(-3,-1,3,2)
            for a in (-3,3):
                for b in (-1,1):self.post(a,b,1,3,self.fence)
            for a in range(-3,4):
                for b in (-2,-1,0,1,2):
                    self.set(a,4-abs(b)//2,b,(color if a%2 else 'white')+'_wool')
                self.set(a,1,1,self.plank if a%2 else self.stone)
            self.set(-2,2,1,'melon');self.set(2,2,1,'pumpkin')
            self.set(0,2,1,self.pick(['potted_fern','potted_red_tulip','lantern','potted_crimson_fungus']))
            self.set(0,3,0,lamp())
    def sign(self,x,y,z):
        self.post(x,z,y,y+1,bark(self.beam));self.set(x,y+2,z,lamp(False))
        self.set(x,y+1,z+1,front(self.wood+'_wall_sign','south'))
    def seat(self,x,y,z,dir='north'):self.set(x,y,z,stair(self.wood,dir))
    def arch(self,x,y,z,w=2):
        for a in (-1,1):
            self.post(x+a*w,z,y,y+2,self.stone)
            self.set(x+a*(w-1),y+2,z,stair(self.rock,'west' if a<0 else 'east',True))
        self.line(x-w,y+3,z,x+w,z,self.wall)
    def gable(self,rx,rz,y,steep=False,material=None,edge=None):
        roof=roofed(material or self.roof);rib=roofed(edge or self.rib)
        for k in range(rx+1):
            h=y+int(k*(1.4 if steep else 1))
            nx=y+int((k+1)*(1.4 if steep else 1))
            i=rx-k
            for q in [-1,1]:
                xx=q*i
                for zz in seq(-rz,rz):
                    m=rib if abs(zz)==rz else roof
                    self.set(xx,h,zz,stair(m,'east' if q<0 else 'west') if i else full(m))
                    if nx-h>1:self.set(xx,h+1,zz,full(m))
                    if i<rx:
                        self.set(xx,h-1,zz,full(m))
                if i<rx and h>y:
                    for zz in (-rz+1,rz-1):self.post(xx,zz,y,h-1,self.wattle if i%3 else bark(self.beam))
        apex=y+int(rx*(1.4 if steep else 1))
        self.line(0,apex+1,-rz,0,rz,slab(rib))
        for zz in (-rz,rz):
            self.set(0,apex+1,zz,full(rib));self.set(0,apex+2,zz,self.fence)
            for j in range(y,apex):
                self.set(0,j,zz,bark(self.beam))
            if self.h in (1,4):self.set(0,apex+3,zz,self.fence)
        return apex
    def house(self,x,z,r,job,i=0):
        with self.here(x,0,z,r):
            p=self.set
            self.ground(-5,-5,5,6)
            self.slabbox(-4,-4,4,4,0,self.plank)
            upper=(i%3==0 and self.h not in (6,9,10))
            top=9 if upper else 5
            for rot in range(4):
                with self.here(0,0,0,rot):
                    self.fill(-4,1,4,4,top,4,self.wattle)
                    self.line(-4,1,4,4,4,self.masons)
                    for level in ([1,5] if upper else [1]):
                        for dx in (-2,2):
                            self.fill(dx,level+1,4,dx,level+2,4,self.pane)
                            p(dx,level,5,slab(self.wood,True))
                            for dd in (dx-1,dx+1):
                                p(dd,level+1,5,front(self.shutter,'south','open=true'))
                                p(dd,level+2,5,front(self.shutter,'south','open=true'))
                        self.line(-4,level+3,4,4,4,bark(self.beam,'x'))
                        for dx in (-4,0,4):self.post(dx,4,level,level+3,bark(self.beam))
            if upper:
                self.slabbox(-3,-3,3,3,4,self.plank)
                self.post(3,-1,1,5,front('ladder','west'))
                self.set(0,8,0,lamp());self.set(0,9,0,self.plank)
                self.fill(-2,5,-3,0,5,-3,'bookshelf')
                self.slabbox(-2,0,1,2,5,self.dye+'_carpet')
                self.set(2,5,2,front('chest','west'))
            if self.terr and i%2:
                self.slabbox(-5,-5,5,5,top,self.stone)
                for a in seq(-4,4):
                    for q in (-4,4):
                        for ax,az in [(a,q),(q,a)]:p(ax,top+1,az,slab('sandstone') if a%2 else self.wall)
                self.slabbox(-2,-2,2,2,top+1,self.col)
                self.slabbox(-1,-1,1,1,top+2,self.col)
                p(0,top+3,0,'lightning_rod')
            else:
                self.gable(5,5,top,self.h in (1,2,4),self.roof if i%2==0 else self.rib,self.rib if i%2==0 else self.roof)
                self.post(2,-2,top-1,top+5,'bricks');p(2,top+6,-2,'flower_pot')
            self.line(-1,3,5,1,5,stair(self.wood,'north'))
            for yy,half in [(1,'lower'),(2,'upper')]:p(0,yy,4,front(self.wood+'_door','north','half='+half))
            p(0,3,4,bark(self.beam,'x'))
            p(0,4,5,front(self.flag,'south')) if upper else None
            p(0,4,0,self.plank);p(0,3,0,lamp())
            self.line(-3,1,-2,-3,-1,front(self.dye+'_bed','north','part=foot'))
            p(-3,1,-2,front(self.dye+'_bed','north','part=head'))
            p(3,1,-2,jobs[job])
            p(-3,1,-3,self.plank);p(-3,2,-3,lamp(False))
            self.line(-1,1,-3,1,-3,'bookshelf' if job in ('librarian','cartographer','cleric','scribe') else self.plank)
            p(1,2,-3,'potted_fern')
            self.slabbox(-1,0,1,2,1,self.dye+'_carpet')
            self.seat(-3,1,2,'west');self.seat(3,1,2,'east')
            for a in (-2,2):
                for b in (-1,1):p(a,4,b,bark(self.beam,'z'))
            a,_,b=self.at(0,0,-1);ax,_,az=self.at(-3,1,-2);jx,_,jz=self.at(3,1,-2)
            self.beds.append((job,a,0,b,ax,az,jx,jz))
    def spire(self,y,r,h,flat=False):
        roof=roofed(self.roof)
        if self.h==6:
            for a in range(0,r+2):
                b=round(math.sqrt(max(0,(r+.84)**2-(a-.28)**2)))
                for x in seq(-b,b):
                    for z in seq(-b,b):
                        d=math.hypot(x,z)
                        if d>b+.38:continue
                        self.set(x,y+a,z,'red_terracotta' if (x and z and a>0) else 'orange_terracotta')
            apex=y+r+1
        elif flat:
            self.slabbox(-r+1,-r+1,r-1,r-1,y,self.stone)
            for k in range(-r,r+1):
                for s in [-r,r]:
                    for x,z in [(k,s),(s,k)]:
                        self.set(x,y,z,self.wall)
                        self.set(x,y+1,z,self.stone if not k%2 else slab(self.rock))
            apex=y+1
        else:
            prev=r+1
            for j in range(h+1):
                k=max(0,math.ceil(r*max(0,1-j/h)**(1.4 if self.h in [1,2,4] else 1.06)))
                for dx in range(-k,k+1):
                    for dz in range(-k,k+1):
                        d=max(abs(dx),abs(dz))
                        if d<k-1 and j>0:continue
                        if k>=4 and abs(dx)+abs(dz)>2*k-1:continue
                        mat=roofed(self.rib) if abs(dx)==abs(dz) or (self.h in (2,3,5) and (dx==0 or dz==0)) else roof
                        if k<prev and d==k and k>0 and abs(dx)!=abs(dz):
                            f=('east' if dx<0 else 'west') if abs(dx)>abs(dz) else ('south' if dz<0 else 'north')
                            self.set(dx,y+j,dz,stair(mat,f))
                        else:self.set(dx,y+j,dz,full(mat))
                prev=k
            apex=y+h
        self.post(0,0,apex+1,apex+2,self.fence)
        self.set(0,apex+3,0,'lightning_rod')
        return apex
    def turret(self,x,z,r,h,flat=False,flag=False,base=0,entry=0):
        with self.here(x,base,z,entry):
            p=self.set
            for y in seq(0,h):
                for a in seq(-r,r):
                    for b in seq(-r,r):
                        d=abs(a)+abs(b)
                        if d>2*r-1:continue
                        edge=(max(abs(a),abs(b))==r or d==2*r-1)
                        floor=y==0 or y==h or y%6==0 and y<h-3
                        if edge:
                            block=(self.stone if d==2*r-1 or y%6==0 or y in (1,h-1) else self.pick(self.masons))
                            if (a==0 or b==0) and y%6 in (3,4):block=self.pane
                            p(a,y,b,block)
                        elif floor:p(a,y,b,self.plank)
                        else:p(a,y,b,None)
            for q in range(4):
                with self.here(0,0,0,q):
                    for a in seq(1-r,r-1):
                        p(a,h-1,r+1,stair(self.rock,'north',True))
                        p(a,h,r+1,self.stone)
                        if a%2==0:
                            p(a,h+1,r+1,self.wall)
                            p(a,h+2,r+1,slab(self.rock))
                    self.post(0,r+1,1,2,None)
                    p(0,h-2,r+1,front(self.flag,'south'))
                    for a in (1-r,r-1):
                        self.post(a,r+1,1,3,self.stone)
                        p(a,4,r+1,stair(self.rock,'north'))
            self.post(0,r,1,3,None)
            self.post(1,-r+1,1,h,front('ladder','south'))
            for y in range(1,h-1,6):
                if self.get(-1,y-1,-r+1)!='air':p(-1,y,-r+1,lamp(False))
            p(1,h+1,0,'lantern')
            if not flat:
                for q in [-1,1]:
                    for n in [-1,1]:self.post(q*(r-1),n*(r-1),h+1,h+3,bark(self.beam))
                apex=self.spire(h+4,r+2,(r+2)*(2 if self.h not in (3,7,9) else 1)+1)
            else:apex=h
            if flag:
                self.post(0,0,apex+1,apex+7,self.fence)
                self.blockflag(0,apex+7,0,(-1 if x<0 else 1)*(-1 if entry==2 else 1))
    def curtain(self,r,h,main=False):
        for side in range(4):
            with self.here(0,0,0,side):
                for a in seq(-r+2,r-2):
                    if side==0 and abs(a)<3:continue
                    self.fill(a,1,r-1,a,h-1,r,self.masons)
                    for y in (1,h):
                        self.line(a,y,r-1,a,r,self.stone)
                    self.set(a,h,r-2,self.plank)
                    self.set(a,h+1,r,self.wall)
                    self.set(a,h+1,r-2,slab(self.wood))
                    if (a%4)<2:
                        self.set(a,h+2,r,self.stone)
                        self.set(a,h+3,r,slab(self.rock))
                    if a%7==0:
                        self.post(a,r+1,1,h-2,self.stone)
                        self.set(a,h-1,r+1,stair(self.rock,'north'))
                        if a%14==0:self.set(a,h+2,r-1,front(self.flag,'north')) if (a%4)<2 else None
                    if a%7==3 and h>=6:
                        self.fill(a,3,r-1,a,4,r,'iron_bars east=true west=true')
                        self.set(a,h,r+1,front(self.flag,'south'))
                    if a%9==1:self.set(a,h+1,r-1,lamp(False))
                if side!=0:
                    self.post(-2,r-2,1,h,front('ladder','north'))
                if main and side in (1,2,3):
                    self.turret(0,r,3,h+3,flat=side!=2,entry=2)
        for sx in (-1,1):
            for sz in (-1,1):
                self.turret(sx*r,sz*r,4 if main else 3,h+(6 if main else 4),self.h==7 or not main and sz<0,sz==1 and main,entry=0 if sz<0 else 2)
        with self.here(0,0,r):
            for sign in (-1,1):self.turret(6*sign,0,3,h+5,flat=self.h in (6,7),flag=not main,entry=2)
            self.fill(-3,1,-2,3,h+4,2,self.masons)
            for i in seq(-2,2):
                hh=h-1 if abs(i)<2 else h-2
                self.fill(i,1,-2,i,hh,2,None)
                self.set(i,hh,2,'iron_bars west=true east=true') if main else None
                self.set(i,hh+1,3,stair(self.rock,'north',True))
                for y in [h,h+4]:self.set(i,y,3,self.stone)
                self.set(i,h+2,3,front(self.flag,'south'))
            self.set(0,h+3,3,'chiseled_stone_bricks')
            self.set(0,h+2,3,self.col)
            self.set(0,h+1,3,front(self.flag,'south'))
            for xx in [-2,2]:self.set(xx,h+1,3,lamp(False))
            self.gable(4,3,h+5,False)
            self.sign(3,1,4)
            self.ground(-2,-5,2,5)
    def hall(self,w,d,h,chapel=False):
        p=self.set
        self.slabbox(-w,-d,w,d,0,self.walk)
        for side in range(4):
            a,b=(w,d) if side%2==0 else (d,w)
            with self.here(0,0,0,side):
                self.fill(-a,1,b,a,h,b,self.masons)
                for y in (1,6,h):
                    self.line(-a,y,b,a,b,self.stone)
                for i in range(-a,a+1,4):
                    self.post(i,b+1,1,h+1,self.stone if self.h not in (1,4) else bark(self.beam))
                    for y in (1,6,h-1):
                        p(i,y,b+2,stair(self.rock,'north'))
                    if i<a-1:
                        for y in (2,7):
                            if side==0 and -3<=i+2<=3 and y==2:continue
                            self.post(i+2,b,y,y+3,self.pane)
                            if self.h in (2,8) and y==7:
                                p(i+2,y+2,b,'yellow_stained_glass')
                                for k in (-1,1):p(i+2+k,y+2,b,self.pane)
                            p(i+2,y-1,b+1,slab(self.rock,True))
                            for k in (1,3):
                                if k+i<a:p(i+k,y+3,b+1,stair(self.rock,'west' if k==1 else 'east',True))
                        if (i+a)%8==0:
                            p(i+2,6,b+1,front(self.flag,'south'))
                for i in seq(-a+1,a-1):
                    p(i,h,b+1,stair(self.wood,'north',True))
        for x in range(-w+4,w,4):
            self.line(x,h-1,1-d,x,d-1,bark(self.beam,'z'))
        self.slabbox(-w+1,-d+1,w-1,d-1,h+1,self.plank)
        if self.h==6:
            self.band(w+1,d+1,h+1,self.stone)
            self.band(w+1,d+1,h+2,slab('sandstone'))
            self.spire(h+2,min(w,d)-1,6)
            for x in (-w+2,w-2):
                for z in (-d+2,d-2):
                    with self.here(x,0,z):self.spire(h+2,2,2)
        elif self.h==7:
            self.band(w+1,d+1,h+1,self.stone)
            self.band(w,d,h+2,self.wall)
            for i in seq(-w,w):
                if i%2==0:
                    p(i,h+3,d,self.stone);p(i,h+3,-d,self.stone)
            for j in (-6,0,6):
                for dx in (-1,1):
                    with self.here(dx*(w-3),0,j):
                        for y in range(h+1,h+10-(abs(j)//2)):
                            self.band(1,1,y,'polished_blackstone_bricks' if y%3 else 'red_nether_bricks')
                        self.set(0,h+2,0,'shroomlight')
        else:
            self.gable(w+2,d+2,h+1,self.h in (1,2,8))
            if self.h in (1,3,4,5):
                for x in (-w-1,w+1):
                    for z in range(4-d,d,6):
                        with self.here(x,0,z,1 if x<0 else 3):
                            self.fill(-1,h+2,-2,1,h+4,0,self.wattle)
                            self.post(0,0,h+2,h+3,self.pane);self.gable(2,2,h+4)
        self.fill(-2,1,d-1,2,4,d+2,None)
        self.fill(-1,5,d-1,1,5,d+1,None)
        for i in (-3,3):
            self.post(i,d+1,1,6,self.stone)
            p(i,4,d+2,front(self.flag,'south'))
        self.line(-4,6,d+2,4,d+2,self.stone)
        for i in seq(-3,3):
            p(i,6,d+3,stair(self.rock,'north',True))
            p(i,7,d+2,slab(self.rock))
        if self.h!=7:
            for x in range(-2,3):
                for y in range(7,11):
                    if abs(x)+abs(y-9)<=3:
                        p(x,y,d,self.pane if x and y!=9 else 'yellow_stained_glass')
            p(0,10,d+1,front(self.flag,'south'))
        self.slabbox(-1,1-d,1,d+1,1,self.dye+'_carpet')
        for z in range(3-d,d-1,4):
            for sign in (-1,1):
                x=sign*(w-3)
                self.post(x,z,1,h,bark(self.beam))
                self.line(-w+1,h,z,w-1,z,bark(self.beam,'x'))
                p(x,1,z,self.stone)
                p(x,4,z+1,front(self.flag,'south'))
                for k in (1,-1):
                    p(x+k,2,z,stair(self.wood,'east' if k<0 else 'west'))
                if z>2-d:
                    if chapel:
                        self.line(min(sign*3,sign*6),1,z,max(sign*3,sign*6),z,stair(self.wood,'south'))
                    else:
                        self.line(min(sign*3,sign*5),1,z,max(sign*3,sign*5),z,slab(self.wood,True))
                        p(4*sign,2,z,lamp(False))
                        self.seat(4*sign,1,z+1,'south')
            self.post(0,z,h-4,h-1,'chain')
            self.line(-2,h-4,z,2,z,bark(self.beam,'x'))
            for a in (-2,0,2):p(a,h-5,z,lamp())
        self.slabbox(-3,-d+1,3,-d+3,1,self.stone)
        self.line(-2,1,-d+4,2,-d+4,stair(self.rock))
        if chapel:
            self.line(-2,2,2-d,2,2-d,'smooth_quartz')
            self.post(0,1-d,3,9,'yellow_terracotta')
            self.line(-2,7,1-d,2,1-d,'yellow_terracotta')
            for a in (-2,2):p(a,3,2-d,lamp(False))
        else:
            self.post(0,2-d,2,5,self.col)
            for a in (-1,1):self.post(a,2-d,2,4,bark(self.beam));p(a,5,2-d,'lantern')
            p(0,2,3-d,stair(self.wood));p(0,5,3-d,front(self.flag,'south'))
            for a in (-2,2):p(a,2,2-d,front('chest','south'))
        for a in (-1,1):
            self.fill(a*(w-1),1,2-d,a*(w-1),3,d-2,'bookshelf' if self.h in (2,8) else self.plank)
            for z in range(3-d,d-1,4):p(a*(w-1),4,z,lamp(False))
    def fountain(self,x,z,r=3):
        with self.here(x,0,z):
            for a in seq(-r,r):
                for b in seq(-r,r):
                    d=math.hypot(a,b)
                    if d>r+.51:continue
                    self.set(a,0,b,'prismarine_bricks')
                    self.set(a,1,b,'water' if d<r-.49 else self.stone)
            self.post(0,0,1,4,self.stone)
            for a,b in [(1,0),(-1,0),(0,1),(0,-1)]:
                self.set(a,3,b,self.stone)
                self.set(a,4,b,slab(self.rock))
            self.set(0,4,0,'sea_lantern')
            self.set(0,5,0,self.dye+'_stained_glass')
            self.set(0,6,0,'lightning_rod')
    def belfry(self,x,z,h,light=False):
        with self.here(x,0,z):
            for y in range(1,h):
                r=4 if y<h//2 else 3
                self.band(r,r,y,self.stone if y%5==0 else 'white_terracotta' if light and y%6>=3 else self.wall)
                for d in (-1,1):
                    for e in (-1,1):self.set(r*d,y,r*e,bark(self.beam))
                if y%6==0:self.slabbox(-r,-r,r,r,y,self.plank)
            self.post(0,4,1,3,None)
            self.post(0,-2,1,h,front('ladder','south'))
            self.slabbox(-4,-4,4,4,h,self.stone)
            self.band(4,4,h+1,self.fence)
            self.fill(-2,h+1,-2,2,h+4,2,'glass' if light else self.plank)
            self.fill(-1,h+1,-1,1,h+3,1,'sea_lantern' if light else 'air')
            for i in range(4):
                with self.here(0,0,0,i):
                    if light:
                        self.post(0,3,5,h-1,self.pane)
                        self.post(0,4,5,h//2-1,self.pane)
                    else:
                        for a in seq(-2,2):
                            for b in seq(-2,2):
                                if a*a+b*b<=6:
                                    self.set(a,h-4+b,4,'black_terracotta' if a*a+b*b>=4 else 'end_stone_bricks')
                        self.set(0,h-4,5,'yellow_terracotta')
                        self.set(-1,h-4,5,'polished_blackstone');self.set(0,h-3,5,'polished_blackstone')
                        self.line(-1,h+1,2,1,2,None)
                        self.line(-1,h+2,2,1,2,None)
                        self.line(-1,h+3,2,1,2,None)
                        self.set(0,h+3,2,'lantern hanging=true')
            apex=self.spire(h+5,5,7 if light else 11)
            self.blockflag(0,apex+6,0)
    def windmill(self,x,z):
        with self.here(x,0,z):
            for y in range(1,13):
                r=4 if y<=5 else 3
                self.band(r,r,y,self.masons if y<5 else self.wattle)
                for d in (-1,1):
                    for e in (-1,1):self.set(r*d,y,r*e,bark(self.beam))
                if y in [5,11]:self.slabbox(-r,-r,r,r,y,self.plank)
            self.post(0,4,1,3,None)
            self.post(0,-2,1,11,front('ladder','south'))
            self.line(0,9,3,0,6,bark(self.beam,'z'))
            for i in range(4):
                a,b=step(1,0,i);u,v=step(0,1,i)
                for s in range(1,8):
                    self.set(a*s,9+b*s,6,bark(self.beam,'x' if a else 'y'))
                    if s>1:
                        for cross in [1,2]:
                            self.set(a*s+u*cross,9+b*s+v*cross,6,self.col if s==6 else 'white_wool')
            self.set(0,9,7,'chiseled_stone_bricks')
            self.spire(12,5,5)
            for i in (-2,2):self.post(i,-2,1,3,'hay_block')
    def keep(self):
        # The front steps climb three blocks from the paved parade to the hall.
        self.fill(-22,1,-40,22,3,-6,self.masons)
        self.fill(-21,3,-39,21,3,-6,self.walk)
        for k in range(1,4):self.line(-5,k,-2-k,5,-2-k,stair(self.rock))
        for q in (-1,1):
            self.line(7*q,4,-6,19*q,-6,slab(self.rock))
            self.set(6*q,4,-6,self.stone);self.set(6*q,5,-6,'lantern')
            for x in [8,12,16,20]:
                self.post(x*q,-5,1,3,self.stone)
                self.set(x*q,3,-4,front(self.flag,'south'))
            for z in (-35,-13):
                h=(19 if z==-35 else 14)+(2 if self.h in (1,2,7) else 0)
                self.turret(q*17,z,4,h,flat=(self.h==7 or self.h==3 and z==-13),base=3,entry=1 if q>0 else 3)
        with self.here(0,3,-24):
            self.hall(12,12,12)
        for q in (-1,1):
            self.fill(q*13,4,-31,q*16,10,-16,self.wattle)
            self.fill(q*13,11,-31,q*16,11,-16,self.stone)
            for z in range(-29,-16,4):
                self.post(q*16,z,6,8,self.pane)
                self.post(q*17,z+1,4,11,bark(self.beam))
        if self.h in (2,5):self.belfry(0,-36,24,self.h==5)
        elif self.h in (1,4):
            with self.here(0,0,-37):
                self.fill(-5,10,-3,5,24,3,self.masons)
                for k in (-3,0,3):self.post(k,-4,14,23,bark(self.beam))
                self.spire(24,7,12)
                self.blockflag(0,41,0)
        else:
            with self.here(0,0,-38):
                self.fill(-6,6,-3,6,21,3,self.masons)
                self.band(7,4,22,self.stone);self.band(6,3,23,self.wall)
                self.slabbox(-6,-3,6,3,22,self.plank)
                self.blockflag(0,28,0)
    def capital(self):
        self.curtain(44,7,True)
        self.ground(-25,-41,25,9)
        self.ground(-7,-3,7,46)
        self.ground(-38,10,38,14)
        self.ground(-38,28,38,32)
        self.ground(-28,-36,-24,39);self.ground(24,-36,28,39)
        self.keep()
        # Hall, house rows, market, planted guild lane and civil infrastructure.
        for q in (-1,1):
            for i,z in enumerate([-20,-4,12,29]):
                j=['librarian','cleric','cartographer','butcher'] if q<0 else ['toolsmith','armorer','fisherman','shepherd']
                if self.h==2 and q<0:j[0]='scribe'
                self.house(q*34,z,1 if q>0 else 3,j[i],i+int(q>0))
            for k in (9,21,33):self.ironlamp(8*q,k)
            self.stall(13*q,21,1 if q>0 else 3,0)
            self.stall(13*q,12,1 if q>0 else 3,2 if q<0 else 3)
            self.stall(13*q,30,1 if q>0 else 3,1 if q<0 else 4)
            self.smalltree(23*q,4,5)
            self.smalltree(18*q,37,5)
            self.plants(q*11,3,q*19,5)
            self.post(21*q,22,1,4,self.fence)
            self.set(21*q,5,22,self.stone)
            self.set(21*q,5,23,front(self.flag,'south'))
            self.set(21*q,6,22,lamp(False))
            self.ground(q*10,6,q*28,8)
            self.ground(q*9,15,q*25,18)
            self.ground(q*9,24,q*25,26)
        self.fountain(0,13)
        self.slabbox(-2,18,2,19,0,self.stone)
        self.slabbox(-2,7,2,8,0,self.stone)
        for z in (-29,-12,4,21,37):
            for x in (-28,28):self.ironlamp(x,z)
        if self.h in (2,3):self.windmill(-33,-34)
        elif self.h==5:self.belfry(-33,-34,16,True)
        else:
            self.plot(-39,-38,12,10)
            self.smalltree(-24,-36)
        if self.h==4:
            self.smalltree(33,-34,10);self.smalltree(38,-30,7)
            self.smalltree(30,-31,8)
        elif self.h==7:
            self.fill(30,1,-37,38,4,-30,'polished_blackstone_bricks')
            for x in (31,34,37):
                self.post(x,-34,5,13+2*(x%2),'bricks')
                self.post(x,-30,2,3,'shroomlight');self.post(x,-29,2,3,'orange_stained_glass')
        else:self.plot(28,-40,11,13)
        self.posts=[(0,0,0,27,0,39),(1,5,0,36,5,8),(1,-5,0,36,-5,8),
            (2,-24,0,22,-24,-20),(2,24,0,22,24,-20),(0,0,3,-9,4,-9),
            (1,-11,0,0,11,0),(2,0,0,46,0,50)]
    def hamlet(self):
        self.ground(-27,-3,27,4)
        self.ground(-3,-26,3,29)
        for q in [-1,1]:
            self.house(q*22,-9,1 if q>0 else 3,'farmer' if q<0 else 'leatherworker',1)
            self.house(q*22,10,1 if q>0 else 3,'shepherd' if q<0 else 'fisherman',2)
            self.house(10*q,20,2,'fletcher' if q<0 else 'mason',3)
            self.plot(-28 if q<0 else 16,17,13,11)
            self.plot(-29 if q<0 else 16,-28,14,12)
            self.smalltree(q*12,8,4);self.smalltree(q*16,-17)
            self.ironlamp(q*4,14)
            self.stall(9*q,-5,0,0 if q<0 else 3)
            self.line(q*4,1,28,q*15,28,self.fence)
        self.fountain(0,0,2)
        if self.h in (1,3,4,7):self.windmill(0,-21)
        else:self.belfry(0,-20,11,light=self.h==5)
        self.sign(3,1,26)
        from marches_front import commons
        commons(self)
        self.posts=[(0,0,0,19,0,8),(1,-15,0,1,-5,1),(2,15,0,1,5,1)]
    def guardhouse(self):
        from marches_front import frontier
        frontier(self)
    def independent(self):
        if self.h==8:
            with self.here(0,0,-12):
                self.hall(8,12,11,True)
            for q in [-1,1]:
                self.turret(q*10,0,3,16,False,True)
                self.house(q*24,-10,1 if q>0 else 3,'cleric')
                self.house(q*24,6,1 if q>0 else 3,'scribe' if q>0 else 'librarian',1)
                self.plot(-29 if q<0 else 17,14,13,13)
                self.plants(5*q,11,12*q,15)
                self.smalltree(11*q,20,5)
                for i in range(7):self.arch(16*q,1,i*5-22,2)
                self.line(16*q,5,-22,16*q,9,bark(self.beam,'z'))
            self.fountain(0,19,3)
            self.ground(-6,4,6,14)
            self.ground(-7,15,-4,25);self.ground(4,15,7,25)
            self.sign(3,1,29)
        elif self.h==9:
            self.curtain(29,5)
            self.ground(-20,-10,20,20)
            for q in (-1,1):
                for i,z in enumerate([-14,-2,11]):
                    self.house(q*21,z,1 if q>0 else 3,['cartographer','fisherman','butcher'][i],i)
                for i,z in enumerate([-7,3,13]):
                    self.stall(q*9,z,1 if q>0 else 3,2*i+(1 if q<0 else 0))
                self.smalltree(16*q,19)
            self.belfry(0,-20,14)
            self.fountain(0,7,2)
        else:
            for a in seq(-26,26):
                for sign in [-1,1]:
                    for x,z in [(a,sign*26),(sign*26,a)]:
                        if z>24 and abs(x)<3:continue
                        h=3+self.rng.randint(0,2)
                        self.post(x,z,1,h,bark(self.beam))
                        if a%3==0:self.set(x,h+1,z,self.fence)
            self.turret(0,-14,5,14,False,True)
            for q in (-1,1):
                self.turret(q*22,q*22,3,8,True)
                self.turret(q*6,24,3,7,True)
                self.house(q*16,-7,1 if q>0 else 3,'weaponsmith',1)
                for i in range(2):
                    with self.here(q*13,0,5+9*i,1 if q>0 else 3):
                        self.slabbox(-3,-3,3,3,0,self.plank)
                        for x in range(-3,4):
                            self.line(x,4-abs(x),-3,x,3,'red_wool' if i else 'brown_wool')
                            self.post(x,-3,1,3-abs(x)+1,'brown_wool')
                        self.set(0,1,-1,'lantern')
            self.sign(-2,1,28)
            self.fountain(0,2,2)
        self.posts=[(0,0,0,13,0,6),(1,4,0,9,4,16),(2,-4,0,9,-4,16)]
        if self.h==9:self.posts[0]=(0,0,0,22,0,12)
        if self.h==10:self.posts+=[(1,0,0,20,0,28),(2,-6,0,-3,6,-3)]
    def waystation(self):
        # South gate, crossroads and four workhouses. Keep the last stretch
        # clear for Discovery.rest and the market board in the game.
        jobs={
            (8,1):('farmer','cleric','shepherd','librarian'),
            (8,2):('cleric','scribe','librarian','farmer'),
            (9,1):('fisherman','cartographer','butcher','toolsmith'),
            (9,2):('leatherworker','shepherd','butcher','cartographer'),
            (10,1):('fletcher','butcher','leatherworker','shepherd'),
            (10,2):('weaponsmith','mason','armorer','toolsmith')
        }[self.h,self.kind]
        self.ground(-25,-3,25,3)
        self.ground(-3,-27,3,35)
        for side in (-1,1):
            for n,z in enumerate((-11,11)):
                self.house(side*21,z,1 if side>0 else 3,jobs[2*n+(side>0)],n+1)
                self.ground(side*4,z-1,side*15,z+1)
            self.ironlamp(side*4,17)
            self.ironlamp(side*4,-6)
        self.sign(-3,1,29)
        self.blockflag(4,7,28)
        self.posts=[(0,0,0,25,0,8),(1,13,0,0,-13,0),(2,-7,0,11,7,11)]
        if self.h==8 and self.kind==1:
            self.windmill(0,-21)
            for x in (-27,14):
                self.plot(x,20,13,10)
                self.plants(x,-28,x+12,-20)
            for x in (-10,10):self.stall(x,5,0,2)
        elif self.h==8:
            with self.here(0,0,-19):self.hall(7,10,10,True)
            for side in (-1,1):
                for z in range(-26,11,6):self.arch(side*11,1,z,2)
                self.line(side*11,5,-26,side*11,10,bark(self.beam,'z'))
                self.plants(side*7,16,side*14,24)
            self.fountain(0,5,2)
        elif self.h==9 and self.kind==1:
            self.belfry(0,-22,14,light=True)
            for side in (-1,1):
                for z in (-6,5,16):self.stall(side*10,z,0,1+z%4)
                for x in (14,18,22):
                    self.slabbox(side*x,-27,side*(x+2),-20,0,self.plank)
                    self.line(side*x,1,-26,side*x,-22,'barrel')
                    self.post(side*(x+1),-23,1,2,'hay_block')
            self.arch(0,1,23,3)
        elif self.h==9:
            # The drovers' paddock opens toward the auction stalls.
            for side in (-1,1):
                self.stall(side*10,5,0,4)
                self.stall(side*10,-6,0,5)
                self.post(side*17,22,1,3,'hay_block')
                self.line(side*12,1,-26,side*12,-15,self.fence)
            self.line(-12,1,-26,12,-26,self.fence)
            self.line(-12,1,-15,-2,-15,self.fence)
            self.line(2,1,-15,12,-15,self.fence)
            self.slabbox(-4,-24,4,-23,1,'hay_block')
            self.fountain(0,17,2)
        elif self.kind==1:
            for x in (-21,-8,8,21):
                for a in range(-4,5):
                    self.line(x+a,5-abs(a),-27,x+a,-19,'red_wool' if x>0 else 'brown_wool')
                    self.post(x+a,-27,1,5-abs(a),self.plank)
                self.set(x,1,-24,lamp(False))
            self.slabbox(-3,3,3,7,0,'cobblestone')
            self.set(0,1,5,'campfire')
            for x in (-2,2):self.line(x,1,4,x,6,bark('spruce','z'))
        else:
            self.curtain(30,5)
            self.turret(0,-19,5,15,False,True)
            for side in (-1,1):
                self.turret(side*15,21,3,8,True)
                for z in (-8,5):
                    self.line(side*9,1,z,side*12,z,'iron_ore')
                    self.line(side*10,2,z,side*11,z,'raw_iron_block')
        x,z={8:(-5,25),9:(10,19),10:(8,23)}[self.h]
        assert self.get(x,1,z)=='air' and self.get(x,2,z)=='air'

    def export(self):
        if self.h>7 and self.kind:self.waystation()
        elif self.h>7:self.independent()
        elif self.kind==0:self.capital()
        elif self.kind==1:self.hamlet()
        else:self.guardhouse()
        from hallmarks import detail
        detail(self)
        from approach import entrance_routes
        entrance_routes(self)
        col=co.defaultdict(list)
        palette={}
        for (x,y,z),v in sorted(self.cells.items()):
            assert abs(x)<=self.r and abs(z)<=self.r and 0<=y<80,(self.h,x,y,z,v)
            if v.endswith('_fence'):
                for a,b,d in ((1,0,'east'),(-1,0,'west'),(0,1,'south'),(0,-1,'north')):
                    nb=self.get(x+a,y,z+b)
                    if nb.endswith(('_fence','_planks','_bricks','_wood')) or '_log' in nb:v+=' '+d+'=true'
            col[x,z].append((y,palette.setdefault(v,len(palette))))
        f=io.BytesIO()
        def pack(fmt,*a):f.write(struct.pack('>'+fmt,*a))
        def text(s):
            v=s.encode('ascii');pack('H',len(v));f.write(v)
        pack('4sBB',b'DHK1',self.r,len(self.posts))
        for post in self.posts:
            role,x,y,z,x2,z2=post
            for a,b in ((x,z),(x2,z2)):
                for h in (1,2):
                    if self.get(a,h+y,b)!='air':raise ValueError((self.h,self.kind,post,(a,h+y,b),self.get(a,h+y,b)))
            pack('bbbbbb',*post)
        pack('B',len(self.beds))
        for job,*fields in self.beds:
            x,fl,z,bx,bz,jx,jz=fields
            assert 'part=head' in self.get(bx,fl+1,bz), (self.h,self.kind,job,(bx,bz))
            assert self.get(jx,fl+1,jz).startswith(jobs[job]), (self.h,self.kind,job)
            assert self.get(x,fl+1,z)=='air'
            text(job);pack('bbbbbbb',*fields)
        pack('H',len(palette))
        for k in palette:text(k)
        pack('I',len(col))
        for (x,z),parts in col.items():
            assert parts[0][0]==0,(x,z,parts)
            dist=max(abs(x),abs(z),(abs(x)+abs(z)+7)*.5)
            taper=min(100,max(0,round((dist-self.edge)/9*100))) if len(parts)==1 else 0
            pack('bbBB',x,z,taper,len(parts))
            for y,v in parts:pack('BH',y,v)
        d=DATA/'plans';d.mkdir(exist_ok=True,parents=True)
        (d/f'{self.h}_{self.kind}.dk').write_bytes(f.getvalue())
        print(CROWNS[self.h][-1][self.kind],len(self.cells),'blocks',len(palette),'states',len(self.beds),'beds',len(self.posts),'posts')
if __name__=='__main__':
    for h in range(1,11):
        for t in range(3):Plan(h,t).export()
