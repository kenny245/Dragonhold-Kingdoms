"""Fir's stricter local checks. No world, saves or running game are involved."""
from collections import Counter, defaultdict, deque
from functools import lru_cache
from random import Random
import argparse

from citycheck import STEP, block, check, clear, floor
from cityplan import BorderPlan, make
from marches import jobs, rotate, step
from .timber import level


@lru_cache(None)
def tread(state):
    if block(state).endswith('_stairs') and 'half=top' not in state:
        return STEP[dict(a.split('=') for a in state.split()[1:])['facing']]


def can_stand(cells,x,y,z):
    return (floor(cells.get((x,y-1,z),'air')) and clear(cells.get((x,y,z),'air'))
            and clear(cells.get((x,y+1,z),'air')))


def move(cells,q,dx,dz):
    """One orthogonal step, allowing changes of height only on a correctly faced stair."""
    x,y,z=q
    a,b=x+dx,z+dz
    if can_stand(cells,a,y,b):
        return a,y,b
    if (tread(cells.get((a,y,b),'air'))==(dx,dz)
            and clear(cells.get((x,y+2,z),'air')) and can_stand(cells,a,y+1,b)):
        return a,y+1,b
    if (tread(cells.get((x,y-1,z),'air'))==(-dx,-dz)
            and clear(cells.get((a,y+1,b),'air')) and can_stand(cells,a,y-1,b)):
        return a,y-1,b


def reach(cells,start,*,flat=False,limit=None):
    assert can_stand(cells,*start),start
    queue=deque([start])
    dist={start:0}
    while queue:
        q=queue.popleft()
        if limit and dist[q]==limit:
            continue
        for dx,dz in STEP.values():
            nxt=move(cells,q,dx,dz)
            if nxt and nxt not in dist and (not flat or nxt[1]==q[1]):
                dist[nxt]=dist[q]+1
                queue.append(nxt)
    return dist


def cross_section(cells,q,dx,dz):
    x,y,z=q
    width=1
    for s in (-1,1):
        for n in range(1,9):
            if not can_stand(cells,x+n*s*dz,y,z+n*s*dx):
                break
            width+=1
    return width


def trace(p,key):
    points=p.routes[key]
    assert points[0]==points[-1]
    steps=rise=0
    width=99
    trail={points[0]}
    for start,end in zip(points,points[1:]):
        x,y,z=start
        a,h,b=end
        d=abs(a-x)+abs(b-z)
        assert d and (x==a or z==b),('diagonal',key,start,end)
        dx,dz=(a-x)//d,(b-z)//d
        q=start
        for _ in range(d):
            nxt=move(p.cells,q,dx,dz)
            if not nxt:
                u,k,v=q
                raise AssertionError(('blocked',key,start,end,q,(u+dx,k,v+dz),
                                      [p.get(u+dx,k+j,v+dz) for j in range(-2,3)]))
            steps+=1
            rise+=int(nxt[1]>q[1])
            trail.add(nxt)
            w=cross_section(p.cells,nxt,dx,dz)
            if w<width:
                width=w
                narrow=nxt
            q=nxt
        assert q==end,('wrong landing',key,q,end)
    if key=='market':
        assert {m.stand for m in p.markers.values() if m.kind=='shop'} <= trail
    if key=='beams':
        assert all(p.markers[k].stand in trail for k in ('east_slot','beam_box','pine_seat','curing_table'))
    if key=='resin':
        assert all(p.markers[k].stand in trail for k in ('resin_sample','upper_screen','old_store_box'))
    return steps,rise,width,narrow


def neighbours(q):
    x,y,z=q
    return ((x+1,y,z),(x-1,y,z),(x,y+1,z),(x,y-1,z),(x,y,z+1),(x,y,z-1))


