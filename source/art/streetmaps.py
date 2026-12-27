"""Render district plates and a small pedestrian network from the packed cities.

Run after citypack.py. Reads DKC1 and DHK1 local coordinates. No game, world or
image dependencies. No player knowledge or game state is baked into a map.
"""
import argparse
import json
from functools import lru_cache
from heapq import heappush, heappop
from io import BytesIO
import struct
import zlib

from citycheck import STEP, block, building_clearance, clear, floor
from livery import ART, DATA

PUBLIC = {'gate', 'court', 'shop', 'landmark', 'relief', 'delivery', 'dock', 'extension'}
CITIES = DATA/'cities'
FOLDER = ART/'gui'/'streets'
ROADS = DATA/'streets'


class Reader(BytesIO):
    def get(self, fmt):
        return struct.unpack('>'+fmt, self.read(struct.calcsize('>'+fmt)))

    def size(self):
        return self.get('H')[0]

    def text(self):
        return self.read(self.size()).decode('ascii')


class Sheet:
    """Read the same block columns as TownFeature. Omit feathered edges."""
    def __init__(self, key):
        source = Reader((CITIES/(key+'.dki')).read_bytes())
        magic, h, kind, variant = source.get('4sBBB')
        assert magic == b'DKC1' and key == f'{h}-{kind}-{chr(64+variant)}'
        self.key, self.house, self.kind, self.variant = key, h, kind, variant
        self.radius = (303, 39, 30)[kind]
        palette = [source.text() for _ in range(source.size())]
        stops = {}
        restricted = set()
        self.protected = set()
        for _ in range(source.size()):
            role, name, profile, district = [source.text() for _ in range(4)]
            at, feet = source.get('hhh'), source.get('hhh')
            self.protected.update((at, feet))
            if role in {'door','gate'}:
                self.protected.update((feet[0]+dx,feet[1],feet[2]+dz) for dx,dz in STEP.values())
            if source.get('B')[0] and role!='extension':
                continue
            if role in PUBLIC:
                stops[name] = role, profile, district, feet
            if role == 'loot':
                restricted.update((at, feet))
        self.gate = stops['south'][-1]
        self.stops = stops
        self.restricted = restricted
        for _ in range(source.get('B')[0]):
            source.text()
            x,y,z,bx,bz,jx,jz = source.get('7h')
            self.protected.update(((x,y+1,z),(bx,y+1,bz),(jx,y+1,jz)))
        for _ in range(source.get('B')[0]):
            _,x,y,z,tx,tz = source.get('B5h')
            self.protected.update(((x,y+1,z),(tx,y+1,tz)))
        self.walks = []
        for _ in range(source.get('B')[0]):
            source.text()
            nodes = [source.get('hhh') for _ in range(source.size())]
            self.walks.append([v for v in nodes if v not in restricted])
        source.read(8*source.size())  # anchors
        # A single map must work before, during and after both building jobs.
        # Keep the original ground. Future stairs cannot support a traveller yet.
        for _ in range(2):
            work = (source.get('hhhH') for _ in range(source.size()))
            restricted.update(building_clearance(((x,y,z),palette[i]) for x,y,z,i in work))
        archive = (CITIES/(key+'.dks')).read_bytes()
        self.cells = cells = {}
        for _ in range(source.size()):
            cx, cz, offset, n = source.get('bbIH')
            tile = Reader(zlib.decompress(archive[offset:offset+n]))
            while tile.tell() < len(tile.getbuffer()):
                column, blend, count = tile.get('BBB')
                x, z = cx*16+(column & 15), cz*16+(column >> 4)
                if blend:
                    tile.read(3*count)
                    continue
                for _ in range(count):
                    y, index = tile.get('bH')
                    cells[x, y, z] = palette[index]
        assert not source.read()


class Legacy:
    """Original occupational blocks have a standing position in each DK record.
    Never mark the bed, containers, patrol destinations or individual villagers.
    """
    def __init__(self, key):
        h, kind = map(int, key.split('-')[:2])
        source = Reader((DATA/'plans'/f'{h}_{kind}.dk').read_bytes())
        magic, self.radius, posts = source.get('4sBB')
        if magic != b'DHK1':
            raise ValueError(key)
        self.key, self.house, self.kind, self.variant = key, h, kind, 0
        source.read(6*posts)
        self.gate = (0,1,34 if h>7 else (47,30,21)[kind])
        self.stops = {'south': ('gate','cart','approach',self.gate)}
        self.walks, self.restricted = [], set()
        for i in range(source.get('B')[0]):
            source.text()
            x, floor_y, z, _, _, job_x, job_z = source.get('7b')
            feet = (x,floor_y+1,z)
            if (job_x-x)**2+(job_z-z)**2>25:
                raise ValueError((key, i, 'workstation outside reach'))
            self.stops[str(i+1)] = ('shop','counter','workstation',feet)
        palette = [source.text() for _ in range(source.size())]
        self.cells = {}
        for _ in range(source.get('I')[0]):
            x,z,margin,count = source.get('bbBB')
            for _ in range(count):
                y,v = source.get('BH')
                if not margin:
                    self.cells[x,y,z] = palette[v]
        if source.read():
            raise ValueError(key+' trailing data')


