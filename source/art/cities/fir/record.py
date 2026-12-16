"""Regenerate the measured plate and the playing notes from the authored blocks.
With --check compare in memory. No user world or shared resources are opened.
"""
from collections import defaultdict
from pathlib import Path
from argparse import ArgumentParser
from xml.etree import ElementTree

from citycheck import block
from cityplan import make
from .audit import INTERIORS,reach,trace
from .timber import level

HERE=Path(__file__).parent
INK='#18334a'
CLAY='#ad512f'
SEA='#076e71'
PLUM='#7c548a'
PAPER='#faf7ed'

NAMES={
    'winter_hall':'重檐长厅 · 雪具间、长桌、暖炉、双阶梁廊和两侧厨库',
    'guard_lodge':'卫队屋 · 格栅、炉台和阁上贮柴',
    'chancery':'文库 · 两列藏书和阁上阅览桌',
    'stone_council':'议事堂 · 王廷、听席和两侧环廊',
    'market_hall':'带顶市廊 · 农贸柜、果筐、卧间及四对货架',
    'factor':'商会 · 货账、临巷挑窗和账册阁',
    'assay':'兑换所 · 带栏验色室和等候长凳',
    'map_house':'书图铺 · 卷架与上层制图间',
    'sawsmith':'铁匠铺 · 低炉罩、锯架和内侧锻台',
    'amber_cut':'琥珀铺 · 原石、浅石框、琥珀柜和吊饰',
    'beamwright':'王室工坊 · 缩小梁架、木瓦搭接与阁上堆料',
    'inn':'冬道旅店 · 窗边暖座、餐席、独立客床和分色卧铺',
    'post_stable':'换驮马院 · 鞍具架、交割通道、马栏和草垛',
    'relay_lodge':'递信长屋 · 分信桌和信使席',
    'netter':'渔网屋 · 网坠、卷网托座及院内网棚',
    'weaver':'织户 · 双织架、卷布、外棚和石烟道',
    'tanner':'鞣革长屋 · 张皮架、干式浸槽、上层晾杆与皮棚',
    'pitchman':'漆匠屋 · 侧门和低披漆棚',
    'copyist':'抄本屋 · 纸卷压架、抄写桌和临街阅览窗室',
    'cooper':'箍桶铺 · 横向门面、桶板和院中桶坯',
    'sled_runner':'橇匠屋 · 底层备材和贮柴阁',
    'glazier':'玻璃铺 · 样板及临坡工作面',
    'old_cart':'旧驿居 · 路图与手记',
    'cobbler':'鞋匠屋 · 鞋楦、炉边和晾皮棚',
    'old_store':'旧仓 · 分层货捆、木端刻记与行商阁箱',
    'measuring':'量材所 · 分级记录和楼上账册',
    'smokehouse':'熏房 · 盐床、切台、柴间、三排晾架和干燥柜',
    'drawknife':'刨料间 · 去皮木架及样材',
    'wheelwright':'车轮坊 · 窗旁两架轮坯',
    'saw_shed':'锯木棚 · 通行料床、锯台和侧卧间',
    'forester':'林场屋 · 伐木工的长凳及料架',
    'resin_house':'松脂窖 · 桌样、六级下行梯和地下双排料架',
    'packhouse':'驮袋屋 · 装驮架、折叠布包与干草',
    'fuel':'贮柴楼 · 抬高储柴层和窄院',
    'resin_market':'松脂柜 · 农贸、熟食和休息间',
    'tapper':'采脂户 · 分材台与楼上晒料',
    'village_curer':'制皮户 · 阁上晾架',
    'woodlands':'织户 · 羊毛和围炉长凳',
    'supply':'补给屋 · 通路边柜台和储备',
    'snow_gear':'雪具屋 · 内炉、冬衣和上层库房',
}
LINKS={'winter_hall':'caller','market_hall':'market_home','saw_shed':'sawyer_home'}
ROUTES={'market':'九柜冬道','beams':'梁廊与分材庭','resin':'松脂窖与旧仓阁'}
VIEWS=(
    ('南林缘远景',0,268,0,'北','从两侧杉林看锯木棚和冬道'),
    ('南路中景',0,194,0,'东北','提梁架、待分级的短木和南门'),
    ('南门人眼',0,169,0,'北，微仰','看门洞如何框住长厅屋脊'),
    ('南门上层',0,163,8,'北','从横桥看市廊、驿街和高脊'),
    ('进市场',0,137,0,'西北','第一处岔口与市廊钟架'),
    ('农贸柜',-24,119,0,'西','正对柜面，右侧是可进的店主卧间'),
    ('铁匠铺内',19,83,0,'西南','石炉、加工台与后巷'),
    ('王室工坊',70,87,0,'西北','看刨料台、梁头与瓦样'),
    ('西路远处',-178,42,0,'东','看偏置的单侧门廊和长脊'),
    ('西门人眼',-160,42,0,'东','由门洞看织户和远处大厅'),
    ('西路近处',-122,42,0,'东北','第一处横巷与低棚'),
    ('普通住宅',-106,10,0,'北','从生活区看织架及卧间'),
    ('楼上挑窗',-95,-34,5,'东','看街面，转身看抄本室'),
    ('长厅入口',0,42,0,'北，仰视','三层挑檐和带枝形纹样的高山墙'),
    ('长厅室内',0,8,0,'北','琥珀炉床、长桌与跨梁'),
    ('楼梯脚',-11,7,0,'北，微仰','木端记号及十级三宽楼梯'),
    ('东窗梁上',14,-5,10,'东，俯视','越过栏杆看分材庭'),
    ('熏房上层',112,-52,5,'北','晾肉架及下层楼梯口'),
    ('蓝顶石堡',44,-108,0,'北','两个侧院和蓝顶议事堂'),
    ('王廷',40,-128,0,'北偏东','从听席外侧斜看会面位置和座台'),
    ('夜路岔口',-87,-98,0,'东','白色木端、石盏和仓门'),
    ('旧仓阁',-72,-116,5,'南','穿木屏后沿阁道找箱'),
    ('松脂地下室',-86,-254,-6,'西','两排暖色料架和窖底箱'),
    ('北栈外缘',-32,-274,0,'南','薪柴堆、林地和抬升收口'),
    ('干沟回望',94,231,0,'东北','看沉泥池干床和木护栏'),
)


