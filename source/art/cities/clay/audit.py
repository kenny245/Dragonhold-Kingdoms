"""Static checks of house 6. Run with source/art on PYTHONPATH. No game files.

Use --tiles for the negative-coordinate four-turn split and --pack for a
temporary, self-cleaning compilation. The shared citycheck always runs.
"""
from argparse import ArgumentParser
from collections import Counter, defaultdict, deque
from functools import lru_cache
from heapq import heappop, heappush
from itertools import pairwise, permutations
from pathlib import Path
from random import Random
from struct import Struct
from tempfile import TemporaryDirectory

from citycheck import STEP, block, clear, floor, check
from cityplan import BorderPlan, make
from frontier import POST_PHASES
from marches import rotate, step, jobs
from .streets import CART, LANES, grade
from .verify import neighbours


@lru_cache(None)
def base(state):
    name=block(state)
    return (floor(state) and not name.endswith(('_leaves','_slab')) and
            name not in ('azalea','flowering_azalea','water_cauldron','cauldron','anvil'))


@lru_cache(None)
def rise(state):
    if '_stairs ' in state and 'half=top' not in state:
        return STEP[dict(v.split('=') for v in state.split()[1:])['facing']]


def free(cells,x,y,z):
    return clear(cells.get((x,y,z),'air')) and clear(cells.get((x,y+1,z),'air'))


def moves(cells,foot):
    """A height change is possible only at a forward-facing bottom stair."""
    x,y,z=foot
    down=rise(cells.get((x,y-1,z),'air'))
    for dx,dz in STEP.values():
        a,b=x+dx,z+dz
        if free(cells,a,y,b):
            if base(cells.get((a,y-1,b),'air')):
                yield a,y,b
            elif (down==(-dx,-dz) and clear(cells.get((a,y-1,b),'air'))
                  and base(cells.get((a,y-2,b),'air'))):
                yield a,y-1,b
        elif (rise(cells.get((a,y,b),'air'))==(dx,dz) and free(cells,a,y+1,b)
              and clear(cells.get((x,y+2,z),'air'))):
            yield a,y+1,b


def reachable(cells,start):
    seen={start}
    todo=deque([start])
    while todo:
        for q in moves(cells,todo.popleft()):
            if q not in seen:
                todo.append(q)
                seen.add(q)
    return seen


def path(cells,start,end):
    costs={start:0}
    via={}
    todo=[(0,0,start)]
    while todo:
        _,n,q=heappop(todo)
        if costs[q]!=n:
            continue
        if q==end:
            route=[q]
            while q!=start:
                q=via[q]
                route.append(q)
            return list(reversed(route))
        for nxt in moves(cells,q):
            if costs.get(nxt,10**7)<=n+1:
                continue
            costs[nxt]=n+1
            via[nxt]=q
            d=abs(end[0]-nxt[0])+abs(end[2]-nxt[2])
            heappush(todo,(n+1+d,n+1,nxt))
    raise AssertionError(('no stair-only path',start,end))


def traffic(p,stretch,radius,height):
    x,z,X,Z,w=stretch
    assert w>=radius and (x==X or z==Z)
    axis=z==Z
    for a in range(min(x,X) if axis else min(z,Z),1+(max(x,X) if axis else max(z,Z))):
        for offset in range(-radius,radius+1):
            u,b=(a,z+offset) if axis else (x+offset,a)
            y=grade(p.variant,b) if not p.kind else 0
            tile=p.get(u,y,b)
            assert base(tile),('road footing',stretch,(u,y,b),tile)
            if not p.kind and grade(p.variant,b+1)<y:
                assert rise(tile)==(0,-1),('terrace step',u,y,b,tile)
            for h in range(y+1,y+height+1):
                assert clear(p.get(u,h,b)),('blocked lane',stretch,(u,h,b),p.get(u,h,b))


def lanes(p):
    for _,x,y,z,X,Z in p.posts:
        traffic(p,(x,z,X,Z,0),0,2)
    if p.kind:
        n=37 if p.kind==1 else 29
        traffic(p,(0,-n,0,n,2),2,5)
        return
    for a in CART:
        traffic(p,a,2,5)
    for a in LANES:
        traffic(p,a,1,3)
    for dx in (-1,0,1):
        # Continuous, three-wide roof route. No jumping onto the parapets.
        for x,z,X,Z in ((-40,84+dx,-23,84+dx),(-23+dx,84,-23+dx,88),
                        (-23,88+dx,-12,88+dx),(-12+dx,84,-12+dx,88),
                        (-12,84+dx,14,84+dx),(14+dx,84,14+dx,126),
                        (14,126+dx,50,126+dx)):
            for a in range(min(x,X),max(x,X)+1):
                for b in range(min(z,Z),max(z,Z)+1):
                    assert base(p.get(a,7,b)) and free(p.cells,a,8,b),(
                        'roof link',a,b,p.get(a,7,b),p.get(a,8,b))


