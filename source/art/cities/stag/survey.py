"""Offline survey of explicit supports, traffic space, interactions and lamp coverage."""
from collections import Counter, defaultdict, deque
from functools import lru_cache
from itertools import permutations

from citycheck import STEP, block, clear, floor
from marches import rotate, seq, stair, step
from .canopy import RING, SPURS
from .layout import OAK, ROADS, YARDS
from .streets import grade, paths, trace
from .walk import moves, path, walkable


def sides(q):
    x,y,z=q
    for i,j in STEP.values():
        yield x+i,y,z+j


def adj(q):
    x,y,z=q
    return (x+1,y,z),(x-1,y,z),(x,y+1,z),(x,y-1,z),(x,y,z+1),(x,y,z-1)


def support(p):
    """Every column begins on a solid block at or below the intended ground.
    Then check six-face connectivity, mounting direction and leaf persistence.
    """
    bases={}
    counts=Counter()
    for q,state in p.cells.items():
        x,y,z=q
        bases[x,z]=min(y,bases.get((x,z),999))
        name=block(state)
        counts[name]+=1
        if name.endswith('_leaves'):
            assert 'persistent=true' in state, ('decaying leaves',q)
        if name in ('lantern','gravel','chain','flower_pot','chest','fern','azure_bluet',
                    'poppy','dandelion','cornflower','oxeye_daisy') or (
                name.startswith('potted_') or name.endswith(('_bed','_carpet'))):
            above='hanging=true' in state or name=='chain'
            prop=p.get(x,y+(1 if above else -1),z)
            assert not clear(prop) and block(prop) not in ('lantern','flower_pot') and not (
                '_slab' in prop and ('type=top' in prop)==above or prop.startswith('potted_')),(
                'unmounted',q,state,prop)
    assert not set(counts).intersection(('water','lava','fire','magma_block','campfire','vine'))
    for (x,z),y in bases.items():
        level=grade(p.variant,z) if not p.kind else 0
        assert y<=level and floor(p.get(x,y,z)), ('missing ground',x,y,z)
    todo=[(x,y,z) for (x,z),y in bases.items()]
    remaining=set(p.cells)
    remaining.difference_update(todo)
    while todo:
        for q in adj(todo.pop()):
            if q in remaining:
                remaining.remove(q)
                todo.append(q)
    assert not remaining, ('detached component',len(remaining),sorted(remaining)[:10])
    return len(bases),counts


def space(p,x,y,z,height=2):
    assert walkable(p.get(x,y-1,z)), ('missing floor',x,y,z)
    for h in range(y,y+height):
        assert clear(p.get(x,h,z)), ('clearance',x,h,z,p.get(x,h,z))


def cartways(p):
    """Check the complete road cores, including corners and bridge piers."""
    for name,line,_ in paths():
        d=2 if name in ROADS else 1
        for x,z in trace(line):
            for a in seq(x-d,x+d):
                for b in seq(z-d,z+d):
                    y=grade(p.variant,b)
                    space(p,a,y+1,b,5 if name in ROADS else 2)
                    if y>grade(p.variant,b+1):
                        assert p.get(a,y,b)==stair('stone_brick','north'), (name,a,y,b)
    with p.here(*OAK):
        for x,z in trace(RING):
            for a in seq(x-2,x+2):
                for b in seq(z-2,z+2):
                    space(p,a,1,b,5)
        for line in SPURS:
            for a,b in zip(line,line[1:]):
                for x,z in trace((a,b)):
                    for d in (-1,0,1):
                        i,j=(x+d,z) if a[0]==b[0] else (x,z+d)
                        space(p,i,1,j,3)
        for turn in range(4):
            with p.here(0,3*turn,0,-turn):
                for x in seq(-5,5):
                    y=min(3,max(0,x+2))
                    for z in seq(3,5):
                        if -1<=x<=1:
                            assert p.get(x,y,z)==rotate(stair('oak','east'),(-turn)%4)
                        space(p,x,y+1,z,3)
        for x in seq(-25,-3):
            for z in seq(3,5):
                space(p,x,13,z,3)
        for z in seq(7,18):
            for x in seq(-21,-19):
                y=19-z
                assert p.get(x,y,z)==stair('oak','north')
                space(p,x,y+1,z,3)
    # Each of the four six-rise flights in the hall is three treads wide.
    with p.here(70,0,-28):
        for x,start,dz,y in ((6,3,-1,0),(11,-2,1,6),(-7,3,-1,12),(0,-2,1,18)):
            for n in range(6):
                h,z=y+1+n,start+dz*n
                for a in seq(x-1,x+1):
                    assert p.get(a,h,z)==stair('oak','north' if dz<0 else 'south')
                    space(p,a,h+1,z,2)
        for n in range(6):
            for x in seq(-10,-8):
                assert p.get(x,-n,-2-n)==stair('stone_brick','south')
                space(p,x,1-n,-2-n)


