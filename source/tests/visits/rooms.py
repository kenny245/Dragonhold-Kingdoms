"""Find standing camera positions inside the actual candidate doorways.
The results only prescribe angles to the separate graphical client.
"""
from routes import packed_plan
from citycheck import clear,block,floor
from collections import deque
from pathlib import Path
from math import sin,cos,pi,hypot
from functools import lru_cache
import csv, argparse

SIGHTS=('shelf','bed','table','loom','chest','barrel','lantern','bell','grindstone','lectern','furnace','campfire','cauldron',
        'smoker','candle','flower','potted','map','brewing_stand','anvil','composter','melon','pot','hay','glass','carpet')
@lru_cache(None)
def furnishing(code):
    return any(name in code for name in SIGHTS)
# Minecraft yaw, oriented south to north.
DIRECTIONS=[
    [(round(-sin(i*pi/16)*r),round(cos(i*pi/16)*r)) for r in range(1,13)]
    for i in range(32)]

def interior(plan,door):
    x0,y,z0=door.stand
    def state(x,h,z):
        return plan.cells.get((x,h,z),'air')
    @lru_cache(None)
    def roof(x,z):
        return next((h for h in range(2,22) if floor(state(x,y+h,z))),0)
    candidates=[]
    q=deque([(x0,z0,0)])
    seen=set()
    while q:
        x,z,d=q.popleft()
        if (x,z) in seen:continue
        seen.add((x,z))
        if d>7 or not clear(state(x,y,z)) or not clear(state(x,y+1,z)):continue
        if d>0 and not floor(state(x,y-1,z)):continue
        if floor(state(x,y-1,z)) and state(x,y+1,z)=='air':
            overhead=roof(x,z)
            value=(10 if overhead else 0)+min(4,overhead)-abs(d-3.5)
            candidates.append((value,x,z,d))
        for dx,dz in [(0,1),(-1,0),(0,-1),(1,0)]:q.append((x+dx,z+dz,d+1))
    order=sorted(candidates,reverse=True)
    if not order:return (*door.stand,180,0,0,0)
    best=None
    for _,x,z,dist in order[:15]:
        rays=[]
        for path in DIRECTIONS:
            length=0; interesting=0; under=0
            for dx,dz in path:
                a,b=x+dx,z+dz
                if roof(a,b):under+=1
                feet=state(a,y,b)
                head=state(a,y+1,b)
                if furnishing(head) or furnishing(feet):interesting+=1
                if not clear(head) and 'glass' not in head or head.split(' ')[0].endswith('_door'):break
                length+=1
            rays.append((length,under,interesting))
        for i in range(0,32,2):
            front=rays[i]
            if front[0]<2:continue
            score=0
            for j in range(-4,5):
                n,r,a=rays[(i+j)%32]
                score+=(min(n,7)*.7+min(r,5)*1.2+min(a,2)*1.55-(4 if n>9 and r<=2 else 0))*(1.5 if abs(j)<2 else 1)
            score+=min(6,front[0])+min(6,roof(x,z))
            line=(score,x,y,z,round(i*11.25),3 if roof(x,z)<6 else -5,dist,roof(x,z))
            if best is None or line[0]>best[0]:best=line
    if best:return best[1:]
    _,x,z,d=order[0]
    return (x,y,z,180,0,d,roof(x,z))

if __name__=='__main__':
    a=argparse.ArgumentParser(description=__doc__)
    a.add_argument('packed',type=Path)
    a.add_argument('house',type=int)
    a.add_argument('variant')
    a.add_argument('--out',type=Path,default=Path(__file__).resolve().parents[2]/'.build/visits')
    opts=a.parse_args()
    p=packed_plan(opts.packed,opts.house,'capital',opts.variant)
    views=[]
    for m in p.markers.values():
        if m.kind=='door' and m.phase==0:
            views.append((m,*interior(p,m)))
    left=views[:]
    x=z=0
    order=[]
    while left:
        line=min(left,key=lambda row:hypot(row[1]-x,row[3]-z))
        order.append(line)
        left.remove(line)
        x,_,z=line[1:4]
    opts.out.mkdir(parents=True,exist_ok=True)
    path=opts.out/f'rooms{opts.house}{opts.variant}'
    with path.with_suffix('.csv').open('w',encoding='utf-8-sig',newline='') as output,path.with_suffix('.txt').open('w',encoding='ascii') as sequence:
        sheet=csv.writer(output)
        sheet.writerow(['house','variant','building','district','use','door','camera','yaw','pitch','steps','roof','image'])
        for m,x,y,z,yaw,pitch,d,r in order:
            img=f'h{opts.house}_{m.id}'
            sheet.writerow([opts.house,opts.variant,m.id,m.district,m.profile,str(m.stand),str((x,y,z)),yaw,pitch,d,r,img+'.png'])
            sequence.write(f'look {img} {opts.house} 0 {x} {y} {z} {yaw} {pitch} 6400\n')
    print(path.name,'door frames',len(order),'no roof above position',[(m.id,m.profile)for m,*rest,r in order if r==0])