@lru_cache(None)
def rising(state):
    if '_stairs ' in state and 'half=top' not in state:
        return STEP[dict(p.split('=') for p in state.split()[1:]).get('facing', 'north')]


def exits(sheet, point):
    """Flat surfaces and stairs in both directions. Exclude reward positions."""
    x, y, z = point
    state = sheet.cells.get
    here = rising(state((x, y-1, z), 'air'))
    for dx, dz in STEP.values():
        a, b = x+dx, z+dz
        if not clear(state((a, y+1, b), 'air')):
            continue
        level = state((a, y, b), 'air')
        if not clear(level):
            if (rising(level) != (dx, dz) or not clear(state((x, y+2, z), 'air'))
                    or not clear(state((a, y+2, b), 'air'))):
                continue
            pos = a, y+1, b
        elif floor(state((a, y-1, b), 'air')):
            pos = a, y, b
        elif (here == (-dx, -dz) and clear(state((a, y-1, b), 'air'))
              and floor(state((a, y-2, b), 'air'))):
            pos = a, y-1, b
        else:
            continue
        if pos not in sheet.restricted:
            yield pos


def distance(a, b):
    return max(abs(a[1]-b[1]), abs(a[0]-b[0])+abs(a[2]-b[2]))


def street(sheet, origin, target):
    queue = [(0, 0, 0, origin)]
    previous = {origin: None}
    best = {origin: 0}
    while queue:
        _, _, length, q = heappop(queue)
        if q == target:
            while q is not None:
                yield q
                q = previous[q]
            return
        if length != best[q]:
            continue
        for nxt in exits(sheet, q):
            if best.get(nxt, length+2) <= length+1:
                continue
            best[nxt] = length+1
            previous[nxt] = q
            left = distance(nxt, target)
            heappush(queue, (length+1+left, left, length+1, nxt))
    raise ValueError((sheet.key, 'public route blocked', origin, target))


def network(sheet):
    """Preserve the public circuit and useful shortcuts, never private tour nodes."""
    sites = sorted({stop[-1] for stop in sheet.stops.values()})
    if not sheet.restricted.isdisjoint(sites):
        raise ValueError((sheet.key, 'public destination obstructed or private'))
    links = {tuple(sorted((sheet.gate, v))) for v in sites if v != sheet.gate}
    for a in sites:
        for b in sorted(sites, key=lambda v: distance(a, v))[1:4]:
            links.add(tuple(sorted((a, b))))
    for walk in sheet.walks:
        # Never copy an authored path whole. Some lead to private rooms.
        points = [v for v in walk if v in sites]
        links.update(tuple(sorted(edge)) for edge in zip(points, points[1:]))
    nodes = set(sites)
    for a, b in sorted(links):
        nodes.update(street(sheet, a, b))
    assert nodes.isdisjoint(sheet.restricted)
    ids = {point: i for i, point in enumerate(sorted(nodes))}
    arcs = {(i, ids[b]) for a, i in ids.items() for b in exits(sheet, a) if b in ids}
    assert all((b,a) in arcs for a,b in arcs)
    edges = sorted((a,b) for a,b in arcs if a < b)
    if not 0 < len(nodes) <= 16384 or len(edges) > 32768:
        raise ValueError((sheet.key, 'street budget', len(nodes), len(edges)))
    packed = BytesIO()
    packed.write(struct.pack('>4sBBBHH', b'DKR1', sheet.house, sheet.kind, sheet.variant, len(ids), len(edges)))
    for point in ids:
        packed.write(struct.pack('>hhh', *point))
    for edge in edges:
        packed.write(struct.pack('>HH', *edge))
    return packed.getvalue(), nodes


# Palettes for the low eaves, steep roof ridges and copper-rich workshops.
ROOFS = [(0, 0, 0), (64, 93, 116), (98, 80, 123), (170, 75, 44),
         (72, 105, 73), (54, 127, 123), (175, 84, 54), (66, 68, 74),
         (79, 124, 128), (179, 92, 58), (114, 61, 54)]


