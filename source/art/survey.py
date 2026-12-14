"""Summarize world-generator samples as a compact gazetteer and an in-game border chart.
The cell score contains no faction or site assignments. Countries make choices at run time."""
from pathlib import Path
import numpy as np
from PIL import Image,ImageDraw
from scipy.ndimage import gaussian_filter,zoom
import sys, math, random, collections, struct,io
from livery import ART,DATA
from vellum import chart
home=Path(__file__).resolve().parent
source=home/'backcountry.npz'
def tag(name):
    if 'ocean' in name or 'river' in name:return 1
    if 'taiga' in name:return 2
    if 'forest' in name or 'jungle' in name:return 3
    if 'desert' in name or 'beach' in name:return 4
    if 'snow' in name or 'peak' in name or name=='grove':return 5
    if 'badlands' in name:return 6
    if 'savanna' in name:return 7
    if 'stony' in name or 'windswept' in name:return 9
    return 8
def gather(d):
    a=np.zeros((512,512,2),dtype=np.int16)
    files=list(d.glob('r*.txt'))
    if len(files)!=128:raise ValueError(str(len(files))+' rows')
    for f in sorted(files):
        for line in f.read_text(encoding='utf8').splitlines():
            x,z,*rest=line.split()
            u=int(x)//64+64;v=int(z)//64+64
            for i in range(16):
                a[4*v+i//4,4*u+i%4]=int(rest[i*2]),tag(rest[i*2+1])
    np.savez_compressed(source,terrain=a)
def field_survey(d):
    files=list(d.glob('r*.txt'))
    assert len(files)==128
    rows={}
    for f in files:
        for line in f.read_text(encoding='utf-8').splitlines():
            x,z,*fields=line.split()
            obs=[int(y) for y in fields[::2]]
            assert len(obs)==81
            rows[(int(x),int(z))]=obs
    ordered=sorted(rows)
    assert len(ordered)==2223
    np.savez_compressed(home/'landforms.npz',columns=np.array([list(k)+rows[k] for k in ordered],dtype='int16'))
def data(a):
    cells=[]
    path=home/'landforms.npz'
    details={(int(u[0]),int(u[1])):u[2:] for u in np.load(path)['columns']} if path.is_file() else {}
    for i in range(128):
        for j in range(128):
            base=a[i*4:i*4+4,j*4:j*4+4]
            x,z=j*64-4064,i*64-4064
            y,b=base[:,:,0],base[:,:,1]
            if not b.min() or max(abs(x),abs(z))<755 or math.hypot(x,z)>3820:continue
            mid=int(round(float(np.median(y))))
            delta=int(np.ptp(y));wet=int((y<62).sum())
            if delta>12 or y.min()<58 or mid<63 or mid>142 or wet>4:continue
            if details:
                close=details[x,z]
                mid=int(round(float(np.median(close))))
                delta=int(np.ptp(close))
                if mid<64 or close.min()<61 or delta>10 or np.sum(close<63)>5:continue
            def count(*s):return sum(int((b==k).sum()) for k in s)
            water=0
            for dx,dz in [(0,1),(-1,0),(1,0),(0,-1),(-1,-1),(-1,1),(1,1),(1,-1)]:
                p=a[(i+dz)*4:(i+dz)*4+4,(j+dx)*4:(j+dx)*4+4]
                if np.count_nonzero((p[:,:,0]<63)&(p[:,:,1]>0))>4:water+=1
            wood=3+min(10,(count(2,3)*3+count(8,7))//5)
            stone=min(14,4+count(5,6,9)//2+delta//3+(mid-63)//19)
            grain=min(14,3+count(8,7)//2+count(2,3)//5+min(water,3))
            biome=collections.Counter(map(int,b.flat)).most_common(1)[0][0]
            cells.append((x,z,mid,delta,grain,wood,stone,water,biome))
    dst=DATA/'surveys.bin'
    with dst.open('wb') as f:
        f.write(struct.pack('>4sI',b'DHS1',len(cells)))
        for c in cells:f.write(struct.pack('>hhBBBBBBB',*c))
    print(len(cells),'sites in survey,',dst.stat().st_size,'bytes')
    print('terrain groups',collections.Counter(c[-1] for c in cells))
def draw(terrain):
    from scipy.ndimage import distance_transform_edt
    r=random.Random(2446)
    h=terrain[:,:,0].astype('float');b=terrain[:,:,1].copy()
    # Blend the player-authored capital survey into the inner cutout.
    known=np.load(home/'coastline.npz')['survey']
    for j in range(190,322):
        for i in range(190,322):
            if b[j,i]:continue
            y,k=known[128+round((j-255.5)*.8),128+round((i-255.5)*.8)]
            if k:h[j,i]=y;b[j,i]=4 if k==9 else k
    _,xy=distance_transform_edt(b==0,return_indices=True)
    h=h[tuple(xy)];b=b[tuple(xy)]
    h=zoom(gaussian_filter(h,.7),2,order=1)
    sea=zoom(gaussian_filter(((b==1)|(h[::2,::2]<62)).astype(float),.7),2,order=1)>.48
    z,x=np.ogrid[-512:512,-512:512]
    inside=np.clip((490-np.hypot(x,z))/35,0,1)
    col=np.array([list(bytes.fromhex(c)) for c in ['dfc69b','649993','7a976f','93a570','dec087','d3d4bf','c2835f','bb9c67','ccc08d','a59984']])
    color=np.stack([zoom(gaussian_filter(col[b,j].astype(float),.88),2,order=1) for j in range(3)],axis=-1)
    d=distance_transform_edt(sea)
    coast=distance_transform_edt(~sea)
    color+=np.where(sea,np.clip(28-d,0,30)+5*np.sin(x*.1+z*.48),np.clip(np.gradient(h)[0]*4+np.gradient(h)[1]*4,-28,24))[:,:,None]
    color[(coast>0)&(coast<1.5)]=[96,80,54]
    color[(d>0)&(d<1.5)]=[227,210,166]
    color[(d>9)&(d<10.2)]=[136,162,147]
    color[(d>4)&(d<5.1)]=[173,184,156]
    noise=np.random.default_rng(512).normal(0,1,(1024,1024))
    grain=noise*5+gaussian_filter(noise,3)*31+gaussian_filter(noise,19)*261
    tone=color*inside[:,:,None]+(1-inside[:,:,None])*col[0]+grain[:,:,None]
    out=Image.fromarray(np.clip(tone,0,255).astype('uint8'))
    draw=ImageDraw.Draw(out,'RGBA')
    for j in range(20,1004,10):
        for i in range(20,1004,10):
            u,v=i+r.randint(-4,4),j+r.randint(-4,4)
            if not inside[v,u] or sea[v,u]:continue
            if h[v,u]>=100 and r.random()<.19:
                draw.polygon([(u-8,v+4),(u,v-8),(u+8,v+4)],(87,58,36,132))
                draw.polygon([(u-8,v+4),(u,v-8),(u+1,v+2)],(246,221,162,160))
            elif b[v//2,u//2] in (2,3) and r.random()<.4:
                draw.polygon([(u,v-4),(u-3,v+2),(u+3,v+2)],(50,88,46,112))
    for i in range(0,1024,64):
        draw.line((i,0,i,1024),(70,39,26,42));draw.line((0,i,1024,i),(70,39,26,42))
    for d in (120,260,400,470):
        draw.ellipse((512-d,512-d,512+d,512+d),outline=(77,41,18,65),width=2)
    for d in (8,16,20):
        draw.rectangle((d,d,1023-d,1023-d),outline=(84,49,26,144),width=3 if d==16 else 2)
    out.save(ART/'gui'/'marches.png')
if __name__=='__main__':
    if len(sys.argv)>1:
        if sys.argv[1]=='detail':field_survey(Path(sys.argv[2]))
        else:gather(Path(sys.argv[1]))
    a=np.load(source)['terrain']
    data(a);draw(a)
