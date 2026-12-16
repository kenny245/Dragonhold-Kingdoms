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
from cityplan import BorderPlan, make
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
    for (x,y,z),state in p.cells.items():
        if y == -1 and state == 'smooth_sandstone' and p.get(x,0,z)=='air':
            assert (x,0,z) in seen,('unconnected low tread',x,z)
    # Inspect both lanes of every indoor flight, including the ones that are not
    # on a named tour. Bridge flights are five-wide. Six rises per flight.
    flights = 0
    for (x,h,z),state in p.cells.items():
        direction = rise(state)
        if not direction:
            continue
        dx,dz = direction
        if not all(rise(p.get(x+i*dx,h+i,z+i*dz))==direction for i in range(1,6)):
            continue
        low,high = (x-dx,h,z-dz),(x+6*dx,h+6,z+6*dz)
        assert low in seen and high in seen,('landing',low,high)
        assert go(p,low,(high[0],high[2]))[-1]==high,('flight',low,high)
        flights += 1
    assert flights == ((78 if p.variant=='A' else 68),4,8)[p.kind],('stairs',flights)
    for job,_,y,_,bx,bz,jx,jz in p.beds:
        for a,b in ((bx,bz),(jx,jz)):
            assert any((a+dx,y+1,b+dz) in seen for dx,dz in STEP.values()),(job,a,y,b)
    return len(seen)


def section(cells,trail):
    sizes = []
    for (x,y,z),(a,_,b) in zip(trail,trail[1:]):
        dx,dz = z-b,a-x
        width = 1
        for sign in (-1,1):
            for n in range(1,9):
                i,j = x+sign*n*dx,z+sign*n*dz
                if not (floor(cells.get((i,y-1,j),'air')) and
                        clear(cells.get((i,y,j),'air')) and
                        clear(cells.get((i,y+1,j),'air'))):
                    break
                width += 1
        sizes.append((width,(x,y,z)))
    return min(sizes,key=lambda result:result[0])


def routes(p):
    print('  gate to market',len(segment(p.cells,p.markers['south'].stand,
                                         p.markers['shop_market'].stand))-1)
    for key,path in p.routes.items():
        assert path[0]==path[-1],key
        trail = [path[0]]
        for a,b in zip(path,path[1:]):
            trail.extend(segment(p.cells,a,b)[1:])
        up = sum(max(0,b[1]-a[1]) for a,b in zip(trail,trail[1:]))
        print(' ',key,len(trail)-1,'steps, ascent',up,'narrowest section',section(p.cells,trail))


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


# Only straight portions of the main freight roads appear here. In particular the
# old warehouse lane starts at the turn, not in the exchange office across the street.
LANES = (
    ((-88,4,215),(-88,-3)), ((-280,1,72),(-51,72)), ((-51,1,72),(-51,40)),
    ((-51,1,40),(99,40)), ((99,1,40),(99,22)), ((99,1,22),(280,22)),
    ((-88,1,96),(-11,96)), ((-88,1,132),(99,132)), ((-51,1,64),(-11,64)),
    ((-80,4,-54),(-80,-3)), ((0,1,-3),(0,-117)), ((-141,4,-54),(141,-54)),
    ((-11,1,16),(-11,134)), ((-11,1,189),(-11,196)), ((11,1,189),(11,196)),
    ((-141,1,72),(-141,-54)), ((99,4,-54),(99,132)),
)


def lanes(p):
    for m in p.markers.values():
        if m.kind == 'guard':
            assert go(p,m.at,(m.stand[0],m.stand[2]))[-1] == m.stand, m
    if p.kind:
        return
    for (x,y,z),(u,v) in (*LANES,*([((0,1,82),(0,232))] if p.variant=='B' else [])):
        for offset in range(-2,3):
            dx,dz = (offset,0) if u == x else (0,offset)
            for a,h,b in go(p,(x+dx,y,z+dz),(u+dx,v+dz)):
                assert all(clear(p.get(a,j,b)) for j in range(h,h+5)),('cart',a,h,b)
    for key in ('assembly','hand_over','petition'):
        x,y,z = p.markers[key].stand
        for i in range(x-1,x+2):
            for j in range(z-1,z+2):
                assert floor(p.get(i,y-1,j)),key
                assert all(p.get(i,h,j)=='air' for h in range(y,y+3)),(key,i,j)
    for src,dst,maximum in (('shop_inn','guest_bed',8),('shop_stable','hand_over',10)):
        assert sum((a-b)**2 for a,b in zip(p.markers[src].at,p.markers[dst].at)) <= maximum**2


