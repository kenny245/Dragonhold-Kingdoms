"""Project the current geometry into review diagrams. Does not render a game scene."""
from collections import defaultdict
from pathlib import Path
from xml.etree import ElementTree
from cityplan import make
from citycheck import block
from .canopy import RING
from .layout import BROOK, EXTENSIONS, GATES, OAK, PLOTS, YARDS
from .streets import grade, paths
from .walk import path

INK='#183b34'
GOLD='#e8d490'
PAPER='#faf7ed'
MUTED='#47665a'
NAMES={
    'ring':('环市','农贸 商会 兑换 铁匠 马厩 旅馆 王室工坊 珠宝 橡实廊','#945125'),
    'herbs':('药草庭','书图铺 蜂房 晒草房 医舍 压蜜坊 箍桶所','#43724c'),
    'boughs':('鹿冠庭','鹿冠圆厅 档房 议事屋','#6a4051'),
    'gates':('两门驿院','行客舍 东驿舍 辎重屋','#3d6076'),
    'grove':('编篱里','苇屋 编筐户 陶匠家 织工家 革匠家','#82603a'),
    'songs':('誓歌庭','誓歌石环 合唱室 抄写室 管乐工房 守林屋','#526b7b'),
    'craft':('树脂院','剖木场 制灯坊 扎篱屋 制屏坊','#8a4b33'),
    'coppice':('萌芽林','剪枝场 晒枝库 炭棚','#45693c'),
    'nursery':('接穗圃','种库 接穗房 筐棚 陶盆坊 育苗房 榨果坊 调釉坊','#396d61'),
}
COLOURS={'ring_market':'#bd5122','antler_bridge':'#156882','timber':'#506929','oath_walk':'#87435d'}


def label(x,y,title,size=16,color=INK,align='start',bold=False):
    return (f'<text x="{x}" y="{y}" font-size="{size}" fill="{color}" text-anchor="{align}" '
            f'font-weight="{700 if bold else 400}">{title}</text>')


def line(points,color,width,dash=''):
    coords=' '.join(f'{x},{z}' for x,z in points)
    stroke=f' stroke-dasharray="{dash}"' if dash else ''
    return (f'<polyline fill="none" stroke="{color}" stroke-width="{width}" '
            f'points="{coords}"{stroke}/>')


def rect(x,y,w,h,colour):
    return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="{colour}"/>'


def disk(x,y,r,colour,edge='none',stroke=0):
    return (f'<circle cx="{x}" cy="{y}" r="{r}" fill="{colour}" '
            f'stroke="{edge}" stroke-width="{stroke}"/>')


def save(name,title,size,content):
    w,h=size
    contents=[f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">',
              f'<title>{title}</title>',rect(0,0,w,h,PAPER),
              '<g font-family="Microsoft YaHei, DengXian, sans-serif" stroke-linejoin="round" stroke-linecap="round">',
              *content,'</g></svg>']
    xml='\n'.join(contents)+'\n'
    ElementTree.fromstring(xml)
    Path(__file__).with_name(name).write_bytes(xml.encode('utf8'))


def groups(cells):
    """Horizontal runs of actual occupied blocks, in half-open SVG rectangles."""
    rows=defaultdict(set)
    for x,y in cells:
        rows[y].add(x)
    result=[]
    for y,xs in sorted(rows.items()):
        last=left=None
        for x in sorted(xs):
            if last is None or x!=last+1:
                if last is not None:
                    result.append(f'M{left} {y}H{last+1}v1H{left}Z')
                left=x
            last=x
        result.append(f'M{left} {y}H{last+1}v1H{left}Z')
    return ''.join(result)


def shape(cells,colour):
    return f'<path fill="{colour}" d="{groups(cells)}"/>'


def bends(trail):
    result=[trail[0]]
    for a,b,c in zip(trail,trail[1:],trail[2:]):
        if a[0]+c[0]!=2*b[0] or a[2]+c[2]!=2*b[2]:
            result.append(b)
    result.append(trail[-1])
    return [(x,z) for x,_,z in result]


