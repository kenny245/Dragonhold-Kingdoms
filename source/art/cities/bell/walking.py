"""Offline traversal constrained to real stair treads. No jump, ladder or assumed native terrain."""
from collections import defaultdict, deque
from functools import lru_cache
from heapq import heappop, heappush
from itertools import permutations

from citycheck import STEP, block, clear, floor
from .sample import adjacent, uphill


@lru_cache(None)
def solid(state):
    return (floor(state) and not block(state).startswith('potted_') and
            block(state) not in {'flowering_azalea', 'lectern', 'stonecutter', 'cauldron'} and
            (not block(state).endswith('_slab') or 'type=top' in state))


def exits(cells, at):
    x, y, z = at
    here = cells.get((x, y-1, z), 'air')
    for dx, dz in STEP.values():
        u, v = x+dx, z+dz
        if not clear(cells.get((u, y+1, v), 'air')):
            continue
        forward = cells.get((u, y, v), 'air')
        lower = cells.get((u, y-1, v), 'air')
        if not clear(forward):
            if (uphill(forward) == (dx, dz) and clear(cells.get((x, y+2, z), 'air')) and
                    clear(cells.get((u, y+2, v), 'air'))):
                yield u, y+1, v
        elif solid(lower):
            yield u, y, v
        elif (clear(lower) and uphill(here) == (-dx, -dz)
              and solid(cells.get((u, y-2, v), 'air'))):
            yield u, y-1, v


def reachable(cells, start):
    seen = {start}
    pending = deque([start])
    while pending:
        for node in exits(cells, pending.popleft()):
            if node not in seen:
                pending.append(node)
                seen.add(node)
    return seen


def shortest(cells, start, end):
    x, y, z = end
    pending = [(0, 0, start)]
    previous = {start: None}
    steps = {start: 0}
    while pending:
        score, estimate, node = heappop(pending)
        if score-estimate != steps[node]:
            continue
        if node == end:
            result = []
            while node is not None:
                result.append(node)
                node = previous[node]
            return result[::-1]
        distance = steps[node]+1
        for target in exits(cells, node):
            if steps.get(target, distance+1) <= distance:
                continue
            a, b, c = target
            h = max(abs(x-a)+abs(z-c), abs(y-b))
            steps[target] = distance
            previous[target] = node
            heappush(pending, (distance+h, h, target))
    raise AssertionError(('blocked or needs a jump', start, end))


def trace(cells, points):
    trail = [points[0]]
    for q in points[1:]:
        trail.extend(shortest(cells, trail[-1], q)[1:])
    # Confirm that the complete route can also be retraced, with no one-way drop.
    for a, b in zip(trail, trail[1:]):
        assert a in exits(cells, b), ('no return', a, b)
    return trail


def lane_width(cells, path):
    """Conservative width on straight runs at the same level. Ignore turning samples."""
    width, narrowest = 999, None
    for a, b, c in zip(path, path[1:], path[2:]):
        x, y, z = b
        dx, dz = x-a[0], z-a[2]
        if (dx, dz) != (c[0]-x, c[2]-z):
            continue
        n = 1
        for side in (-1, 1):
            for i in range(1, 16):
                u, v = x+dz*i*side, z-dx*i*side
                if not (solid(cells.get((u, y-1, v), 'air')) and
                        clear(cells.get((u, y, v), 'air')) and clear(cells.get((u, y+1, v), 'air'))):
                    break
                n += 1
        if n < width:
            width, narrowest = n, b
    return width, narrowest


@lru_cache(None)
def translucent(state):
    return clear(state) or block(state).endswith('_glass') or state == 'chain'


def line_free(cells, q, light, axes):
    pos = list(q)
    for axis in axes:
        while pos[axis] != light[axis]:
            pos[axis] += 1 if pos[axis] < light[axis] else -1
            cell = tuple(pos)
            if cell == light:
                return True
            if not translucent(cells.get(cell, 'air')):
                return False
    return False


def lamp_paths(cells, points):
    """Find a light path at most 14 cells long. Ignore sky light and glass tint.

    First try orthogonal paths to candidate lamps, then bounded flood only in
    obstructed corners. This avoids a whole-city three-dimensional light array.
    """
    lights = defaultdict(list)
    for q, state in cells.items():
        if block(state) in ('lantern', 'sea_lantern'):
            lights[tuple(i//14 for i in q)].append(q)
    missing = []
    longest = 0
    axes = list(permutations(range(3)))
    for q in sorted(set(points)):
        x, y, z = q
        candidates = []
        for i in range(x//14-1, x//14+2):
            for j in range(y//14-1, y//14+2):
                for k in range(z//14-1, z//14+2):
                    for a, b, c in lights.get((i, j, k), ()):
                        d = abs(a-x)+abs(b-y)+abs(c-z)
                        if d <= 14:
                            candidates.append((d, (a, b, c)))
        if not candidates:
            missing.append(q)
            continue
        for length, light in sorted(candidates):
            if any(line_free(cells, q, light, order) for order in axes):
                longest = max(longest, length)
                break
        else:
            goals = {pos for _, pos in candidates}
            queue = deque([(q, 0)])
            visited = {q}
            while queue:
                node, distance = queue.popleft()
                if node in goals:
                    longest = max(longest, distance)
                    break
                if distance < 14:
                    for nxt in adjacent(node):
                        if nxt in visited:
                            continue
                        visited.add(nxt)
                        if nxt in goals or translucent(cells.get(nxt, 'air')):
                            queue.append((nxt, distance+1))
            else:
                missing.append(q)
    return longest, missing
