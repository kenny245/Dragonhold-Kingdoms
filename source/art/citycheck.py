"""Offline geometry checks in local block coordinates. No simulation of vanilla NPC goals."""
from collections import Counter, deque
from functools import lru_cache
from cityplan import CityPlan, make, SERVICES
from marches import jobs, DIR
from approach import district_routes

SIDES = ((0,1),(-1,0),(0,-1),(1,0))
STEP = dict(zip(DIR,SIDES))


@lru_cache(None)
def block(state):
    return state.partition(' ')[0]


@lru_cache(None)
def clear(state):
    name=block(state)
    return name in {'air','cave_air','vine','grass','tall_grass','fern','ladder','wheat','beetroots','carrots',
                    'potatoes','snow','torch','wall_torch','soul_torch','soul_wall_torch','dead_bush','tripwire',
                    'azure_bluet','cornflower','oxeye_daisy','poppy','dandelion','lily_of_the_valley'} or (
        name.endswith(('_carpet','_sign','_banner','_sapling','_tulip','_button')) or
        name.endswith('_door') and name!='iron_door')


def building_clearance(additions):
    """Foot positions that will lose floor-level or head clearance as the plots fill."""
    return {(x,feet,z) for (x,y,z),state in additions if not clear(state)
            for feet in (y,y-1)}


@lru_cache(None)
def floor(state):
    name=block(state)
    return not clear(state) and not name.endswith(('_wall','_fence','_gate','_pane','_bed','_trapdoor','_candle',
        '_sapling','_banner','_pressure_plate','_rod')) and name not in {
            'water','lava','fire','iron_bars','cactus','chain','campfire','soul_campfire','flower_pot',
            'lantern','soul_lantern','chest','cobweb','azalea','end_rod','brewing_stand','bamboo','scaffolding'}


def flood(cells,origin):
    """Feet graph, doors openable on foot, one-block steps and ladders. No swimming."""
    def state(x,y,z):
        return cells.get((x,y,z),'air')
    def free(x,y,z):
        return clear(state(x,y,z)) and clear(state(x,y+1,z))
    def allowed(x,y,z):
        return free(x,y,z) and (floor(state(x,y-1,z)) or block(state(x,y,z))=='ladder')
    if not allowed(*origin):
        return set()
    seen={origin}
    todo=deque([origin])
    while todo:
        x,y,z=todo.popleft()
        for dx,dz in SIDES:
            for b in (y,y+1,y-1):
                nxt=(x+dx,b,z+dz)
                if nxt in seen:
                    break
                if not allowed(*nxt):
                    continue
                if b>y and not clear(state(x,y+2,z)) or b<y and not clear(state(x+dx,y+1,z+dz)):
                    continue
                seen.add(nxt)
                todo.append(nxt)
                break
        if block(state(x,y,z))=='ladder':
            for b in (y+1,y-1):
                nxt=(x,b,z)
                if nxt not in seen and free(*nxt):
                    todo.append(nxt)
                    seen.add(nxt)
    return seen


