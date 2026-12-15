"""Grain-specific regressions, run with python -B -m cities.grain.verify.

Requires the shared cityplan and citycheck modules. This is a static survey, not
a simulation of pathfinding AI, world generation, inventory or player speed.
"""
from collections import defaultdict, deque
from random import Random
from functools import lru_cache
from heapq import heappop, heappush
from itertools import count
from citycheck import STEP, block, check, clear, floor, flood
from cityplan import BorderPlan, make
from marches import rotate, step
from .streets import grade


@lru_cache(None)
def uphill(v):
    if '_stairs ' not in v or 'half=top' in v:
        return None
    return STEP[dict(t.split('=') for t in v.split()[1:])['facing']]


def exits(cells, point):
    """Restrict the common survey to level walking and correctly oriented stairs."""
    x, y, z = point
    current = cells.get((x, y-1, z), 'air')
    for dx, dz in STEP.values():
        a, b = x+dx, z+dz
        same = cells.get((a, y, b), 'air')
        if not clear(cells.get((a, y+1, b), 'air')):
            continue
        if not clear(same):
            if (uphill(same) == (dx, dz) and clear(cells.get((x, y+2, z), 'air'))
                    and clear(cells.get((a, y+2, b), 'air'))):
                yield (a, y+1, b)
        elif floor(cells.get((a, y-1, b), 'air')):
            yield (a, y, b)
        elif (uphill(current) == (-dx, -dz) and clear(cells.get((a, y-1, b), 'air'))
              and floor(cells.get((a, y-2, b), 'air'))):
            yield (a, y-1, b)


def walk(cells, origin):
    todo = deque([origin])
    seen = {origin}
    while todo:
        for nxt in exits(cells, todo.popleft()):
            if nxt not in seen:
                seen.add(nxt)
                todo.append(nxt)
    return seen


def segment(cells, origin, target):
    serial = count()
    queue = [(0, 0, next(serial), origin)]
    prev = {origin: None}
    dist = {origin: 0}
    a, b, c = target
    while queue:
        _, _, _, pos = heappop(queue)
        if pos == target:
            result = []
            while pos is not None:
                result.append(pos)
                pos = prev[pos]
            return result[::-1]
        d = dist[pos]+1
        for q in exits(cells, pos):
            if dist.get(q, d+1) <= d:
                continue
            dist[q], prev[q] = d, pos
            x, y, z = q
            estimate = max(abs(x-a)+abs(z-c), abs(y-b))
            heappush(queue, (d+estimate, estimate, next(serial), q))
    raise ValueError(('blocked route', origin, target))


def supports(p):
    """Trace face-connected components back to ground. No unsupported moving parts."""
    def level(z):
        if p.kind == 0:
            return grade(p.variant, z)
        landing = 14 if p.kind == 1 else 24
        return 0 if p.variant == 'A' else (-1 if z > 0 else 1)*min(2, max(0, abs(z)-landing+1))

    base = set()
    all_columns = set()
    stack = []
    high = set()
    cells = p.cells
    heights = {z: level(z) for z in range(-p.r, p.r+1)}
    for pos, state in cells.items():
        x, y, z = pos
        all_columns.add((x, z))
        if y <= heights[z]:
            base.add((x, z))
            stack.append(pos)
        else:
            high.add(pos)
        name = block(state)
        if name == 'water':
            assert (x, y-1, z) in cells, ('no bed', pos)
            for i, j in STEP.values():
                assert (x+i, y, z+j) in cells, ('open bank', pos, i, j)
        if name in ('lantern', 'flower_pot', 'lightning_rod') or name.startswith('potted_'):
            dy = 1 if 'hanging=true' in state else -1
            assert (x, y+dy, z) in cells, ('fixture', pos, state)
    assert not all_columns-base, ('floating columns', sorted(all_columns-base)[:12])
    while stack:
        x, y, z = stack.pop()
        for q in ((x+1,y,z), (x-1,y,z), (x,y+1,z), (x,y-1,z), (x,y,z+1), (x,y,z-1)):
            if q in high:
                high.remove(q)
                stack.append(q)
    assert not high, ('floating components', len(high), sorted(high)[:12])


def lanes(p, cells):
    seen = walk(cells, p.markers['south'].stand)
    misses = [(m.id, m.stand) for m in p.markers.values() if m.stand not in seen]
    assert not misses, ('jump required', misses)
    for job, _, y, _, bx, bz, jx, jz in p.beds:
        for x, z in ((bx, bz), (jx, jz)):
            assert any((x+dx, y+1, z+dz) in seen for dx, dz in STEP.values()), (job, x, y, z)
    for marker in p.markers.values():
        if marker.kind == 'guard':
            assert marker.at in seen, ('patrol', marker.id)
        if marker.kind in ('shop', 'loot', 'guest'):
            assert sum(abs(a-b) for a, b in zip(marker.at, marker.stand)) == 1, marker
    return seen


