"""Country 7 authoring regressions. Run python -B -m cities.iron.audit with art on PYTHONPATH.
Offline block geometry only. This does not assert worldgen order, NPC AI, or game light levels.
"""
from collections import Counter, defaultdict, deque
from functools import lru_cache
from struct import Struct
from heapq import heappop, heappush
from random import Random
import argparse

from citycheck import STEP, block, check, clear, floor
from cityplan import BorderPlan, make
from marches import rotate, step
from .ridge import LEVELS


@lru_cache(None)
def rising(state):
    name, *properties = state.split()
    if name.endswith('_stairs') and 'half=top' not in properties:
        return STEP[dict(prop.split('=') for prop in properties).get('facing', 'north')]


def neighbours(cells, foot):
    """Reject routes which require jumping over a counter or hopping off a wall."""
    x, y, z = foot
    here = rising(cells.get((x, y-1, z), 'air'))

    def free(a, h, b):
        return clear(cells.get((a, h, b), 'air'))

    for dx, dz in STEP.values():
        a, b = x+dx, z+dz
        if free(a, y, b) and free(a, y+1, b):
            if floor(cells.get((a, y-1, b), 'air')):
                yield a, y, b
            elif here == (-dx, -dz) and free(a, y-1, b) and floor(cells.get((a, y-2, b), 'air')):
                yield a, y-1, b
        elif (rising(cells.get((a, y, b), 'air')) == (dx, dz)
              and free(a, y+1, b) and free(a, y+2, b) and free(x, y+2, z)):
            yield a, y+1, b


def reach(cells, start):
    seen = {start}
    queue = deque([start])
    while queue:
        for nxt in neighbours(cells, queue.popleft()):
            if nxt not in seen:
                seen.add(nxt)
                queue.append(nxt)
    return seen


def path(cells, start, end):
    """Grid steps, with the horizontal Manhattan distance as a lower bound."""
    cost = {start: 0}
    previous = {}
    queue = [(0, 0, start)]
    while queue:
        _, n, pos = heappop(queue)
        if pos == end:
            trail = [pos]
            while pos != start:
                pos = previous[pos]
                trail.append(pos)
            return trail[::-1]
        if cost[pos] != n:
            continue
        for nxt in neighbours(cells, pos):
            if cost.get(nxt, 1 << 30) > n+1:
                cost[nxt] = n+1
                previous[nxt] = pos
                gap = abs(end[0]-nxt[0])+abs(end[2]-nxt[2])
                heappush(queue, (n+1+gap, n+1, nxt))
    raise AssertionError(('no stair route', start, end))


