"""Find standing camera positions inside the actual candidate doorways.
The results only prescribe angles to the separate graphical client.
"""
from routes import packed_plan, leg
from cityplan import NATIONS
from citycheck import clear,block,floor
from collections import deque
from pathlib import Path
from math import sin,cos,pi,hypot
from functools import lru_cache
import csv, argparse

SIGHTS=('shelf','_bed','table','loom','barrel','bell','grindstone','lectern','furnace','campfire','cauldron',
        'smoker','candle','flower','potted','brewing_stand','anvil','composter','melon','pot','hay','_ice',
        '_wool','iron_bars','lightning_rod','_plate','rail','chain','beehive','cartography','fletching','smithing')
@lru_cache(None)
def furnishing(code):
    name=block(code)
    if any(part in name for part in SIGHTS):return 4
    if name.endswith(('lantern','chest','_carpet')):return 2
    return 0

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
        if d>10 or not clear(state(x,y,z)) or not clear(state(x,y+1,z)):continue
        if d>0 and not floor(state(x,y-1,z)):continue
        if floor(state(x,y-1,z)) and state(x,y+1,z)=='air':
            overhead=roof(x,z)
            value=(10 if overhead else 0)+min(5,overhead)-abs(d-6)
            candidates.append((value,x,z,d))
        for dx,dz in [(0,1),(-1,0),(0,-1),(1,0)]:q.append((x+dx,z+dz,d+1))
    order=sorted(candidates,reverse=True)
    if not order:return (*door.stand,180,0,0,0)
    best=None
    desks={m.at for m in plan.markers.values() if m.kind=='shop' and m.district==door.district}
    for _,x,z,dist in order[:48]:
        if not roof(x,z):continue
        rays=[]
        for path in DIRECTIONS:
            length=0; interest=0; under=0
            for r,(dx,dz) in enumerate(path,1):
                a,b=x+dx,z+dz
                if roof(a,b):under+=1
                feet=state(a,y,b);head=state(a,y+1,b)
                # Windows and doors end this interior. A table, display or work
                # surface at knee height should be visible at a useful distance.
                if r>=2:
                    score=max(furnishing(feet),furnishing(head))
                    if (a,y,b) in desks:score+=5
                    if head=='air' and floor(feet) and not floor(state(a,y+2,b)):
                        score+=1
                    interest+=score*(1 if 3<=r<=8 else .55)
                if not clear(head) or block(head).endswith('_door'):break
                length+=1
            rays.append((length,under,min(interest,15)))
        for i in range(32):
            if rays[i][0]<3:continue
            score=0
            for j in range(-4,5):
                n,r,a=rays[(i+j)%32]
                quality=min(n,6)+min(r,5)*.8+a*1.45-(4 if n>9 and r<=2 else 0)
                score+=quality*(1.5 if abs(j)<2 else 1)
            score+=min(6,rays[i][0])+min(6,roof(x,z))
            line=(score,x,y,z,round(i*11.25),8 if roof(x,z)<7 else 2,dist,roof(x,z))
            if best is None or line[0]>best[0]:best=line
    if best:return best[1:]
    _,x,z,d=order[0]
    return (x,y,z,180,0,d,roof(x,z))

def approved_angles(house,variant):
    # Cover at the opposite shop can win the automatic framing score.
    # These poses were checked at the named doors in a real test world.
    file=Path(__file__).resolve().parents[2]/'art/cities'/NATIONS[house]/f'interiors_{variant}.txt'
    angles={}
    if file.exists():
        for line in file.read_text(encoding='ascii').splitlines():
            op,image,h,t,*coords=line.split()
            if op!='look' or int(h)!=house or t!='0' or image in angles or len(coords)!=6:
                raise ValueError(('invalid interior pose',file,line))
            angles[image]=tuple(map(int,coords))
    return angles


def inspect_pose(plan,door,pose):
    x,y,z,yaw,pitch,hour=pose
    steps=leg(plan.cells,door.stand,(x,y,z),False,set())
    if steps is None or not clear(plan.cells.get((x,y+1,z),'air')):
        raise ValueError(('unreachable interior pose',door.id,pose))
    roof=next((k for k in range(2,22) if floor(plan.cells.get((x,y+k,z),'air'))),0)
    return x,y,z,yaw,pitch,len(steps),roof,hour


if __name__=='__main__':
    a=argparse.ArgumentParser(description=__doc__)
    a.add_argument('packed',type=Path)
    a.add_argument('house',type=int)
    a.add_argument('variant')
    a.add_argument('--out',type=Path,default=Path(__file__).resolve().parents[2]/'.build/visits')
    opts=a.parse_args()
    p=packed_plan(opts.packed,opts.house,'capital',opts.variant)
    angles=approved_angles(opts.house,opts.variant)
    views=[]
    for m in p.markers.values():
        if m.kind=='door' and m.phase==0:
            pose=angles.pop(f'h{opts.house}_{m.id}',None)
            view=inspect_pose(p,m,pose) if pose else (*interior(p,m),6400)
            views.append((m,*view))
    if angles:raise ValueError(('unknown entrance',sorted(angles)))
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
        for m,x,y,z,yaw,pitch,d,r,hour in order:
            img=f'h{opts.house}_{m.id}'
            sheet.writerow([opts.house,opts.variant,m.id,m.district,m.profile,str(m.stand),str((x,y,z)),yaw,pitch,d,r,img+'.png'])
            sequence.write(f'look {img} {opts.house} 0 {x} {y} {z} {yaw} {pitch} {hour}\n')
    print(path.name,'door frames',len(order),'no roof above position',[(m.id,m.profile)for m,*rest,r,hour in order if r==0])