@lru_cache(None)
def colour(name, h, raised):
    if name == 'water':
        return 74, 151, 172
    if name in {'farmland', 'wheat', 'hay_block', 'carrots', 'potatoes'}:
        return 219, 174, 65
    if name.endswith('_leaves') or 'azalea' in name:
        return 78, 118, 73
    if name in {'grass_block', 'podzol', 'moss_block', 'fern', 'grass'}:
        return 155, 168, 104
    if 'copper' in name or name in {'bricks', 'terracotta'}:
        return 193, 109, 65
    if name.endswith('_wool') or 'stained_glass' in name:
        return 223, 161, 64
    if name.endswith(('_fence', '_wall', '_log', '_wood')):
        return 101, 75, 58
    if raised:
        if 'sandstone' in name or 'calcite' in name:
            return 208, 167, 112
        if name in {'stone','andesite','tuff','cobblestone','deepslate'}:
            return 128, 120, 107
        if name.endswith(('_slab', '_stairs', '_tiles', '_planks')) or 'blackstone' in name:
            return ROOFS[h]
        return 137, 100, 75
    if name in {'coarse_dirt', 'dirt_path', 'gravel', 'dirt', 'mud'}:
        return 184, 149, 95
    if name in {'stone', 'andesite', 'tuff', 'deepslate'}:
        return 152, 141, 123
    if name.endswith('_planks'):
        return 191, 152, 96
    return 219, 195, 149


def chunk(tag, body):
    return struct.pack('>I', len(body))+tag+body+struct.pack('>I', zlib.crc32(tag+body))


