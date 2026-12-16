"""Two engineering plates made from the same authoring cells as citypack."""
from collections import defaultdict
from itertools import pairwise
from pathlib import Path
from xml.etree import ElementTree

from citycheck import block
from cityplan import make
from .audit import path
from .streets import grade, CART


def sheet(w,h,title):
    return [f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}" lang="zh-CN">',
            f'<title>{title}</title><rect width="{w}" height="{h}" fill="#fffaf2"/>',
            '<g font-family="Microsoft YaHei, Noto Sans CJK SC, sans-serif" fill="#412a23">',
            f'<text x="44" y="53" font-size="31" font-weight="bold">{title}</text>']


def finish(out,name):
    out.append('</g></svg>')
    payload=('\n'.join(out)+'\n').encode()
    ElementTree.fromstring(payload)
    Path(__file__).with_name(name).write_bytes(payload)


def footprint(p):
    """Select the highest block in each column. One map square spans 4x4."""
    top={}
    for (x,y,z),s in p.cells.items():
        if y>top.get((x,z),(-99,None))[0]:
            top[x,z]=(y,block(s))
    grid={}
    for (x,z),(y,s) in top.items():
        if s=='water':
            level=7
        elif s.endswith('_leaves') or s in ('azalea','flowering_azalea'):
            level=6
        elif y>grade(p.variant,z)+3:
            level=5 if y>grade(p.variant,z)+11 else 4
        elif s in ('smooth_sandstone','cut_sandstone','smooth_red_sandstone'):
            level=3
        else:
            level=2 if y>12 else 1
        cell=x//4,z//4
        grid[cell]=max(level,grid.get(cell,0))
    groups=defaultdict(list)
    for z in range(-73,73):
        x=-73
        while x<73:
            level=grid.get((x,z))
            start=x
            x+=1
            while x<73 and grid.get((x,z))==level:
                x+=1
            if level:
                groups[level].append(f'M{start} {z}h{x-start}v1h{start-x}Z')
    return ''.join(f'<path fill="#{c}" d="{"".join(groups[i])}"/>' for i,c in enumerate(
        ('f1ddbf','debd90','e5c294','bd7652','863835','70935b','27808c'),1))


def tour(p,waypoints):
    corners=[waypoints[0]]
    last=None
    for a,b in pairwise(waypoints):
        for start,end in pairwise(path(p.cells,a,b)):
            delta=end[0]-start[0],end[2]-start[2]
            if last and delta!=last:
                corners.append(start)
            last=delta
    corners.append(waypoints[-1])
    return ' '.join(f'{x},{z}' for x,y,z in corners)


