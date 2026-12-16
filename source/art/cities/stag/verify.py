"""Country 4 offline geometry. python -B -m cities.stag.verify [--tiles]"""
import argparse
from collections import Counter
from hashlib import sha256
from math import floor as lower

from charters import compile_house, production
from citycheck import block, check, clear, floor
from cityplan import BorderPlan, make
from frontier import POST_PHASES
from marches import seq, step
from .layout import EXTENSIONS, PLOTS
from .seams import binary, tiles
from .streets import grade
from .survey import LampMap, adj, cartways, journeys, premises, sides, space, support, transparent
from .walk import path, traverse


# Stage directions in CHECKS.md use these actual, no-jump foot positions.
# The first five coordinates lie on the lower road in A.
CAMERAS=(
    (0,-1,275),(0,-1,250),(0,-1,232),(0,-1,225),(0,-1,244),
    (0,1,208),(-22,1,194),(0,1,157),(1,1,108),(1,1,95),(-23,1,150),(-23,1,141),
    (279,1,-58),(264,1,-56),(250,1,-56),(188,1,-56),(112,1,-56),
    (-120,1,-30),(-120,1,-42),(-155,1,104),(-155,1,98),(-158,6,94),
    (62,1,75),(84,1,49),(134,1,16),(112,1,-8),(99,1,-28),
    (108,1,-28),(116,4,-28),(108,13,-28),(92,13,-28),(92,1,-13),
    (70,1,1),(70,1,-16),(70,1,-25),(61,-5,-37),(77,7,-35),(70,19,-22),(70,25,-24),
    (-274,1,64),(245,1,164),(-222,1,83),(204,1,33),
    (122,5,-141),(159,5,-105),(107,1,136),(151,1,92),(-42,5,-126),
)


def sightlines(p):
    """Sample from eye height to the first opaque cell on each desired view.
    Natural terrain, render distance and actual visibility still need the client.
    """
    shots=(((0,275),(0,6,195),4),((279,-58),(112,19,-32),6),
           ((264,-56),(73,44,-28),2),((62,75),(70,31,-28),7),((62,75),(67,44,-28),1))
    for (x,z),target,tolerance in shots:
        eye=x+.5,grade(p.variant,z)+2.62,z+.5
        delta=[end+.5-start for start,end in zip(eye,target)]
        steps=round(max(abs(d) for d in delta)*10)
        for i in range(1,steps+1):
            q=tuple(lower(a+d*i/steps) for a,d in zip(eye,delta))
            if not transparent(p.get(*q)):
                assert all(abs(b-a)<=tolerance for a,b in zip(q,target)), ('blocked view',eye,q)
                break
        else:
            raise AssertionError(('missing landmark',target))


def compare_access(p,seen,stops):
    assert not stops-seen, ('lost after construction',sorted(stops-seen)[:5])
    for phase,(profile,(x,z)) in enumerate(EXTENSIONS.items(),1):
        marker=next(m for m in p.markers.values() if m.kind=='extension' and m.profile==profile)
        assert marker.stand[1]==1
        turn=2 if phase==1 else 1
        for d in range(8):
            for i in (-1,0,1):
                a,b=step(i,d,turn)
                assert (x+a,1,z+b) in seen, ('narrow yard',phase,x+a,z+b)
        assert (x,1,z) in seen


def commissions(p,stops):
    occupied=set()
    for n,extra in p.extensions.items():
        assert 50<=len(extra)<=8192
        assert not occupied.intersection(extra) and not extra.keys() & p.cells.keys()
        occupied.update(extra)
        cx,cz=EXTENSIONS['industry' if n==1 else 'service']
        for x,y,z in extra:
            assert abs(x-cx)<=8 and abs(z-cz)<=8 and 0<y<=20
            assert floor(p.get(x,0,z)), ('unprepared yard',n,x,y,z)
            if y==1:
                assert (x,0,z) in p.cells
    counts=[]
    for phases in ((1,),(2,),(1,2)):
        base=p.cells
        p.cells=base.copy()
        try:
            for phase in phases:
                p.cells.update(p.extensions[phase])
            seen=traverse(p.cells,p.markers['south'].stand)
            compare_access(p,seen,stops)
            counts.append(len(seen))
            lamps=LampMap(p.cells)
            # Only the intersection of the light radius and new structures
            # can change. Check it for each single addition and the combined plan.
            for q in seen:
                if any(abs(x-q[0])+abs(z-q[2])<=30 for x,z in EXTENSIONS.values()):
                    assert lamps.lit(q), ('unlit addition',phases,q)
            del lamps
            if len(phases)==2:
                support(p)
                cartways(p)
                premises(p,seen)
            del seen
        finally:
            p.cells=base
    return counts


def ground_only(p):
    """Physically cut the bridge, bar vertical detours and reach each door and desk."""
    cut={q:v for q,v in p.cells.items() if 97<=q[0]<=100 and 10<=q[1]<=17 and -30<=q[2]<=-26}
    assert all((x,12,-28) in cut for x in seq(97,100))
    for q in cut:
        del p.cells[q]
    try:
        def level(z):
            return grade(p.variant,z)
        seen=traverse(p.cells,p.markers['south'].stand,surface=level)
        for m in p.markers.values():
            if m.kind in ('door','home','shop','guest','paddock','guard','gate','delivery','relief','court'):
                assert m.stand in seen, ('needs bridge',m)
        for job,x,y,z,bx,bz,a,b in p.beds:
            for target in ((bx,y+1,bz),(a,y+1,b)):
                assert any(q in seen for q in sides(target)), ('work after cut',job,target)
        # Either end can still be left by its own staircase.
        for point in ((108,13,-28),(92,13,-28)):
            here=(point[0],1,point[2] if point[0]==108 else -13)
            assert max(q[1] for q in path(p.cells,point,here))==13
        return len(seen)
    finally:
        p.cells.update(cut)