def foundations(p):
    bases={}
    for q,state in p.cells.items():
        x,y,z=q
        bases[x,z]=min(bases.get((x,z),121),y)
        name=block(state)
        if name=='lantern':
            hanging='hanging=true' in state
            support=p.get(x,y+(1 if hanging else -1),z)
            assert support!='air' and not (block(support).endswith('_slab')
                                           and ('type=top' in support)==hanging), ('lamp',q,support)
        if name in ('flower_pot','potted_fern','chest','anvil') or name.endswith(('_bed','_carpet')):
            assert not clear(p.get(x,y-1,z)),('no support',q,name)
        assert name not in ('lava','fire','soul_fire','campfire','soul_campfire','water',
                            'powder_snow','magma_block','hopper','tnt','snow_block'),(q,state)
    stack=[]
    for (x,z),y in bases.items():
        expected=level(p.variant,z) if not p.kind else 0
        assert y<=expected,('missing base',x,z,y,expected)
        assert floor(p.get(x,y,z)),('weak base',x,y,z,p.get(x,y,z))
        stack.append((x,y,z))
    other=p.cells.keys()-set(stack)
    while stack:
        for q in neighbours(stack.pop()):
            if q in other:
                other.remove(q)
                stack.append(q)
    assert not other,('detached',len(other),sorted(other)[:12])
    return len(bases)


def light(p,q):
    """Conservative path to a lantern or a contained lit block, ignoring sunlight."""
    seen={q}
    queue=deque([(q,0)])
    while queue:
        a,n=queue.popleft()
        for b in neighbours(a):
            if b in seen:
                continue
            state=p.cells.get(b,'air')
            name=block(state)
            if name in ('lantern','shroomlight','sea_lantern'):
                return 14-n
            if n<13 and (clear(state) or name.endswith(('_glass','_bed')) or name in ('chain','iron_bars')):
                seen.add(b)
                queue.append((b,n+1))
    return 0

def distance(a,b):
    return sum((i-j)**2 for i,j in zip(a,b))


def doorway(p,foot):
    """Keep a straight centre, three clear at the sill and through the next five rows.
    Two adjacent rows must share at least two lanes when the aisle shifts by a block.
    """
    x,y,z=foot
    def axis(dx,dz):
        if not all(can_stand(p.cells,x+i*dz,y,z+i*dx) for i in (-1,0,1)):
            return False
        for sign in (-1,1):
            q=foot
            centres={0}
            for _ in range(5):
                q=move(p.cells,q,sign*dx,sign*dz)
                if q is None:
                    return False
                a,b,c=q
                centres={i for i in (-1,0,1) if any(abs(prev-i)<=1 for prev in centres)
                         and all(can_stand(p.cells,a+j*dz,b,c+j*dx) for j in (i-1,i,i+1))}
                if not centres:
                    return False
        return True
    return axis(1,0) or axis(0,1)


# id, subject, x, z, height above the street, yaw, pitch, two foreground materials.
# These are static framing aids for the independent, in-game comparison.
INTERIORS=(
    ('h1_sawsmith','低炉罩与锯架',19,75,0,304,2,'bricks','iron_bars'),
    ('fir_smith','内侧锻台与旧砧',19,83,0,64,7,'anvil','polished_deepslate'),
    ('h1_amber_cut','琥珀柜与浅石框',45,75,0,304,2,'orange_stained_glass','chiseled_sandstone'),
    ('h1_beamwright','梁架与木瓦',70,75,0,315,8,'stripped_birch_log','dark_prismarine_stairs'),
    ('h1_market_hall','农贸柜与货筐',-21,123,0,146,2,'birch_slab','pumpkin'),
    ('h1_factor','商会账桌与货捆',-40,119,0,43,5,'hay_block','brown_terracotta'),
    ('h1_map_house','路线样图和卷架',-69,83,0,22,8,'green_terracotta','birch_slab'),
    ('h1_inn','旅店餐席与接待间',25,109,0,325,5,'spruce_trapdoor','bricks'),
    ('h1_post_stable','鞍架与挂具',65,116,0,281,2,'brown_wool','stripped_birch_log'),
    ('h1_weaver','织架和布边',-107,16,0,146,6,'blue_wool','white_wool'),
    ('h1_netter','网架与蓝布托座',-131,6,0,45,8,'iron_bars','blue_wool'),
    ('h1_tanner','张皮架与皮边',-70,20,0,135,8,'orange_terracotta','brown_terracotta'),
    ('h1_copyist','抄本压架与书案',-105,-46,0,304,8,'birch_slab','dark_oak_fence'),
    ('h1_wheelwright','轮坯及短轴',106,25,0,225,2,'stripped_birch_log','spruce_stairs'),
    ('h1_smokehouse','盐床与切台',97,-64,0,281,8,'white_wool','red_terracotta'),
    ('fir_smoke','上层三列熏架',112,-52,5,181,3,'chain','brown_terracotta'),
    ('fir_attic','行商包与木端',-72,-116,5,2,4,'blue_wool','stripped_birch_log'),
    ('fir_audience','议事堂西侧斜看',40,-128,0,198,-3,'light_blue_wool','blue_terracotta'),
    ('h1_stone_council','议事堂东侧斜看',48,-128,0,162,-3,'light_blue_wool','blue_terracotta'),
)