def map_sheet(p):
    out=sheet(1360,1020,'赫日城　/　竣工总图与三条回路')
    out.extend(['<text x="46" y="88" font-size="17">赤砂王国　第 6 国　·　A 版蓝图俯视，北为 −Z。每小格汇总 4 × 4 列，水面和树冠优先显示。</text>',
                '<rect x="44" y="120" width="847" height="847" fill="#fff5e3" stroke="#b98b62"/>',
                '<g transform="translate(467.5 543.5) scale(1.45)">',
                '<g transform="scale(4)" shape-rendering="crispEdges" id="blocks">',
                footprint(p),'</g>'])
    for x,z,X,Z,w in CART:
        out.append(f'<path d="M{x} {z}L{X} {Z}" stroke="#613324" stroke-width="3" fill="none"/>')
    for m in p.markers.values():
        x,_,z=m.stand
        if m.kind=='door':
            out.append(f'<circle cx="{x}" cy="{z}" r="1.8" fill="#381b14"/>')
        elif m.kind=='shop':
            out.append(f'<circle cx="{x}" cy="{z}" r="3.5" fill="#fff0be" stroke="#7c2424" stroke-width="1.8"/>')
    for x,z in ((224,54),(-132,209)):
        out.append(f'<rect x="{x}" y="{z}" width="16" height="16" stroke="#572862" stroke-width="1.8" stroke-dasharray="4 2" fill="none"/>')
    out.append('<g font-size="11" font-weight="bold" text-anchor="middle" stroke="#fff7e8" stroke-width="3" paint-order="stroke">')
    for x,z,tag in ((22,-272,'北蓄水池'),(23,-202,'日轮台 · 王廷'),(-4,-142,'王室工坊'),
                    (-48,-105,'分水院'),(72,-34,'刻漏楼'),(-126,-31,'井巷'),
                    (-92,40,'染坊街'),(-17,65,'陶市'),(70,63,'商会坊'),(92,156,'客商庭'),
                    (-217,66,'西南果园'),(198,45,'东窑场'),(238,-32,'东门'),(-31,211,'南荫院'),
                    (-32,268,'南门'),(251,78,'① 晒坯场'),(-136,241,'② 歇脚院')):
        out.append(f'<text x="{x}" y="{z}">{tag}</text>')
    out.extend(['</g><g fill="#56301f"><path d="M260 -270l-7 22 7-4 7 4Z"/>',
                '<text x="255" y="-232" font-size="10">北</text>',
                '<path d="M-271 261v5h64v-5m-32 0v5" fill="none" stroke="#56301f"/>',
                '<text x="-271" y="280" font-size="10">64 格</text></g></g>',
                '<text x="46" y="997" font-size="15">黑点为入口，黄圈为柜台，深棕线为主轴，紫框为扩建范围。空白处保留原地形。未标出隐藏奖励。</text>'])
    details=(('访市','南门至九柜中的六处','由陶市穿厅出货，','再到客栈和马院。','#98441e'),
             ('上台','蓄水室与宫苑高台','登日轮台，经刻漏楼','与屋顶连道回客栈。','#246f81'),
             ('送坯','东门至窑场和果园','取泥、制坯、看成品，','经井巷转入果园。','#5f7034'))
    for i,((name,points),(title,tag,note,line,colour)) in enumerate(zip(p.routes.items(),details)):
        top=120+282*i
        out.extend([f'<path d="M923 {top}H1320" stroke="#b98b62"/>',
                    f'<text x="927" y="{top+37}" font-size="24" font-weight="bold" fill="{colour}">0{i+1}　{title}</text>',
                    f'<g transform="translate(1030 {top+151}) scale(.36)">',
                    '<use href="#blocks" opacity=".48"/>',
                    f'<polyline points="{tour(p,points)}" fill="none" stroke="{colour}" stroke-width="5" stroke-linejoin="round"/>',
                    '</g>',
                    f'<text x="1140" y="{top+108}" font-size="17" font-weight="bold">{tag}</text>',
                    f'<text x="1140" y="{top+148}" font-size="16">{note}</text>',
                    f'<text x="1140" y="{top+177}" font-size="16">{line}</text>'])
    out.append('<text x="925" y="991" font-size="14">回路为逐段无跳最短格路。实走时间须在游戏里另测。</text>')
    finish(out,'built.svg')


def silhouette(cells,left,y0,scale,layers):
    out=[]
    for start,end,tone in layers:
        high={}
        for x,y,z in cells:
            if start<=z<=end:
                high[x]=max(high.get(x,0),y+1)
        if not high:
            continue
        lo,hi=min(high),max(high)
        moves=[f'M{lo} 0']
        prev=0
        for x in range(lo,hi+1):
            h=high.get(x,0)
            if h!=prev:
                moves.append(f'H{x}V{-h}')
                prev=h
        moves.append(f'H{hi+1}V0Z')
        out.append(f'<path transform="translate({left} {y0}) scale({scale})" fill="#{tone}" d="{"".join(moves)}"/>')
    return '\n'.join(out)


def main():
    out=sheet(1350,815,'赤砂王国　/　南向去色轮廓')
    out.append('<text x="45" y="87" font-size="17">按方块最高点投影。浅灰为宫苑及高园，中灰为井巷、商会和刻漏楼，深灰为荫院、客商庭和果园。</text>')
    for variant,baseline in (('A',292),('B',530)):
        p=make(6,'capital',variant)
        if variant=='A':
            map_sheet(p)
        out.append(f'<text x="44" y="{baseline-140}" font-size="21">赫日城 {variant}　/　每格 2.2 像素</text>')
        out.append(silhouette(p.cells,675,baseline,2.2,((-292,-104,'a8a8a8'),(-103,103,'747474'),(104,292,'373737'))))
        out.append(f'<path d="M44 {baseline}H1305" stroke="#999"/>')
        del p
    for kind,title,x in (('village','赤陶村',244),('keep','砂门关',684),('border','边镇第六期',1090)):
        p=make(6,kind)
        out.append(f'<text x="{x-165}" y="607" font-size="19">{title}　/　每格 5 像素</text>')
        out.append(silhouette(p.cells,x,766,5,((-50,50,'4c4c4c'),)))
        del p
    out.append('<text x="44" y="800" font-size="15">显示本国初建方块。省略天然地貌、人物和扩建工程，边镇显示六期累计结构。图形仅用于核对形体。</text>')
    finish(out,'outline.svg')


if __name__=='__main__':
    main()
