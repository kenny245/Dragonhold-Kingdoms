"""Write continuous, local-coordinate walking traces for the isolated client.

From source:
  python -B tests/visits/routes.py 3 capital A
  python -B tests/visits/routes.py 3 capital B grain --no-jumps
"""
from collections import Counter, defaultdict
from functools import lru_cache
from hashlib import sha256
from heapq import heappop, heappush
from itertools import count
from pathlib import Path
from io import BytesIO
from types import SimpleNamespace
from zipfile import ZipFile
import struct
import zlib
import argparse
import re
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1] / 'art'))
from citycheck import block, building_clearance, clear, floor, STEP
from cityplan import make


@lru_cache(None)
def facing(state):
    props = dict(p.split('=') for p in state.split()[1:])
    return STEP.get(props.get('facing'))


@lru_cache(None)
def stairs(state):
    return block(state).endswith('_stairs') and 'half=top' not in state


@lru_cache(None)
def half(state):
    return block(state).endswith('_slab') and 'type=top' not in state and 'type=double' not in state


@lru_cache(None)
def surface(state):
    if not floor(state):
        return False
    b = block(state)
    return not (b.startswith('potted_') or b in {
        'cake', 'scaffolding', 'stonecutter', 'anvil', 'chipped_anvil', 'damaged_anvil',
        'bell', 'grindstone', 'comparator', 'repeater', 'cobweb', 'pointed_dripstone'})


def moves(cells, pos, allow_jump):
    x, y, z = pos
    here = cells.get(pos, 'air')
    current = cells.get((x,y-1,z), 'air')
    if block(here) == 'ladder':
        for inc in (-1,1):
            below = cells.get((x,y+inc-1,z), 'air')
            target = cells.get((x,y+inc,z), 'air')
            above = cells.get((x,y+inc+1,z), 'air')
            if clear(above) and (block(target) == 'ladder' or inc > 0 and
                                 block(below) == 'ladder' and clear(target)):
                yield (x,y+inc,z), ('UP' if inc == 1 else 'DOWN'), 16
    for dx, dz in STEP.values():
        a, b = x+dx, z+dz
        foot = cells.get((a,y,b), 'air')
        head = cells.get((a,y+1,b), 'air')
        if not clear(head):
            continue
        support = cells.get((a,y-1,b), 'air')
        if not clear(foot):
            if not (surface(foot) and clear(cells.get((x,y+2,z), 'air')) and
                    clear(cells.get((a,y+2,b), 'air'))):
                continue
            if half(foot) or stairs(foot) and facing(foot) == (dx,dz):
                yield (a,y+1,b), 'STEP', 12
            elif allow_jump and clear(cells.get((x,y+3,z), 'air')):
                yield (a,y+1,b), 'JUMP', 38
        elif surface(support) or block(foot) == 'ladder':
            if block(foot).endswith('_door'):
                if facing(foot) not in ((dx,dz), (-dx,-dz)):
                    continue
                yield (a,y,b), 'FLAT', 14
            else:
                yield (a,y,b), 'FLAT', 10
        elif clear(support) and surface(cells.get((a,y-2,b), 'air')):
            if half(current) or stairs(current) and facing(current) == (-dx,-dz):
                yield (a,y-1,b), 'STEP', 12
            elif allow_jump:
                yield (a,y-1,b), 'DROP', 20


def leg(cells, start, end, allow_jump, reserved):
    # Tie-break toward the goal, then the heading, to avoid sawtooth routes in plazas.
    order = count()
    queue = [(0, 0, next(order), 0, start)]
    previous = {start: None}
    action = {start: 'START'}
    cost = {start: 0}
    gx, gy, gz = end
    while queue:
        _, _, _, taken, pos = heappop(queue)
        if taken != cost[pos]:
            continue
        if end == pos:
            result = []
            while previous[pos] is not None:
                result.append((pos, action[pos]))
                pos = previous[pos]
            return result[::-1]
        prev = previous[pos]
        for q, how, effort in moves(cells, pos, allow_jump):
            if q in reserved:
                continue
            x, y, z = q
            if prev and (prev[0]+x != 2*pos[0] or prev[2]+z != 2*pos[2]):
                effort += 2
            new = taken+effort
            if cost.get(q, new+1) <= new:
                continue
            cost[q], previous[q], action[q] = new, pos, how
            estimate = 10*max(abs(x-gx)+abs(z-gz), abs(y-gy))
            heappush(queue, (new+estimate, estimate, next(order), new, q))
    return None


def describe(cells, pos):
    x, y, z = pos
    return [cells.get((x,b,z), 'air') for b in range(y-1, y+2)]


def trace(plan, name, no_jumps):
    points = plan.routes[name]
    plots = plan.additions if hasattr(plan,'additions') else (e.items() for e in plan.extensions.values())
    reserved = building_clearance(task for plot in plots for task in plot)
    labels = defaultdict(list)
    for m in plan.markers.values():
        if m.phase == 0:
            labels[m.stand].append(m.id)
    result = [(points[0], 'START', 0)]
    for i, (a,b) in enumerate(zip(points,points[1:]), 1):
        part = leg(plan.cells, a, b, False, reserved)
        if part is None and not no_jumps:
            part = leg(plan.cells, a, b, True, reserved)
        if part is None:
            raise ValueError((name,'unroutable leg',i,a,b,describe(plan.cells,a),describe(plan.cells,b)))
        if not part:
            continue
        result.extend((q,how,i if q == b else -1) for q, how in part)
    rows = []
    for pos, action, index in result:
        support, foot, head = describe(plan.cells,pos)
        if not (clear(foot) and clear(head)) or not (floor(support) or block(foot)=='ladder' or
                                                       block(support)=='ladder'):
            raise ValueError((name,'blocked cell',pos,(support,foot,head)))
        features = []
        if block(foot).endswith('_door'):
            features.append('door')
        if block(foot) == 'ladder' or block(support) == 'ladder':
            features.append('ladder')
        if stairs(support):
            features.append('stairs')
        if half(support):
            features.append('slab')
        if block(foot).endswith('_carpet'):
            features.append('carpet')
        rows.append((*pos,action,','.join(features) or '-',index,','.join(labels[pos]) or '-'))
    return rows