def route_lengths(p):
    result = {}
    for label, points in p.routes.items():
        path = [points[0]]
        for origin, target in zip(points, points[1:]):
            path.extend(segment(p.cells, origin, target)[1:])
        result[label] = (len(path)-1, sum(max(0, b[1]-a[1]) for a,b in zip(path,path[1:])))
    return result


def seams(p):
    """An independent round trip of the source columns at a deliberately split bed.

    This exercises local rotations and chunk math. Integration tests still have to
    verify the encoded resources, actual world writes, and a real process restart.
    """
    _, _, level, _, bx, bz, *_ = p.beds[0]
    head = (bx, level+1, bz)
    dx, dz = STEP[dict(kv.split('=') for kv in p.cells[head].split()[1:])['facing']]
    foot = (bx-dx, level+1, bz-dz)
    for turn in range(4):
        hx, hz = step(bx, bz, turn)
        sx, sz = step(dx, dz, turn)
        ox = -4096-hx-int(sx < 0)
        oz = -4112-hz-int(sz < 0)
        assert ((ox+hx)//16, (oz+hz)//16) != ((ox+hx-sx)//16, (oz+hz-sz)//16)
        chunks = defaultdict(list)
        for (x, y, z), state in p.cells.items():
            i, j = step(x, z, turn)
            cx, lx = divmod(ox+i, 16)
            cz, lz = divmod(oz+j, 16)
            chunks[cx,cz].append((lx, y, lz, rotate(state, turn)))
        keys = sorted(chunks)
        if turn == 1:
            keys.reverse()
        elif turn >= 2:
            Random(307+turn).shuffle(keys)
        # Leave the chunk containing the other half of the bed for after the cut.
        if turn == 3:
            key = ((ox+hx-sx)//16, (oz+hz-sz)//16)
            keys.remove(key)
            keys.append(key)
        missing = set(p.cells)
        for cx, cz in keys:
            if turn == 3 and (cx, cz) == keys[-1]:
                assert head not in missing and foot in missing
            for lx, y, lz, state in chunks.pop((cx, cz)):
                x, z = step(cx*16+lx-ox, cz*16+lz-oz, -turn)
                pos = x, y, z
                missing.remove(pos)
                assert rotate(state, (-turn) % 4) == p.cells[pos], (turn, pos, state)
        assert not missing


def clearances(p):
    # Five clear blocks wide and high from the southern fields, through the water
    # mill and the weigh house. The four side streets meet a wider cart crossing.
    for x, first, last in ((0, 0, 280), (-34, 90, 140), (-76, 215, 241)):
        for z in range(first, last+1):
            h = grade(p.variant, z)
            for a in range(x-2, x+3):
                assert floor(p.get(a, h, z)), (a, h, z)
                for dy in range(1, 6):
                    assert clear(p.get(a, h+dy, z)), ('freight', a, h+dy, z)
    for key in ('hand_over', 'petition'):
        x, y, z = p.markers[key].stand
        for i in range(x-1, x+2):
            for j in range(z-1, z+2):
                assert floor(p.get(i, y-1, j))
                assert all(clear(p.get(i, b, j)) for b in range(y, y+3)), key
    for a, b, limit in (('shop_stable', 'hand_over', 10), ('shop_inn', 'guest_bed', 8)):
        distance = sum((i-j)**2 for i,j in zip(p.markers[a].at, p.markers[b].at))
        assert distance <= limit*limit
    assert len(p.beds) <= 40
    assert {m.at for m in p.markers.values() if m.kind == 'loot'} == {
        q for q,v in p.cells.items() if block(v) == 'chest'}


def charter():
    p = make(3, 'border')
    old = BorderPlan(3)
    check(p)
    assert p.beds == old.beds and p.posts == old.posts
    assert all(p.cells[pos] == v and p.log[pos] == old.log[pos] for pos, v in old.cells.items())
    for stage in range(1, 7):
        cells = {q:v for q,v in p.cells.items() if p.log[q] <= stage}
        seen = flood(cells, (1, 1, 1))
        for m in p.markers.values():
            assert (m.at in cells) == (m.phase <= stage), (stage, m.id)
            if m.phase <= stage:
                assert m.stand in seen, (stage, m.id)
        print('border', stage, len(cells), 'blocks', len(seen), 'steps reachable')


def inspect(kind, variant):
    p = make(3, kind, variant)
    summary = check(p)
    supports(p)
    lanes(p, p.cells)
    if p.kind == 0:
        clearances(p)
    if p.extensions:
        merged = p.cells.copy()
        for phase in (1, 2):
            merged.update(p.extensions[phase])
        lanes(p, merged)
    seams(p)
    print(kind, variant, len(p.cells), summary, route_lengths(p))


if __name__ == '__main__':
    import sys
    if len(sys.argv) == 3:
        inspect(*sys.argv[1:])
    else:
        for k in ('village', 'keep', 'capital'):
            for tag in ('A', 'B'):
                inspect(k, tag)
        charter()
