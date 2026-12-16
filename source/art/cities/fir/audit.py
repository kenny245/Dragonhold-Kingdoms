"""Fir's stricter local checks. No world, saves or running game are involved."""
from collections import Counter, defaultdict, deque
from functools import lru_cache
from random import Random
import argparse

from citycheck import STEP, block, check, clear, floor
from cityplan import BorderPlan, make
from marches import jobs, rotate, step
from .timber import level


@lru_cache(None)
def tread(state):
    if block(state).endswith('_stairs') and 'half=top' not in state:
        return STEP[dict(a.split('=') for a in state.split()[1:])['facing']]


def can_stand(cells,x,y,z):
    return (floor(cells.get((x,y-1,z),'air')) and clear(cells.get((x,y,z),'air'))
            and clear(cells.get((x,y+1,z),'air')))


def move(cells,q,dx,dz):
    """One orthogonal step, allowing changes of height only on a correctly faced stair."""
    x,y,z=q
    a,b=x+dx,z+dz
    if can_stand(cells,a,y,b):
        return a,y,b
    if (tread(cells.get((a,y,b),'air'))==(dx,dz)
            and clear(cells.get((x,y+2,z),'air')) and can_stand(cells,a,y+1,b)):
        return a,y+1,b
    if (tread(cells.get((x,y-1,z),'air'))==(-dx,-dz)
            and clear(cells.get((a,y+1,b),'air')) and can_stand(cells,a,y-1,b)):
        return a,y-1,b


def reach(cells,start,*,flat=False,limit=None):
    assert can_stand(cells,*start),start
    queue=deque([start])
    dist={start:0}
    while queue:
        q=queue.popleft()
        if limit and dist[q]==limit:
            continue
        for dx,dz in STEP.values():
            nxt=move(cells,q,dx,dz)
            if nxt and nxt not in dist and (not flat or nxt[1]==q[1]):
                dist[nxt]=dist[q]+1
                queue.append(nxt)
    return dist


def cross_section(cells,q,dx,dz):
    x,y,z=q
    width=1
    for s in (-1,1):
        for n in range(1,9):
            if not can_stand(cells,x+n*s*dz,y,z+n*s*dx):
                break
            width+=1
    return width


def trace(p,key):
    points=p.routes[key]
    assert points[0]==points[-1]
    steps=rise=0
    width=99
    trail={points[0]}
    for start,end in zip(points,points[1:]):
        x,y,z=start
        a,h,b=end
        d=abs(a-x)+abs(b-z)
        assert d and (x==a or z==b),('diagonal',key,start,end)
        dx,dz=(a-x)//d,(b-z)//d
        q=start
        for _ in range(d):
            nxt=move(p.cells,q,dx,dz)
            if not nxt:
                u,k,v=q
                raise AssertionError(('blocked',key,start,end,q,(u+dx,k,v+dz),
                                      [p.get(u+dx,k+j,v+dz) for j in range(-2,3)]))
            steps+=1
            rise+=int(nxt[1]>q[1])
            trail.add(nxt)
            w=cross_section(p.cells,nxt,dx,dz)
            if w<width:
                width=w
                narrow=nxt
            q=nxt
        assert q==end,('wrong landing',key,q,end)
    if key=='market':
        assert {m.stand for m in p.markers.values() if m.kind=='shop'} <= trail
    if key=='beams':
        assert all(p.markers[k].stand in trail for k in ('east_slot','beam_box','pine_seat','curing_table'))
    if key=='resin':
        assert all(p.markers[k].stand in trail for k in ('resin_sample','upper_screen','old_store_box'))
    return steps,rise,width,narrow


def neighbours(q):
    x,y,z=q
    return ((x+1,y,z),(x-1,y,z),(x,y+1,z),(x,y-1,z),(x,y,z+1),(x,y,z-1))


def foundations(p):
    bases={}
    for q,state in p.cells.items():
        x,y,z=q
        bases[x,z]=min(bases.get((x,z),121),y)
        name=block(state)
        if name=='lantern':
            hanging='hanging=true' in state
            support=p.get(x,y+(1 if hanging else -1),z)
            assert support!='air' and not (block(support).endswith('_slab')
                                           and ('type=top' in support)==hanging), ('lamp',q,support)
        if name in ('flower_pot','potted_fern','chest','anvil') or name.endswith(('_bed','_carpet')):
            assert not clear(p.get(x,y-1,z)),('no support',q,name)
        assert name not in ('lava','fire','soul_fire','campfire','soul_campfire','water',
                            'powder_snow','magma_block','hopper','tnt','snow_block'),(q,state)
    stack=[]
    for (x,z),y in bases.items():
        expected=level(p.variant,z) if not p.kind else 0
        assert y<=expected,('missing base',x,z,y,expected)
        assert floor(p.get(x,y,z)),('weak base',x,y,z,p.get(x,y,z))
        stack.append((x,y,z))
    other=p.cells.keys()-set(stack)
    while stack:
        for q in neighbours(stack.pop()):
            if q in other:
                other.remove(q)
                stack.append(q)
    assert not other,('detached',len(other),sorted(other)[:12])
    return len(bases)


def light(p,q):
    """Conservative path to a lantern or a contained lit block, ignoring sunlight."""
    seen={q}
    queue=deque([(q,0)])
    while queue:
        a,n=queue.popleft()
        for b in neighbours(a):
            if b in seen:
                continue
            state=p.cells.get(b,'air')
            name=block(state)
            if name in ('lantern','shroomlight'):
                return 14-n
            if n<13 and (clear(state) or name.endswith(('_glass','_bed')) or name in ('chain','iron_bars')):
                seen.add(b)
                queue.append((b,n+1))
    return 0
