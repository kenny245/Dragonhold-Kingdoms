"""Reproducible offline survey of Cloudbell's authored coordinates. No world or save I/O."""
from collections import defaultdict
from hashlib import sha256
from pathlib import Path
from random import Random
from tempfile import TemporaryDirectory

from citycheck import STEP, block, check, clear, floor
from cityplan import BorderPlan, CityPlan, make
from citypack import encode
from charters import compile_house, production
from frontier import POST_PHASES
from marches import jobs, rotate, step

from . import build
from .sample import adjacent, views, widths, walk
from .settlements import step_level
from .sightlines import verify
from .streets import grade
from .walking import lane_width, lamp_paths, reachable, shortest, solid, trace


def geometry(p):
    """Every column starts on or beneath its scheduled grade. Trace face bonds from that floor."""
    lowest = {}
    for q, state in p.cells.items():
        x, y, z = q
        lowest[x, z] = min(y, lowest.get((x, z), y))
        name = block(state)
        assert name not in ('water', 'lava', 'fire', 'campfire', 'soul_campfire'), (q, state)
        if name in ('lantern', 'lightning_rod', 'bell', 'chest', 'flower_pot', 'anvil') or name.startswith('potted_'):
            up = 'hanging=true' in state or 'attachment=ceiling' in state
            support = p.get(x, y+(1 if up else -1), z)
            assert (support == 'chain' or block(support).endswith('_fence') or
                    floor(support) and ('_slab' not in support or ('type=top' in support) != up)), (
                        'fixture', q, state, support)
    ground = []
    for (x, z), y in lowest.items():
        level = grade(p.variant, x, z) if p.kind == 0 else step_level(p.variant, p.kind, z)
        assert y <= level and floor(p.get(x, y, z)), ('foundation', x, z, y, level)
        ground.append((x, y, z))
    loose = set(p.cells).difference(ground)
    while ground:
        for pos in adjacent(ground.pop()):
            if pos in loose:
                loose.remove(pos)
                ground.append(pos)
    assert not loose, ('unbonded masonry', len(loose), sorted(loose)[:5])
    return len(lowest)


def stand(cells, pos):
    x, y, z = pos
    assert solid(cells.get((x, y-1, z), 'air')), ('bad footing', pos)
    assert all(clear(cells.get((x, b, z), 'air')) for b in (y, y+1)), ('blocked', pos)


def target(cells, mark):
    """Test a face-on click from the centre of the neighbouring foot cell."""
    x, y, z = mark.at
    a, h, b = mark.stand
    assert abs(x-a)+abs(z-b) == 1 and y == h, mark
    assert cells.get((x, y+1, z)) is None and cells.get((a, h+1, b)) is None, ('click', mark)
    assert floor(cells[x, y-1, z]) and floor(cells[a, h-1, b]), mark
    if mark.kind == 'loot':
        state = cells[x, y, z]
        props = dict(s.split('=') for s in state.split()[1:])
        assert props['type'] == 'single' and STEP[props['facing']] == (a-x, b-z), mark
    elif mark.kind == 'shop':
        assert solid(cells[x, y, z]), ('counter', mark)


def access(p):
    seen = reachable(p.cells, p.markers['south'].stand)
    marks = list(p.markers.values())
    assert {m.at for m in marks if m.kind == 'loot'} == {q for q, s in p.cells.items() if block(s) == 'chest'}
    assert {(x, y+1, z) for _, _, y, _, _, _, x, z in p.beds} == {
        q for q, state in p.cells.items() if block(state) in jobs.values()}
    assert {m.at for m in marks if m.kind in ('home', 'guest')} == {
        q for q, state in p.cells.items() if 'part=head' in state}
    for m in marks:
        assert m.stand in seen, ('jump required', m)
        stand(p.cells, m.stand)
        if m.kind == 'guard':
            assert m.at in seen
            path = shortest(p.cells, m.at, m.stand)
            assert all(y == m.at[1] for _, y, _ in path), ('patrol', m)
        if m.kind in ('shop', 'loot', 'guest'):
            target(p.cells, m)
        if m.kind == 'door':
            x, y, z = m.stand
            assert any(all((x+dx*i, y, z+dz*i) in seen for i in range(-2, 3))
                       for dx, dz in ((1, 0), (0, 1))), ('blind threshold', m)
        if m.kind in ('landmark', 'delivery'):
            assert m.profile == m.id
        if m.kind in ('paddock', 'court'):
            x, y, z = m.stand
            for i in range(x-1, x+2):
                for k in range(z-1, z+2):
                    assert solid(p.get(i, y-1, k)) and all(p.get(i, j, k) == 'air' for j in range(y, y+3)), m
        if m.kind == 'gate':
            x, y, z = m.stand
            around = [(x, y-1, z), *((x+dx, y-1, z+dz) for dx, dz in STEP.values())]
            assert sum(solid(p.get(*pos)) and p.get(*pos) not in ('stone', 'grass_block', 'dirt')
                       for pos in around) >= 3, m
    sites = []
    for m in marks:
        if m.kind != 'shop':
            continue
        households = sorted((sum((a-b)**2 for a, b in zip(m.at, h.stand)), h.id)
                            for h in marks if h.kind == 'home')
        distance, name = households[0]
        assert distance <= 100 and name not in sites, ('staff', m, households[:2])
        sites.append(name)
    for job, x, y, z, bx, bz, jx, jz in p.beds:
        # Each workplace and headboard must be approachable from the owner's
        # actual room, without going up to another floor or crossing the city.
        for a, b in ((bx, bz), (jx, jz)):
            candidates = [(a+dx, y+1, b+dz) for dx, dz in STEP.values() if (a+dx, y+1, b+dz) in seen]
            assert candidates, ('no access', job, a, b)
            paths = [shortest(p.cells, (x, y+1, z), q) for q in candidates]
            direct = min(paths, key=len)
            assert len(direct) <= 30 and all(q[1] == y+1 for q in direct), ('household detour', job, direct)
    if not p.kind:
        for a, b, limit in (('counter_stable', 'relay_horse', 10), ('counter_inn', 'visitor_bed', 8)):
            left, right = p.markers[a], p.markers[b]
            assert sum((x-y)**2 for x, y in zip(left.at, right.at)) <= limit*limit
            assert len(shortest(p.cells, left.stand, right.stand))-1 <= limit+2
    return seen