DOORS = {
    'south': 'brining_house guild_hall sealed_store well_house sun_house tidal_clock rib_shed audience_hall seal_room copper_studio salt_barn basket_shop log_store lookout stores',
    'north': 'fish_hall net_house nail_house beacon lantern_makers watch_lodge yardstick',
    'east': 'horse_court ice_house exchange_house corner_store inlayer',
    'west': 'post_house pilot_inn warehouse weavers map_house copyists tide_school winch_house oarmaker net_loft fish_buyer sail_dryer knot_book rope_walk salt_pan dispatch',
}


def thresholds(p):
    for m in p.markers.values():
        if m.kind != 'door':
            continue
        face, = (face for face,keys in DOORS.items() if m.id in keys.split())
        dx,dz = STEP[face]
        x,y,z = m.stand
        for n in range(-1,5):
            a,b = x+n*dx,z+n*dz
            assert floor(p.get(a,y-1,b)) and clear(p.get(a,y,b)) and clear(p.get(a,y+1,b)),(m.id,n,a,y,b)


def fixtures(p):
    """Check actual target faces and conservatively bound the distance to an authored light."""
    thresholds(p)
    loot = set()
    for m in p.markers.values():
        x,y,z = m.stand
        if m.kind in ('shop','loot','guest'):
            assert sum(abs(a-b) for a,b in zip(m.stand,m.at)) == 1,m
            assert p.get(x,y,z)=='air' and p.get(x,y+1,z)=='air',m
            assert p.get(m.at[0],m.at[1]+1,m.at[2])=='air',('obscured',m)
            assert m.at[1] == y and floor(p.get(x,y-1,z)),m
            if m.kind=='loot':
                loot.add(m.at)
                props = dict(s.split('=') for s in p.get(*m.at).split()[1:])
                assert props['type']=='single' and STEP[props['facing']] == (x-m.at[0],z-m.at[2])
            elif m.kind=='shop':
                assert floor(p.get(*m.at))
                staff = [(a,b+1,c) for _,a,b,c,*_ in p.beds
                         if sum((i-j)**2 for i,j in zip((a,b+1,c),m.at)) <= 100]
                assert len(staff)==1,('staff',m.id,staff)
                assert len(segment(p.cells,staff[0],m.stand))<=18, ('back room',m.id)
        if m.kind in ('gate','door','court','shop','guest','home','loot','paddock','relief'):
            # This is a bounded reach test through glass and open doorways. It is
            # not a client light engine or an assertion about the time of day.
            queue = deque([(m.stand,0)])
            visited = {m.stand}
            while queue:
                (a,b,c),d = queue.popleft()
                if d == 10:
                    break
                for q in ((a+1,b,c),(a-1,b,c),(a,b+1,c),(a,b-1,c),(a,b,c+1),(a,b,c-1)):
                    if q in visited:
                        continue
                    visited.add(q)
                    state = p.get(*q)
                    if block(state) in ('sea_lantern','lantern','shroomlight'):
                        queue.clear()
                        break
                    if clear(state) or 'glass' in state:
                        queue.append((q,d+1))
                else:
                    continue
                break
            assert any(block(p.get(*q)) in ('lantern','sea_lantern','shroomlight')
                       for q in visited),('dark approach',m)
    assert loot == {q for q,state in p.cells.items() if block(state)=='chest'}
    assert len(loot) == sum(m.kind=='loot' for m in p.markers.values())
    x,y,z = p.markers['south'].stand
    for d in range(-3,4):
        assert floor(p.get(x,y-1,z+d)) and p.get(x,y,z+d)==p.get(x,y+1,z+d)=='air'
    assert all(p.get(x+a,y-1,z+b) in ('smooth_sandstone','cut_sandstone','sandstone',
               'waxed_exposed_cut_copper','sea_lantern') for a,b in ((0,0),*STEP.values()))