def key(out,lengths):
    out.extend([label(1210,167,'沿街查找',29,INK,bold=True),
                label(1210,203,'编号对应屋檐及门庭包络，浅色小院为露天作业区。',18,MUTED)])
    n=1
    y=254
    for district,lots in PLOTS.items():
        title,words,colour=NAMES[district]
        names=words.split()
        assert len(lots)==len(names)
        out.extend([disk(1218,y-7,6,colour),label(1236,y,title,21,colour,bold=True)])
        for row in (names[:5],names[5:]):
            if row:
                y+=31
                out.append(label(1210,y,'　'.join(f'{n+i:02} {name}' for i,name in enumerate(row)),18))
                n+=len(row)
        y+=40
    out.extend([line([(1210,y-15),(1748,y-15)],'#adbfad',1),label(1210,y+21,'步行回路',23,bold=True)])
    for i,route in enumerate(COLOURS):
        title=('九柜','树冠','林材','誓歌')[i]+f'　{lengths[route]:,} 步'
        x=1210+i%2*260
        v=y+63+i//2*37
        out.extend([line([(x,v-7),(x+28,v-7)],list(COLOURS.values())[i],5),label(x+42,v,title,18)])
    out.extend([label(1210,y+154,'Ⅰ　西林晒枝棚　　Ⅱ　东圃接驳亭',18,INK,bold=True),
                label(1210,y+186,'红虚线指进城视线。里程为相邻格步数。',17,MUTED)])


def atlas(p):
    out=[rect(0,0,1800,96,INK),label(54,63,'林环堡',39,PAPER,bold=True),
         label(237,61,'苍鹿王国　 /　林地版 A 的街巷、屋院与步行回路',23,GOLD),
         label(1746,60,'04　　P4　·　成品总图',18,PAPER,'end'),
         '<g transform="translate(608 685) scale(1.8)">',
         rect(-292,-292,584,584,'#e8ebd9'),rect(-292,-292,584,104,'#cedfc5'),
         rect(-292,-188,584,103,'#dae5cb'),rect(-292,216,584,76,'#f2e7cc')]
    for a in range(-250,251,50):
        out += [line([(a,-292),(a,292)],'#a8baa8',.4,'2 5'),
                line([(-292,a),(292,a)],'#a8baa8',.4,'2 5'),
                label(a,-299,str(a),9,MUTED,'middle'),
                label(-298,a+3,str(a),9,MUTED,'end')]
    for z,delta in ((-193,4),(-89,4),(215,2)):
        for b in (z,z+delta):
            out.append(line([(-292,b),(292,b)],'#98a88d',.65))
    # Project the silhouette of the actual canopies. Do not fill the unused ground.
    crowns={(x,z) for (x,y,z),state in p.cells.items() if block(state).endswith('_leaves')
            and y>=grade('A',z)+4}
    out.append(shape(crowns,'#9db784'))
    out.extend([line(BROOK,'#9cb5a4',11),line(BROOK,'#539394',5),
                disk(-12,73,8,'#72a7a4')])
    for _,_,x,z,_,_ in YARDS:
        out.append(disk(x,z,8,'#d4c28d','#b5a471',.7))
    for level,tone in ((1.6,'#c7aa71'),(0,'#fff5d3')):
        for _,points,w in paths():
            out.append(line(points,tone,w*2+1+level))
        out.append(line([(OAK[0]+x,OAK[2]+z) for x,z in RING],tone,5+level))
    lengths={}
    for name,points in p.routes.items():
        trail=[points[0]]
        for a,b in zip(points,points[1:]):
            trail.extend(path(p.cells,a,b)[1:])
        lengths[name]=len(trail)-1
        out.append(line(bends(trail),COLOURS[name],1.7))
    out.extend([line([(0,275),(0,195)],'#ac3425',1.6,'4 3'),
                line([(279,-58),(112,-32)],'#ac3425',1.6,'4 3'),
                line([(62,75),(70,-28)],'#ac3425',1.3,'4 3'),
                line([(86,-28),(108,-28)],INK,4),line([(86,-28),(108,-28)],'#ebcf81',2)])
    n=0
    for district,lots in PLOTS.items():
        for key_id,x,z,r in lots:
            n+=1
            colour=NAMES[district][2]
            out.extend([disk(x,z,r,colour,PAPER,.7),
                        disk(x,z,r-2,'none',GOLD,.42),label(x,z+3.1,f'{n:02}',9,PAPER,'middle',True)])
    for name,(x,z) in GATES.items():
        out.append(f'<path transform="translate({x} {z}) rotate({90 if name=="east" else 0})" '
                   f'stroke="{INK}" stroke-width="3.5" fill="none" d="M-12 4L-5 0H5L12 4M-5 0V-4M5 0V-4"/>')
    for name,(x,z) in EXTENSIONS.items():
        out.extend([f'<rect x="{x-8}" y="{z-8}" width="16" height="16" fill="#fae3bf" '
                    'stroke="#924d2c" stroke-width="1.4" stroke-dasharray="2 2"/>',
                    label(x,z+3.5,'I' if name=='industry' else 'II',10,'#853817','middle',True)])
    for x,z,title in ((0,195,'栎'),(112,-32,'台')):
        out.extend([disk(x,z,8,'#29533e',PAPER,1),label(x,z+3.5,title,9,PAPER,'middle',True)])
    for x,z,title in ((-277,-254,'+8 / +3'),(-277,-144,'+4 / +2'),(-277,-56,'0 / 0'),(-277,249,'−2 / 0')):
        out.append(label(x,z,title,10,MUTED,bold=True))
    out.extend([f'<path d="M254 -234L262 -265L270 -234L262 -240Z" fill="{INK}"/>',
                label(262,-273,'北',10,INK,'middle',True),
                line([(-273,269),(-173,269)],INK,2),line([(-223,269),(-173,269)],PAPER,1.1),
                label(-273,284,'0',9),label(-223,284,'50',9,align='middle'),
                label(-173,284,'100 格',9,align='middle'),'</g>'])
    key(out,lengths)
    out.extend([line([(54,1245),(1746,1245)],'#acbdab',1),
                label(54,1280,'+X 向东　·　+Z 向南　 /　左侧标高为 A 林地与 B 疏林的地面层　 /　45 处入口　·　32 个作业院　·　39 户',18),
                label(1746,1280,'蓝图投影　·　未作实机取景',17,MUTED,'end')])
    save('plan.svg','林环堡成品总图与步行回路',(1800,1310),out)


