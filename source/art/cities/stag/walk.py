"""Inspection paths use only the explicit plan. Never grant a free one-block jump."""
from collections import deque
from functools import lru_cache
from heapq import heappop, heappush

from citycheck import STEP, block, clear, floor


@lru_cache(None)
def tread(state):
    name, *props = state.split()
    if name.endswith('_stairs') and 'half=top' not in props:
        return STEP[dict(v.split('=') for v in props).get('facing','north')]


@lru_cache(None)
def walkable(state):
    return floor(state) and not (block(state).endswith('_slab') and 'type=top' not in state)


def moves(cells, q):
    x,y,z = q
    def at(a,h,b):
        return cells.get((a,h,b),'air')
    here = tread(at(x,y-1,z))
    for dx,dz in STEP.values():
        a,b = x+dx,z+dz
        f = at(a,y,b)
        if not clear(at(a,y+1,b)):
            continue
        if clear(f):
            ground = at(a,y-1,b)
            if walkable(ground):
                yield a,y,b
            elif here==(-dx,-dz) and clear(ground) and walkable(at(a,y-2,b)):
                yield a,y-1,b
        elif tread(f)==(dx,dz) and clear(at(x,y+2,z)) and clear(at(a,y+2,b)):
            yield a,y+1,b


def traverse(cells, start, *, level=False, surface=None):
    seen = {start}
    todo = deque(seen)
    while todo:
        q = todo.popleft()
        for nxt in moves(cells,q):
            if nxt not in seen and (not level or nxt[1]==start[1]):
                if surface is not None and surface(nxt[2])+1!=nxt[1]:
                    continue
                seen.add(nxt)
                todo.append(nxt)
    return seen


def path(cells,start,goal):
    def distance(q):
        return abs(q[0]-goal[0])+abs(q[2]-goal[2])
    pending = [(distance(start),0,start)]
    best = {start:0}
    parent = {}
    while pending:
        _,n,q = heappop(pending)
        if q==goal:
            trail = [q]
            while q!=start:
                q=parent[q]
                trail.append(q)
            return trail[::-1]
        if n==best[q]:
            for nxt in moves(cells,q):
                if best.get(nxt,1<<25)>n+1:
                    best[nxt]=n+1
                    parent[nxt]=q
                    heappush(pending,(distance(nxt)+n+1,n+1,nxt))
    raise AssertionError(('no step-free path',start,goal))
