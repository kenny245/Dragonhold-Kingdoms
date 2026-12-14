"""Original block model UV artwork. Two texels per model unit, hand-placed seams and insignia."""
from livery import *
from PIL import Image,ImageDraw
import random,math
from functools import lru_cache
# tunic, main trim, sleeves, headdress, satchel, mantle
WORK={
 'farmer': '71843d 435736 f4deb2 d9a849 a36a36 63542a',
 'fisherman': '275972 182e46 c4d3c0 315f7d 8c512c 779a9c',
 'shepherd': '8a6639 433332 c1a270 e2d6be 91522e e9dbbf',
 'fletcher': '346052 183e37 aa9060 447057 854633 244131',
 'librarian': '7c293e 391932 e9dbb6 832540 68422e b04b40',
 'cartographer': '376b79 243753 ead5a1 25506b 915636 2c4356',
 'cleric': '664279 352446 e4c88e 925797 61311f f4d59c',
 'mason': '616668 423c39 bda68b 8d8177 936044 505356',
 'butcher': '963938 5a212a f1dcc7 b03836 723828 d6c4ab',
 'leatherworker': '974629 512d26 d09a66 b85734 713d25 593026',
 'toolsmith': '2e6172 1e3441 95a6ab 3f6271 713d26 59312a',
 'weaponsmith': '7a3030 30293a 908782 3c3c4a 542721 503227',
 'armorer': '526579 202534 9facb1 647d87 704730 374a5b',
 'none': '798390 423f48 eac58e 8b6332 925637 82442a',
 'nitwit': '618345 283c30 dab987 688956 673a29 877847',
 'wayfarer': '245992 1a3152 d0ad78 226baa 774e32 275c8d',
 'scribe': '282948 121835 c4d6d5 243352 803f2b 364f74',
 'child': 'c26135 594038 f9e2bf c7af70 814633 338179'
}
FACES=[
# skin, hair, iris, beard / fringe
 ('ebb482','542e23','357a78','stubble'),('ffcca3','a54c26','578241','swept'),
 ('bd7d54','312332','443036','beard'),('d7986e','322032','3d7977','part'),
 ('e2a674','8f5530','415e85','moustache'),('f5bc94','5a372c','696e49','bangs'),
 ('f2c299','bcb0a1','637e83','elder'),('a86e4b','221b25','6d3727','curl'),
 ('a86844','281e26','578799','short'),('f6c29b','da9e50','3b7e93','part'),
 ('f1b484','bc7745','688039','short'),('e9b18d','786554','80573a','swept')]
EDGE='e4b75d'
BRASS='bc8438'
BLANK='00000000'
@lru_cache(None)
def rgb(c):
    return tuple(bytes.fromhex(c)) if isinstance(c,str) else c
def tone(c,l=0):
    return tuple(min(255,max(0,round(v*l))) for v in rgb(c)[:3])
def mix(a,b,t):
    return tuple(round((1-t)*x+t*y) for x,y in zip(rgb(a),rgb(b)))