def frame(dx,dy,size,points,colour):
    return (f'<g transform="translate({dx} {dy}) scale({size})">'
            f'{shape(points,colour)}</g>')


def silhouette(p,x0,x1,z0,z1):
    return {(x-x0,-y-1) for x,y,z in p.cells if x0<=x<=x1 and z0<=z<=z1}


def elevations():
    slate='#303735'
    out=[rect(0,0,1800,96,INK),label(54,63,'从街面到树梢',38,PAPER,bold=True),
         label(399,60,'林环堡　 /　南向正投影与桥头剖面',23,GOLD),
         label(1746,60,'04　　P4　·　方块轮廓',18,PAPER,'end'),
         label(54,153,'01　林环堡 A　 /　南面全景',25,bold=True),
         label(1746,151,'横纵同尺度　·　不含自然地形与过渡带',17,MUTED,'end')]
    for i,v in enumerate('AB'):
        p=make(4,'capital',v)
        if not i:
            out.extend([frame(54,315,2.9,silhouette(p,-292,292,-292,292),slate),
                        line([(54,315),(1746,315)],'#acbdab',.9)])
            atlas(p)
        x=54+i*870
        title='02　A　 /　老栎承冠' if not i else '03　B　 /　苗圃木架'
        out.extend([label(x,383,title,24,bold=True),
                    frame(x,780,8,silhouette(p,50,149,-47,-9),slate),
                    line([(x,780),(x+800,780)],'#acbdab',1),
                    label(x+158,865,'鹿冠圆厅',18,INK,'middle',True),
                    label(x+355,865,'树冠短桥',17,MUTED,'middle'),
                    label(x+498,865,'回转梯',17,MUTED,'middle'),
                    label(x+696,865,'书图铺',18,INK,'middle',True)])
        if not i:
            out.extend([line([(54,902),(1746,902)],'#acbdab',1),
                        label(54,950,'04　桥面、厅内楼梯与地窖',24,bold=True),
                        label(54,983,'地上剖至 Z −28，浅灰为后两格内的构件。地下剖至 Z −36。',17,MUTED)])
            for z,colour in ((-30,'#c8cdc0'),(-29,'#c8cdc0'),(-28,'#5a4c3b')):
                cut={(x-50,-y-1) for x,y,b in p.cells if b==z and 50<=x<=120 and 0<=y<=17}
                out.append(frame(54,1264,13,cut,colour))
            basement={(x-50,-y-1) for x,y,b in p.cells if b==-36 and y<0 and 50<=x<=91}
            out.append(frame(54,1264,13,basement,'#5a4c3b'))
            out.extend([line([(54,1264),(977,1264)],MUTED,1),
                        line([(54+13*30,1264-13*13),(54+13*64,1264-13*13)],'#b9502c',2),
                        line([(54+13*47,1264-13),(54+13*52,1264-13)],'#2c7290',3),
                        label(1016,1045,'桥面 +12　 /　脚位 +13',22,'#a44d28',bold=True),
                        label(1016,1085,'由东向西进入圆厅。栏杆之间净宽三格，',18),
                        label(1016,1116,'树台和厅内各有楼梯，桥外另设一条落地梯。',18),
                        label(1016,1188,'货道 ±0　 /　脚位 +1',22,'#24647e',bold=True),
                        label(1016,1229,'蓝线标明桥下货道。五格宽的中心路面',18),
                        label(1016,1260,'保留五格净高，过桥的访客与居民在此分流。',18),
                        label(1016,1320,'西侧地窖地面 −6，主厅最高灯室地面 +24。',18,MUTED)])
        del p
    out.append(line([(54,1382),(1746,1382)],'#acbdab',1))
    for kind,x,y,s,r,title in (
        ('village',54,1595,7,38,'05　栎叶村　 /　老树与晒药坪'),
        ('keep',671,1595,6,29,'06　青枝寨　 /　转折木栅'),
        ('border',1230,1595,5,28,'07　边镇　 /　六期合成'),
    ):
        p=make(4,kind)
        out.extend([frame(x,y,s,silhouette(p,-r,r,-r,r),slate),
                    label(x,1644,title,20,INK,bold=True)])
        del p
    out.extend([line([(54,1684),(1746,1684)],'#acbdab',1),
                label(54,1720,'02 与 03 使用同一比例。最下排按各据点单独缩放。',17,MUTED),
                label(1746,1720,'蓝图投影　·　未作实机取景',17,MUTED,'end')])
    save('section.svg','林环堡实物轮廓、桥头剖面和腹地立面',(1800,1750),out)