def point(q):
    return '('+','.join(map(str,q))+')'


def camera_table(p):
    accessible=reach(p.cells,p.markers['south'].stand)
    lines=['## 寒枝堡取景脚位','',
           '按未旋转的局部坐标，朝向随落位一起旋转。两版都从同一平面位置取景。表中为脚部和下一格地面，眼高须另加。全部脚位在实物蓝图上检查，等待客户端取景。','',
           '| 场景 | (x,z) | A 脚 / 地 | B 脚 / 地 | 面朝 | 看什么 |',
           '| --- | --- | ---: | ---: | --- | --- |']
    for label,x,z,dy,direction,view in VIEWS:
        y=level('B',z)+dy
        assert (x,y+1,z) in accessible,(label,x,y+1,z)
        lines.append(f'| {label} | ({x},{z}) | {dy+1} / {dy} | {y+1} / {y} | {direction} | {view} |')
    lines+=['','### 室内复拍','',
            '下列镜头为返修后的静态检查位。A、B 脚位按局部方块坐标。朝向随城市旋转，俯仰角为正朝下。锯匠铺、琥珀铺和王室工坊保留原柜位，复拍优先看侧边的炉罩、玻璃陈列和梁架。王廷两处都沿侧席拍摄，避开中央会面位置。','',
            '| 镜头 | 主体 | A 脚位 | B 脚位 | 水平角 | 俯仰角 |',
            '| --- | --- | --- | --- | ---: | ---: |']
    for key,label,x,z,dy,yaw,pitch,*materials in INTERIORS:
        a=(x,1+dy,z)
        b=(x,level('B',z)+dy+1,z)
        assert b in accessible,key
        lines.append(f'| {key} | {label} | {point(a)} | {point(b)} | {yaw}° | {pitch}° |')
    return lines


