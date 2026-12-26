"""Compile authored districts into an immutable index and independently deflated 16x16 slices.
Run from source with python -B art/citypack.py [country ...]. No image libraries are needed.
"""
from collections import defaultdict
from functools import lru_cache
from io import BytesIO
from pathlib import Path
import argparse
import hashlib
import json
import struct
import zlib

from cityplan import make, KINDS, NATIONS
from citycheck import check, block, floor
from livery import DATA


class Writer(BytesIO):
    def put(self,fmt,*values):
        self.write(struct.pack('>'+fmt,*values))

    def text(self,value):
        raw=value.encode('ascii')
        self.put('H',len(raw))
        self.write(raw)


@lru_cache(None)
def connectable(name):
    return name.endswith(('_planks','_log','_wood','_bricks','_wool','_terracotta','_concrete')) or name in {
        'bricks','stone','polished_andesite','cobblestone','smooth_sandstone','sandstone','calcite','quartz_block'}


def joined(p,x,y,z,state):
    # Decoration suppresses neighbour updates. Resolve rails and lattice panels in
    # local space, even if the other end belongs to a different generated chunk.
    name=block(state)
    if name.endswith('_fence'):
        suffix='_fence'
    elif name.endswith('_pane') or name=='iron_bars':
        suffix='_pane'
    elif name.endswith('_wall'):
        suffix='_wall'
    else:
        return state
    for dx,dz,direction in ((1,0,'east'),(-1,0,'west'),(0,1,'south'),(0,-1,'north')):
        if ' '+direction+'=' in state:
            continue
        near=block(p.get(x+dx,y,z+dz))
        if near==name or near.endswith(suffix) or connectable(near):
            state+=' '+direction+('=low' if suffix=='_wall' else '=true')
    return state


def metadata(out,p):
    out.put('H',len(p.markers))
    for m in p.markers.values():
        for s in (m.kind,m.id,m.profile,m.district):
            out.text(s)
        out.put('6hB',*m.at,*m.stand,m.phase)
    out.put('B',len(p.beds))
    for job,*coords in p.beds:
        out.text(job)
        out.put('7h',*coords)
    out.put('B',len(p.posts))
    for post in p.posts:
        out.put('B5h',*post)
    out.put('B',len(p.routes))
    for name,points in p.routes.items():
        out.text(name)
        out.put('H',len(points))
        for xyz in points:
            out.put('3h',*xyz)


def apron(columns,r,stone):
    """Create a short ground-only blend. Interior overpasses retain their low road."""
    ring={pos:col[0][0] for pos,col in columns.items()}
    for n in range(1,12):
        next_ring={}
        for (x,z),y in ring.items():
            for pos in ((x-1,z),(x+1,z),(x,z-1),(x,z+1)):
                if pos in columns or max(abs(pos[0]),abs(pos[1]))>r:
                    continue
                next_ring[pos]=min(y,next_ring.get(pos,y))
        for pos,y in next_ring.items():
            columns[pos]=[(y,stone,n*8)]
        ring=next_ring


def outlet(p,columns):
    """Only the authored, open water gate continues through the apron."""
    mouths=[m for m in p.markers.values() if m.kind=='dock' and m.profile=='inlet']
    if not mouths:
        if p.h==5 and p.variant=='A':
            raise ValueError('Open harbour needs an inlet')
        return
    if p.h!=5 or p.variant!='A' or len(mouths)!=1 or mouths[0].at!=(0,-1,292):
        raise ValueError(('unexpected inlet', mouths))
    basins=[m for m in p.markers.values() if m.kind=='dock' and m.profile=='basin']
    if len(basins)!=1 or basins[0].at!=(0,-1,2):
        raise ValueError(('harbour needs its landing',basins))
    for x in range(-3,4):
        for z in range(1,293):
            if any(p.cells.get((x,y,z))!='water' for y in (-2,-1)) or any(
                    (x,y,z) in p.cells for y in range(5)):
                raise ValueError(('blocked waterway',x,z))
    for x in range(-7,8):
        edge=columns[x,292]
        if (not edge or abs(x)<7 and edge[-2:]!=[(-2,'water',0),(-1,'water',0)] or
                abs(x)==7 and (edge[-1][0]!=0 or not floor(edge[-1][1]))):
            raise ValueError(('broken bank or channel',x,edge))
        for z in range(293,304):
            columns[x,z]=edge