def inventory(p,site):
    from citycheck import STEP
    from cityplan import BorderPlan, Mark
    from charters import production
    from frontier import POST_PHASES
    from marches import DIR
    from .layout import PORCHES
    rows={}
    points=list(p.markers.values())
    if site=='border':
        points.extend(production(BorderPlan(4),p))
        for i,(rank,bed) in enumerate(zip(p.cabin,p.beds)):
            job,x,y,z,bx,bz,a,b=bed
            points.append(Mark('home',f'charter_home_{i}',(bx,y+1,bz),job,(x,y+1,z),'charter',rank))
        for i,(rank,post) in enumerate(zip(POST_PHASES,p.posts)):
            role,x,y,z,a,b=post
            points.append(Mark('guard',f'charter_guard_{i}',(x,y+1,z),str(role),(a,y+1,b),'charter',rank))
    work=iter(p.beds)
    for m in points:
        station='—'
        direction='—'
        stand=m.stand
        x,y,z=m.at
        if m.kind=='home':
            _,_,b,_,_,_,a,c=next(work)
            station=(a,b+1,c)
        if m.kind=='work':
            stand={'crop':(-2,1,z),'quarry':(x,1,18),'log':(4,1,z)}[m.profile]
        if m.kind in ('shop','loot','guest','work'):
            dx,dz=x-stand[0],z-stand[2]
            direction=next(k for k,(i,j) in STEP.items() if i*dx+j*dz>0)
        elif m.kind=='door':
            if site=='capital':
                key_id={'door_oak_hall':'court','door_acorn':'acorn_court','herbarium':'books'}.get(
                    m.id,m.id.removeprefix('door_'))
                direction=DIR[(PORCHES[key_id][0]+2)%4]
            else:
                direction=next(f.split('=')[1] for f in p.get(*m.at).split() if f.startswith('facing='))
        rows[m.id]=((site,m.phase,m.district,m.kind,m.id,m.profile,direction),
                    (m.at,stand,station),block(p.get(*m.at)))
    return rows


def locations():
    lines=['site\tphase\tdistrict\tkind\tid\tprofile\tlook\tat_A\tstand_A\tdesk_A\tat_B\tstand_B\tdesk_B\tblock_A']
    for site in ('capital','village','keep','border'):
        first=inventory(make(4,site),site)
        second=inventory(make(4,site,'B'),site) if site!='border' else {}
        for k,(fields,positions,material) in first.items():
            if second:
                assert second[k][0]==fields
            other=second[k][1] if second else ('—','—','—')
            lines.append('\t'.join(map(str,(*fields,*positions,*other,material))))
    Path(__file__).with_name('locations.tsv').write_bytes(('\n'.join(lines)+'\n').encode('utf8'))


if __name__=='__main__':
    elevations()
    locations()