def interior_checks(p):
    """Probe four horizontal slices. A ray stops at the first occupied block.
    These tests detect newly blocked views, not actual camera or lighting results.
    """
    from hashlib import sha256
    from math import radians,sin,cos,floor as down
    # Capture before the furnishing pass, including the two original sets of yard tasks.
    fixed={'A':'c7c33bc292be90861252d9e8f63d8606e75c3d3280c6c481d02ff67855e92efa',
           'B':'452009f451af79d577030d1ca8c8e1b1c54b880bf1d3f20e83119e6e40662c33'}
    identity=(p.markers,p.beds,p.posts,p.routes,p.extensions)
    assert sha256(repr(identity).encode()).hexdigest()==fixed[p.variant], 'city addresses or routes changed after 46b82d1'
    counts=Counter(map(block,p.cells.values()))
    assert (counts['anvil'],counts['chest'],counts['bookshelf'])==(1,15,306)
    assert not any(counts[n] for n in ('gold_block','diamond_block','emerald_block','amethyst_block',
                                       'iron_block','item_frame','spawner','beacon','hopper','tnt'))
    seen=reach(p.cells,p.markers['south'].stand)
    for key,title,x,z,dy,yaw,pitch,*required in INTERIORS:
        y=level(p.variant,z)+1+dy
        assert (x,y,z) in seen and p.get(x,y+1,z)=='air',('camera',key,x,y,z)
        if key in ('fir_audience','h1_stone_council'):
            assert distance((x,y,z),p.markers['pine_seat'].stand)>=64
        visible=set()
        for bearing in range(yaw-45,yaw+46,3):
            dx,dz=-sin(radians(bearing)),cos(radians(bearing))
            for h in range(4):
                for n in range(2,77):
                    state=p.get(down(x+.5+.25*n*dx),y+h,down(z+.5+.25*n*dz))
                    if not clear(state):
                        visible.add(block(state))
                        break
        assert set(required)<=visible,('hidden sample',key,required,visible)
    print('interior lines',len(INTERIORS),'legacy addresses, roles and route keys unchanged')