def encode(p,folder):
    counts=check(p)
    states=set()
    columns=defaultdict(list)
    numbered=sorted(p.cells.items())
    for (x,y,z),v in numbered:
        state=joined(p,x,y,z,v)
        columns[x,z].append((y,state,0))
        states.add(state)
    del numbered
    if p.kind==0:
        outlet(p,columns)
        ground='stone' if p.h==7 else 'sandstone' if p.h in (5,6) and p.variant=='A' else 'grass_block'
        states.add(ground)
        apron(columns,303,ground)
    elif p.variant=='B':
        states.add(p.terrain)
        apron(columns,p.r+1,p.terrain)
    for extra in p.extensions.values():
        states.update(extra.values())
    palette={value:n for n,value in enumerate(sorted(states))}
    out=Writer()
    out.put('4sBBBH',b'DKC1',p.h,p.kind,ord(p.variant)-64,len(palette))
    for state in palette:
        out.text(state)
    metadata(out,p)
    # Use small architectural samples close to actual entrances, not a
    # centre-of-town radius. They can be inspected without loading a tile.
    anchors={}
    for marker in p.markers.values():
        if marker.phase or marker.kind not in ('gate','court','landmark','shop','door','road','dock','home'):
            continue
        x,y,z=marker.stand
        for a,b in ((0,0),(-1,0),(1,0),(0,-1),(0,1)):
            pos=(x+a,y-1,z+b)
            state=p.cells.get(pos)
            if state and floor(state) and state not in ('grass_block','stone','dirt','sand','gravel','water'):
                anchors[pos]=palette[joined(p,*pos,state)]
    out.put('H',len(anchors))
    for pos,state in sorted(anchors.items()):
        out.put('3hH',*pos,state)
    for n in (1,2):
        tasks=p.extensions.get(n,{})
        out.put('H',len(tasks))
        for (x,y,z),v in sorted(tasks.items(),key=lambda ent:(ent[0][1],ent[0][2],ent[0][0])):
            out.put('3hH',x,y,z,palette[v])
    parts=defaultdict(Writer)
    for (x,z),values in sorted(columns.items()):
        tile=parts[x>>4,z>>4]
        tile.put('BBB',(x&15)|((z&15)<<4),values[0][2],len(values))
        for y,state,_ in values:
            tile.put('bH',y,palette[state])
    prefix=f'{p.h}-{p.kind}-{p.variant}'
    out.put('H',len(parts))
    packed=Writer()
    for (cx,cz),part in sorted(parts.items()):
        data=zlib.compress(part.getvalue(),level=9)
        out.put('bbIH',cx,cz,packed.tell(),len(data))
        packed.write(data)
    files={}
    for ext,binary in [('dki',out),('dks',packed)]:
        target=folder/(prefix+'.'+ext)
        target.write_bytes(binary.getvalue())
        files[target.name]=hashlib.sha256(binary.getvalue()).hexdigest()
    result=dict(house=p.h,site=KINDS[p.kind],variant=p.variant,blocks=len(p.cells),columns=len(columns),
                tiles=len(parts),states=len(palette),markers=dict(sorted(counts.items())),files=files)
    print(prefix,len(p.cells),'blocks',len(parts),'slices',packed.tell(),'bytes',dict(counts),flush=True)
    return result


def catalogue(folder):
    records=[]
    for path in sorted(folder.glob('*.dki')):
        if not path.with_suffix('.dks').is_file():
            raise ValueError('Missing piece archive '+str(path))
        records.append(path.stem)
    (folder/'index.txt').write_bytes(('\n'.join(records)+'\n').encode('ascii'))


if __name__=='__main__':
    args=argparse.ArgumentParser(description=__doc__)
    args.add_argument('houses',nargs='*',type=int)
    args.add_argument('--output',type=Path,default=DATA/'cities')
    args.add_argument('--only',choices=KINDS)
    opts=args.parse_args()
    opts.output.mkdir(exist_ok=True,parents=True)
    for h in sorted(opts.houses or NATIONS):
        result=[]
        for kind in KINDS:
            if opts.only and opts.only!=kind:
                continue
            variants=('ABC' if h==7 else 'AB') if kind=='capital' else 'AB'
            for v in variants:
                p=make(h,kind,v)
                result.append(encode(p,opts.output))
                del p
        if not opts.only:
            (opts.output/f'{h}.json').write_bytes((json.dumps(result,indent=2,sort_keys=True)+'\n').encode('utf8'))
    catalogue(opts.output)