def inventory(p,title):
    lines=['','## '+title,'',
           '| 入口 ID | 用途及可达空间 | 入门 | 职业及居民站位 | 床头 | 工位 |',
           '| --- | --- | --- | --- | --- | --- |']
    homes={m.id:m for m in p.markers.values() if m.kind=='home'}
    desks={k:(a,y+1,b) for k,(_,x,y,z,bx,bz,a,b) in zip(homes,p.beds,strict=True)}
    used=set()
    for m in p.markers.values():
        if m.kind!='door':
            continue
        name=LINKS.get(m.id,m.id+'_home')
        if m.id=='stone_council':
            data=['—','—','—']
        else:
            data=[homes[name].profile+' '+point(homes[name].stand),point(homes[name].at),point(desks[name])]
            used.add(name)
        lines.append('| '+' | '.join([m.id,NAMES[m.id],point(m.stand),*data])+' |')
    assert used==homes.keys()
    lines+=['','| 类型 | ID | 职能 | 目标 | 顾客、巡逻终点或交互位置 |',
            '| --- | --- | --- | --- | --- |']
    for kind in ('shop','guest','paddock','gate','court','relief','delivery','extension','guard','loot'):
        for m in p.markers.values():
            if m.kind==kind:
                lines.append(f'| {kind} | {m.id} | {m.profile} | {point(m.at)} | {point(m.stand)} |')
    return lines


def notes(p):
    lines=['# 寒枝堡与腹地 · 蓝图验收坐标','',
           '数据来自 cities.fir.record。A、B 共用平面和室内高差。建筑、户位和交互清单采用 B 版 (x,脚部或目标方块 y,z)。A 版将街面归零，保留楼层高差。村、哨均为 A。工作站列登记实物，居民站位与职业由同一户位键绑定。','',
           '## 三条闭合步行线','',
           '下列折点按 B 版脚位依次走。两点之间只沿一个平面轴前进，遇坡走楼梯。路线包括进店、回到路口及返程的重复路段。脚步数为水平网格距离。耗时与碰撞感受等待实机记录。']
    for key,points in p.routes.items():
        steps,rise,width,narrow=trace(p,key)
        lines+=['',f'### {ROUTES[key]} · {steps} 格','',
                f'B 版累计升 {rise} 格，横向净宽最少 {width} 格，首处在 {point(narrow)}。','']
        for n in range(0,len(points),6):
            lines.append(f'{n//6+1}. '+' → '.join(map(point,points[n:n+6])))
    lines+=['',*camera_table(p),*inventory(p,'寒枝堡')]
    return lines

def paths(pixels):
    """Compress adjacent cells into unbroken horizontal runs of the same ink."""
    rows=defaultdict(list)
    for (x,y),colour in pixels.items():
        rows[y].append((x,colour))
    strokes=defaultdict(list)
    for y,row in sorted(rows.items()):
        row.sort()
        begin=0
        for stop in range(1,len(row)+1):
            if stop==len(row) or row[stop][0]!=row[stop-1][0]+1 or row[stop][1]!=row[begin][1]:
                x,c=row[begin]
                strokes[c].append(f'M{x} {y}h{stop-begin}v1H{x}Z')
                begin=stop
    return '\n'.join(f'<path fill="{c}" d="{"".join(runs[n:n+100])}"/>'
                     for c,runs in strokes.items() for n in range(0,len(runs),100))