def supports(cells,border=False):
    levels={}
    for (x,y,z),s in cells.items():
        levels[x,z]=min(y,levels.get((x,z),999))
        name=block(s)
        assert name not in {'lava','fire','soul_fire','campfire','magma_block'},(name,x,y,z)
        if name=='water' and not border:
            for dx,dy,dz in ((0,-1,0),(0,0,1),(0,0,-1),(1,0,0),(-1,0,0)):
                side=cells.get((x+dx,y+dy,z+dz),'air')
                assert side=='water' or (base(side) and not rise(side)),(
                    'open bank',(x,y,z),(dx,dy,dz),side)
        if name=='lantern':
            up='hanging=true' in s
            support=cells.get((x,y+(1 if up else -1),z),'air')
            assert (not clear(support) and not ('_slab' in support and ('type=top' in support)==up)),(
                'lamp support',x,y,z,support)
        if name.endswith(('_bed','_carpet')) or name in ('chest','flower_pot','anvil'):
            support=cells.get((x,y-1,z),'air')
            assert floor(support) and ('_slab' not in support or 'type=top' in support),(
                'item support',name,x,y,z,support)
        if name in ('flowering_azalea','azalea','grass'):
            assert cells.get((x,y-1,z)) in ('grass_block','dirt','coarse_dirt','moss_block'),(
                'planting',x,y,z,cells.get((x,y-1,z)))
    pending={(x,y,z) for (x,z),y in levels.items()}
    left=set(cells)-pending
    if not border:
        for q in pending:
            assert base(cells[q]),('unfounded',q,cells[q])
    while pending:
        for q in neighbours(pending.pop()):
            if q in left:
                left.remove(q)
                pending.add(q)
    assert not left,('floating assembly',len(left),[(q,cells[q]) for q in sorted(left)[:12]])
    return len(levels)


def controls(p,seen):
    targets={m.stand for m in p.markers.values()}
    targets.update(m.at for m in p.markers.values() if m.kind=='guard')
    targets.update(q for route in p.routes.values() for q in route)
    assert not targets-seen,('jump required',targets-seen)
    for m in p.markers.values():
        x,y,z=m.stand
        if m.kind in ('shop','guest','loot'):
            a,h,b=m.at
            assert h==y and (a-x,b-z) in STEP.values(),('not adjacent',m)
            assert p.get(a,h+1,b)=='air',('obstructed target',m,p.get(a,h+1,b))
            if m.kind=='shop':
                assert p.get(x,y,z)==p.get(x,y+1,z)=='air',m
                assert base(p.get(x,y-1,z)) and not rise(p.get(x,y-1,z)),m
                assert base(p.get(a,h,b)),m
                # The line to the front face stays in the eye and aim cells.
                assert min((a-u)**2+(h-v-1)**2+(b-w)**2 for _,u,v,w,*_ in p.beds)<=100
            if m.kind=='loot':
                assert 'type=single' in p.get(*m.at),m
                facing=dict(prop.split('=') for prop in p.get(*m.at).split()[1:])['facing']
                assert STEP[facing]==(x-a,z-b),m
            if m.kind=='guest':
                assert 'part=head' in p.get(*m.at) and m.at not in {
                    (bx,b+1,bz) for _,_,b,_,bx,bz,_,_ in p.beds},m
                inn=next(s for s in p.markers.values() if s.profile=='inn' and s.kind=='shop')
                assert sum((a-b)**2 for a,b in zip(m.at,inn.at))<=64
        if m.kind in ('court','paddock'):
            for a in range(x-1,x+2):
                for b in range(z-1,z+2):
                    assert base(p.get(a,y-1,b)) and all(p.get(a,t,b)=='air' for t in range(y,y+3)),(
                        'blocked area',m,(a,b))
            if m.kind=='paddock':
                stable=next(s for s in p.markers.values() if s.profile=='stable' and s.kind=='shop')
                assert sum((a-b)**2 for a,b in zip(m.at,stable.at))<=100
        if m.kind=='gate' and m.id=='south':
            assert sum(p.get(x+a,y-1,z+b) not in ('air','sand','gravel','grass_block','stone','dirt')
                       for a,b in ((0,0),*STEP.values()))>=3
        if m.kind=='door':
            def two_steps(dx,dz):
                q=m.stand
                for _ in range(2):
                    q=next((t for t in moves(p.cells,q)
                            if t[0]==q[0]+dx and t[2]==q[2]+dz),None)
                    if q is None:
                        return False
                return True
            assert any(two_steps(a,b) and two_steps(-a,-b) for a,b in ((0,1),(1,0))),(
                'sealed threshold',m)
        if m.kind=='home':
            assert 'part=head' in p.get(*m.at) and p.get(*m.stand)=='air',m
    assert {q for q,s in p.cells.items() if block(s)=='chest'}=={
        m.at for m in p.markers.values() if m.kind=='loot'}
    for job,x,y,z,bx,bz,jx,jz in p.beds:
        assert (x-jx,z-jz) in STEP.values() and block(p.get(jx,y+1,jz))==jobs[job]
        adjacent=[(bx+a,y+1,bz+b) for a,b in STEP.values() if (bx+a,y+1,bz+b) in seen]
        assert adjacent,('isolated bed',job,bx,bz)
        commute=path(p.cells,(x,y+1,z),adjacent[0])
        assert len(commute)<=26 and all(q[1]==y+1 for q in commute),('commute',job,commute)
        targets.update(commute)
    return targets