def defects(p, *, quota=True):
    cells=p.cells
    markers=list(p.markers.values())
    if hasattr(p,'cabin'):
        p.sanity()
        for n in range(1,7):
            district_routes(p,n)
        if quota:
            for kind,minimum in [('shop',1),('loot',2)]:
                if sum(m.kind==kind for m in markers)<minimum:
                    yield ('missing border marker',kind)
        for m in markers:
            if m.at not in cells or m.phase!=p.log[m.at]:
                yield ('marker phase',m.id,m.phase,m.at,p.log.get(m.at))
        return
    if quota:
        count=Counter(m.kind for m in markers)
        if p.kind==0:
            for kind,minimum in [('gate',2),('court',1),('shop',9),('guest',1),('paddock',1),('door',24),
                                 ('home',24),('landmark',4),('extension',2)]:
                if count[kind]<minimum:
                    yield ('missing',kind,minimum,count[kind])
            if count['home']>40 or count['home']!=len(p.beds):
                yield ('household count',count['home'],len(p.beds))
            if sorted(m.profile for m in markers if m.kind=='extension')!=['industry','service']:
                yield ('expected one industry yard and one service yard',)
            if not 12<=count['loot']<=18:
                yield ('discovery count',count['loot'])
            if len({m.district for m in markers})<8:
                yield ('districts',len({m.district for m in markers}))
            if len({m.district for m in markers if m.kind=='loot'})<4:
                yield ('loot must be spread across four districts',)
            profiles={m.profile for m in markers if m.kind=='shop'}
            for s in SERVICES:
                if s not in profiles:
                    yield ('service',s)
            if len(p.routes)<3:
                yield ('routes',len(p.routes))
            if set(p.extensions)!={1,2}:
                yield ('extensions',set(p.extensions))
        elif count['shop']<1 or count['loot']<(3 if p.kind==1 else 1):
            yield ('village or keep services',count)
    gate=p.markers.get('south')
    if gate is None or gate.kind!='gate':
        yield ('missing south gate',)
        return
    if quota and p.kind==0:
        x,y,z=gate.stand
        for offset in range(-3,4):
            if not (floor(p.get(x,y-1,z+offset)) and clear(p.get(x,y,z+offset)) and clear(p.get(x,y+1,z+offset))):
                yield ('main gate threshold',x,y,z+offset)
        for marker in markers:
            if marker.kind=='paddock':
                x,y,z=marker.stand
                for dx in (-1,0,1):
                    for dz in (-1,0,1):
                        if not (floor(p.get(x+dx,y-1,z+dz)) and clear(p.get(x+dx,y,z+dz)) and
                                clear(p.get(x+dx,y+1,z+dz)) and p.get(x+dx,y+2,z+dz)=='air'):
                            yield ('horse delivery',x+dx,y,z+dz)
            if marker.kind=='guest' and any(marker.at==(bx,b+1,bz) for _,_,b,_,bx,bz,_,_ in p.beds):
                yield ('room uses a resident bed',marker.id)
    occupied=set()
    for k,extra in p.extensions.items():
        if not extra or len(extra)>8192:
            yield ('extension capacity',k,len(extra))
            continue
        for a in extra:
            if a in cells or a in occupied:
                yield ('two phases write the same block',k,a)
            occupied.add(a)
            x,y,z=a
            if not any((x,y-d,z) in cells and floor(cells[x,y-d,z]) for d in range(1,22)):
                yield ('extension needs an existing base',k,a)
    for (x,y,z),state in cells.items():
        if max(abs(x),abs(z))>p.r or not -32<=y<=120:
            yield ('bounds',x,y,z,state)
        name=block(state)
        if name.endswith(('_door','_bed')) or name in {'chest','trapped_chest'}:
            props=dict(pair.split('=') for pair in state.split()[1:])
            facing=props.get('facing','north')
            if name.endswith('_door'):
                low=props.get('half','lower')=='lower'
                other=cells.get((x,y+(1 if low else -1),z),'')
                if block(other)!=name or ('half=upper' in other)==(not low):
                    yield ('door pair',(x,y,z),state,other)
            elif name.endswith('_bed'):
                head=props.get('part','foot')=='head'
                dx,dz=STEP[facing]
                s=-1 if head else 1
                other=cells.get((x+dx*s,y,z+dz*s),'')
                if block(other)!=name or ('part=head' in other)==head or 'facing='+facing not in other:
                    yield ('bed pair',(x,y,z),state,other)
            elif props.get('type','single')!='single':
                side=props['type']
                dx,dz=STEP[DIR[(DIR.index(facing)+(1 if side=='left' else -1))%4]]
                other=cells.get((x+dx,y,z+dz),'')
                if block(other)!=name or 'type='+('right' if side=='left' else 'left') not in other:
                    yield ('chest pair',(x,y,z),state,other)
    seen=flood(cells,gate.stand)
    def adjacent(at):
        x,y,z=at
        return any((x+dx,y,z+dz) in seen for dx,dz in SIDES)
    def describe(at):
        x,y,z=at
        return [cells.get((x,b,z),'air') for b in range(y-1,y+2)]
    if not seen:
        yield ('blocked gate',gate.stand,describe(gate.stand))
        return
    targets=set()
    for m in markers:
        if m.kind in ('shop','loot'):
            if m.at in targets or m.phase!=0:
                yield ('duplicate or delayed fixed target',m.id,m.at)
            targets.add(m.at)
            if m.kind=='loot' and any(v in cells.get(m.at,'') for v in ('type=left','type=right')):
                yield ('discovery must be a single chest',m.at)
        if (m.phase==0 or m.kind=='extension') and m.stand not in seen:
            yield ('unreachable',m.id,m.stand,describe(m.stand))
        if m.kind=='guard' and m.at not in seen:
            yield ('unreachable patrol',m.id,m.at)
        if m.kind in ('shop','loot','guest'):
            state=(p.extensions[m.phase] if m.phase else cells).get(m.at,'air')
            if state=='air' or m.kind=='loot' and block(state)!='chest' or m.kind=='guest' and '_bed' not in state:
                yield ('wrong target',m.id,m.at,state)
            if sum(abs(a-b) for a,b in zip(m.at,m.stand))>4:
                yield ('stand too far',m.id,m.at,m.stand)
            if m.kind=='loot' and not clear(cells.get((m.at[0],m.at[1]+1,m.at[2]),'air')):
                yield ('lid blocked',m.id,m.at)
            if m.kind=='shop' and not m.phase and not any(
                (m.at[0]-x)**2+(m.at[1]-y-1)**2+(m.at[2]-z)**2<=100 for job,x,y,z,*_ in p.beds):
                yield ('no local shopkeeper within 10 blocks',m.id,m.at)
    for job,x,y,z,bx,bz,jx,jz in p.beds:
        bed=(bx,y+1,bz)
        work=(jx,y+1,jz)
        if (x,y+1,z) not in seen or 'part=head' not in cells.get(bed,'') or not adjacent(bed):
            yield ('bed and access',job,bed)
        if block(cells.get(work,''))!=jobs[job] or not adjacent(work):
            yield ('work and access',job,work)
    for kind,points in p.routes.items():
        for n,q in enumerate(points):
            if q not in seen:
                yield ('route interrupted',kind,n,q,describe(q))


def check(p, *, quota=True):
    fails=list(defects(p,quota=quota))
    if fails:
        raise ValueError(str(len(fails))+' geometry errors\n'+'\n'.join(map(str,fails[:80])))
    return Counter(m.kind for m in p.markers.values())


def fixture():
    p=CityPlan(3)
    p.line(-3,0,-40,3,164,'bricks')
    p.mark('gate','south',(0,1,164))
    p.mark('door','hall',(0,1,-40))
    check(p,quota=False)
    p.fill(-3,1,17,3,3,17,'stone_bricks')
    assert any(f[:2]==('unreachable','hall') for f in defects(p,quota=False))
    print('Walkable approach accepted. Sealed passage rejected.')


if __name__=='__main__':
    import sys
    if len(sys.argv)==1:
        fixture()
    else:
        h,kind,variant=sys.argv[1:4]
        p=make(int(h),kind,variant)
        print(h,kind,variant,len(p.cells),'blocks',check(p,quota='partial' not in sys.argv))