def plate(p):
    top={}
    for (x,y,z),v in p.cells.items():
        if y>top.get((x,z),(-99,None))[0]:
            top[x,z]=y,block(v)
    pixels={}
    for (x,z),(y,name) in top.items():
        h=y-level(p.variant,z)
        if name=='spruce_leaves':
            c='#658673'
        elif name=='cyan_terracotta':
            c='#78a0ac'
        elif h>22:
            c='#263e58'
        elif h>10:
            c='#496384' if not name.startswith('spruce') else '#865838'
        elif h>4:
            c='#6b8299' if not name.startswith('spruce') else '#ac7a52'
        elif h>0:
            c='#b88a61'
        elif name in ('coarse_dirt','podzol','grass_block'):
            c='#c7c8a6'
        elif 'log' in name or 'planks' in name:
            c='#cfb08b'
        else:
            c='#fffaf0'
        pixels[x,z]=c
    parts=[paths(pixels)]
    for z in (-222,-170,-77,49,148,214):
        parts.append(f'<path d="M-179 {z}H154" stroke="#58766d" stroke-width=".65" stroke-dasharray="2 2"/>')
    for key,c in (('market',CLAY),('beams',SEA),('resin',PLUM)):
        pts=' '.join(f'{x},{z}' for x,y,z in p.routes[key])
        parts.append(f'<polyline points="{pts}" fill="none" stroke="{PAPER}" stroke-width="2.5"/>')
        parts.append(f'<polyline points="{pts}" fill="none" stroke="{c}" stroke-width="1.45"/>')
    for m in p.markers.values():
        x,y,z=m.stand
        if m.kind=='extension':
            parts.append(f'<rect x="{x-8}" y="{235 if m.phase==1 else -207}" width="16" height="16" fill="#f2cb9b" stroke="#a25139" stroke-width="1"/>')
        if m.kind=='shop':
            parts.append(f'<circle cx="{x}" cy="{z}" r="2.5" fill="{PAPER}" stroke="{INK}" stroke-width="1"/>')
    for x,z,label in ((-87,-270,'松脂窖'),(-19,-264,'北栈'),(-32,-196,'Ⅱ'),(43,-162,'蓝顶石堡'),
                      (-68,-114,'旧仓阁'),(-137,-62,'长屋街'),(111,-55,'熏房'),(59,-37,'分材庭'),
                      (0,-13,'长厅'),(-162,22,'西门'),(-16,92,'市廊'),(46,72,'工坊街'),
                      (22,126,'旅店'),(65,128,'马院'),(-35,160,'南门'),(23,177,'伐木场'),
                      (-33,260,'锯木棚'),(84,246,'Ⅰ'),(114,235,'沉泥池')):
        parts.append(f'<text x="{x}" y="{z}" font-size="7.8" text-anchor="middle" stroke="{PAPER}" stroke-width="2" paint-order="stroke" font-weight="bold">{label}</text>')
    return ''.join(parts)


def silhouette(p,bounds,left,base,scale):
    x1,x2,z1,z2=bounds
    levels={}
    for (x,y,z),v in p.cells.items():
        if x1<=x<=x2 and z1<=z<=z2 and 'leaves' not in v and 'banner' not in v:
            levels[x-x1,-y-1]='#303e4b'
    return f'<g transform="translate({left},{base}) scale({scale})">{paths(levels)}</g>'


def measured(p):
    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="1680" height="1440" viewBox="0 0 1680 1440" font-family="Microsoft YaHei,Noto Sans CJK SC,sans-serif" font-size="18" fill="{INK}" lang="zh-CN">