def reservations(p):
    for n,addition in p.extensions.items():
        m=next(m for m in p.markers.values() if m.kind=='extension' and m.phase==n)
        h=m.stand[1]-1
        assert m.profile==('industry' if n==1 else 'service')
        assert 50<=len(addition)<=8192 and max(y for x,y,z in addition)<=h+20
        assert not (p.cells.keys()&addition.keys()) and m.stand not in addition
        for x,y,z in addition:
            assert y>h and base(p.get(x,h,z)),('unfounded addition',n,x,y,z)
        assert all(max(abs(x-m.at[0]),abs(z-m.at[2]))<32 for x,_,z in addition)
        assert m.stand in reachable(p.cells,p.markers['south'].stand)


def journeys(p):
    targets=set()
    for name,route in p.routes.items():
        assert route[0]==route[-1],name
        travel=[route[0]]
        for a,b in pairwise(route):
            travel.extend(path(p.cells,a,b)[1:])
        targets.update(travel)
        gains=sum(max(0,b[1]-a[1]) for a,b in pairwise(travel))
        minima=9
        for (x,y,z),(a,h,b) in pairwise(travel):
            dx,dz=z-b,a-x
            width=1
            for side in (-1,1):
                for i in range(1,5):
                    u,v=x+i*dx*side,z+i*dz*side
                    if not free(p.cells,u,y,v) or not base(p.get(u,y-1,v)):
                        break
                    width+=1
            minima=min(minima,width)
        print(' ',name,'steps',len(travel)-1,'climb',gains,'narrowest',minima)
    return targets



EMITTERS={'lantern','shroomlight','sea_lantern','glowstone'}
ORDERS=tuple(permutations(range(3)))


@lru_cache(None)
def transparent(s):
    name=block(s)
    return (clear(s) or name.endswith(('_glass','_bed')) or
            name in ('glass','chain','iron_bars','flower_pot'))