def premises(p,seen):
    south=p.markers['south'].stand
    for dx in seq(-2,2):
        for dz in seq(-3,3):
            space(p,south[0]+dx,south[1],south[2]+dz,5)
    for q,state in p.cells.items():
        if block(state).endswith('_door') and 'half=lower' in state:
            x,y,z=q
            props=dict(item.split('=') for item in state.split()[1:])
            assert p.get(x,y+1,z)==state.replace('half=lower','half=upper')
            a,b=STEP[props['facing']]
            for i in seq(-2,2):
                space(p,x+a*i,y,z+b*i)
                assert (x+a*i,y,z+b*i) in seen, ('door threshold',q,i)
    homes=[m for m in p.markers.values() if m.kind=='home']
    assert len(homes)==len(p.beds)
    for m,bed in zip(homes,p.beds):
        job,x,y,z,bx,bz,a,b=bed
        assert (m.profile,m.stand,m.at)==(job,(x,y+1,z),(bx,y+1,bz))
        # The resident stands in the same room as a reachable bedside and the
        # working face. Restrict this test to the home's own floor, no gallery.
        assert (a,y+1,b) in sides(m.stand), ('desk',m.id)
        bedside=[q for q in sides(m.at) if q in seen]
        assert bedside and m.stand in seen, ('commute',m.id)
        assert any(all(q[1]==y+1 for q in path(p.cells,m.stand,end)) for end in bedside),m.id
    claims=set()
    for m in p.markers.values():
        assert m.district!='main' and m.profile, ('unlabelled',m)
        assert m.stand in seen, ('unreachable',m)
        space(p,*m.stand)
        if m.kind in ('court','paddock'):
            x,y,z=m.stand
            for i in seq(-1,1):
                for j in seq(-1,1):
                    space(p,x+i,y,z+j,3)
                    assert all(p.get(x+i,y+k,z+j)=='air' for k in range(3))
                    assert (x+i,y,z+j) not in (h.stand for h in homes)
        if m.kind in ('shop','loot','guest'):
            assert m.at in sides(m.stand), ('interaction range',m)
            x,y,z=m.at
            assert p.get(x,y+1,z)=='air', ('blocked target',m)
            assert p.get(*m.stand)=='air' and p.get(m.stand[0],y+1,m.stand[2])=='air',m
            if m.kind=='shop':
                assert floor(p.get(x,y,z)), ('shop block',m)
                distance,index=min((sum((a-b)**2 for a,b in zip(m.at,h.stand)),i)
                                   for i,h in enumerate(homes))
                assert distance<=100 and index not in claims and homes[index].district==m.district,m
                _,_,h,_,bx,bz,jx,jz=p.beds[index]
                for target in ((bx,h+1,bz),(jx,h+1,jz)):
                    assert sum((a-b)**2 for a,b in zip(m.at,target))<=100, ('far duty room',m.id,target)
                claims.add(index)
            if m.kind=='loot':
                assert 'type=single' in p.get(*m.at)
                face=p.get(*m.at).split('facing=')[1].split()[0]
                assert STEP[face]==(m.stand[0]-x,m.stand[2]-z)
        if m.kind=='guard':
            x,y,z=m.at
            for i,j in trace(((x,z),(m.stand[0],m.stand[2]))):
                assert (i,y,j) in seen, ('patrol',m.id,i,y,j)
    assert {m.at for m in p.markers.values() if m.kind=='loot'}=={
        q for q,v in p.cells.items() if block(v)=='chest'}
    if not p.kind:
        for key,limit in (('guest',8),('paddock',10)):
            shop=p.markers['desk_inn' if key=='guest' else 'desk_stable']
            guest=next(m for m in p.markers.values() if m.kind==key)
            assert sum((a-b)**2 for a,b in zip(shop.at,guest.at))<=limit*limit
        for key,_,x,z,r,_ in YARDS:
            y=grade(p.variant,z)
            for d in range(-5,9):
                a,b=step(0,d,r)
                assert (x+a,y+1,z+b) in seen, ('yard',key,x+a,y+1,z+b)


def journeys(p):
    """Measure actual paths, and re-check every edge in reverse."""
    results={}
    critical=set(m.stand for m in p.markers.values())
    for m in p.markers.values():
        if m.kind=='guard':
            critical.add(m.at)
    for name,waypoints in p.routes.items():
        assert waypoints[0]==waypoints[-1]
        trail=[waypoints[0]]
        for a,b in zip(waypoints,waypoints[1:]):
            trail.extend(path(p.cells,a,b)[1:])
        for a,b in zip(trail,trail[1:]):
            assert a in moves(p.cells,b), ('one-way',name,b,a)
        results[name]=(len(trail)-1,sum(b[1]-a[1] for a,b in zip(trail,trail[1:]) if b[1]>a[1]))
        critical.update(trail)
    return results,critical


@lru_cache(None)
def transparent(state):
    name=block(state)
    return (clear(state) or name.endswith(('_glass','_bed','_pane')) or
            name in ('glass','iron_bars','chain'))


class LampMap:
    """A conservative block-light proxy. No skylight. Each step costs one level."""
    def __init__(self,cells):
        self.cells=cells
        self.sources=defaultdict(list)
        for q,state in cells.items():
            if block(state) in ('lantern','shroomlight','sea_lantern'):
                self.sources[q[0]//16,q[2]//16].append(q)

    def lit(self,q):
        x,y,z=q
        near=[]
        for i in range(x//16-1,x//16+2):
            for j in range(z//16-1,z//16+2):
                for a,h,b in self.sources.get((i,j),()):
                    d=abs(x-a)+abs(y-h)+abs(z-b)
                    if d<=14:
                        near.append((d,(a,h,b)))
        if not near:
            return False
        # Fast unobstructed case, then a true bounded flood around screens.
        for d,source in sorted(near):
            for order in permutations(range(3)):
                here=list(q)
                for axis in order:
                    while here[axis]!=source[axis]:
                        here[axis]+=1 if here[axis]<source[axis] else -1
                        if tuple(here)==source:
                            return True
                        if not transparent(self.cells.get(tuple(here),'air')):
                            break
                    else:
                        continue
                    break
        sources={q for _,q in near}
        seen={q}
        todo=deque([(q,0)])
        while todo:
            current,n=todo.popleft()
            for other in adj(current):
                if other in sources:
                    return True
                if n>=13 or other in seen:
                    continue
                seen.add(other)
                if transparent(self.cells.get(other,'air')):
                    todo.append((other,n+1))
        return False
