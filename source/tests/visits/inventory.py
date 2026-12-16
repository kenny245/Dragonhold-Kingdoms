"""Audit registered city data in the packaged JAR and export review tables.
The coordinates in the tables are development evidence, not a public atlas feed.
"""
import argparse, csv, hashlib, json, sys
from collections import Counter, deque
from pathlib import Path
from struct import iter_unpack, unpack_from
from zipfile import ZipFile
from routes import packed_plan, trace, moves
from citycheck import block, clear, floor
from cityplan import KINDS, SERVICES

ROOT=Path(__file__).resolve().parents[2]
PREFIX='realm/kingdoms/'
sys.path.insert(0,str(ROOT))
from build import CACHE, JAR, districts


def csv_table(directory,name,fields,rows):
    with (directory/name).open('w',encoding='utf-8-sig',newline='') as out:
        table=csv.writer(out)
        table.writerow(fields.split())
        table.writerows(rows)


def silhouette(cells,axis):
    top={}
    for p in cells:
        u=p[axis]
        top[u]=max(top.get(u,-32),p[1])
    points=['M'+str(min(top))+',32']
    last=-32
    for u in range(min(top),max(top)+1):
        y=top.get(u,-32)
        if y!=last:
            points.extend((f'H{u}',f'V{-y}'))
            last=y
    return ''.join(points)+f'H{max(top)+1}V32Z'


def outline(directory,rows):
    h=105+len(rows)*181
    out=[f'<svg xmlns="http://www.w3.org/2000/svg" width="1480" height="{h}" viewBox="0 0 1480 {h}">',
         '<title>王都对照 · 两向最高实物列</title>',
         '<rect width="100%" height="100%" fill="#fbf7ed"/>',
         '<g font-family="Microsoft YaHei,sans-serif" font-size="17" fill="#263438">',
         '<text x="30" y="43" font-size="25">王都轮廓　/　同一比例</text>',
         '<text x="30" y="76">从已打包的固定列投影，含树木。浅线标出本地基准面。横向、纵向一像素均为一格，不含天然山体和施工后的新增房屋。</text>',
         '<text x="546" y="43">正面 · 横轴 X</text><text x="1190" y="43">侧面 · 横轴 Z</text>']
    for i,(label,front,side) in enumerate(rows):
        y=225+i*181
        out.append(f'<text x="30" y="{y-35}">{label}</text>')
        for x,path in [(484,front),(1148,side)]:
            out.append(f'<path d="{path}" transform="translate({x} {y})" fill="#344247"/>')
            out.append(f'<path d="M{x-304} {y}h608" stroke="#bfa46d" stroke-width="1"/>')
    out.append('</g></svg>')
    (directory/'skyline.svg').write_text('\n'.join(out),encoding='utf8')


def walking_distances(plan):
    """Independent, jump-free distances through the fixed part of the build."""
    start=plan.markers['south'].stand
    distances={start:0}
    queue=deque([start])
    while queue:
        pos=queue.popleft()
        for nxt,action,_ in moves(plan.cells,pos,False):
            if nxt not in distances:
                distances[nxt]=distances[pos]+1
                queue.append(nxt)
    return distances


def check_paths(name, cells, streets, walks):
    # Reaching the next stop via a detour is insufficient. The arrows and
    # the recorded walks must still work during construction, step by step.
    if streets[:4]!=b'DKR1':raise ValueError(('street format',name))
    count=unpack_from('>H',streets,7)[0]
    for x,y,z in iter_unpack('>hhh',streets[11:11+6*count]):
        for b in (y,y+1):
            pos=x,b,z
            if not clear(cells.get(pos,'air')):
                raise ValueError(('blocked public street',name,pos,cells[pos]))
    for route,rows in walks.items():
        for at,step in zip(rows,rows[1:]):
            if not any(q==step[:3] and move==step[3] for q,move,_ in moves(cells,at[:3],False)):
                raise ValueError(('blocked walking step',name,route,at[:3],step[:3]))


def yards(plan,name,streets,walks):
    """An obstruction on one plot must not make the other plot a dead end."""
    from copy import copy
    tasks=plan.additions[0]+plan.additions[1]
    assert len(dict(tasks))==len(tasks) and not any(q in plan.cells for q,_ in tasks),name
    for phases in ((1,), (2,), (1,2)):
        expanded=copy(plan)
        expanded.cells=plan.cells.copy()
        for n in phases:expanded.cells.update(plan.additions[n-1])
        check_paths((name,phases),expanded.cells,streets,walks)
        reached=walking_distances(expanded)
        for m in plan.markers.values():
            if not m.phase or m.phase in phases or m.kind=='extension':
                if m.stand not in reached:raise ValueError(('yard interrupts access',name,phases,m.id,m.stand))
        for route,stops in plan.routes.items():
            for q in stops:
                if q not in reached:raise ValueError(('yard interrupts walk',name,phases,route,q))
        yield (name,'+'.join(map(str,phases)),len(expanded.cells)-len(plan.cells),len(reached))
        del reached,expanded