def illumination(cells,targets):
    """Find an emitter within fourteen transparent moves. Test straight legs
    first, and do a bounded flood behind corners. Ignore sky and time of day."""
    lamps=defaultdict(list)
    for q,state in cells.items():
        if block(state) in EMITTERS:
            lamps[q[0]//16,q[2]//16].append(q)

    def level(q):
        x,y,z=q
        candidates=[]
        for i in range(x//16-1,x//16+2):
            for j in range(z//16-1,z//16+2):
                for a,b,c in lamps.get((i,j),()):
                    distance=abs(a-x)+abs(b-y)+abs(c-z)
                    if distance<15:
                        candidates.append((distance,(a,b,c)))
        if not candidates:
            return 0
        for distance,target in sorted(candidates):
            for order in ORDERS:
                point=list(q)
                for axis in order:
                    sign=1 if point[axis]<target[axis] else -1
                    while point[axis]!=target[axis]:
                        point[axis]+=sign
                        at=tuple(point)
                        if at==target:
                            return 15-distance
                        if not transparent(cells.get(at,'air')):
                            break
                    else:
                        continue
                    break
        todo=deque([(q,0)])
        seen={q}
        while todo:
            here,n=todo.popleft()
            for dest in neighbours(here):
                if dest in seen:
                    continue
                s=cells.get(dest,'air')
                if block(s) in EMITTERS:
                    return 14-n
                if n<13 and transparent(s):
                    seen.add(dest)
                    todo.append((dest,n+1))
        return 0

    return {q:level(q) for q in sorted(targets)}


def seams(cells,anchor):
    """Tile a negative world grid in all four orientations. Move the origin
    to put the two halves of a real household bed in different tiles."""
    head=cells[anchor]
    facing=dict(item.split('=') for item in head.split()[1:])['facing']
    stride=Struct('<hhh')
    counts=[]
    for r in range(4):
        x,y,z=anchor
        ax,az=step(x,z,r)
        dx,dz=step(*STEP[facing],r)
        ox=-4096-ax-int(dx<0)
        oz=-8192-az-int(dz<0)
        tiles=defaultdict(list)
        for (a,b,c),state in cells.items():
            u,v=step(a,c,r)
            i,s=divmod(ox+u,16)
            j,t=divmod(oz+v,16)
            assert i<0 and j<0
            tiles[i,j].append((s,b,t,rotate(state,r)))
        keys=sorted(tiles)
        mixed=list(keys)
        Random(660+r).shuffle(mixed)
        key=(ox+ax)//16,(oz+az)//16
        assert key!=((ox+ax-dx)//16,(oz+az-dz)//16)
        orders=(keys,keys[::-1],mixed,[key]+[k for k in mixed if k!=key])
        # Preserve the inverse-mapped state as well as the local address.
        canonical={}
        for (i,j),values in tiles.items():
            page=[]
            for s,b,t,state in values:
                u,v=step(16*i+s-ox,16*j+t-oz,-r)
                value=rotate(state,-r)
                assert value==cells[u,b,v],('seam state',r,u,b,v,value)
                page.append((u,b,v))
            canonical[i,j]=page
        del tiles
        for index,order in enumerate(orders):
            seen=set()
            for n,k in enumerate(order):
                for q in canonical[k]:
                    assert q not in seen,('tile overwritten',r,k,q)
                    seen.add(q)
                if index==3 and n==0:
                    a,b=STEP[facing]
                    assert anchor in seen and (x-a,y,z-b) not in seen
                    # A byte round trip of the half-loaded address set. The
                    # game-level save and restart test is a separate check.
                    blob=b''.join(stride.pack(*q) for q in seen)
                    seen=set(stride.iter_unpack(blob))
            assert seen==cells.keys()
            del seen
        counts.append(len(keys))
        del canonical
    return counts


def views(p,seen):
    """Static camera feet and five unobstructed lines. No simulation of draw distance."""
    if p.kind:
        return
    from math import floor as rounded_down
    palace=grade(p.variant,-225)
    middle=grade(p.variant,-125)
    low=grade(p.variant,-57)
    cameras=((-32,1,278),(-31,1,254),(-31,1,245),(-14,1,182),(-31,1,93),
             (278,1,-5),(253,1,-5),(239,1,-5),(205,1,-5),(-128,1,-7),
             (-117,1,-7),(-49,1,89),(-10,1,84),(-31,1,98),(-221,1,122),
             (14,8,110),(23,palace+1,-218),(13,palace+8,-225),
             (23,palace+15,-219),(-4,palace+36,-220),(-36,middle-7,-127),
             (67,low+29,-53),(23,grade(p.variant,-178)+1,-178))
    assert not set(cameras)-seen,('bad camera',set(cameras)-seen)
    sun=(23,palace+30,-224)
    for source,target in ((cameras[0],sun),(cameras[2],sun),
                          (cameras[3],(-14,8,100)),(cameras[3],(-10,11,99)),
                          (cameras[7],(74,low+32,-57))):
        x,y,z=source
        eye=(x+.5,y+1.62,z+.5)
        finish=tuple(v+.5 for v in target)
        distance=int(5*max(abs(a-b) for a,b in zip(eye,finish)))
        assert p.get(*target)!='air',('missing landmark',target)
        for i in range(distance):
            at=tuple(rounded_down(a+(b-a)*i/distance) for a,b in zip(eye,finish))
            assert at==target or transparent(p.get(*at)),('sight line',source,target,at,p.get(*at))


def country(kind,variant,tiles=False,output=None):
    p=make(6,kind,variant)
    counts=check(p)
    print(kind,variant,len(p.cells),'blocks',dict(counts),flush=True)
    lanes(p)
    reservations(p)
    columns=supports(p.cells)
    before=reachable(p.cells,p.markers['south'].stand)
    places=controls(p,before)
    views(p,before)
    places.update(journeys(p))
    print('  columns',columns,'reachable',len(before),'water',Counter(p.cells.values())['water'])
    del before
    if p.extensions:
        initial=illumination(p.cells,places)
        assert min(initial.values())>0,('unlit before construction',[q for q,n in initial.items() if not n][:20])
    if output:
        from citypack import encode
        print('  temporary compilation',encode(p,output)['files'])
    for n,cells in sorted(p.extensions.items()):
        p.cells.update(cells)
        assert supports(p.cells)==columns
        current=reachable(p.cells,p.markers['south'].stand)
        assert places<=current,('street obstructed after work',n,places-current)
        controls(p,current)
        lanes(p)
        print('  addition',n,len(cells),'blocks, reachable',len(current))
        del current
    levels=illumination(p.cells,places)
    dark=[q for q,n in levels.items() if not n]
    assert not dark,('unlit approach',len(dark),dark[:24])
    print('  lit cells',len(places),'minimum estimate',min(levels.values()),flush=True)
    if tiles:
        print('  negative tiles',seams(p.cells,next(m.at for m in p.markers.values() if m.kind=='home')))


def frontier(tiles=False):
    from charters import encode,production
    p,old=make(6,'border'),BorderPlan(6)
    print('border',dict(check(p)))
    assert all(p.cells[q]==s and p.log[q]==old.log[q] for q,s in old.cells.items())
    assert (p.beds,p.cabin,p.posts)==(old.beds,old.cabin,old.posts)
    work=production(old,p)
    assert Counter(m.profile for m in work)=={'crop':18,'log':4,'quarry':4}
    print('  DKF3',len(encode(old,p)),'bytes')
    for rank in range(1,7):
        cells={q:v for q,v in p.cells.items() if p.log[q]<=rank}
        quantity=len(cells)
        # Exactly the columns that have already received work get their footing.
        for x,_,z in tuple(cells):
            cells.setdefault((x,0,z),p.cells.get((x,0,z),'sandstone'))
        seen=reachable(cells,(0,1,1))
        active=[m for m in p.markers.values() if m.phase<=rank]
        required={m.stand for m in active}
        required.add((0,1,6 if rank==1 else 19 if rank<5 else 27))
        for n,(_,x,y,z,bx,bz,jx,jz) in zip(p.cabin,p.beds):
            if n<=rank:
                required.add((x,y+1,z))
                for u,v in ((bx,bz),(jx,jz)):
                    assert any((u+a,y+1,v+b) in seen for a,b in STEP.values()),(rank,u,v)
        for n,(_,x,y,z,tx,tz) in zip(POST_PHASES,p.posts):
            if n<=rank:
                required.update(((x,y+1,z),(tx,y+1,tz)))
        for m in work:
            if m.phase<=rank:
                x,_,z=m.at
                required.add({'crop':(-2,1,z),'quarry':(x,1,18),'log':(4,1,z)}[m.profile])
        assert not required-seen,('border stair route',rank,required-seen)
        assert sum(m.kind=='shop' for m in active)==(2 if rank>=4 else 0)
        assert sum(m.kind=='loot' for m in active)==rank//2
        assert all(illumination(cells,{m.stand for m in active}).values())
        print('  phase',rank,'blocks',quantity,'required',len(required),'reachable',len(seen))
    if tiles:
        anchor=next(q for q,s in p.cells.items() if '_bed ' in s and 'part=head' in s)
        print('  negative tiles',seams(p.cells,anchor))


def main():
    parser=ArgumentParser()
    parser.add_argument('--tiles',action='store_true')
    parser.add_argument('--pack',action='store_true')
    opts=parser.parse_args()
    if not __debug__:
        raise SystemExit('Assertions must be enabled')
    with TemporaryDirectory(dir=Path(__file__).parent) as directory:
        for kind in ('capital','village','keep'):
            for variant in 'AB' if kind=='capital' else 'A':
                country(kind,variant,opts.tiles,Path(directory) if opts.pack else None)
        frontier(opts.tiles)


if __name__=='__main__':
    main()