def lane(p, points, axis, width, height):
    for x, y, z in points:
        for d in range(-(width//2), width//2+1):
            a, b = (x+d, z) if axis == 'z' else (x, z+d)
            if not floor(p.get(a, y-1, b)) or any(not clear(p.get(a, y+k, b)) for k in range(height)):
                raise AssertionError(('obstructed lane', axis, (a, y, b), width, height))


def roads(p):
    m, top = LEVELS[p.variant]
    lane(p, ((0, 1, z) for z in range(36, 161)), 'z', 9, 5)
    lane(p, ((x, 1, 36) for x in range(-278, 267)), 'x', 9, 5)
    lane(p, ((x, m+1, -23) for x in range(-170, 171)), 'x', 7, 3)
    lane(p, ((x, top+1, -86) for x in range(-90, 91)), 'x', 9, 3)
    lane(p, ((x, 1, z) for x in (0, 22) for z in range(-45, 32)), 'z', 5, 3)
    for x in (-37, 37):
        for z, bottom, gain, length in [(0, 0, m, 19), (-39, m, top-m, 38)]:
            route = ((x, 1+bottom+(j*gain+gain//2)//length, z-j) for j in range(length+1))
            lane(p, route, 'z', 7, 3)
    for key in ('audience', 'mount'):
        x, y, z = p.markers[key].stand
        lane(p, ((x, y, a) for a in range(z-1, z+2)), 'z', 3, 3)
    # Test the sloping axis at the turn where the visitor faces the tower after entering.
    for z in range(-104, 124):
        y = round(2 + (124-z)*(top+52-2)/241)
        assert clear(p.get(0, y, z)), ('blocked view toward keep', (0, y, z))
    if p.variant == 'B':
        for s in (-1, 1):
            lane(p, ((s*x, 8, -10) for x in range(171, 187)), 'x', 3, 2)


def adjacent(pos):
    x, y, z = pos
    return ((x-1,y,z),(x+1,y,z),(x,y-1,z),(x,y+1,z),(x,y,z-1),(x,y,z+1))


def supports(cells):
    """Six-face connectivity from each explicit foundation, not just a diagonal contact."""
    bases = {}
    for (x, y, z), state in cells.items():
        bases[x, z] = min(y, bases.get((x, z), 999))
        name = block(state)
        if name == 'lantern':
            up = 'hanging=true' in state
            support = cells.get((x, y+(1 if up else -1), z), 'air')
            assert support!='air' and not ('_slab' in support and ('type=top' in support)==up), (
                'lamp', (x,y,z), support)
        if name == 'flowering_azalea':
            assert cells.get((x,y-1,z)) in ('moss_block','grass_block','podzol','dirt'), (x,y,z)
        if name.endswith('_button'):
            # A reversed pin can still touch the rack sideways but drops on a block update.
            props = dict(pair.split('=') for pair in state.split()[1:])
            face = props.get('face', 'wall')
            dx, dz = STEP[props['facing']] if face == 'wall' else (0, 0)
            dy = {'floor': -1, 'wall': 0, 'ceiling': 1}[face]
            support = cells.get((x-dx, y+dy, z-dz), 'air')
            assert floor(support), ('unbacked pin', (x,y,z), state, support)
        if name in ('chest','cake','flower_pot') or name.startswith('potted_') or name.endswith(('_bed','_carpet')):
            assert not clear(cells.get((x,y-1,z), 'air')), ('missing support', (x,y,z), name)
        assert name not in ('lava','fire','soul_fire','campfire','magma_block'), ('hot floor', name)
    stack = [(x,y,z) for (x,z),y in bases.items()]
    remaining = set(cells).difference(stack)
    while stack:
        for q in adjacent(stack.pop()):
            if q in remaining:
                remaining.remove(q)
                stack.append(q)
    assert not remaining, ('detached', len(remaining), sorted(remaining)[:10])
    return len(bases)


def light(cells, foot):
    """Check for a short path through transparent blocks to an emitter, without sunlight."""
    todo = deque([(foot, 0)])
    seen = {foot}
    while todo:
        q, i = todo.popleft()
        for nxt in adjacent(q):
            if nxt in seen:
                continue
            state = cells.get(nxt, 'air')
            name = block(state)
            if name in ('shroomlight','lantern','sea_lantern'):
                return 14-i
            if i<13 and (clear(state) or name.endswith(('_glass','_bed'))
                         or name in ('glass','iron_bars','chain')):
                todo.append((nxt, i+1))
                seen.add(nxt)
    return 0


def seams(cells):
    """Round-trip the authoring cells through local 16x16 tiles and negative world positions.
    The Java encoder, natural ground, protection checks and live updates have separate tests.
    """
    origin = (-4113, -8193)
    stride = Struct('<hhh')
    counts = []
    for turn in range(4):
        tiles = defaultdict(list)
        for (x,y,z), state in cells.items():
            a, b = step(x, z, turn)
            cx, dx = divmod(origin[0]+a, 16)
            cz, dz = divmod(origin[1]+b, 16)
            tiles[cx,cz].append((dx, y, dz, rotate(state, turn)))
        keys = sorted(tiles)
        if turn == 1:
            keys.reverse()
        if turn in (2,3):
            Random(721).shuffle(keys)
        seen = set()
        for index,key in enumerate(keys):
            if turn==3 and index==len(keys)//2:
                # Restore the local occupied positions from bytes before continuing.
                saved = b''.join(stride.pack(*q) for q in seen)
                seen = set(stride.iter_unpack(saved))
            cx, cz = key
            for dx, y, dz, state in tiles[key]:
                assert cx<0 and cz<0 and 0<=dx<16 and 0<=dz<16
                x, z = step(cx*16+dx-origin[0], cz*16+dz-origin[1], -turn)
                assert (x,y,z) not in seen, ('overlap', key, x, y, z)
                assert cells[x,y,z]==rotate(state, -turn), ('rotation', x, y, z, state)
                seen.add((x,y,z))
        assert len(seen)==len(cells)
        counts.append(len(keys))
    return counts


def whole(p, tiled):
    counts = check(p)
    if p.kind==0:
        roads(p)
    all_cells = p.cells.copy()
    for phase in sorted(p.extensions):
        all_cells.update(p.extensions[phase])
    columns = supports(all_cells)
    seen = reach(all_cells, p.markers['south'].stand)
    targets = {m.stand for m in p.markers.values()}
    targets.update(m.at for m in p.markers.values() if m.kind=='guard')
    targets.update(q for points in p.routes.values() for q in points)
    assert not targets-seen, ('jump needed', targets-seen)
    for job, x, y, z, bx, bz, jx, jz in p.beds:
        for a, b in [(bx,bz),(jx,jz)]:
            assert any((a+dx,y+1,b+dz) in seen for dx,dz in STEP.values()), (job, x, z, a, b)
    assert {m.at for m in p.markers.values() if m.kind=='loot'}=={
        q for q,s in all_cells.items() if block(s)=='chest'}, 'unregistered reward'
    # Keep phase-zero waypoints clear on the original streets as well.
    dists = {}
    for name, points in p.routes.items():
        assert points[0]==points[-1], name
        steps = 0
        for a,b in zip(points,points[1:]):
            segment = path(p.cells,a,b)
            steps += len(segment)-1
            targets.update(segment)
        dists[name] = steps
    for q in sorted(targets):
        assert light(p.cells,q)>0, ('unlit',q)
    if p.kind==0:
        assert 24 <= len(p.beds) <= 40 and 12 <= counts['loot'] <= 18
        dists['south_to_guild'] = len(path(p.cells,p.markers['south'].stand,p.markers['guild_desk'].stand))-1
        # Both streets remain open when the other public stair is blocked.
        for side in (-1,1):
            closed = p.cells.copy()
            for x in range(side*37-4,side*37+5):
                for y in range(1,60):
                    closed[x,y,-8] = closed[x,y,-46] = 'stone'
            path(closed, p.markers['south'].stand, p.markers['audience'].stand)
    print('  cells',len(p.cells),'columns',columns,'reachable',len(seen),
          'homes',counts['home'],'doors',counts['door'],'shops',counts['shop'],'loot',counts['loot'])
    print('  steps',dists)
    if tiled:
        print('  tiles',seams(all_cells))


def frontier():
    p, old = make(7,'border'), BorderPlan(7)
    check(p)
    assert (p.beds,p.posts,p.cabin)==(old.beds,old.posts,old.cabin)
    for (x,y,z), state in old.cells.items():
        if (x==5 and 7<=z<=16 and y==3 or z==17 and 11<x<=15 and y==1
                or -5<=x<=-3 and 7<=z<=15 and y<=1):
            assert (state,old.log[x,y,z])==(p.cells[x,y,z],p.log[x,y,z]), (x,y,z)
    supports(p.cells)
    assert {m.at for m in p.markers.values() if m.kind=='loot'} == {
        pos for pos,state in p.cells.items() if block(state)=='chest'}
    for rank in range(1,7):
        active = [m for m in p.markers.values() if m.phase<=rank]
        cells = {pos:v for pos,v in p.cells.items() if p.log[pos]<=rank}
        # The inherited frontier charter starts on natural level ground.
        for x in range(-28,29):
            for z in range(-28,29):
                cells.setdefault((x,0,z),'grass_block')
        seen = reach(cells,(0,1,27))
        for m in active:
            assert m.stand in seen, ('phase',rank,m.id,m.stand)
            assert light(cells,m.stand)>0, ('unlit',rank,m.id)
        assert sum(m.kind=='shop' for m in active)==(2 if rank>=4 else 0)
        print('  phase',rank,Counter(m.kind for m in active))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--tiles', action='store_true', help='also rotate and reassemble all explicit cells')
    args = parser.parse_args()
    for kind in ('capital','village','keep'):
        for variant in 'ABC':
            print(kind,variant,flush=True)
            whole(make(7,kind,variant),args.tiles)
    frontier()


if __name__=='__main__':
    main()