def waters(p):
    sea = p.kind==0 and p.variant=='A'
    wet = {(x,z) for (x,y,z),v in p.cells.items() if y == -1 and v == 'water'}
    assert wet
    if not p.kind:
        assert wet == set(wet_columns(sea))
    distance = {}
    coast = 0
    for x,z in wet:
        assert p.get(x,-3,z)=='prismarine_bricks' and p.get(x,-2,z)=='water'
        for dx,dz in STEP.values():
            a,b = x+dx,z+dz
            if (a,b) in wet or (sea and b==INLET+1):
                continue
            assert all(floor(p.get(a,h,b)) for h in (-2,-1)), ('leak',a,b)
            coast += 1
            if p.get(a,0,b)=='air' and p.get(a,1,b)=='air':
                # Each exposed low tread leads out via stairs, rather than a one-block jump.
                trail = go(p,(a,0,b),(a+2*dx,b+2*dz))
                assert trail[-1][1] == 1, ('sill',a,b)
                distance[x,z] = 0
    todo = deque(distance)
    while todo:
        x,z = todo.popleft()
        for dx,dz in STEP.values():
            neighbour = x+dx,z+dz
            if neighbour in wet and neighbour not in distance:
                distance[neighbour] = distance[x,z]+1
                todo.append(neighbour)
    assert distance.keys()==wet,('isolated water',len(wet)-len(distance))
    docks = {m.profile:m for m in p.markers.values() if m.kind=='dock'}
    if sea:
        assert (docks['inlet'].at,docks['inlet'].stand)==((0,-1,292),(7,1,292))
        assert (docks['basin'].at,docks['basin'].stand)==((0,-1,2),(0,0,0))
        for m in p.markers.values():
            if m.kind=='dock':
                assert p.get(*m.at)=='water',m
        for x in range(-3,4):
            for z in range(BASIN-1,INLET+1):
                assert (x,z) in wet and all(p.get(x,h,z)=='air' for h in range(5)),('sailing',x,z)
        assert go(p,(0,0,0),(0,-117))[-1]==p.markers['assembly'].stand
        assert go(p,(-7,0,96),(-66,96),(-66,109),(-63,109))[-1]==p.markers['shop_market'].stand
        assert go(p,(43,0,77),(48,77),(48,79),(50,79))[-1]==p.markers['launch_cradle'].stand
    else:
        assert not docks and (p.kind or max(z for _,z in wet)==79)
    assert max(distance.values()) <= 28
    return len(wet),coast,max(distance.values())


def growth(p):
    if not p.extensions:
        return
    for stage, role in ((1,'industry'),(2,'service')):
        extra = p.extensions[stage]
        assert 50 <= len(extra) <= 8192
        mark = p.markers[role+'_yard']
        for x,y,z in extra:
            assert 0 <= y-mark.stand[1] < 20 and floor(p.get(x,mark.stand[1]-1,z))
            assert (x,y,z) not in p.cells
        p.cells.update(extra)
        print('  extension',stage,len(extra),'blocks, accessible',access(p))
        lanes(p)
        x,y,z = mark.stand
        assert go(p,mark.stand,(x,z-16))[-1] == (x,y,z-16)
    supports(p)
    for extra in p.extensions.values():
        for q in extra:
            del p.cells[q]



