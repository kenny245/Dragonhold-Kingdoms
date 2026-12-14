"""Reject plans with unreachable household and patrol anchors before writing the game resources."""
from collections import deque

def open_space(name):
    return (name.endswith(('_door','_carpet','_wall_banner','_wall_sign','_sapling','_tulip')) or
            name in {'air','vine','grass','poppy','azure_bluet','dandelion','oxeye_daisy','ladder','wheat','potatoes','carrots'})

def footing(name):
    return not (open_space(name) or name.endswith(('_fence','_wall','_bed','_gate','_trapdoor','_pane')) or
                name in {'iron_bars','barrel','chest','water','lantern','campfire','chain','azalea','flowering_azalea','cobweb','cactus'})

def entrance_routes(plan):
    # Validate two-block walking space from the door, not just empty spawn coordinates.
    # This check is for the static masonry, not simulation of vanilla path selection.
    voxels={k:v.split()[0] for k,v in plan.cells.items()}
    def at(x,h,z):return voxels.get((x,h,z),'air')
    edge=plan.r-7
    front=(0,0,34 if plan.h>7 else (47,30,21)[plan.kind])
    todo=deque([front])
    seen={front}
    while todo:
        a,b,c=todo.popleft()
        for x,z in ((a+1,c),(a-1,c),(a,c+1),(a,c-1)):
            if abs(x)>edge or abs(z)>edge:continue
            for h in (b,b+1,b-1):
                if h<0 or h>8 or (x,h,z) in seen:continue
                if not footing(at(x,h,z)):continue
                if not open_space(at(x,h+1,z)) or not open_space(at(x,h+2,z)):continue
                if b<h and not open_space(at(a,b+3,c)):continue
                seen.add((x,h,z));todo.append((x,h,z))
    def require(condition,*info):
        if not condition:raise ValueError((plan.h,plan.kind,*info))
    around=((0,1),(0,-1),(1,0),(-1,0))
    for job,x,y,z,bx,bz,jx,jz in plan.beds:
        require((x,y,z) in seen,job,'residence')
        require(any((jx+i,y,jz+j) in seen for i,j in around),job,'workstation')
        require(any((bx+i,y,bz+j) in seen for i,j in around),job,'bed')
    for role,x,y,z,tx,tz in plan.posts:
        require((x,y,z) in seen and (tx,y,tz) in seen,'watch route',role,x,y,z,tx,tz)


def district_routes(plan,k):
    import collections
    p={(a,b,d):x.split()[0] for (a,b,d),x in plan.cells.items() if plan.log[a,b,d]<=k}
    def can(x,z):return footing(p.get((x,0,z),'grass_block')) and open_space(p.get((x,1,z),'air')) and open_space(p.get((x,2,z),'air'))
    nodes=set([(0,25)])
    queue=collections.deque(nodes)
    while queue:
        x,z=queue.popleft()
        for u,v in [(x+1,z),(x-1,z),(x,z+1),(x,z-1)]:
            if (u,v) in nodes or max(abs(u),abs(v))>28 or not can(u,v): continue
            nodes.add((u,v));queue.append((u,v))
    def near(x,z):
        return any((x+j,z+l)in nodes for j,l in [(0,1),(0,-1),(1,0),(-1,0)])
    failed=[]
    for rank,(job,x,y,z,ax,az,bx,bz) in zip(plan.cabin,plan.beds):
        if rank<=k:
            if (x,z) not in nodes:failed.append(job+' house')
            if not near(ax,az):failed.append(job+' bed')
            if not near(bx,bz):failed.append(job+' station')
    for rank,(_,x,y,z,a,b) in zip([1,4,4,5,5],plan.posts):
        if rank<=k and ((x,z) not in nodes or (a,b) not in nodes):failed.append('post'+str((x,z,a,b)))
    if failed:raise ValueError((plan.owner,k,failed))
