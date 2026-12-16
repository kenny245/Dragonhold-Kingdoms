"""Compare the public and persistent parts of two releases with DKC1 cities.

A refit can change furniture. It must not send a proprietor, registered
reward, construction cursor, or public route to a different place.
"""
import argparse
from hashlib import sha256
from pathlib import Path
from zipfile import ZipFile
from routes import packed_plan
from cityplan import KINDS


def check(before,after):
    base='realm/kingdoms/'
    index=base+'cities/index.txt'
    with ZipFile(before) as old,ZipFile(after) as new:
        names=old.read(index).decode('ascii').splitlines()
        missing=set(names)-set(new.read(index).decode('ascii').splitlines())
        if missing:raise ValueError(('missing layouts',sorted(missing)))
        for name in names:
            graph=base+'streets/'+name+'.dkr'
            if graph in old.namelist() and old.read(graph)!=new.read(graph):
                raise ValueError(('changed navigation',name))
        for house in range(8):
            key=base+f'border/{house}.dkf'
            if old.read(key)!=new.read(key):raise ValueError(('legacy charter',house))
    for name in names:
        house,kind,variant=name.split('-')
        args=int(house),KINDS[int(kind)],variant
        a=packed_plan(before,*args)
        b=packed_plan(after,*args)
        for key in ('beds','patrols','routes','additions'):
            if getattr(a,key)!=getattr(b,key):raise ValueError(('changed '+key,name))
        for key,m in a.markers.items():
            if m.kind=='sight':continue
            if b.markers.get(key)!=m:raise ValueError(('changed address',name,key))
            if m.kind in ('shop','home','loot','guest'):
                if a.cells[m.at]!=b.cells.get(m.at):raise ValueError(('changed target',name,key))
        for role,x,y,z,bx,bz,jx,jz in a.beds:
            at=jx,y+1,jz
            if a.cells[at]!=b.cells.get(at):raise ValueError(('changed job',name,at,role))
        del a,b
    for path in (before,after):print(sha256(path.read_bytes()).hexdigest(),path.name)
    print('Continuity PASS',len(names),'fixed layouts, eight legacy charters')


if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('before',type=Path)
    p.add_argument('after',type=Path)
    o=p.parse_args()
    check(o.before,o.after)