def checks_at_marks(p, *, night=True):
    """Human interaction and short, level commutes, in addition to the shared flood."""
    seen=reach(p.cells,p.markers['south'].stand)
    homes=[m for m in p.markers.values() if m.kind=='home']
    shops={m.profile:m for m in p.markers.values() if m.kind=='shop'}
    desks=set()
    gate=p.markers['south'].stand
    x,y,z=gate
    assert z>0 and all(can_stand(p.cells,x,y,z+t) for t in range(-3,4))
    anchors=[p.get(x+a,y-1,z+b) for a,b in ((0,0),*STEP.values())]
    assert sum(floor(v) and v not in ('stone','grass_block','dirt','sand','gravel','water') for v in anchors)>=3
    def around(q):
        x,y,z=q
        return {(x+dx,y,z+dz) for dx,dz in STEP.values()}
    for marker,(job,x,b,z,a,c,u,v) in zip(homes,p.beds,strict=True):
        head=(a,b+1,c)
        work=(u,b+1,v)
        assert work not in desks and block(p.get(*work))==jobs[job]
        desks.add(work)
        assert marker.at==head and marker.stand==(x,b+1,z)
        assert 'part=head' in p.get(*head)
        reachable=reach(p.cells,marker.stand,flat=True,limit=28)
        for target in (head,work):
            assert around(target).intersection(reachable),('commute',marker.id,target)
            assert clear(p.get(target[0],target[1]+1,target[2])),('headroom',marker.id,target)
    unmarked={q for q,v in p.cells.items() if block(v) in jobs.values() and q not in desks}
    assert not unmarked,('additional workstations',sorted(unmarked))
    marked_boxes={m.at for m in p.markers.values() if m.kind=='loot'}
    assert {q for q,v in p.cells.items() if block(v)=='chest'}==marked_boxes
    assert len({m.at for m in p.markers.values() if m.kind=='door'})==sum(m.kind=='door' for m in p.markers.values())
    dark=[]
    for m in p.markers.values():
        assert m.stand in seen,('requires jump',m.id,m.stand)
        x,y,z=m.stand
        if m.kind=='door':
            if p.kind==0:
                assert doorway(p,m.stand),('three lanes, five steps',m.id)
            assert any((x+dx,y,z+dz) in seen and (x-dx,y,z-dz) in seen
                       and can_stand(p.cells,x+2*dx,y,z+2*dz)
                       and can_stand(p.cells,x-2*dx,y,z-2*dz)
                       for dx,dz in STEP.values()),('door depth',m.id,m.stand)
        if m.kind=='guard':
            assert m.at in seen
            assert m.stand in reach(p.cells,m.at,flat=True,limit=80),('guard',m.id)
        if m.kind in ('court','paddock'):
            for a in range(x-1,x+2):
                for b in range(z-1,z+2):
                    assert p.get(a,y-1,b) in ('stone_bricks','polished_andesite','polished_diorite')
                    assert all(p.get(a,y+j,b)=='air' for j in range(3)),('open court',m.id,a,b)
                    assert not any(h.stand==(a,y,b) for h in homes)
            if m.kind=='paddock':
                assert distance(shops['stable'].at,m.stand)<=100
        if m.kind in ('shop','loot','guest'):
            assert m.stand in around(m.at),('reach from side',m)
            a,h,b=m.at
            assert p.get(a,h+1,b)=='air' and p.get(x,y,z)==p.get(x,y+1,z)=='air',('sight',m.id)
            assert floor(p.get(a,h-1,b)) and floor(p.get(x,y-1,z))
            if m.kind=='shop':
                seller=min(homes,key=lambda home:distance(home.stand,m.at))
                assert seller.district==m.district and distance(seller.stand,m.at)<=100
                assert distance(seller.at,m.at)<=100
                assert p.get(x,y-1,z) in ('spruce_planks','polished_andesite','stone_bricks',
                                          'dark_oak_log axis=z','dark_oak_log axis=x'),m
            if m.kind=='loot':
                assert 'type=single' in p.get(*m.at)
                direction=dict(prop.split('=') for prop in p.get(*m.at).split()[1:])['facing']
                assert STEP[direction]==(x-a,z-b)
            if m.kind=='guest':
                assert 'part=head' in p.get(*m.at) and m.at not in {home.at for home in homes}
                assert distance(shops['inn'].at,m.at)<=64
                assert m.stand in reach(p.cells,shops['inn'].stand,flat=True,limit=8)
        if night and (n:=light(p,m.stand))<4:
            dark.append((m.id,m.stand,n))
    assert not dark,('dark markers',dark)
    return len(seen)