def roofscape(sheet, nodes):
    """View from above, one block to a pixel. Keep unplanned ground transparent."""
    top, base = {}, {}
    for (x, y, z), state in sheet.cells.items():
        k = x, z
        name = block(state)
        if (name in {'chest', 'trapped_chest', 'barrel', 'air', 'cave_air', 'lantern', 'chain',
                     'soul_lantern', 'torch', 'fire', 'soul_fire', 'ladder'}
                or name.endswith(('_sign', '_banner', '_button', '_trapdoor'))):
            continue
        base[k] = min(y, base.get(k, y))
        if k not in top or y > top[k][0]:
            top[k] = y, name
    streets = set()
    for x, y, z in nodes:
        for a, b in ((x, z), (x-1, z), (x+1, z), (x, z-1), (x, z+1)):
            if abs(top.get((a, b), (-1000,))[0]-y+1) <= 1:
                streets.add((a,b))
    r = sheet.radius
    size = 2*r+1
    stride = 1+size*4
    bitmap = bytearray(size*stride)
    for (x,z), (y,name) in top.items():
        if abs(x) > r or abs(z) > r:
            raise ValueError((sheet.key, x, z))
        if (x,z) in streets:
            hue = 252, 224, 163
        else:
            hue = colour(name, sheet.house, y > base[x,z]+3)
        # Oblique sun from the north-west makes ridges and terraces legible.
        a = top.get((x-1,z),(y,))[0]
        b = top.get((x,z-1),(y,))[0]
        c = top.get((x+1,z),(y,))[0]
        d = top.get((x,z+1),(y,))[0]
        tilt = max(-3, min(3, c+d-a-b))
        shade = tilt*9 + max(-5,min(10,y//4))
        if y+2 < max(a,b):
            shade -= 21
        if y > min(c,d)+3:
            shade -= 14
        if name in {'water', 'farmland', 'wheat'}:
            shade += 9 if (x+z//4)%3 == 0 else -5
        off = (z+r)*stride+1+(x+r)*4
        bitmap[off:off+4] = bytes([*(max(0, min(255, n+shade)) for n in hue), 255])
    header = struct.pack('>IIBBBBB', size, size, 8, 6, 0, 0, 0)
    return (b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR', header)+chunk(b'IDAT', zlib.compress(bitmap, 9))
            +chunk(b'IEND', b''))


def compile_sheet(key, check):
    p = Legacy(key) if key.endswith('-L') else Sheet(key)
    graph, nodes = network(p)
    art = roofscape(p, nodes)
    for target, binary in ((ROADS/(key+'.dkr'), graph), (FOLDER/(key.lower()+'.png'), art)):
        if check:
            if target.read_bytes() != binary:
                raise ValueError('Stale map '+str(target))
        else:
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(binary)
    print(key, len(p.stops), 'public stops', len(nodes), 'walkable positions', len(art), 'png bytes', flush=True)


def depot_positions(sheet):
    # Work in template coordinates so rotations and palette changes cannot
    # introduce a collision. Keep every candidate inside the old 4-block
    # ownership check. Never turn a path, door or working place into a depot.
    graph=Reader((ROADS/(sheet.key+'.dkr')).read_bytes())
    magic,h,t,v,n,_=graph.get('4sBBBHH')
    assert (magic,h,t,v)==(b'DKR1',sheet.house,sheet.kind,sheet.variant)
    roads={graph.get('hhh') for _ in range(n)}
    omit=sheet.restricted | sheet.protected | roads
    def available(q):
        x,y,z=q
        base=sheet.cells.get((x,y-1,z),'air')
        return (q not in omit and floor(base) and
                not block(base).endswith(('_stairs','_slab','_leaves','dirt_path')) and
                all(sheet.cells.get((x,j,z),'air')=='air' for j in (y,y+1)))
    for name,(role,_,_,at) in sheet.stops.items():
        if role!='delivery':
            continue
        x,y,z=at
        spots=[]
        for i in range(x-3,x+4):
            for j in range(z-3,z+4):
                q=(i,y,j)
                d=(i-x)**2+(j-z)**2
                if not 4<=d<16 or not available(q):
                    continue
                # A carrier can stand on an existing route, or take one
                # clear step off it in a recessed yard.
                ways=[]
                for dx,dz in STEP.values():
                    side=(i+dx,y,j+dz)
                    if side in roads:
                        ways.append(0)
                    elif available(side) and (i+2*dx,y,j+2*dz) in roads:
                        ways.append(1)
                if ways:
                    spots.append((min(ways),d,q))
        if not spots:
            raise ValueError(f'{sheet.key}/{name} needs a safe loading bay')
        yield sheet.key+'/'+name,[q for _,_,q in sorted(spots)[:4]]


def crop_index(check):
    # One signed footprint per 16x16 template tile. These bounds locate
    # potential growing areas only. Live farmland is verified in the world.
    records = {}
    bays = {}
    names = [p.stem.replace('_','-')+'-L' for p in sorted((DATA/'plans').glob('*.dk'))]
    names.extend((CITIES/'index.txt').read_text(encoding='ascii').splitlines())
    for key in names:
        if not 1 <= int(key.split('-')[0]) <= 7:
            continue
        sheet = Legacy(key) if key.endswith('-L') else Sheet(key)
        if isinstance(sheet, Sheet):
            bays.update(depot_positions(sheet))
        tiles = {}
        for (x,y,z),state in sheet.cells.items():
            if block(state) not in {'wheat','potatoes','carrots','beetroots'}:
                continue
            k = x>>4,z>>4
            a,b,c,d = tiles.get(k,(x,z,x,z))
            tiles[k] = min(a,x),min(b,z),max(c,x),max(d,z)
        records[key] = [tiles[k] for k in sorted(tiles)]
        del sheet
    target = DATA/'depot_sites.json'
    if check:
        if json.loads(target.read_bytes()) != json.loads(json.dumps(bays)):
            raise ValueError('Stale depot sites. Run python -B art/streetmaps.py --crop-index')
    else:
        target.write_text('{\n'+',\n'.join('  '+json.dumps(k)+': '+json.dumps(v,separators=(',',':'))
                          for k,v in sorted(bays.items()))+'\n}\n',encoding='ascii',newline='\n')
    print('Verified side access for',len(bays),'delivery markers')
    target = DATA/'crop_tiles.json'
    raw = ('{\n'+',\n'.join('  '+json.dumps(k)+': '+json.dumps(v,separators=(',',':'))
                            for k,v in sorted(records.items()))+'\n}\n').encode('ascii')
    if check:
        if json.loads(target.read_bytes()) != json.loads(raw):
            raise ValueError('Stale farm index. Run python -B art/streetmaps.py --crop-index')
    else:
        target.write_bytes(raw)
    print('Verified crop footprints for',len(records),'plans,',sum(map(len,records.values())),'tiles')


if __name__ == '__main__':
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument('houses', type=int, nargs='*')
    args.add_argument('--check', action='store_true')
    args.add_argument('--legacy-only', action='store_true')
    args.add_argument('--crop-index',action='store_true',help='Update farm and depot indexes for all shipped plans')
    opts = args.parse_args()
    if opts.crop_index:
        crop_index(opts.check)
        raise SystemExit(0)
    names = [path.stem.replace('_','-')+'-L' for path in sorted((DATA/'plans').glob('*.dk'))]
    if not opts.legacy_only:
        names.extend((CITIES/'index.txt').read_text(encoding='ascii').splitlines())
    for item in names:
        if not opts.houses or int(item.split('-')[0]) in opts.houses:
            compile_sheet(item, opts.check)
