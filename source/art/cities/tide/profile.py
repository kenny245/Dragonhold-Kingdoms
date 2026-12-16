"""Generate a compact vector survey from the authored blocks, with no image library."""
from collections import defaultdict
from itertools import groupby
from pathlib import Path
from cityplan import make
from .verify import DOORS, segment

PAPER = '#fffdf6'
INK = '#163a43'
WATER = '#8ad2da'
TILE = '#b5694a'
COPPER = '#317c76'
STONE = '#e7d6b2'
VERGE = '#92aa78'
PATHS = {'freight':'#694a3a','old_manifest':'#744f99','lantern':'#087799','nine_counters':'#c7472d'}
KEYS = ('stable','inn','market','exchange','guild','gems','royal','books','smith')


def text(x,y,label,size=16,fill=INK,weight=400,align='start',halo=False):
    edge = ' stroke="#fffdf6" stroke-width="4" paint-order="stroke"' if halo else ''
    return (f'<text x="{x:g}" y="{y:g}" font-size="{size}" font-weight="{weight}" '
            f'text-anchor="{align}" fill="{fill}"{edge}>{label}</text>')


def top_view(p,box):
    """2x2 sample cells preserve the outline of roofs and the open water."""
    x0,z0,x1,z1 = box
    tiles = {}
    for (x,y,z),state in p.cells.items():
        if not (x0<=x<x1 and z0<=z<z1):
            continue
        cell = x//2,z//2
        if cell not in tiles or y>tiles[cell][0]:
            tiles[cell] = y,state
    def colour(q):
        if q not in tiles:
            return ''
        y,state = tiles[q]
        if 'water'==state:
            return WATER
        if 'leaves' in state:
            return VERGE
        if y<5 or y<=9 and q[1]<-36:
            return STONE
        if 'copper' in state or 'prismarine' in state:
            return COPPER
        return TILE
    paths = defaultdict(list)
    for z in range(z0//2,z1//2):
        row = range(x0//2,x1//2)
        for mat,run in groupby(row,lambda x:colour((x,z))):
            if mat:
                x = list(run)
                paths[mat].append(f'M{x[0]*2} {2*z}h{2*len(x)}v2H{x[0]*2}Z')
    return [f'<path d="{"".join(v)}" fill="{k}"/>' for k,v in paths.items()]


def routes(p):
    result = []
    for label,colour in PATHS.items():
        points = p.routes[label]
        line = [points[0]]
        for start,end in zip(points,points[1:]):
            line.extend(segment(p.cells,start,end)[1:])
        last = None
        trace = []
        for (x,_,z),(a,_,b) in zip(line,line[1:]):
            direction = x-a,z-b
            if last!=direction:
                trace.append(f'{x},{z}')
            last = direction
        trace.append(f'{line[-1][0]},{line[-1][2]}')
        result.append(f'<polyline fill="none" points="{" ".join(trace)}" stroke="{colour}" '
                      'stroke-width="1.5" stroke-linejoin="round"/>')
    for i,key in enumerate(KEYS,1):
        x,_,z = p.markers['shop_'+key].stand
        result.append(f'<circle cx="{x}" cy="{z}" r="6.6" fill="{INK}" stroke="{PAPER}"/>')
        result.append(text(x,z+3.6,i,10,PAPER,700,'middle'))
    return result


def elevation(p,x,y,s):
    heights = {}
    for a,h,_ in p.cells:
        heights[a] = max(h+1,heights.get(a,0))
    d = []
    for a in range(min(heights),max(heights)+1):
        h = heights.get(a,0)
        d.append(f'V{-h}h1')
    return (f'<g transform="translate({x} {y}) scale({s})">'
            f'<path d="M{min(heights)} 0{"".join(d)}V0Z" fill="#393939"/></g>')


def register(rows,p,site):
    """Developer list. Nothing here is part of the player's live map."""
    beds = iter(p.beds)
    def coord(q):
        return ','.join(str(k) for k in q)
    def record(phase,district,kind,key,profile,at,stand,desk='',face=''):
        rows.append('\t'.join(map(str,(site,phase,district,kind,key,profile,
                                      coord(at),coord(stand),stand[1]-1,desk or '-',face or '-'))))
    for m in p.markers.values():
        desk = face = ''
        if m.kind=='home':
            _,_,h,_,_,_,a,b = next(beds)
            desk = coord((a,h+1,b))
        elif m.kind=='door':
            face, = (side for side,keys in DOORS.items() if m.id in keys.split())
        record(m.phase,m.district,m.kind,m.id,m.profile,m.at,m.stand,desk,face)
    if site=='border':
        from charters import production
        from cityplan import BorderPlan
        from frontier import POST_PHASES
        for i,(phase,bed) in enumerate(zip(p.cabin,p.beds)):
            role,x,h,z,a,b,u,v = bed
            record(phase,'legacy','home',i,role,(a,h+1,b),(x,h+1,z),coord((u,h+1,v)))
        for i,(phase,post) in enumerate(zip(POST_PHASES,p.posts)):
            role,x,h,z,u,v = post
            record(phase,'legacy','guard',i,role,(x,h+1,z),(u,h+1,v))
        for m in production(BorderPlan(5),p):
            x,_,z = m.at
            stand = {'crop':(-2,1,z),'log':(4,1,z),'quarry':(x,1,18)}[m.profile]
            record(m.phase,m.district,m.kind,m.id,m.profile,m.at,stand)


def draw():
    rows = ['site\tphase\tdistrict\tkind\tid\tprofile\tat\tstand\tfloor_y\tdesk\tfront']
    svg = ['<svg xmlns="http://www.w3.org/2000/svg" width="1440" height="1110" '
           'viewBox="0 0 1440 1110" lang="zh-CN">',
           '<title>碧潮港实建平面、通行路线与南向去色轮廓</title>',
           '<desc>程序按首建方块最高层绘制，左图含两侧产业和四条步行线，右图放大内陆货街。</desc>',
           '<style>text{font-family:"Microsoft YaHei","Noto Sans CJK SC",sans-serif}</style>',
           f'<rect width="1440" height="1110" fill="{PAPER}"/>',
           text(52,60,'碧潮港　两岸商宅与北台',34,INK,700),
           text(1388,56,'澜帆王国   /   05　　　　首建几何   ·   北 ↑',18,INK,600,'end'),
           '<path d="M52 83H1388M52 780H1388M52 965H1388" fill="none" stroke="#a7b5ae"/>',
           text(52,115,'A　外口至内港',20,INK,700),
           text(52,140,'按两格方格内的最高方块取色。四色线是沿各折点求出的无跳跃路线。',15),
           text(880,115,'B　旱码头与货街',20,INK,700),
           text(880,140,'放大南段。封边在 Z 80，货街不接海路。',15),
           '<rect x="52" y="155" width="794" height="601" fill="#f3f0e6"/>',
           '<rect x="880" y="155" width="508" height="601" fill="#f3f0e6"/>']
    p = make(5)
    register(rows,p,'capital-A')
    svg.append('<g transform="translate(450 361) scale(1.29)">')
    svg.extend(top_view(p,(-284,-146,284,294)))
    svg.extend(routes(p))
    svg.append('<path d="M0 292V2" stroke="#135779" stroke-width="2" stroke-dasharray="5 3"/>')
    for x,z,t in ((-250,92,'西盐场'),(251,81,'东木行'),(0,-148,'北台会见厅'),
                  (-136,-93,'西井庭'),(120,-103,'书街'),(-91,222,'陆门'),
                  (85,201,'灯塔'),(0,266,'外港'),(-22,299,'南口'),(-23,-9,'内港')):
        svg.append(text(x,z,t,12,INK,700,'middle',True))
    for x,z in ((-204,24),(208,40)):
        svg.append(f'<rect x="{x-8}" y="{z-8}" width="16" height="16" fill="none" '
                   'stroke="#815079" stroke-dasharray="3 1.5" stroke-width="1.8"/>')
    svg.append('</g>')
    svg.append(elevation(p,475,938,1.42))
    del p
    p = make(5,variant='B')
    register(rows,p,'capital-B')
    svg.append('<g transform="translate(1122 283) scale(1.86)">')
    svg.extend(top_view(p,(-126,-66,140,236)))
    for x,z,t in ((0,55,'折券桥'),(0,77,'封边'),(-68,94,'鱼厅'),
                  (54,79,'车架棚'),(1,120,'货街'),(1,143,'横廊'),
                  (1,184,'陆路双门'),(58,200,'铜灯')):
        svg.append(text(x,z,t,8.5,INK,700,'middle',True))
    svg.append('</g>')
    del p
    svg.extend((text(67,732,'0',14),text(194,732,'100 格',14),
                '<path d="M70 713v5h129v-5" stroke="#163a43" stroke-width="2" fill="none"/>',
                text(894,741,'沿货街北行，过横廊后西转进鱼市。',15),
                text(52,817,'南向去色轮廓',20,INK,700),
                text(52,842,'各列取最高点，按相同纵横比例投影。村哨另行放大。',15),
                text(568,841,'铜顶灯塔  +69',14,INK,500),
                text(70,958,'碧潮港 A',14), text(952,958,'织网村',14),text(1195,958,'望帆塔',14)))
    for kind,x in (('village',1021),('keep',1273)):
        p = make(5,kind)
        register(rows,p,kind+'-A')
        svg.append(elevation(p,x,938,2.3))
        del p
    for i,(label,col) in enumerate(zip(('货运','旧货号','登灯','九柜'),PATHS.values())):
        x = 54+132*i
        svg.append(f'<path d="M{x} 996h34" stroke="{col}" stroke-width="4"/>')
        svg.append(text(x+45,1002,label))
    svg.append(text(633,1002,'柜台编号按九柜回路排序。虚线框为两处扩建场地，蓝色虚线为船航中线。',16))
    for i,label in enumerate(('马厩','旅馆','鱼市','兑换','商会','珠宝','王室工坊','书图','铁匠'),1):
        svg.append(text(54+150*(i-1),1043,f'{i}　{label}',17,INK,700))
    svg.append(text(54,1082,'这张图不含程序过渡带、天然地形和实机画面。精确脚位、最窄截面与待实走项目见 CHECKS.md。',15))
    register(rows,make(5,'border'),'border')
    Path(__file__).with_name('register.tsv').write_bytes(('\n'.join(rows)+'\n').encode('utf8'))
    svg.append('</svg>')
    Path(__file__).with_name('survey.svg').write_bytes(('\n'.join(svg)+'\n').encode('utf8'))


if __name__=='__main__':
    draw()