def audit(path,directory,full):
    directory.mkdir(exist_ok=True,parents=True)
    with ZipFile(path) as z:
        files=set(z.namelist())
        districts(z,files,complete=full)
        names=z.read(PREFIX+'cities/index.txt').decode('ascii').splitlines()
        streets={k:z.read(PREFIX+'streets/'+k+'.dkr') for k in names if '-0-' in k}
        countries=json.loads(z.read(PREFIX+'crowns.json'))
        labels=[json.loads(z.read(f'assets/dragonkingdoms/lang/{lang}.json')) for lang in ('en_us','zh_cn')]
    footprints=[];marks=[];jobs=[];runs=[];outlines=[];keys=set();growth=[]
    for name in names:
        a,b,v=name.split('-')
        h,t=int(a),int(b)
        p=packed_plan(path,h,KINDS[t],v)
        count=Counter(point.kind for point in p.markers.values())
        digits=[(min(pos[k] for pos in p.cells),max(pos[k] for pos in p.cells)) for k in range(3)]
        spans=[hi-lo+1 for lo,hi in digits]
        homes=[m for m in p.markers.values() if m.kind=='home']
        assert len(homes)==len(p.beds) and count['guard']==len(p.patrols),name
        for m,bed in zip(homes,p.beds):
            role,x,y,z,bx,bz,dx,dz=bed
            assert m.stand==(x,y+1,z) and m.at==(bx,y+1,bz) and m.profile==role,(name,m.id)
            jobs.append((name,m.district,m.id,role,m.stand,m.at,(dx,y+1,dz)))
        distances=walking_distances(p)
        stalls=set()
        for m in p.markers.values():
            uid=f'1/{3*h+t}/{v}/{m.district}/{m.id}'
            if uid in keys:raise ValueError(('Duplicate point',uid))
            keys.add(uid)
            if m.kind in ('gate','court','shop','landmark','relief','delivery','dock','extension') and (
                    m.phase==0 or m.kind=='extension'):
                terms=['district.'+m.district]
                families={'shop':'service','landmark':'landmark','delivery':'delivery','extension':'yard','dock':'dock'}
                if m.kind in families:terms.append(families[m.kind]+'.'+m.profile)
                for key in terms:
                    assert all(lang.get('dragonkingdoms.atlas.'+key) for lang in labels),(name,m.id,key)
            if m.kind=='shop':
                text=m.district+'/'+m.id
                n=0
                for c in text:n=(31*n+ord(c)) & 0x7fffffff
                if n in stalls:raise ValueError(('Duplicate shop key',uid))
                stalls.add(n)
            if m.kind=='loot':
                table=f'data/dragonkingdoms/loot_tables/discovery/{h}/{m.profile}.json'
                assert table in files and block(p.cells[m.at])=='chest',(name,m.id)
            steps=distances.get(m.stand)
            if steps is None and (not m.phase or m.kind=='extension'):
                if full:raise ValueError(('unreachable without jumping',name,m.kind,m.id,m.stand))
                print('Review pedestrian access',name,m.kind,m.id,m.stand)
            marks.append((uid,name,m.district,m.id,m.kind,m.profile,m.phase,m.at,m.stand,steps))
        cityname=countries[h]['places'][t]
        walks={k:trace(p,k,True) for k in sorted(p.routes)}
        if t==0:
            assert {m.profile for m in p.markers.values()if m.kind=='shop'}==set(SERVICES)
            assert count['door']>=24 and 24<=len(homes)<=40 and len(p.routes)>=3
            assert all(0<n<=8192 for n in p.yards)
            if full:
                check_paths(name,p.cells,streets[name],walks)
                growth.extend(yards(p,name,streets[name],walks))
            outlines.append((cityname+' '+v,silhouette(p.cells,0),silhouette(p.cells,2)))
        covered=sum(1 for x,y,z in p.cells if floor(p.cells[x,y,z]) and
            clear(p.cells.get((x,y+1,z),'air')) and clear(p.cells.get((x,y+2,z),'air')))
        footprints.append((name,cityname,*spans,len(p.cells),p.panels,count['door'],len(homes),
            count['guard'],count['shop'],count['loot'],*p.yards,covered))
        for k,trail in walks.items():
            rise=sum(max(0,b[1]-a[1]) for a,b in zip(trail,trail[1:]))
            runs.append((name,k,trail[0][:3],trail[-1][:3],len(trail)-1,rise,len(p.routes[k])))
        del p
    csv_table(directory,'buildings.csv','plan place span_x span_y span_z fixed_blocks slices doors homes guards shops loot works_1 works_2 surfaces',footprints)
    csv_table(directory,'markers.csv','variant_id plan district id kind profile phase at stand steps_from_gate',marks)
    csv_table(directory,'addresses.csv','plan district id occupation stand bed work',jobs)
    csv_table(directory,'trails.csv','plan route from to steps ascent waypoints',runs)
    if growth:csv_table(directory,'additions.csv','plan completed added_blocks reachable_positions',growth)
    outline(directory,outlines)
    sha=hashlib.sha256(path.read_bytes()).hexdigest()
    (directory/'package.sha256').write_text(sha+'  '+path.name+'\n',encoding='ascii')
    print('Verified',len(names),'plans',len(keys),'points',len(jobs),'addresses',len(runs),'walks',sha)

if __name__=='__main__':
    args=argparse.ArgumentParser(description=__doc__)
    args.add_argument('--jar',type=Path,default=CACHE/JAR)
    args.add_argument('--output',type=Path,default=CACHE/'inventory')
    args.add_argument('--complete',action='store_true')
    options=args.parse_args()
    audit(options.jar,options.output,options.complete)
