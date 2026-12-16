"""Static survey of the lagoon plans. Run from source with art on PYTHONPATH.

Checks designed block geometry, not a running client's collisions, pathfinding,
simulation, outside coastline, transaction ledger, or save/load behaviour.
"""
from collections import Counter, defaultdict, deque
from functools import lru_cache
from heapq import heappop, heappush
from itertools import count
from random import Random

from citycheck import STEP, block, check, clear, floor
from cityplan import make
from marches import rotate, step
from .harbour import BASIN, INLET, wet_columns
from .streets import grade
from .verify_sample import go


@lru_cache(None)
def rise(state):
    if block(state).endswith('_stairs') and 'half=top' not in state:
        return STEP[dict(s.split('=') for s in state.split()[1:])['facing']]


def walkable(cells, origin):
    """Four neighbours on level ground. Ascents and descents need oriented stairs."""
    x,y,z = origin
    tread = rise(cells.get((x,y-1,z),'air'))
    for dx,dz in STEP.values():
        a,b = x+dx,z+dz
        if not clear(cells.get((a,y+1,b),'air')):
            continue
        feet = cells.get((a,y,b),'air')
        if clear(feet):
            below = cells.get((a,y-1,b),'air')
            if floor(below):
                yield a,y,b
            elif tread == (-dx,-dz) and clear(below) and floor(cells.get((a,y-2,b),'air')):
                yield a,y-1,b
        elif (rise(feet)==(dx,dz) and clear(cells.get((x,y+2,z),'air'))
              and clear(cells.get((a,y+2,b),'air'))):
            yield a,y+1,b


def reach(cells, start):
    found = {start}
    pending = deque([start])
    while pending:
        for q in walkable(cells,pending.popleft()):
            if q not in found:
                found.add(q)
                pending.append(q)
    return found


def segment(cells, src, dest):
    seq = count()
    queue = [(0,0,next(seq),src)]
    back = {src:None}
    costs = {src:0}
    while queue:
        _,_,_,q = heappop(queue)
        if q == dest:
            trail = []
            while q is not None:
                trail.append(q)
                q = back[q]
            return list(reversed(trail))
        cost = costs[q]+1
        for nxt in walkable(cells,q):
            if costs.get(nxt, cost+1) <= cost:
                continue
            back[nxt] = q
            costs[nxt] = cost
            estimate = abs(nxt[0]-dest[0])+abs(nxt[2]-dest[2])
            heappush(queue,(cost+estimate,estimate,next(seq),nxt))
    raise AssertionError(('no walk',src,dest))


def access(p):
    seen = reach(p.cells,p.markers['south'].stand)
    misses = [(m.id,m.stand) for m in p.markers.values() if m.stand not in seen]
    misses += [(m.id,m.at) for m in p.markers.values() if m.kind=='guard' and m.at not in seen]
    misses += [(k,i,q) for k,path in p.routes.items() for i,q in enumerate(path) if q not in seen]
    assert not misses, ('no dry, stair-only route',misses)
    for job,_,y,_,bx,bz,jx,jz in p.beds:
        for a,b in ((bx,bz),(jx,jz)):
            assert any((a+dx,y+1,b+dz) in seen for dx,dz in STEP.values()),(job,a,y,b)
    return len(seen)


def routes(p):
    for key,path in p.routes.items():
        assert path[0]==path[-1],key
        trail = [path[0]]
        for a,b in zip(path,path[1:]):
            trail.extend(segment(p.cells,a,b)[1:])
        up = sum(max(0,b[1]-a[1]) for a,b in zip(trail,trail[1:]))
        print(' ',key,len(trail)-1,'steps, ascent',up)


def supports(p):
    """Trace every elevated component through a face, not a corner, back to a ground course."""
    low = {}
    for x,y,z in p.cells:
        low[x,z] = min(y,low.get((x,z),y))
    high = {pos for pos,state in p.cells.items() if state != 'water'}
    todo = []
    for (x,z),y in low.items():
        level = grade(x,z) if p.kind==0 else 0
        assert y <= level and floor(p.get(x,y,z)),('missing support',x,y,z,level,p.get(x,y,z))
        pos = (x,y,z)
        high.remove(pos)
        todo.append(pos)
    while todo:
        x,y,z = todo.pop()
        for q in ((x-1,y,z),(x+1,y,z),(x,y-1,z),(x,y+1,z),(x,y,z-1),(x,y,z+1)):
            if q in high:
                high.remove(q)
                todo.append(q)
    assert not high,('floating',len(high),sorted(high)[:30])
    for (x,y,z),state in p.cells.items():
        if block(state) in ('lantern','lightning_rod') or state.startswith('potted_'):
            dy = 1 if 'hanging=true' in state else -1
            assert p.get(x,y+dy,z) not in ('air','water'),('fixture',x,y,z,state)
    return len(low)