def dark(c):return tone(c,.75)
def pale(c):return tone(c,1.19)
class Skin:
    def __init__(self,job,face,king=-1,rank=0):
        self.job,self.face,self.king,self.rank=job,face,king,rank
        self.skin,self.hair,self.eye,self.form=FACES[face]
        self.r=random.Random(face*127+king*19+rank)
        self.texture=Image.new('RGBA',(256,160))
        self.draw=ImageDraw.Draw(self.texture)
        if job in ('child','none','nitwit'):
            self.form=['short','part','short','curl','swept','bangs'][face%6] if job=='child' else self.form
        self.flags=king>=0
        self.mail=job in ['armorer','weaponsmith'] or self.flags
        self.apron=job in ['mason','butcher','leatherworker','toolsmith','weaponsmith','armorer','farmer','fisherman']
        if self.flags:
            self.coat,self.trim,self.gold=CROWNS[king][4:7]
            if king==8:self.gold='446587'
            self.shirt,self.cap,self.bag,self.scarf=['626b77','7f8b98','71402b',self.coat]
        else:
            self.gold=EDGE
            self.coat,self.trim,self.shirt,self.cap,self.bag,self.scarf=WORK[job].split()
            self.coat=mix(self.coat,['ba691e','9d6254','2a7591','7c483a','dc9134','254762','7b4253','61994a'][face%8],.09)
        self.cut()
    def dot(self,x,y,c):
        self.draw.point((int(x+self.x),int(y+self.y)),rgb(c))
    def line(self,x,y,u,v,c,w=1):
        self.draw.line((self.x+x,self.y+y,self.x+u,self.y+v),rgb(c),width=w)
    def box(self,x,y,w,h,c):
        self.draw.rectangle((x+self.x,y+self.y,x+w-1+self.x,y+h-1+self.y),rgb(c))
    def part(self,u,v,w,h,d):
        # local UV origins for +X, front, -X, rear, crown and base
        x,y=2*u,2*v
        w,h,d=2*w,2*h,2*d
        for name,ox,oy,a,b in [('right',x,y+d,d,h),('front',x+d,y+d,w,h),('left',x+d+w,y+d,d,h),('back',x+2*d+w,y+d,w,h),('top',x+d,y,w,d),('base',x+d+w,y,w,d)]:
            self.x,self.y=ox,oy
            self.w,self.h=a,b
            yield name,a,b
    def cloth(self,c,lines=0,grain=.045,shade=.14):
        w,h=self.w,self.h
        for i in range(w):
            a=1+self.r.uniform(-grain,grain)-(.06 if lines and i%lines==0 else 0)
            for j in range(h):
                l=a+self.r.uniform(-grain,grain)-shade*(j/max(h-1,1))**1.8
                if i in (0,w-1):l-=.055
                self.dot(i,j,tone(c,l))
    def strap(self,x,y,x2,y2,w=3,c='74432b'):
        self.line(x,y,x2,y2,dark(c),w+2)
        self.line(x,y,x2,y2,c,w)
        self.line(x,y+1,x2,y2+1,pale(c),1)
    def mask(self):
        f=self.form
        skin,hair=self.skin,self.hair
        for n,w,h in self.part(0,0,8,8,8):
            self.cloth(skin,grain=.024,shade=.13)
            if n in ('top','back'):self.cloth(hair,2)
            if n in ('left','right'):
                x=0 if n=='left' else 16-5
                self.box(x,0,5,12,skin)
                self.box(0 if x else 5,0,11,13,hair)
                self.box(6,8,4,5,dark(skin))
                self.box(6,8,4,4,pale(skin))
                self.box(7,9,2,2,tone(skin,.81))
                if self.face%2:self.dot(7,12,EDGE)
                if f in ('beard','elder','stubble','moustache'):self.box(0,13,16,3,mix(skin,hair,.68))
            if n=='front':
                self.box(0,0,w,3,hair)
                self.box(0,0,2,8,hair);self.box(14,0,2,8,hair)
                for i in (2,10):
                    self.box(i,8,4,2,'fff2d8')
                    a=i+(2 if i==2 else 0)
                    self.box(a,8,2,3,dark(self.eye))
                    self.box(a,8,2,2,self.eye)
                    self.box(a,8,2,1,'302028')
                    self.dot(a+1,9,pale(self.eye))
                    self.line(i,7,i+3,7,'392328')
                    self.line(i,5,i+3,5,dark(hair))
                    self.dot(i+(0 if i==2 else 3),6,dark(hair))
                    if self.face%2:
                        self.dot(i+(-1 if i==2 else 4),7,'291d28')
                    self.box(i,11,3,1,mix(skin,'d75f4f',.45))
                if self.face in [1,10,5]:
                    for x,y in ((2,11),(4,12),(5,11),(10,11),(12,12),(13,11)):self.dot(x,y,dark(skin))
                self.box(7,9,2,2,pale(skin));self.box(7,11,2,1,tone(skin,.8))
                if f in ('beard','elder','stubble','moustache'):
                    for x in range(w):
                        f2=(.42 if f=='stubble' else .82 if f!='moustache' else .22)
                        for y in range(11+min(3,x,15-x),16):
                            self.dot(x,y,mix(skin,hair,f2+self.r.uniform(-.09,.09)))
                    if f!='stubble':
                        for a,b in [(4,7),(8,11)]:self.line(a,12,b,12,hair)
                        self.dot(4,13,dark(hair));self.dot(11,13,dark(hair))
                self.box(6,13,4,1,mix('813d38',self.skin,.27 if self.face%2 else .12))
                self.dot(10,12,mix('9f4c3d',self.skin,.4))
                if f in ('short','part','curl','bangs','swept'):self.box(7,14,2,1,mix(skin,'f9c096',.54))
                if self.job=='weaponsmith':
                    self.line(0,3,15,10,'322431',2);self.box(9,7,5,4,'281d20');self.dot(11,8,'716057')
        for n,w,h in self.part(32,0,8,8,8):
            if n=='base':continue
            for i in range(w):
                if n=='front':
                    length={'swept':[9,8,6,5,5,4,3,3,2,3,3,4,4,5,8,10],
                            'part':[9,7,5,4,3,3,2,2,2,2,3,3,4,6,7,9],
                            'bangs':[9,8,5,4,4,5,5,4,5,5,4,5,5,4,6,9],
                            'curl':[10,9,5,4,4,3,4,4,5,5,4,4,5,4,8,10]}.get(f,[10,6,4,4,3,3,4,4,3,4,3,3,4,3,7,9])[i]
                elif n in ('left','right'):
                    j=i if n=='left' else 15-i
                    length=(8 if j<3 else 11 if j<6 else 7 if j<=9 else 13+(i%2))+(2 if self.face%2 and j>9 else 0)
                elif n=='back':length=16 if self.face%2 else 12+self.r.randrange(3)
                else:length=16
                val=self.r.uniform(.87,1.16)
                for j in range(length):
                    self.dot(i,j,tone(hair,val*(1+.14*(j in (1,2))-.23*(j==length-1)-.035*j+self.r.uniform(-.06,.06))))
            if self.flags and self.rank!=2 and n not in ('base','top'):
                self.box(0,0,16,4,self.trim)
    def chest(self):
        for n,w,h in self.part(0,16,8,12,4):
            self.cloth(self.coat,5)
            if n in ('base','top'):continue
            for y,t in [(15,self.trim),(16,dark(self.bag)),(17,self.bag),(18,'452921'),(22,self.trim),(23,self.gold)]:
                self.box(0,y,w,1,t)
            if n=='front':
                for i in range(5):
                    self.box(4+i,i,8-i*2,1,self.shirt) if i<4 else None
                self.box(6,0,4,2,self.skin)
                self.line(3,0,7,5,self.gold)
                self.line(12,0,8,5,self.gold)
                if self.flags:
                    for x,y in points(self.king):
                        if y<12:self.dot(2+x,4+y,self.gold)
                    self.box(6,16,5,3,BRASS);self.box(7,17,3,1,'563823')
                else:
                    self.box(7,6,2,9,dark(self.coat))
                    for y in range(6,16,3):self.dot(7,y,self.gold)
                    self.box(6,16,4,3,self.gold);self.box(7,17,2,1,'66402e')
                    if self.job in ('cartographer','librarian','leatherworker','fletcher','shepherd','wayfarer','toolsmith'):
                        self.strap(14,0,0,16)
                        self.box(8,5,3,3,BRASS);self.dot(9,6,'633c20')
                    if self.job=='scribe':
                        for k in (1,12):
                            self.box(k,0,3,23,'bc8937')
                            self.box(k+1,0,1,21,'ffda83')
                            for y in (2,8,14,20):self.dot(k+1,y,'434261')
                        self.line(5,3,7,5,'c49958')
                        self.line(10,3,8,5,'c49958')
                        self.box(7,6,2,2,'82f5e7')
                        self.strap(12,6,5,15,2,'925733')
                    if self.job=='cleric':
                        for a in (1,11):
                            self.box(a,0,4,22,'e7d2a6')
                            self.box(a+1,16,2,3,'a6493a')
                            self.box(a,20,4,1,BRASS)
                        self.box(7,6,2,5,self.gold);self.box(5,7,6,2,self.gold)
                    if self.job=='nitwit':
                        for x,y in [(3,10),(11,19)]:
                            self.box(x,y,4,3,self.scarf);self.line(x,y,x+2,y+1,'cfb67a')
                    if self.apron:
                        for x in (2,12):
                            self.box(x,0,2,10,self.bag)
                            self.dot(x,3,EDGE)
            if n=='back':
                if self.apron or self.job=='fletcher':
                    self.strap(3,0,13,16,2,self.bag)
                    self.strap(13,0,3,16,2,self.bag)
    def limbs(self):
        for pos in range(4):
            arms=pos<2
            boot='482a20' if self.face%4<2 else '332529'
            for n,w,h in self.part(24+16*pos,16,4,12,4):
                if arms:
                    self.cloth(self.shirt,4)
                    if n in ('top','base'):
                        self.cloth(self.skin if n=='base' else self.coat)
                        continue
                    self.box(0,0,8,4,self.coat)
                    self.box(0,4,8,1,self.gold)
                    self.box(0,5,8,1,self.trim)
                    for y in (9,13):
                        self.box(0,y,8,1,tone(self.shirt,.79))
                    if self.job in ('butcher','toolsmith','farmer','mason','weaponsmith'):
                        self.box(0,11,8,1,pale(self.shirt));self.box(0,12,8,7,self.skin)
                    elif self.mail:
                        for y in range(5,15):
                            for x in range(8):
                                self.dot(x,y,tone('717988',[1.4,1.15,.87,.56][(x+(y//2)%2)%2+2*(y%2)]))
                    self.box(0,16,8,4,self.trim if self.flags else self.bag)
                    self.box(0,16,8,1,self.gold)
                    self.box(0,19,8,1,dark(self.bag))
                    self.box(0,20,8,4,self.skin if not self.flags else self.bag)
                    for x in (0,7):self.box(x,20,1,4,dark(self.skin if not self.flags else self.bag))
                    for x in (2,5):self.dot(x,23,dark(self.skin if not self.flags else self.bag))
                else:
                    self.cloth(self.trim,4)
                    if n in ('base','top'):continue
                    self.box(0,0,8,3,self.coat)
                    self.box(0,3,8,1,self.trim);self.box(0,4,8,1,self.gold)
                    if self.job in ('cleric','wayfarer','shepherd','librarian','scribe'):
                        self.box(0,0,8,13,self.coat)
                        self.box(0,12,8,1,self.gold)
                        self.box(pos%2*7,0,1,12,self.trim)
                    for y in range(13,24):
                        for x in range(8):
                            self.dot(x,y,tone(boot,self.r.uniform(.82,1.23)))
                    self.box(0,13,8,2,'785039');self.box(0,15,8,1,'3d2824')
                    self.box(0,20,8,1,'694539');self.box(0,22,8,2,'261f20')
                    if n=='front':
                        self.box(1,14,2,2,BRASS)
                        for y in [17,19]:self.box(2,y,4,1,'966441')
    def trim_parts(self):
        for n,w,h in self.part(64,0,12,1,12):
            self.cloth(self.cap,3)
            if n not in ('base','top'):self.box(0,1,w,1,dark(self.cap))
            else:
                for x in range(w):
                    for y in range(h):
                        if min(x,y,w-1-x,h-1-y) in (1,3):self.dot(x,y,tone(self.cap,.72))
        for n,w,h in self.part(88,16,8,8,1):
            c='e2d3b2' if self.job=='butcher' else self.bag if self.job in ('farmer','mason','leatherworker') else self.scarf
            self.cloth(c,5)
            if n=='front':
                self.box(0,0,16,1,pale(c))
                self.box(0,14,16,1,dark(c))
                for i in (0,15):self.box(i,0,1,16,dark(c))
                for i in (1,14):self.dot(i,1,EDGE)
                if self.job in ('armorer','weaponsmith','toolsmith'):
                    for x,y in [(4,3),(6,4),(12,2),(2,5),(8,13)]:
                        self.dot(x,y,dark(c));self.dot(x+1,y+1,pale(c))
                    self.box(0,7,16,3,'37262a');self.box(6,7,4,3,BRASS);self.box(7,8,2,1,'3c2b27')
                elif self.job=='fisherman':
                    for j in range(4,15,3):
                        self.box(0,j,16,1,'b1a985')
                        for x in range((j%2)*2,16,4):self.dot(x,j,'4f7477')
                else:
                    self.box(3,6,10,5,dark(c))
                    self.box(4,7,8,3,c);self.box(3,6,10,1,pale(c))
                    if self.job=='farmer':
                        self.line(8,8,10,3,'b7c64f',2);self.line(8,8,5,4,'947234',2)
                    if self.job=='butcher':
                        for x in [2,4,12,14]:self.line(x,10,x,15,'a24337')
        for n,w,h in self.part(108,16,4,5,2):
            self.cloth(self.bag,3)
            if n not in ('top','base'):
                self.box(0,0,w,3,pale(self.bag));self.box(0,3,w,1,dark(self.bag))
                self.box(w//2-1,2,2,4,'522d21');self.box(w//2-1,4,2,1,EDGE)
        for n,w,h in self.part(0,32,9,4,9):
            self.cloth(self.cap,3)
            if n not in ('top','base'):
                self.box(0,5,w,3,self.trim)
                self.box(0,6,w,1,EDGE if self.job not in ('farmer','fisherman') else self.bag)
                if self.flags or self.job=='armorer':
                    for i in range(w):self.box(i,0,1,5,tone(self.cap,(1.35,1.18,.85,1.1,1.32,.96,.9,.68,.67)[i%9]))
                    self.box(0,4,w,1,'363644')
                    self.box(0,5,w,1,self.coat)
                    for i in range(2,w,4):self.dot(i,5,self.gold)
                if n=='front' and self.job in ('cleric','wayfarer','librarian','scribe'):
                    self.box(7,1,4,5,self.gold);self.box(8,2,2,3,'8a2625')
                if self.job=='scribe' and n=='front':
                    self.box(8,2,2,3,'43cac6')
                if self.job=='fisherman' and n=='front':self.box(3,2,3,3,'f5edbe')
        for n,w,h in self.part(36,32,9,3,5):
            self.cloth(self.scarf,4)
            if n not in ('base','top'):
                self.box(0,h-1,w,1,self.trim)
                if self.job=='shepherd':
                    for i in range(0,w,3):self.box(i,3,2,2,'fff6d4')
                else:self.box(0,1,w,1,pale(self.scarf))
                if n=='front':
                    self.box(7,1,4,4,BRASS);self.box(8,2,2,2,self.gold)
        for n,w,h in self.part(64,32,9,14,1):
            self.cloth(self.coat if self.flags else self.scarf,4)
            if n in ('back','front'):
                for x in (1,16):self.box(x,0,1,28,self.gold)
                self.box(0,25,18,1,self.trim);self.box(0,26,18,1,self.gold)
                if self.flags:
                    for x,y in points(self.king):
                        self.dot(x+3,y+6,self.trim)
                    for x,y in points(self.king):
                        self.dot(x+3,y+5,self.gold)
        steel='717e8b' if self.mail else self.scarf
        for n,w,h in self.part(84,32,4,4,5):
            self.cloth(steel)
            if n not in ('base','top'):
                self.box(0,1,w,2,pale(steel))
                self.box(0,4,w,2,dark(steel))
                self.box(0,6,w,1,self.gold)
                self.box(0,7,w,1,self.trim)
                for i in range(1,w,4):self.dot(i,4,EDGE)
        for n,w,h in self.part(104,32,5,7,3):
            self.cloth(self.bag,5)
            if n not in ('base','top'):
                for x in [1,w-2]:self.box(x,0,1,h,'4b3027')
                for y in [1,7,12]:self.box(0,y,w,1,'4b3027')
                for x in [1,w-2]:self.dot(x,7,EDGE)
        # Material swatches for the small three-dimensional props. 16 x 8 UV each.
        colors=[self.hair,self.skin,self.gold,self.coat,self.trim,self.shirt,self.bag,self.scarf,
                '302128','788b9d','edd6a1','91623a','ae4135','c9d8c9','429581','466393',
                'f2dac2','876345','a3a3a3','5cca90','5dc5e6','9d473b','f9e4bd','35303b',
                pale(self.hair),dark(self.hair),'ece7d5',self.cap,BRASS,'3b634c','757278','f3cf6b']
        for i,c in enumerate(colors):
            self.x,self.y=(i%8)*32,96+(i//8)*16
            self.w,self.h=32,16
            self.cloth(c,5,grain=.065,shade=.21)
    def cut(self):
        self.mask();self.chest();self.limbs();self.trim_parts()
        key=f'{self.job}_{self.face}' if not self.flags else f'retinue_{self.king}_{self.rank}_{self.face}'
        self.texture.save(ART/'folk'/(key+'.png'))
def render():
    banners()
    (ART/'folk').mkdir(parents=True,exist_ok=True)
    for key in WORK:
        for i in range(len(FACES)): Skin(key,i)
    for nation in range(len(CROWNS)):
        for rank in range(3):
            for i in (0,1,2,3):Skin('soldier',i,nation,rank)
if __name__=='__main__':render()