def seams(p):
    """Cross a negative world chunk seam through the first bed. Restore every cell.

    Each turn has its own visitation order. In the last one, explicitly withhold
    the foot tile until the rest of the settlement has been checked.
    """
    _,_,h,_,a,b,*_ = p.beds[0]
    head = a,h+1,b
    facing = dict(k.split('=') for k in p.cells[head].split()[1:])['facing']
    dx,dz = STEP[facing]
    foot = a-dx,h+1,b-dz
    for turn in range(4):
        u,v = step(a,b,turn)
        sx,sz = step(dx,dz,turn)
        ox,oz = -4096-u-int(sx<0),-4112-v-int(sz<0)
        final_key = ((ox+u-sx)//16,(oz+v-sz)//16)
        assert ((ox+u)//16,(oz+v)//16) != final_key
        chunks = defaultdict(list)
        for (x,y,z),state in p.cells.items():
            i,j = step(x,z,turn)
            cx,lx = divmod(ox+i,16)
            cz,lz = divmod(oz+j,16)
            assert cx<0 and cz<0
            chunks[cx,cz].append((lx,y,lz,rotate(state,turn)))
        order = sorted(chunks,reverse=turn==1)
        if turn>1:
            Random(127+turn).shuffle(order)
        if turn==3:
            order.remove(final_key)
            order.append(final_key)
        missing = set(p.cells)
        for cx,cz in order:
            if turn==3 and (cx,cz)==final_key:
                assert head not in missing and foot in missing
            for lx,y,lz,state in chunks.pop((cx,cz)):
                x,z = step(cx*16+lx-ox,cz*16+lz-oz,-turn)
                pos = x,y,z
                missing.remove(pos)
                assert rotate(state,(-turn)%4)==p.cells[pos],(turn,pos,state)
        assert not missing


def packed(p):
    """Round-trip the public compiler's palette, points, tasks, compressed columns and outlet."""
    from pathlib import Path
    from tempfile import TemporaryDirectory
    import zlib
    from citypack import Writer, encode, joined, metadata
    from streetmaps import Reader
    with TemporaryDirectory(dir=Path(__file__).parent) as directory:
        folder = Path(directory)
        result = encode(p,folder)
        name = f'5-{p.kind}-{p.variant}'
        header = Reader((folder/(name+'.dki')).read_bytes())
        archive = (folder/(name+'.dks')).read_bytes()
        assert header.get('4sBBB')==(b'DKC1',5,p.kind,ord(p.variant)-64)
        palette = [header.text() for _ in range(header.size())]
        expected = Writer()
        metadata(expected,p)
        assert header.read(expected.tell()) == expected.getvalue()
        anchors = {}
        for _ in range(header.size()):
            x,y,z,index = header.get('3hH')
            anchors[x,y,z] = palette[index]
        x,h,z = p.markers['south'].stand
        assert sum((x+dx,h-1,z+dz) in anchors for dx,dz in ((0,0),*STEP.values()))==5
        for phase in (1,2):
            tasks = {}
            for _ in range(header.size()):
                x,y,z,index = header.get('3hH')
                tasks[x,y,z] = palette[index]
            assert tasks == p.extensions.get(phase,{})
        missing = set(p.cells)
        seam = set()
        for _ in range(header.size()):
            cx,cz,start,n = header.get('bbIH')
            tile = Reader(zlib.decompress(archive[start:start+n]))
            while tile.tell() < len(tile.getbuffer()):
                within,blend,length = tile.get('BBB')
                x,z = cx*16+(within&15),cz*16+(within>>4)
                assert max(abs(x),abs(z)) <= (303,39,30)[p.kind]
                for _ in range(length):
                    h,index = tile.get('bH')
                    if blend:
                        continue
                    if z>INLET:
                        assert not p.kind and p.variant=='A' and abs(x)<=7
                        seam.add((x,h,z))
                        assert palette[index]==p.get(x,h,INLET)
                    else:
                        q = x,h,z
                        missing.remove(q)
                        assert joined(p,x,h,z,p.cells[q]) == palette[index]
        assert not missing and not header.read()
        if not p.kind and p.variant=='A':
            assert seam == {(x,y,z) for z in range(293,304) for x in range(-7,8)
                            for y in range(-3,1 if abs(x)==7 else 0)}
        else:
            assert not seam
        print('  encoded',result['columns'],'columns,',result['tiles'],'tiles,',result['files'])


def charter():
    from charters import encode, production
    from frontier import POST_PHASES
    from hashlib import sha256
    old = BorderPlan(5)
    p = make(5,'border')
    assert old.beds==p.beds and old.posts==p.posts and old.cabin==p.cabin
    assert all(p.cells[q]==v and p.log[q]==old.log[q] for q,v in old.cells.items())
    check(p)
    work = production(old,p)
    # The DKF3 encoder checks the four negative-coordinate rotations and all job faces.
    data = encode(old,p)
    print('border',len(data),'bytes',sha256(data).hexdigest())
    for phase in range(1,7):
        cells = {q:v for q,v in p.cells.items() if p.log[q]<=phase}
        seen = reach(cells,(0,1,1))
        required = {(0,1,6 if phase==1 else 19 if phase<5 else 27)}
        if phase>=2:
            required.update(((0,1,4),(-3,1,0)))
        if phase>=3:
            required.add((3,1,0))
        for n,(_,x,y,z,bx,bz,jx,jz) in zip(p.cabin,p.beds):
            if n<=phase:
                required.add((x,y+1,z))
                for a,b in ((bx,bz),(jx,jz)):
                    assert any((a+dx,y+1,b+dz) in seen for dx,dz in STEP.values())
        for n,(_,x,y,z,u,v) in zip(POST_PHASES,p.posts):
            if n<=phase:
                required.update(((x,y+1,z),(u,y+1,v)))
        for m in work:
            if m.phase<=phase:
                x,_,z = m.at
                required.add({'crop':(-2,1,z),'log':(4,1,z),'quarry':(x,1,18)}[m.profile])
        for m in p.markers.values():
            assert (m.at in cells) == (m.phase<=phase)
            if m.phase<=phase:
                required.add(m.stand)
                assert cells.get((m.at[0],m.at[1]+1,m.at[2]),'air')=='air'
        # Check every added ground tile without assuming unbuilt grass or the later gate.
        for x,y,z in cells:
            if y==0 and (x,y,z) not in old.cells and clear(cells.get((x,1,z),'air')):
                required.add((x,1,z))
        assert not required-seen,('phase',phase,required-seen)
        print(' ',phase,len(cells),'blocks',len(seen),'feet',len(required),'checks')


def negative_controls(p):
    """Restore previous failure modes in memory. Each one has to be rejected."""
    for probe,q,state in (
            (waters,(0,4,40),'sandstone'),
            (waters,(-7,-1,96),None),
            (lanes,(-88,2,166),'sandstone'),
            (lanes,(-19,5,96),'lantern hanging=true'),
            (fixtures,(-63,2,110),'glass')):
        saved = p.cells.get(q)
        p.set(*q,state)
        try:
            probe(p)
        except AssertionError:
            pass
        else:
            raise AssertionError(('missed regression',q))
        finally:
            p.set(*q,saved)


def survey(kind, variant, binary=True):
    p = make(5,kind,variant)
    report = check(p)
    print(kind,variant,len(p.cells),'blocks',supports(p),'columns',access(p),'feet',report)
    lanes(p)
    fixtures(p)
    print('  water, edges, max swim',waters(p))
    print('  profiles',Counter(m.profile for m in p.markers.values() if m.kind=='loot'))
    counts = Counter(block(state) for state in p.cells.values())
    print('  light',sum(counts[k] for k in ('lantern','sea_lantern','shroomlight')),
          'beds',sum(n for k,n in counts.items() if k.endswith('_bed'))//2,
          'stairs',sum(n for k,n in counts.items() if k.endswith('_stairs')),
          'highest',max(y for _,y,_ in p.cells))
    routes(p)
    growth(p)
    if kind=='capital' and variant=='A':
        negative_controls(p)
    if binary:
        seams(p)
        packed(p)


if __name__ == '__main__':
    import argparse
    if not __debug__:
        raise RuntimeError('Run the geometry checks without -O')
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--quick',action='store_true',help='omit chunk and binary checks')
    parser.add_argument('--only',choices=['village','keep','A','B','border'])
    options = parser.parse_args()
    for tag in ('village','keep','A','B','border'):
        if options.only and options.only != tag:
            continue
        if tag == 'border':
            charter()
        elif tag in ('A','B'):
            survey('capital',tag,not options.quick)
        else:
            survey(tag,'A',not options.quick)
