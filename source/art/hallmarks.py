"""Local building customs, layered frontispieces and guild courtyards."""
import math
from livery import points
def detail(self):
    from marches import bark,slab,stair,front,lamp,seq,step,full,roofed
    h=self.h
    p=self.set
    def medallion(x,y,z,radius,kind):
        # Amber back-light behind the traced window, with a projecting carved rim.
        r=radius
        ink='yellow_stained_glass' if h!=3 else 'orange_stained_glass'
        dark=full(self.rib) if h!=7 else 'polished_blackstone'
        with self.here(x,y,z):
            for i in seq(-r,r):
                for j in seq(-r,r):
                    d=math.hypot(i,j)
                    if d>r+.48:continue
                    if d>r-.58:
                        p(i,j,0,dark)
                        p(i,j,1,self.stone if (i and j) else 'yellow_terracotta')
                    else:
                        sym=(6+round(i*6/(r-.5)),6-round(j*6/(r-.5)))
                        if kind=='star':
                            symbol=i==0 or j==0 or abs(i)==abs(j) and abs(j)<3
                        elif kind=='wheel':symbol=abs(i)+abs(j) in (0,1,3)
                        elif kind=='anvil':symbol=(0<=j<=1 and abs(i)<4) or (-2<=j<0 and not i) or (j==-3 and abs(i)<3)
                        else:symbol=sym in points(h)
                        p(i,j,-1,('shroomlight' if (i+j)%3 else 'glowstone') if symbol else 'deepslate_tiles')
                        p(i,j,0,ink if symbol else self.pane)
                        p(i,j,1,None)
                        if i==j==0:p(i,j,1,'orange_stained_glass')
            for xx,yy in [(0,r+1),(r+1,0),(-r-1,0),(0,-r-1)]:
                p(xx,yy,0,'chiseled_stone_bricks' if not self.terr else 'chiseled_sandstone')
    def precinct():
        if h in (1,2,3,4,5):
            front_z=-11
            y=23 if h in (1,2,4) else 21
            medallion(0,y,front_z,5 if h in (1,2,4) else 4,'star' if h==2 else 'sigil' if h!=5 else 'wheel')
            for a in (-1,1):
                for i in range(1,11):
                    q=int(i*1.4) if h in (1,2,4) else i
                    p(a*(13-i),q+15,-10,bark(self.beam,'x'))
                for b in range(6,12):
                    p(a*b,15,-10,slab(self.rock,True))
                    p(a*b,16,-10,self.stone)
                    if b%2==0:p(a*b,17,-10,slab(self.rock))
                for x in (6,10):
                    zz=front_z+1
                    self.post(a*x,zz,10,14,bark(self.beam))
                    p(a*x,13,zz+1,front(self.flag,'south'))
                    p(a*x,15,zz+1,stair(self.wood,'north',True))
                    p(a*x,14,zz+1,lamp())
                if h==1:
                    for i in range(5):
                        self.post(a*(i+1),-10,35+i//2,36+i//2,bark(self.beam))
                    self.line(a*4,38,-10,a*6,-10,bark(self.beam,'x'))
                    p(a*5,39,-10,'lightning_rod');p(a*6,37,-10,slab(self.wood,True))
                elif h==2:
                    self.post(a*11,-10,11,23,'quartz_pillar')
                    with self.here(a*11,0,-10):self.spire(22,2,7)
                elif h==3:
                    with self.here(a*10,0,-14):
                        self.band(2,2,14,self.stone);self.fill(-1,15,-1,1,19,1,self.wattle)
                        self.spire(20,3,5)
                        self.post(0,2,16,18,self.pane)
                elif h==4:
                    self.post(a*8,-10,8,20,bark('oak'))
                    for x,z in [(7,-9),(9,-10),(8,-8)]:
                        self.post(x*a,z,17,20,self.leaves)
                        self.post(x*a,z+1,14,19,'vine north=true')
            if h==5:
                self.belfry(-19,22,15,True)
                # Sails set over a cut-stone cistern
                for x in range(-7,8):
                    for z in range(3,19):
                        if 3<=abs(x)<=6 and z not in (8,9,10,15,16):
                            p(x,0,z,'water' if z>4 and abs(x) in (4,5) else 'prismarine_bricks')
                            p(x,1,z,None)
        if h==2:
            # the sunset-tower cupola breaks the hall ridge
            with self.here(0,25,-28):self.belfry(0,0,14)
        if h==4:
            # Pollarded oak over the forecourt.
            with self.here(0,0,13):
                self.fill(-1,0,-1,1,10,1,bark('oak'))
                for i in range(4):
                    with self.here(0,0,0,i):
                        self.post(0,2,1,4,bark('oak'))
                        self.post(0,3,1,2,bark('oak'))
                        for k in range(1,6):self.post(0,k,5+k,7+k,bark('oak'))
                        self.post(0,4,7,8,'chain');p(0,6,4,lamp())
                for i in range(-7,8):
                    for j in range(-7,8):
                        for k in range(10,18):
                            if i*i+j*j+2.4*(k-13)**2<=49+self.rng.randrange(-8,9) and self.get(i,k,j)=='air':
                                p(i,k,j,'flowering_azalea_leaves persistent=true distance=1' if self.rng.random()<.12 else self.leaves)
        if h==6:
            # Paired arcades around rain-fed garden pools.
            for q in (-1,1):
                with self.here(q*7,0,-6):
                    self.post(0,0,4,14,'cut_sandstone')
                    self.post(0,0,14,19,'smooth_sandstone')
                    self.spire(19,2,3)
                for z in range(-4,4,4):self.arch(q*9,1,z)
                self.slabbox(7*q,-5,11*q,1,5,'smooth_sandstone')
                self.line(9*q,6,-5,9*q,1,'red_sandstone')
                for z in range(10,32,6):
                    self.smalltree(q*20,z,5)
                for z in range(4,32):
                    if z in (8,9,15,16,17,24,25):continue
                    for a in (5,6,7):
                        p(q*a,0,z,'prismarine' if a!=6 else 'water')
            medallion(0,12,-10,3,'wheel')
            self.posts[6]=(1,-6,0,1,6,1)
        if h==7:
            for q in [-1,1]:
                for u in (6,10):
                    self.post(q*u,-10,4,17,'polished_basalt')
                    self.post(q*u,-10,7,14,'shroomlight')
                    self.post(q*u,-9,7,14,'orange_stained_glass')
                    p(q*u,15,-9,stair(self.rock,'north',True))
                self.fill(q*6,13,-13,q*10,16,-10,'deepslate_bricks')
                self.line(q*4,17,-10,q*11,-10,'polished_blackstone_bricks')
            medallion(0,13,-10,4,'anvil')
            for q in (-1,1):
                self.line(q*7,1,3,q*19,3,slab('deepslate_tile'))
        if h==3:
            for x in (-20,20):
                self.plot(x-3,10,7,10)
                for a in range(4):
                    for b in range(3-a//2):self.post(x+a-2,26+b,1,3-b,'hay_block')
        if h==1:
            for side in [-1,1]:
                for z in (12,21,30):
                    xx=19*side
                    self.post(xx,z,1,5,bark('spruce'))
                    for i in range(3,8):
                        r=2 if i in (3,5) else 1 if i in (4,6) else 0
                        for x in range(-r,r+1):
                            for k in range(-r,r+1):
                                if abs(x)+abs(k)<=r+1 and (i>=6 or x or k):p(xx+x,i,z+k,self.leaves)
    if self.h<=7 and self.kind==0:precinct()
    if h==8 and self.kind==0:
        medallion(0,18,1,4,'star')