def clearance(p):
    def require(x,z,r,h=5,along_z=True):
        y=(level(p.variant,z) if not p.kind else 0)+1
        for d in range(-r,r+1):
            a,b=(x+d,z) if along_z else (x,z+d)
            assert floor(p.get(a,y-1,b)),('missing road',a,y,b)
            for k in range(h):
                assert p.get(a,y+k,b)=='air',('clearance',x,z,a,y+k,b,p.get(a,y+k,b))
    if p.kind:
        span=37 if p.kind==1 else 28
        for z in range(-span,span+1):
            require(0,z,3)
        return
    for z in range(35,278):
        require(0,z,3)
    for z in range(62,131):
        require(-20,z,3)
    for x in range(-178,137):
        require(x,42,3,along_z=False)
    for z in range(-274,43):
        require(-32,z,2)
    for z in range(-90,43):
        require(80,z,2)
    for x in range(32,140):
        require(x,-4,2,along_z=False)
    for z in range(42,231):
        require(88,z,2)
    for z in range(230,270):
        require(-32,z,2)
    for z in range(62,138):
        require(-34,z,1,3)
    for n in range(11):
        for s in (-1,1):
            for i in (10,11,12):
                assert can_stand(p.cells,s*i,n+1,7-n)
    # Eye rays from the main gate to the front ridgeline, and out over the sorted wood.
    for z in range(169,32,-1):
        low=level(p.variant,169)+2.62
        y=int((low+(46-low)*(169-z)/138)//1)
        assert clear(p.get(0,y,z)),('main view',0,y,z,p.get(0,y,z))
    for x in range(15,58):
        y=int(12.62-(x-14)*10/43)
        assert clear(p.get(x,y,-5)),('east view',x,y,-5,p.get(x,y,-5))

def seams(p):
    """Force the shopkeeper's bed across a negative chunk seam. Reassemble columns
    without relying on the order or on a nonnegative remainder in world space.
    """
    from struct import Struct
    record=Struct('>BbH')
    shop=next(m for m in p.markers.values() if m.kind=='shop')
    head=min((m for m in p.markers.values() if m.kind=='home'),
             key=lambda m:distance(m.stand,shop.at)).at
    facing=dict(part.split('=') for part in p.get(*head).split()[1:])['facing']
    dx,dz=STEP[facing]
    foot=head[0]-dx,head[1],head[2]-dz
    assert 'part=foot' in p.get(*foot)
    result=[]
    for turn in range(4):
        a,b=step(head[0],head[2],turn)
        c,d=step(foot[0],foot[2],turn)
        ox=-4112-max(a,c)
        oz=-8208-max(b,d)
        assert ((a+ox)//16,(b+oz)//16)!=((c+ox)//16,(d+oz)//16)
        assert ox+p.r<0 and oz+p.r<0
        parts=defaultdict(bytearray)
        palette={}
        for (x,y,z),v in p.cells.items():
            u,w=step(x,z,turn)
            cx,dx=divmod(u+ox,16)
            cz,dz=divmod(w+oz,16)
            state=rotate(v,turn)
            idx=palette.setdefault(state,len(palette))
            parts[cx,cz]+=record.pack(dx+16*dz,y,idx)
        states=tuple(palette)
        ordered=sorted(parts)
        shuffled=ordered.copy()
        Random(1456).shuffle(shuffled)
        split=len(ordered)//2
        # Check every position/state in each reconstruction. Chunk address + the
        # within-chunk mask is a bijection; an omitted page changes the total.
        for order in (ordered,reversed(ordered),shuffled,
                      (q for group in (ordered[split:],ordered[:split]) for q in group)):
            count=0
            pages=set()
            for cx,cz in order:
                assert (cx,cz) not in pages
                pages.add((cx,cz))
                for k,y,idx in record.iter_unpack(parts[cx,cz]):
                    x,z=step(16*cx+(k&15)-ox,16*cz+(k>>4)-oz,-turn)
                    assert p.cells[x,y,z]==rotate(states[idx],-turn),(x,y,z,turn)
                    count+=1
            assert len(pages)==len(parts) and count==len(p.cells)
        for m in p.markers.values():
            for x,y,z in (m.at,m.stand):
                u,w=step(x,z,turn)
                assert ((ox+u)//16,(oz+w)//16) in parts
                assert step(u,w,-turn)==(x,z)
        if p.kind==0:
            chips={( (ox+step(-11,z,turn)[0])//16, (oz+step(-11,z,turn)[1])//16 )
                   for z in range(-3,7)}
            assert len(chips)>1,('no stair seam',turn)
        result.append(len(parts))
    return result


def active_yards(p):
    """Recheck the whole inhabited plant with one, then both additions built."""
    expected={k:trace(p,k) for k in p.routes}
    for phase,profile in ((1,'industry'),(2,'service')):
        marker,=[m for m in p.markers.values() if m.kind=='extension' and m.phase==phase]
        assert marker.profile==profile and marker.at==marker.stand
        parts=p.extensions[phase]
        assert 50<=len(parts)<=8192 and p.cells.keys().isdisjoint(parts)
        lane=marker.stand[1]-1
        for x,y,z in parts:
            assert 1<=y-lane<=20 and floor(p.get(x,lane,z))
        p.cells.update(parts)
        assert check_yard_path(p,marker)
        foundations(p)
        count=checks_at_marks(p,night=False)
        clearance(p)
        assert {k:trace(p,k) for k in p.routes}==expected
        print('addition',phase,profile,len(parts),'blocks, reachable',count)
    for phase in (1,2):
        for q in p.extensions[phase]:
            del p.cells[q]


def check_yard_path(p,marker):
    x,y,z=marker.stand
    sign=1 if marker.phase==1 else -1
    for n in range(-2,13):
        for a in range(x-1,x+2):
            assert can_stand(p.cells,a,y,z+sign*n),('addition access',marker.id,a,z+sign*n)
    return True


def daytime_and_night(p,key,seen):
    """Test each route step at night with a conservative light path in six directions."""
    minimum=15
    for start,end in zip(p.routes[key],p.routes[key][1:]):
        x,y,z=start
        a,h,b=end
        d=abs(a-x)+abs(b-z)
        dx,dz=(a-x)//d,(b-z)//d
        q=start
        for n in range(d):
            if q not in seen:
                seen[q]=light(p,q)
            if seen[q]<minimum:
                minimum=seen[q]
                darkest=q
            q=move(p.cells,q,dx,dz)
    assert minimum>=3,('unlit turn',key,darkest,minimum)
    return minimum


def settlement(kind,v):
    p=make(1,kind,v)
    print(kind,v,len(p.cells),'blocks,',foundations(p),'columns,',check(p),flush=True)
    clearance(p)
    print('accessible',checks_at_marks(p),'no-jump positions')
    night={}
    for key in p.routes:
        print(key,trace(p,key),'night minimum',daytime_and_night(p,key,night))
    if not p.kind:
        interior_checks(p)
        active_yards(p)
        # Negative control. The shared flood may jump up this, the directed walk cannot.
        q=(-11,4,3)
        saved=p.cells[q]
        p.cells[q]='spruce_stairs facing=south'
        try:
            trace(p,'beams')
        except AssertionError as error:
            assert error.args[0][0]=='blocked'
        else:
            raise AssertionError('reversed stair accepted')
        finally:
            p.cells[q]=saved
    print('negative tiles',seams(p),flush=True)
    print('fixtures',Counter(block(v) for v in p.cells.values() if block(v) in
                             ('lantern','sea_lantern','shroomlight','chest','flower_pot','potted_fern')))
    print('discoveries',Counter(m.profile for m in p.markers.values() if m.kind=='loot'))


def charter():
    from charters import encode
    from hashlib import sha256
    old=BorderPlan(1)
    p=make(1,'border')
    assert (old.beds,old.cabin,old.posts)==(p.beds,p.cabin,p.posts)
    for q,state in old.cells.items():
        assert p.cells[q]==state and p.log[q]==old.log[q],('legacy override',q,state)
    print('border',check(p),'authored additions',len(p.cells)-len(old.cells))
    new=p.cells.keys()-old.cells.keys()
    for q in new:
        v=p.cells[q]
        assert block(v) not in jobs.values()
        if block(v)=='lantern':
            x,y,z=q
            parent=x,y+(1 if 'hanging=true' in v else -1),z
            assert parent in p.cells and p.log[parent]<=p.log[q],('early lamp',q,parent)
    # encode calls production, fixtures, check, and routes for all six phases x four turns.
    # Charter's own crop fix removes unsupported plants over the irrigation channels.
    data=encode(old,p)
    print('DKF3',len(data),sha256(data).hexdigest())
    for n in range(1,7):
        cells={q:v for q,v in p.cells.items() if p.log[q]<=n}
        for x,y,z in tuple(cells):
            cells.setdefault((x,0,z),'stone_bricks')
        seen=reach(cells,(0,1,1))
        active=[m for m in p.markers.values() if m.phase<=n]
        for m in active:
            assert m.stand in seen and cells.get((m.at[0],m.at[1]+1,m.at[2]),'air')=='air',m
        for phase,(job,x,y,z,bx,bz,a,b) in zip(p.cabin,p.beds):
            if phase<=n:
                assert (x,y+1,z) in seen,(n,job)
                for u,w in ((a,b),(bx,bz)):
                    assert any((u+dx,y+1,w+dz) in seen for dx,dz in STEP.values()),(n,job,u,w)
        print('stage',n,'authored',sum(d<=n for d in p.log.values()),'new',sum(p.log[q]==n for q in new),
              'walkable',len(seen),'active',','.join(m.id for m in active))


def pack():
    """Exercise the command-line encoders in this package's temporary directory.
    Run the same public navigation compiler against those decoded files, in memory.
    """
    from json import loads
    from hashlib import sha256
    from pathlib import Path
    from runpy import run_path
    from tempfile import TemporaryDirectory
    from unittest.mock import patch
    import streetmaps
    here=Path(__file__).parent
    with TemporaryDirectory(dir=here,prefix='.audit-') as folder:
        for name,extra in (('charters',[]),('charters',['--check']),('citypack',[])):
            path=str(here.parents[1]/(name+'.py'))
            with patch('sys.argv',[path,'1','--output',folder,*extra]):
                run_path(path,run_name='__main__')
        with patch.object(streetmaps,'CITIES',Path(folder)):
            for row in loads((Path(folder)/'1.json').read_text(encoding='utf-8')):
                key=Path(next(iter(row['files']))).stem
                sheet=streetmaps.Sheet(key)
                graph,nodes=streetmaps.network(sheet)
                # The first played release is the public wayfinding reference.
                # Matching counts alone missed a one-block shift beside two counters.
                if sheet.kind==0:
                    reference={'A':'3d27d3a9781dc33b714c2a2fa2cc5ac0d213225a60b89263ea9385ccb2cd6618',
                               'B':'a8dd7765457945c61aeff26138751abb4497059ee5867beaa88a2919e06a4784'}
                    assert sha256(graph).hexdigest()==reference[row['variant']],('changed public paths',key)
                print('map',key,'stops',len(sheet.stops),'nodes',len(nodes),'states',row['states'],
                      'tiles',row['tiles'],'columns',row['columns'],'hashes',row['files'])
                del sheet,graph,nodes


if __name__=='__main__':
    args=argparse.ArgumentParser(description=__doc__)
    args.add_argument('targets',nargs='*',default=['A','B','village','keep','border'])
    for target in args.parse_args().targets:
        if target=='border':
            charter()
        elif target=='pack':
            pack()
        elif target in ('A','B'):
            settlement('capital',target)
        elif target in ('village','keep'):
            settlement(target,'A')
        else:
            args.error('Choose A, B, village, keep, border or pack')