def streets(p):
    widths(p)
    views(p)
    for i in range(-4, 5):
        for x, z, u, v in ((i, -26, i, 208), (-278, 38+i, -15, 38+i),
                           (-85, 62+i, 276, 62+i), (-85+i, 38, -85+i, 62)):
            line = [(j, grade(p.variant, j, k)+1, k) for j, k in ((x, z), (u, v))]
            trail = walk(p.cells, line)
            assert walk(p.cells, line[::-1]) == trail[::-1]
            for j, y, k in trail:
                assert all(clear(p.get(j, h, k)) for h in range(y, y+5)), ('cart', j, y, k)
    top = grade(p.variant, 0, 0)+1
    # Both the crossing and the longitudinal street must be usable concurrently.
    for i in range(-2, 3):
        walk(p.cells, [(8, top+20, -40+i), (49, top+20, -40+i)])
        walk(p.cells, [(30+i, top, -49), (30+i, top, -32)])
        low = grade(p.variant, 137, 62)
        for z in range(24, 100):
            assert solid(p.get(137+i, low, z)) and all(
                clear(p.get(137+i, j, z)) for j in range(low+1, low+6)), ('shop aisle', i, z)


def survey(p):
    counts = check(p)
    cols = geometry(p)
    seen = access(p)
    verify(p, seen)
    if not p.kind:
        streets(p)
    public = {m.stand for m in p.markers.values()}
    rows = []
    for name, route in p.routes.items():
        assert route[0] == route[-1]
        path = trace(p.cells, route)
        public.update(path)
        minimum, at = lane_width(p.cells, path)
        rows.append((name, len(path)-1, sum(b[1] > a[1] for a, b in zip(path, path[1:])), minimum, at))
    longest, missing = lamp_paths(p.cells, public)
    assert not missing, ('lighting', sorted(missing)[:10])
    print('  geometry', len(p.cells), cols, 'reach', len(seen), 'light', len(public), longest,
          'points', dict(counts))
    for row in rows:
        print('  route', *row)
    if p.extensions:
        # Reuse the plan to avoid holding two complete cities. Verify the
        # industry-only, service-only and both-built cases, then restore it.
        for subset in ((1,), (2,), (1, 2)):
            for phase in subset:
                extra = p.extensions[phase]
                m = next(m for m in p.markers.values() if m.phase == phase and m.kind == 'extension')
                y = m.stand[1]
                assert 50 <= len(extra) <= 8192 and min(q[1] for q in extra) == y
                assert all(q not in p.cells and y <= q[1] < y+20 and solid(p.get(q[0], y-1, q[2])) for q in extra)
                p.cells.update(extra)
            after = access(p)
            assert public <= after, ('expanded across a route', subset, (public-after).pop())
            assert not lamp_paths(p.cells, public)[1]
            if len(subset) == 2:
                geometry(p)
            print('  expanded', subset, 'reach', len(after))
            del after
            for phase in subset:
                for q in p.extensions[phase]:
                    del p.cells[q]


