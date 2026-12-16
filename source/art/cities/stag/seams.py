"""Round-trip DKC1, then reassemble authored cells across negative chunk edges."""
from collections import defaultdict
from io import BytesIO
from pathlib import Path
from random import Random
from struct import calcsize, iter_unpack, pack, unpack
from tempfile import TemporaryDirectory
from zlib import decompress

from citycheck import STEP
from citypack import Writer, encode, joined, metadata
from marches import rotate, step


def binary(p):
    with TemporaryDirectory(dir=Path(__file__).parent) as root:
        folder=Path(root)
        record=encode(p,folder)
        index=BytesIO(next(folder.glob('*.dki')).read_bytes())
        archive=next(folder.glob('*.dks')).read_bytes()

    def take(fmt,stream=index):
        return unpack('>'+fmt,stream.read(calcsize('>'+fmt)))

    assert take('4sBBB')==(b'DKC1',p.h,p.kind,ord(p.variant)-64)
    palette=[index.read(take('H')[0]).decode('ascii') for _ in range(take('H')[0])]
    expected=Writer()
    metadata(expected,p)
    assert index.read(expected.tell())==expected.getvalue()
    for phase in (0,1,2):
        cells={}
        for n in range(take('H')[0]):
            x,y,z,i=take('3hH')
            assert (x,y,z) not in cells
            cells[x,y,z]=palette[i]
        if phase:
            assert cells==p.extensions.get(phase,{})
        else:
            for q,v in cells.items():
                assert v==joined(p,*q,p.cells[q])
            x,y,z=p.markers['south'].stand
            assert sum((x+i,y-1,z+j) in cells for i,j in ((0,0),*STEP.values()))>=3
    missing=set(p.cells)
    n,=take('H')
    assert n==record['tiles']
    for _ in range(n):
        cx,cz,offset,size=take('bbIH')
        raw=decompress(archive[offset:offset+size])
        data=BytesIO(raw)
        while data.tell()<len(raw):
            pos,blend,count=take('BBB',data)
            x,z=16*cx+pos%16,16*cz+pos//16
            last=-128
            for i in range(count):
                y,state=take('bH',data)
                assert y>last
                last=y
                q=x,y,z
                if blend:
                    assert count==1 and q not in p.cells
                else:
                    assert palette[state]==joined(p,x,y,z,p.cells[q]), q
                    missing.remove(q)
    assert not missing and not index.read()
    return record


def tiles(p):
    """Place the first bed across a seam on each turn, with both world axes
    beyond the old bounds. World data is represented by ordinary dictionaries.
    """
    counts=[]
    head=next(m.at for m in p.markers.values() if m.kind=='home')
    properties=dict(field.split('=') for field in p.get(*head).split()[1:])
    dx,dz=STEP[properties['facing']]
    foot=head[0]-dx,head[1],head[2]-dz
    assert 'part=foot' in p.get(*foot)
    for turn in range(4):
        a,b=step(head[0],head[2],turn)
        i,j=step(foot[0],foot[2],turn)
        ox,oz=-4096-max(a,i),-8192-max(b,j)
        head_key=((a+ox)//16,(b+oz)//16)
        foot_key=((i+ox)//16,(j+oz)//16)
        assert head_key!=foot_key
        chunks=defaultdict(list)
        for q,v in p.cells.items():
            x,y,z=q
            a,b=step(x,z,turn)
            cx,lx=divmod(ox+a,16)
            cz,lz=divmod(oz+b,16)
            assert cx<0 and cz<0
            chunks[cx,cz].append((lx,y,lz,rotate(joined(p,x,y,z,v),turn)))
        for q in [a for m in p.markers.values() for a in (m.at,m.stand)]+[
                q for path in p.routes.values() for q in path]:
            x,y,z=q
            a,b=step(x,z,turn)
            assert ((a+ox)//16,(b+oz)//16) in chunks
            assert step(a,b,-turn)==(x,z)
        ordered=sorted(chunks)
        counts.append(len(ordered))
        mixed=ordered.copy()
        Random(416+turn).shuffle(mixed)
        late=[k for k in mixed if k!=foot_key]+[foot_key]
        for keys in (ordered,ordered[::-1],mixed,late):
            seen=set()
            for key in keys:
                if keys is late and key==foot_key:
                    saved=b''.join(pack('<3h',*q) for q in seen)
                    seen=set(iter_unpack('<3h',saved))
                    assert head in seen and foot not in seen
                    del saved
                cx,cz=key
                for lx,y,lz,v in chunks[key]:
                    x,z=step(cx*16+lx-ox,cz*16+lz-oz,-turn)
                    q=x,y,z
                    assert q not in seen and q in p.cells
                    if keys is ordered:
                        assert rotate(v,-turn)==joined(p,x,y,z,p.cells[q])
                    seen.add(q)
            assert len(seen)==len(p.cells)
            del seen
        del chunks
    return counts
