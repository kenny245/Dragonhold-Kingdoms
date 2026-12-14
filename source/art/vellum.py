"""Northwind chart. 20-block overworld samples, pen contours, mountain and tree symbols."""
from livery import *
import numpy as np
from PIL import Image,ImageDraw
from scipy.ndimage import gaussian_filter, distance_transform_edt, zoom
import math,random
def chart():
    dest=ART/'gui';dest.mkdir(parents=True,exist_ok=True)
    n=1024
    rng=np.random.default_rng(1201)
    r=random.Random(202)
    arr=np.load(Path(__file__).with_name('coastline.npz'))['survey']
    a,b=arr[:,:,0].astype(float),arr[:,:,1]
    ds,xy=distance_transform_edt(b==0,return_indices=True)
    inside=ds<20
    b=b[tuple(xy)];a=a[tuple(xy)]
    scale=lambda v:zoom(v,4,order=1)[2:n+2,2:n+2]
    x,z=np.meshgrid(np.arange(n)-512,np.arange(n)-512)
    val=np.hypot(x,z)
    radial=np.clip((493-val)/50,0,1)
    a=scale(gaussian_filter(a,.62))
    rain=rng.normal(0,1,(n,n))
    grain=rain*5+gaussian_filter(rain,3)*31+gaussian_filter(rain,21)*255
    grain-=np.maximum(0,np.maximum(abs(x),abs(z))-454)*.8
    grain+=np.sin((x+z)*.043)*1.8+np.sin(x*.42)*1.7
    sea=scale(gaussian_filter((b==1).astype(float),.45))>.49
    colors=['ead19e','74a2a0','96a16f','afb077','e2b579','ebe1bd','bd7e51','c89f5b','d4c68b','c08344']
    hues=np.array([list(bytes.fromhex(s)) for s in colors])
    paper=np.array([225,199,146])+grain[:,:,None]
    terrain=np.stack([scale(gaussian_filter(hues[b,i].astype(float),1.1)) for i in range(3)],axis=-1)
    shade=np.gradient(a)[0]*6+np.gradient(a)[1]*2
    contours=np.where((a+1)%10<.69,-7,0)
    land_d=distance_transform_edt(~sea);water_d=distance_transform_edt(sea)
    sea_field=np.outer(np.ones(n),np.arange(n))
    waves=6*np.sin(z*.63+x*.063)
    landlight=(np.clip(shade,-49,40)+contours)
    terrain+=np.where(sea,waves+np.clip(38-water_d,0,30),landlight)[:,:,None]
    terrain[(land_d>0)&(land_d<2)]=[104,84,56]
    terrain[(water_d>0)&(water_d<2)]=[238,220,166]
    terrain[(water_d>5)&(water_d<6.1)]=[180,190,149]
    terrain[(water_d>11)&(water_d<12)]=[154,182,145]
    land=radial[:,:,None]*terrain+(1-radial[:,:,None])*hues[0]+grain[:,:,None]
    def img(a):return Image.fromarray(np.clip(a,0,255).astype('uint8')).convert('RGB')
    for use,inmap in ((True,img(land)),(False,img(paper))):
        draw=ImageDraw.Draw(inmap,'RGBA')
        if use:
            for y in range(46,979,10):
                for i in range(40,975,10):
                    j=i+r.randrange(-5,6);k=y+r.randrange(-5,6)
                    if val[k,j]>458 or sea[k,j] or b[k//4,j//4] not in (2,3):continue
                    if r.random()<.5:continue
                    draw.line((j,k,j,k+6),(82,62,37,150),1)
                    draw.polygon([(j,k-4),(j-4,k+3),(j+4,k+3)],(45,71,38,128))
                    draw.line((j-3,k+2,j,k-4),(250,216,154,96))
            for i in range(930):
                j,k=r.randint(10,1010),r.randint(10,1010)
                if sea[k,j] and val[k,j]<440:
                    draw.line((j-4,k,j+6,k),(246,224,168,132))
                if a[k,j]>100 and val[k,j]<449 and not sea[k,j]:
                    d=min(30,round(.16*a[k,j]))
                    draw.polygon([(j-d,k+6),(j,k+4-d),(j+d,k+6)],(126,85,52,150))
                    draw.polygon([(j-d,k+6),(j,k+4-d),(j+2,k)],(243,226,162,154))
                    draw.line([(j-d,k+6),(j,k+4-d),(j+d,k+6)],(80,49,27,165),2)
            # Road notations between each kingdom's own sites. These are guides, not built roads.
            groups={}
            for s in (DATA/'northwind.tsv').read_text(encoding='utf8').splitlines():
                if s.startswith('#') or not s:continue
                h,t,u,y,v,turn=map(int,s.split())
                groups.setdefault(h,[]).append((512+u*.2,512+v*.2))
            for h,points in groups.items():
                for (u,v),(a1,b1) in zip(points,points[1:]):
                    div=max(2,int(math.hypot(u-a1,v-b1)/9))
                    for i in range(div):
                        t=i/div;dx=u*(1-t)+a1*t;dy=v*(1-t)+b1*t
                        draw.ellipse((dx-2,dy-2,dx+2,dy+2),(80,42,27,166))
        for i in range(12,1015,100):
            draw.line((10,i,1014,i),(79,42,25,38),1)
            draw.line((i,10,i,1014),(79,42,25,38),1)
        for i in (134,279,421,479):
            draw.ellipse((512-i,512-i,512+i,512+i),outline=(82,48,23,58),width=2)
        for angle in np.arange(0,2*math.pi,math.pi/8):
            draw.line((512,512,512+502*math.cos(angle),512+502*math.sin(angle)),(99,59,33,44))
        for i in range(360):
            angle=i*math.pi/180
            def ptr(rad):return (512+rad*math.sin(angle),512-rad*math.cos(angle))
            draw.line((ptr(480),ptr(495 if i%15==0 else 488 if i%5==0 else 484)),(79,45,19,123),2)
        for i in (7,14,19):draw.rectangle((i,i,n-1-i,n-1-i),outline=(84,49,26,121),width=2 if i!=14 else 4)
        for cx,cy in ((86,86),(938,938),(86,938),(938,86)):
            radius=60 if cx==938 and cy==86 else 28
            draw.ellipse((cx-radius,cy-radius,cx+radius,cy+radius),outline=(95,56,23,167),width=2)
            for j in range(8):
                a1=j*math.pi/4
                def rot(x,y):return (cx+math.cos(a1)*x-math.sin(a1)*y,cy+math.sin(a1)*x+math.cos(a1)*y)
                tip=rot(0,-radius*(.73 if j%2 else 1.12))
                draw.polygon([tip,rot(-radius*.16,-radius*.16),(cx,cy)],(105,53,35,185))
                draw.polygon([tip,rot(radius*.16,-radius*.16),(cx,cy)],(160,92,48,154))
        inmap.save(dest/('northwind.png' if use else 'vellum.png'))
if __name__=='__main__':chart()