def signature(p, turn):
    """Compare four independent placements after signed world-to-section conversion."""
    _, _, _, _, bx, bz, *_ = p.beds[0]
    head = next(m.at for m in p.markers.values() if m.kind == 'home')
    props = dict(item.split('=') for item in p.cells[head].split()[1:])
    dx, dz = STEP[props['facing']]
    ox = -4096-bx-int(dx < 0)
    oz = -8192-bz-int(dz < 0)
    inverse = (-turn)%4

    def original(q):
        x, y, z = q
        a, b = step(x, z, inverse)
        return a, y, b

    records = []
    for phase, cells in [(0, p.cells), *sorted(p.extensions.items())]:
        pages = defaultdict(list)
        for (x, y, z), state in cells.items():
            cx, a = divmod(ox+x, 16)
            cz, b = divmod(oz+z, 16)
            assert cx < 0 and cz < 0
            pages[cx, cz].append((a, y, b, state))
        order = sorted(pages)
        if turn == 1:
            order.reverse()
        elif turn >= 2:
            Random(2026).shuffle(order)
        if not phase:
            tiles = len(order)
            a, y, b = head
            top = ((ox+a)//16, (oz+b)//16)
            bottom = ((ox+a-dx)//16, (oz+b-dz)//16)
            assert top != bottom
            if turn == 3:
                order.remove(bottom)
                order.append(bottom)
        restored = {}
        for cx, cz in order:
            if turn == 3 and not phase and (cx, cz) == bottom:
                assert original(head) in restored and original((a-dx, y, b-dz)) not in restored
            for u, h, v, state in pages.pop((cx, cz)):
                pos = original((cx*16+u-ox, h, cz*16+v-oz))
                assert pos not in restored
                restored[pos] = rotate(state, inverse)
        digest = sha256()
        for item in sorted(restored.items()):
            digest.update(repr(item).encode('ascii'))
        records.append((phase, digest.hexdigest()))
        del restored
    marks = [(m.kind, m.id, m.profile, m.district, m.phase, original(m.at), original(m.stand))
             for m in p.markers.values()]
    routes = [(name, [original(q) for q in points]) for name, points in p.routes.items()]
    beds = [(job, original((x, y, z)), original((bx, y, bz)), original((a, y, b)))
            for job, x, y, z, bx, bz, a, b in p.beds]
    posts = [(role, original((x, y, z)), original((a, y, b))) for role, x, y, z, a, b in p.posts]
    return (records, marks, routes, beds, posts), tiles


def border():
    old = BorderPlan(2)
    p = make(2, 'border')
    assert (old.beds, old.cabin, old.posts) == (p.beds, p.cabin, p.posts)
    assert all(v == p.cells.get(q) and old.log[q] == p.log.get(q) for q, v in old.cells.items())
    work = production(old, p)
    check(p)
    for n in range(1, 7):
        # Unlike the compiler's compatibility pass, this test offers no
        # fallback paving beneath a wall, and no silent walk on unbuilt terrain.
        cells = {q: v for q, v in p.cells.items() if p.log[q] <= n}
        seen = reachable(cells, (0, 1, 1))
        required = {(0, 1, 6 if n == 1 else 19 if n < 5 else 27)}
        if n >= 2:
            required.update({(0, 1, 4), (-3, 1, 0)})
        if n >= 3:
            required.add((3, 1, 0))
        for m in p.markers.values():
            if m.phase <= n:
                required.add(m.stand)
                target(cells, m)
        for phase, (_, x, y, z, a, b) in zip(POST_PHASES, p.posts):
            if phase <= n:
                required.update({(x, y+1, z), (a, y+1, b)})
        for phase, (_, x, y, z, bx, bz, jx, jz) in zip(p.cabin, p.beds):
            if phase <= n:
                required.add((x, y+1, z))
                for a, b in ((bx, bz), (jx, jz)):
                    assert any((a+dx, y+1, b+dz) in seen for dx, dz in STEP.values()), (n, a, b)
        for m in work:
            if m.phase <= n:
                x, _, z = m.at
                required.add({'crop': (-2, 1, z), 'log': (4, 1, z), 'quarry': (x, 1, 18)}[m.profile])
        assert required <= seen, ('unbuilt street', n, sorted(required-seen))
        print('border', n, len(cells), 'reach', len(seen), 'loot/shop',
              *(sum(m.phase <= n and m.kind == k for m in p.markers.values()) for k in ('loot', 'shop')))
    del old, p
    binary = compile_house(2)
    print('DKF3', len(binary), sha256(binary).hexdigest())


def inspect(kind, variant, tiles):
    expected = None
    sizes = []
    for turn in (range(4) if tiles else (0,)):
        p = CityPlan(2, kind, variant)
        with p.here(0, 0, 0, turn):
            build(p, kind, variant)
        if not turn:
            print(kind, variant)
            survey(p)
            if tiles:
                with TemporaryDirectory(dir=Path(__file__).parent) as folder:
                    result = encode(p, Path(folder))
                    print('  DKC1', result['files'])
        else:
            check(p)
        if tiles:
            actual, n = signature(p, turn)
            if turn:
                assert expected == actual, ('rotation', kind, variant, turn)
            else:
                expected = actual
            sizes.append(n)
        del p
    if tiles:
        print('  section counts', sizes)


if __name__ == '__main__':
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--tiles', action='store_true', help='compile temporarily and compare four rotated builds')
    parser.add_argument('--kind', choices=('capital', 'village', 'keep', 'border'))
    parser.add_argument('--variant', choices=('A', 'B'))
    args = parser.parse_args()
    for kind in ('capital', 'village', 'keep'):
        if args.kind is None or args.kind == kind:
            for v in args.variant or 'AB':
                inspect(kind, v, args.tiles)
    if args.kind in (None, 'border'):
        border()