def fixed(kind,variant,full):
    p=make(4,kind,variant)
    counts=check(p)
    columns,materials=support(p)
    start=p.markers['south'].stand
    seen=traverse(p.cells,start)
    premises(p,seen)
    routes,stops=journeys(p)
    lamps=LampMap(p.cells)
    dark=[q for q in seen if not lamps.lit(q)]
    assert not dark, ('dim feet',len(dark),sorted(dark)[:10])
    print(kind,variant,'cells',len(p.cells),'columns',columns,'reachable',len(seen),
          'bounds',[(min(q[i] for q in p.cells),max(q[i] for q in p.cells)) for i in range(3)],
          'doors',counts['door'],'beds',len(p.beds),'posts',len(p.posts),'counters',counts['shop'],
          'lights',materials['lantern'],materials['shroomlight'],
          'leaves',sum(n for k,n in materials.items() if k.endswith('_leaves')),
          'loot',dict(Counter(m.profile for m in p.markers.values() if m.kind=='loot')),flush=True)
    print(' routes, ascent',routes,'checked positions',len(stops),flush=True)
    del lamps
    if kind=='capital':
        assert counts['door']==sum(len(v) for v in PLOTS.values())
        assert sum(m.id.startswith('loft_') for m in p.markers.values())>=8
        cartways(p)
        compare_access(p,seen,stops)
        sightlines(p)
        for x,y,z in CAMERAS:
            if variant=='B':
                y+=grade('B',z)-grade('A',z)
            assert (x,y,z) in seen, ('camera',x,y,z)
            space(p,x,y,z)
        print(' ground after cut',ground_only(p),'first desk steps',
              len(path(p.cells,start,p.markers['desk_market'].stand))-1,flush=True)
        print(' additions',[len(v) for v in p.extensions.values()],'open after',commissions(p,stops),flush=True)
    del seen
    if full:
        record=binary(p)
        print(' binary',record['files'],flush=True)
        for phase in p.extensions.values():
            p.cells.update(phase)
        print(' negative seam tiles',tiles(p),flush=True)


def charter():
    old,p=BorderPlan(4),make(4,'border')
    assert (old.beds,old.posts,old.cabin)==(p.beds,p.posts,p.cabin)
    assert all((p.cells[q],p.log[q])==(s,old.log[q]) for q,s in old.cells.items())
    check(p)
    inherited={q for q,s in old.cells.items() if block(s)=='chest'}
    marked={m.at for m in p.markers.values() if m.kind=='loot'}
    assert inherited.isdisjoint(marked)
    assert inherited|marked=={q for q,v in p.cells.items() if block(v)=='chest'}
    # Use the compiler's own production fixture. It normalizes unsupported
    # legacy crops still drawn above canals before exporting the 26 work sites.
    work=production(old,p)
    for n in range(1,7):
        cells={q:v for q,v in p.cells.items() if p.log[q]<=n}
        built=len(cells)
        for x,_,z in tuple(cells):
            base=p.get(x,0,z)
            cells.setdefault((x,0,z),base if base not in ('air','water') else 'stone_bricks')
        ground=[q for q in cells if q[1]==0]
        left=set(cells).difference(ground)
        while ground:
            for neighbour in adj(ground.pop()):
                if neighbour in left:
                    left.remove(neighbour)
                    ground.append(neighbour)
        assert not left, ('floating charter blocks',n,sorted(left)[:10])
        origin=(0,1,1)
        seen=traverse(cells,origin)
        lamps=LampMap(cells)
        assert (0,1,6 if n==1 else 19 if n<5 else 27) in seen
        for rank,(_,x,y,z,bx,bz,a,b) in zip(p.cabin,p.beds):
            if rank<=n:
                assert (x,y+1,z) in seen
                for target in ((bx,y+1,bz),(a,y+1,b)):
                    assert any(q in seen for q in sides(target)), (rank,n,target)
        for rank,(_,x,y,z,a,b) in zip(POST_PHASES,p.posts):
            if rank<=n:
                assert (x,y+1,z) in seen and (a,y+1,b) in seen
        for m in work:
            if m.phase<=n:
                x,_,z=m.at
                face={'crop':(-2,1,z),'quarry':(x,1,18),'log':(4,1,z)}[m.profile]
                assert face in seen, ('active work',n,m,face)
        active=[m for m in p.markers.values() if m.phase<=n]
        for m in active:
            assert m.stand in seen and lamps.lit(m.stand), ('counter',n,m)
            x,y,z=m.at
            assert clear(cells.get((x,y+1,z),'air')), ('blocked',n,m)
        print(' charter',n,'plans',built,'walked',len(seen),
              dict(Counter(m.kind for m in active)),flush=True)
    data=compile_house(4)
    print(' DKF3',len(data),sha256(data).hexdigest(),flush=True)


if __name__=='__main__':
    if not __debug__:
        raise SystemExit('Assertions must be enabled')
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--tiles',action='store_true',help='serialize, decode and rotate each plan')
    args=parser.parse_args()
    for kind in ('capital','village','keep'):
        for variant in 'AB':
            fixed(kind,variant,args.tiles)
    charter()