def emit(plan, h, kind, variant, name, out, no_jumps):
    if not re.fullmatch('[a-zA-Z0-9_]+',name):
        raise ValueError(name)
    rows = trace(plan,name,no_jumps)
    body = ''.join('\t'.join(map(str, row))+'\n' for row in rows)
    digest = sha256(body.encode()).hexdigest()
    meta = f'#WALK1\t{h}\t{kind}\t{variant}\t{name}\t{digest}\n'
    out.mkdir(parents=True,exist_ok=True)
    dst = out / f'{h}_{kind}_{variant}_{name}.tsv'
    dst.write_bytes((meta+body).encode())
    rise = sum(max(0,b[1]-a[1]) for a,b in zip(rows,rows[1:]))
    flags = Counter(word for row in rows for word in row[4].split(',') if word!='-')
    print(dst.name,rows[0][:3],'->',rows[-1][:3],len(rows)-1,'steps',rise,'rise',
          dict(Counter(q[3] for q in rows)),dict(flags),digest[:12],flush=True)


def packed_plan(path, house, kind, variant):
    """Read the exact DKC1 trace and split blocks used by the candidate jar."""
    type_no = ('capital','village','keep').index(kind)
    stem = f'{house}-{type_no}-{variant}'
    if path.is_dir():
        index = (path/(stem+'.dki')).read_bytes()
        data = (path/(stem+'.dks')).read_bytes()
    else:
        with ZipFile(path) as jar:
            root = 'realm/kingdoms/cities/'+stem
            index, data = (jar.read(root+suffix) for suffix in ('.dki','.dks'))
    stream = BytesIO(index)
    def read(fmt):
        row=struct.Struct('>'+fmt)
        return row.unpack(stream.read(row.size))
    def text():
        return stream.read(read('H')[0]).decode('ascii')
    if read('4sBBB') != (b'DKC1',house,type_no,ord(variant)-64):
        raise ValueError(('wrong DKC1 asset',stem))
    palette = [text() for _ in range(read('H')[0])]
    markers = {}
    for _ in range(read('H')[0]):
        m, key, profile, district = text(),text(),text(),text()
        if key in markers:raise ValueError(('duplicate marker',stem,key))
        values = read('6hB')
        markers[key] = SimpleNamespace(kind=m, id=key, at=values[:3], profile=profile, district=district, stand=values[3:6], phase=values[6])
    beds=[(text(),*read('7h')) for _ in range(read('B')[0])]
    patrols=[read('B5h') for _ in range(read('B')[0])]
    routes = {}
    for _ in range(read('B')[0]):
        name=text()
        routes[name]=[read('3h') for _ in range(read('H')[0])]
    stream.seek(8*read('H')[0],1)  # current street anchors
    additions=[]
    for _ in range(2):
        work=[]
        for _ in range(read('H')[0]):
            x,y,z,state=read('3hH')
            work.append(((x,y,z),palette[state]))
        additions.append(work)
    tiles = [read('bbIH') for _ in range(read('H')[0])]
    if stream.read(1):
        raise ValueError(('trailing point data',stem))
    cells={}
    for cx,cz,offset,size in tiles:
        raw=zlib.decompress(data[offset:offset+size])
        n=0
        while n<len(raw):
            lane,margin,height=raw[n:n+3]
            n+=3
            if margin:  # the blend outside the actual prebuilt area varies with terrain
                n+=3*height
                continue
            x,z=16*cx+(lane&15),16*cz+(lane>>4)
            for _ in range(height):
                y,state=struct.unpack_from('>bH',raw,n)
                n+=3
                if (x,y,z) in cells:
                    raise ValueError(('overlapping cells',stem,x,y,z))
                cells[x,y,z]=palette[state]
        if n!=len(raw):
            raise ValueError(('misaligned split',stem,cx,cz))
    print('packed',stem,len(cells),'cells',len(tiles),'tiles',
          'dki='+sha256(index).hexdigest()[:12], 'dks='+sha256(data).hexdigest()[:12])
    return SimpleNamespace(cells=cells,markers=markers,routes=routes,beds=beds,patrols=patrols,
                           yards=list(map(len,additions)),additions=additions,panels=len(tiles))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('house',type=int,choices=range(1,8))
    parser.add_argument('kind',choices=('capital','village','keep'))
    parser.add_argument('variant')
    parser.add_argument('route',nargs='?')
    parser.add_argument('--no-jumps',action='store_true')
    parser.add_argument('--packed',type=Path,help='candidate .jar or resource folder containing .dki + .dks')
    parser.add_argument('--out',type=Path,default=HERE.parents[1]/'.build/visits/routes')
    args = parser.parse_args()
    plan = (packed_plan(args.packed,args.house,args.kind,args.variant) if args.packed else
            make(args.house,args.kind,args.variant))
    if not plan.routes:
        parser.error('no named walking routes for this plan')
    for name in [args.route] if args.route else sorted(plan.routes):
        if name not in plan.routes:
            parser.error(f'unknown route {name}. options: {list(plan.routes)}')
        emit(plan,args.house,args.kind,args.variant,name,args.out,args.no_jumps)


if __name__ == '__main__':
    main()
