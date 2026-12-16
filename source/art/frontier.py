"""Stage-separated, additive homesteads for the autonomous settlement system.
All anchors lie within the inside of a four-by-four chunk holding."""
from marches import *
from approach import open_space,footing
from collections import deque

POST_PHASES=(1,4,4,5,5)

class Charter(Plan):
    def __init__(self,realm):
        self.rank=0
        self.owner=realm
        self.log={}
        super().__init__(realm or 3,2)
        self.r=27
        if not realm:
            self.dye='orange';self.flag='orange_wall_banner';self.col='orange_wool'
            self.roof='waxed_cut_copper';self.rib='deepslate_tile';self.pane='orange_stained_glass'
        self.cabin=[]
    def overlay(self):pass
    def set(self,x,y,z,v):
        if not v and self.at(x,y,z) not in self.cells:return
        super().set(x,y,z,v)
        q=self.at(x,y,z)
        if v:self.log[q]=min(self.rank,self.log.get(q,self.rank))
        else:self.log.pop(q,None)
    def manor(self,x,z,r,job,variant):
        self.house(x,z,r,job,variant)
        # A raised first rung and a closed hatch stop villagers from walking into
        # the attic and losing the route to the workshop below. Players can still climb.
        if variant%3==0 and not self.terr:
            with self.here(x,0,z,r):
                self.set(3,1,-1,None)
                self.set(3,5,-1,front(self.wood+'_trapdoor','west','half=bottom'))
        self.cabin.append(self.rank)
    def tower_keep(self):
        with self.here(0,0,-14):
            p=self.set
            self.slabbox(-8,-5,8,5,0,self.walk)
            for i in range(4):
                with self.here(0,0,0,i):
                    w,d=(8,5) if i%2==0 else (5,8)
                    self.fill(-w,1,d,w,8,d,self.masons)
                    for x in seq(-w,w):
                        p(x,1,d,self.stone)
                        p(x,6,d,bark(self.beam,'x'))
                        if abs(x)%4==2:
                            self.post(x,d,3,5,self.pane)
                            p(x,2,d+1,slab(self.rock,True))
                        if abs(x)%4==0 or abs(x)==w:
                            self.post(x,d+1,1,8,bark(self.beam) if self.owner in (1,3,4) else self.stone)
                            p(x,8,d+2,stair(self.rock,'north',True))
                            p(x,5,d+2,front(self.flag,'south'))
                    self.line(-w,9,d+1,w,d+1,self.stone)
            self.slabbox(-8,-5,8,5,9,self.plank)
            self.fill(-1,1,5,1,4,7,None)
            self.post(0,7,5,6,self.col)
            p(0,6,8,front(self.flag,'south'))
            self.line(-2,5,6,2,6,bark(self.beam,'x'))
            for q in (-1,1):
                self.post(q*2,6,1,5,self.stone)
                p(q*2,5,7,lamp(False));p(q*2,4,7,front(self.flag,'south'))
                self.line(3*q,1,-2,6*q,-2,'bookshelf')
                self.line(3*q,1,2,6*q,2,slab(self.wood,True))
                p(q*4,2,2,lamp(False))
                self.seat(q*4,1,3,'south')
                self.seat(q*5,1,3,'south')
            self.line(-1,1,-4,1,-4,self.stone)
            self.post(0,-4,2,5,self.col)
            self.seat(0,1,-3)
            self.slabbox(-1,-1,1,4,1,self.dye+'_carpet')
            self.post(0,0,5,8,'chain')
            p(0,4,0,lamp())
            self.post(7,-4,1,9,front('ladder','south'))
            if self.owner in (5,6):
                self.band(8,5,10,slab(self.rock))
                apex=self.spire(10,6,11)
            elif self.owner==7:
                for h in (10,11):
                    self.band(8,5,h,self.wall)
                for x in range(-8,9,2):
                    for q in (-5,5):p(x,12,q,self.stone)
                for s in (-1,1):
                    with self.here(5*s,0,0):
                        for y in range(10,18):self.band(1,1,y,'bricks' if y%4 else 'polished_blackstone_bricks')
                apex=9
            else:
                apex=self.gable(9,6,10,self.owner in (1,2,4))
                for x in (-2,-1,0,1,2):
                    for y in range(11,16):
                        if abs(y-13)+abs(x)<=2:p(x,y,6,'yellow_stained_glass' if x==0 or y==13 else self.pane)
                p(0,13,5,'shroomlight')
            self.post(0,0,apex,apex+2,self.fence);self.blockflag(0,apex+7,0)
            if self.owner in (0,2,4,5):
                for s in (-1,1):
                    with self.here(s*7,0,3):
                        self.fill(-1,4,-1,1,12,1,self.wall)
                        self.post(0,2,7,10,self.pane)
                        self.spire(13,2,6)
    def camp(self):
        self.rank=1
        self.ground(-9,-6,9,1)
        self.ground(-2,-6,2,6)
        for q in (-1,1):
            with self.here(q*5,0,-3):
                for x in seq(-2,2):
                    cloth=self.col if x and abs(x)%2 else 'white_wool'
                    self.line(x,4-abs(x),-2,x,2,cloth)
                    self.post(x,-2,1,4-abs(x),self.col)
                self.slabbox(-2,-1,2,1,1,self.dye+'_carpet')
                self.set(0,1,0,lamp(False))
                self.set(2,1,-1,'hay_block')
                self.set(-2,1,-1,'crafting_table')
        self.post(0,-2,1,7,self.fence);self.blockflag(0,7,-2)
        self.set(0,1,-2,self.stone)
        self.set(0,3,-1,front(self.flag,'south'))
        self.sign(-2,1,0)
        self.ironlamp(2,0)
        self.set(-7,1,1,'hay_block');self.set(7,1,1,'crafting_table')
        self.posts=[(0,1,0,1,1,5)]
        # Short timber bridge; the irrigation channel arrives with the farms.
        for x in range(-2,3):
            self.line(x,0,2,x,4,bark(self.wood,'z'))
            if abs(x)==2:
                self.line(x,1,2,x,4,self.fence)
                self.set(x,2,3,lamp(False))
    def farms(self):
        self.rank=2
        self.ground(-19,1,19,5)
        for q in (-1,1):
            for k in range(3,18):
                self.set(q*k,0,3,'water')
                if k in (7,8,9,15,16):self.set(q*k,0,3,bark(self.wood,'z'))
            self.ironlamp(q*18,3)
        self.ground(-2,6,2,19)
        self.manor(-12,11,3,'farmer',1)
        self.plot(-6,6,5,11)
        self.line(-6,0,6,-6,16,bark(self.wood,'z'))
        for z in range(7,16):
            self.set(-4,0,z,'water')
            for x in (-3,-5):
                self.set(x,0,z,'farmland moisture=7');self.set(x,1,z,'wheat age=7')
        self.set(-12,1,17,'hay_block');self.set(-13,1,17,'hay_block')
        self.set(-12,2,17,'hay_block')
        self.ironlamp(-2,18)
    def yard(self):
        self.rank=3
        self.manor(12,11,1,'toolsmith' if self.owner not in (2,5) else 'fisherman',2)
        self.ground(3,6,6,17);self.ground(7,16,17,18)
        for z in (7,10,13,16):
            self.post(5,z,1,3,bark(self.wood));self.set(5,4,z,self.leaves)
            self.set(5,4,z+1,self.leaves);self.set(5,4,z-1,self.leaves)
        for i in range(9,16):
            self.post(i,17,1,1+(i%2),'cobblestone' if not self.terr else 'sandstone')
        self.post(8,17,1,5,bark(self.beam))
        self.line(8,5,17,12,17,bark(self.beam,'x'))
        self.post(11,17,3,4,'chain')
        self.set(11,2,17,'cut_copper')
        self.ironlamp(2,18)
    def market(self):
        self.rank=4
        for q in [-1,1]:
            self.manor(q*15,-5,1 if q>0 else 3,'mason' if q<0 else 'shepherd',0)
            self.ground(q*7,-16,q*13,-10)
            self.ground(q*10,-11,q*10,0)
            self.manor(q*15,-15,1 if q>0 else 3,'leatherworker' if q>0 else 'cartographer',2)
            # no additional barrel workstations in the marketplace
            self.stall(q*6,2,0,0 if q<0 else self.owner%6)
            self.ironlamp(q*10,-10)
        self.posts+=[(1,0,0,10,0,17),(2,11,0,1,8,-5)]
    def walls(self):
        self.rank=5
        self.curtain(22,5)
        self.ground(-2,18,2,27)
        for x in (-19,19):self.line(x,0,-19,x,19,self.walk)
        self.line(-19,0,-20,19,-20,self.walk)
        self.posts+=[(1,-1,0,24,-1,18),(2,1,0,24,1,18)]
    def finish(self):
        self.rank=6
        self.ground(-10,-19,10,-6)
        self.tower_keep()
        # Retain two three-block-high lanes between the keep's side galleries
        # and the two back cottages. An overhanging sill must not seal either door.
        for x in (-9,9):
            self.ground(x,-18,x,-6)
            self.fill(x,1,-18,x,3,-6,None)
            for z in (-17,-14,-11):
                self.set(x,5,z,bark(self.beam,'x'))
                self.set(x,4,z,'lantern hanging=true')
    def export(self):
        self.camp();self.farms();self.yard();self.market();self.walls();self.finish()
        self.sanity()
        from approach import district_routes
        for stage in range(1,7):district_routes(self,stage)
        f=io.BytesIO()
        columns=self.write(f)
        d=DATA/'border';d.mkdir(exist_ok=True,parents=True)
        (d/f'{self.owner}.dkf').write_bytes(f.getvalue())
        print(self.owner,len(self.cells),columns,'households',len(self.beds),'districts',co.Counter(self.log.values()))
    def write(self,f,magic=b'DKF2'):
        """Write the common header and ordered columns of an already drawn plan."""
        col=co.defaultdict(list);palette={}
        for (x,y,z),v in sorted(self.cells.items()):
            if x< -28 or x>28 or abs(z)>28 or not 0<=y<52:raise ValueError((x,y,z,v))
            if v.endswith('_fence'):
                for a,b,d in ((1,0,'east'),(-1,0,'west'),(0,1,'south'),(0,-1,'north')):
                    nb=self.get(x+a,y,z+b)
                    if nb.endswith(('_fence','_planks','_bricks','_wood')) or '_log' in nb:v+=' '+d+'=true'
            col[x,z].append((self.log[x,y,z],y,palette.setdefault(v,len(palette))))
        def pack(fmt,*a):f.write(struct.pack('>'+fmt,*a))
        def text(s):
            v=s.encode('ascii');pack('H',len(v));f.write(v)
        pack('4sB',magic,len(self.posts))
        for j,v in enumerate(self.posts):pack('7b',POST_PHASES[j],*v)
        pack('B',len(self.beds))
        for rank,(job,*fields) in zip(self.cabin,self.beds):
            text(job);pack('8b',rank,*fields)
        pack('H',len(palette))
        for k in palette:text(k)
        pack('H',len(col))
        for (x,z),parts in sorted(col.items()):
            rank=min(row[0] for row in parts)
            pack('bbBB',x,z,rank,len(parts))
            for stage,y,v in parts:pack('BBH',max(rank,stage),y,v)
        return len(col)
    def sanity(self):
        for i,(job,x,y,z,bx,bz,jx,jz) in enumerate(self.beds):
            assert self.get(jx,y+1,jz).startswith(jobs[job]),(self.h,job,self.get(jx,y+1,jz))
            assert 'head' in self.get(bx,1,bz),(self.h,job)
            assert self.get(x,1,z)=='air'
        for q,x,y,z,u,v in self.posts:
            for a,b in ((x,z),(u,v)):
                if not all(open_space(self.get(a,w,b).split()[0]) for w in (y+1,y+2)):raise ValueError((self.owner,q,a,b,self.get(a,1,b)))
if __name__=='__main__':
    for i in range(8):Charter(i).export()