<title>寒枝堡 · 坡地 B 版实测总图与去色轮廓</title>
<desc>图形按蓝图列顶和南向正投影生成。彩线为三条实测回路。左图上北下南，未画列保留地貌底色。</desc>
<rect width="1680" height="1440" fill="{PAPER}"/>
<text x="52" y="66" font-size="36" font-weight="bold">寒枝堡</text>
<text x="234" y="62" font-size="24">实测街区与屋脊　/　B 版</text>
<text x="1625" y="61" text-anchor="end">霜杉王国　01　·　方块投影　·　未做客户端取景</text>
<path d="M52 91H1628M853 117V1388" stroke="#a1b0b6"/>
<rect x="51" y="120" width="770" height="1218" fill="#dce8d7"/>
<g transform="translate(460 728) scale(2.1)" shape-rendering="crispEdges">{plate(p)}</g>
<path d="M787 148l-10 29 10-5 10 5Z"/><text x="787" y="199" text-anchor="middle">北</text>
<path d="M584 1305h210m-210-6v12m105-12v12m105-12v12" stroke="{INK}" stroke-width="2"/>
<text x="688" y="1291" text-anchor="middle">100 格</text>
<text x="51" y="1376" font-size="17">浅绿为未绘列，虚线为坡折，白圆为顾客脚位。Ⅰ 干燥棚，Ⅱ 换驮驿。</text>
<text x="51" y="1407" font-size="17">东为 +x，南为 +z。左图取初建列顶，不含地形过渡带。青灰水沟采用干床。</text>
<g font-size="23" font-weight="bold">
<text x="895" y="146">重檐长厅与蓝顶石堡</text>
<text x="895" y="527">西街北排　·　漆匠屋、抄本屋和箍桶铺</text>
<text x="895" y="814">从市廊到工坊街</text>
</g>
<text x="895" y="178">三个檐口分开收住外廊、侧厅与高窗，石堡塔群退到北面。</text>
{silhouette(p,(-24,92,-161,36),914,471,5.9)}
{silhouette(p,(-151,-53,-54,-22),903,757,7)}
{silhouette(p,(-88,88,63,133),896,963,4.1)}
<path d="M890 471H1627M890 757H1627M890 976H1627" stroke="#9eaab2"/>
<text x="895" y="1022" font-size="22" font-weight="bold">松脂村</text>
<text x="1300" y="1022" font-size="22" font-weight="bold">雪线哨所</text>
"""


def files():
    p=make(1,'capital','B')
    lines=notes(p)
    svg=measured(p)
    del p
    for kind,title,bounds,left in (('village','松脂村',(-35,35,-37,37),904),
                                   ('keep','雪线哨所',(-28,28,-28,28),1310)):
        p=make(1,kind)
        lines.extend(inventory(p,title))
        svg+=silhouette(p,bounds,left,1169,4.7)
        del p
    svg+=f"""
<path d="M890 1169H1248M1290 1169H1627M890 1231H1627" stroke="#9eaab2"/>
<text x="895" y="1207" font-size="17">上列各按局部范围投影，去除树叶和旗号。村、哨同尺度。</text>
<g font-size="19" font-weight="bold">
<path d="M895 1271H951" stroke="{CLAY}" stroke-width="5"/><text x="968" y="1278">九柜冬道　 1,338 格　/　农贸、商会、工坊、旅店和马院</text>
<path d="M895 1319H951" stroke="{SEA}" stroke-width="5"/><text x="968" y="1326">梁廊回路　　 724 格　/　分材庭、熏房和石堡</text>
<path d="M895 1367H951" stroke="{PLUM}" stroke-width="5"/><text x="968" y="1374">北栈回路　 1,030 格　/　松脂窖、旧仓阁和贮柴巷</text>
</g>
</svg>
"""
    ElementTree.fromstring(svg)
    return {'survey.svg':svg,'ACCESS.md':'\n'.join(lines)+'\n'}


if __name__=='__main__':
    parser=ArgumentParser(description=__doc__)
    parser.add_argument('--check',action='store_true')
    args=parser.parse_args()
    for name,data in files().items():
        path=HERE/name
        if args.check:
            assert path.read_text(encoding='utf-8')==data,name
        else:
            path.write_bytes(data.encode('utf-8'))
        print(name,len(data.encode('utf-8')),'bytes')
