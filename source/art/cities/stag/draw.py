"""Redraw the planning map and the neutral elevations from this package only."""
from pathlib import Path
from .layout import BROOK, EXTENSIONS, GATES, OAK, PLOTS, ROADS
from .sample import RING, section

INK = '#183b34'
GOLD = '#e8d490'
PAPER = '#faf7ed'


def label(x, y, title, size=16, color=INK, align='start', weight='400'):
    return (f'<text x="{x}" y="{y}" font-size="{size}" fill="{color}" text-anchor="{align}" '
            f'font-weight="{weight}">{title}</text>')


def line(points, color, width, dash=''):
    coords = ' '.join(f'{x},{z}' for x, z in points)
    stroke = f' stroke-dasharray="{dash}"' if dash else ''
    return (f'<polyline fill="none" stroke="{color}" stroke-width="{width}" '
            f'points="{coords}"{stroke}/>')


def save(name, title, size, content):
    w, h = size
    contents = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">',
                f'<title>{title}</title>', f'<rect width="{w}" height="{h}" fill="{PAPER}"/>',
                '<g font-family="Microsoft YaHei, DengXian, sans-serif" stroke-linejoin="round" stroke-linecap="round">',
                *content, '</g></svg>']
    Path(__file__).with_name(name).write_bytes(('\n'.join(contents)+'\n').encode())


def atlas():
    out = [f'<rect width="1500" height="92" fill="{INK}"/>',
           label(42, 58, '林环堡', 39, PAPER, weight='700'),
           label(201, 55, '苍鹿王国　 /　东部林界　 ·　街区、坡线与桥口', 21, GOLD),
           label(1455, 55, '04　　P4　 ·　施工前总图', 18, PAPER, 'end'),
           '<g transform="translate(500 580) scale(1.5)">',
           '<rect x="-292" y="-292" width="584" height="584" fill="#e8e8d1" stroke="#89a18a"/>',
           '<path fill="#d8e1c4" d="M-292 -292H292V-83Q214 -53 131 -99T-50 -74T-292 -31Z"/>',
           '<path fill="#c7d8ba" d="M-292 -292H292V-177Q232 -122 157 -181T-65 -177T-292 -149Z"/>',
           '<path fill="#d5dfbf" d="M-292 127Q-106 196 -13 163T157 197T292 148V292H-292Z"/>',
           '<path fill="#f4ebcb" d="M-93 71L-18 1L68 65L77 135L26 201L-104 152Z"/>',
           '<path fill="#e1dab7" d="M-269 20L-175 36L-109 5L-95 102L-177 131L-277 110Z"/>',
           '<path fill="#d1dfbd" d="M140 3L260 -31L275 164L128 154L169 88Z"/>']
    for a in range(-200, 201, 100):
        out += [line([(a,-292),(a,292)], '#acb79e', .4, '2 4'),
                line([(-292,a),(292,a)], '#acb79e', .4, '2 4'),
                label(a, -298, str(a), 9, '#556e59', 'middle'),
                label(-297, a+3, str(a), 9, '#556e59', 'end')]
    for d in (0, 8):
        out += [f'<path transform="translate(0 {d})" d="M-292 -149Q-175 -189 -65 -177T157 -181T292 -177" fill="none" stroke="#92a687" stroke-width=".75"/>',
                f'<path transform="translate(0 {d})" d="M-292 -31Q-150 -49 -50 -74T131 -99T292 -83" fill="none" stroke="#92a687" stroke-width=".75"/>',
                f'<path transform="translate(0 {d})" d="M-292 127Q-106 196 -13 163T157 197T292 148" fill="none" stroke="#92a687" stroke-width=".75"/>']
    for x, z in ((-216,-201), (-249,-123), (-219,-113), (-240,-65), (-223,-17),
                 (-123,-161), (-133,-128), (-35,-254), (94,-223), (73,-250), (180,-210),
                 (192,-166), (239,-139), (235,10), (179,74), (213,164), (255,202),
                 (110,211), (150,233), (-122,181), (-168,223), (-206,205), (-234,162)):
        out.append(f'<path transform="translate({x} {z})" fill="#9cb88c" d="M0 3a10 10 0 1 1 3-16a7 7 0 1 1 6 13a6 6 0 1 1-9 3Z"/>')
    out += [line(BROOK, '#aec6ae', 13), line(BROOK, '#578783', 5),
            line(BROOK, '#b2d4c6', 2.5), '<ellipse cx="-12" cy="73" rx="9" ry="7" fill="#578783"/>']
    for color, width in (('#9b8258', 6), ('#fff1bf', 4.5)):
        for name, points in ROADS.items():
            out.append(line(points, color, width if name not in ('resin','wattle','seed','graft') else width-2))
        out.append(line([(OAK[0]+x, OAK[2]+z) for x,z in RING], color, width))
        out.append(line([(112,-8),(112,-19),(137,-19),(137,-25)], color, width-2))
    for x, z in ((0,195), (112,-32)):
        radius = 13 if not x else 6
        out += [f'<circle cx="{x}" cy="{z}" r="{radius}" fill="#467b48" stroke="{INK}" stroke-width="1.4"/>',
                f'<circle cx="{x}" cy="{z}" r="{radius/2}" fill="#8eaa5a"/>']
    for k, (x, z) in GATES.items():
        out.append(f'<path transform="translate({x} {z}) rotate({90 if k=="east" else 0})" stroke="{INK}" stroke-width="3" fill="none" d="M-10 4L-5 0H5L10 4M-5 0V-4M5 0V-4"/>')
    for k, (x, z) in EXTENSIONS.items():
        out.append(f'<rect x="{x-8}" y="{z-8}" width="16" height="16" fill="#f6decb" stroke="#ab5622" stroke-width="1.7" stroke-dasharray="3 2"/>')
        out.append(label(x, z+4, 'I' if k=='industry' else 'II', 11, '#954125', 'middle', '700'))
    shops = ('market','guild','exchange','smith','stable','inn','royal','gems','books')
    for lots in PLOTS.values():
        for name, x, z, r in lots:
            color = INK if name in shops else '#ac642e' if name=='court' else '#6d684b'
            out.append(f'<circle cx="{x}" cy="{z}" r="{r}" fill="{color}" stroke="#f6edcc" stroke-width="1.1"/>')
            out.append(f'<circle cx="{x}" cy="{z}" r="{r-3}" stroke="{GOLD}" fill="none" stroke-width=".6"/>')
            if name in shops:
                out.append(label(x, z+3.6, str(1+shops.index(name)), 10, PAPER, 'middle', '700'))
            else:
                out.append(f'<circle cx="{x}" cy="{z}" r="2" fill="{GOLD}"/>')
    out += [line([(0,232),(0,195)], '#a24d22', 1.7, '4 3'),
            line([(250,-56),(110,-38)], '#a24d22', 1.7, '4 3'),
            line([(62,75),(70,-28)], '#a24d22', 1.7, '4 3'),
            '<rect x="88" y="-48" width="61" height="43" fill="none" stroke="#b74428" stroke-width="1.4" stroke-dasharray="3 2"/>',
            line([(90,-28),(108,-28)], '#b74428', 2.7),
            line([(146,-48),(155,-68)], '#b74428', 1),
            label(158, -69, '样段', 10, '#a53b24', 'middle', '700')]
    for x, z, name in ((-154,-243,'炭棚'),(-44,-156,'誓歌庭'),(126,-202,'北脊林道'),
                       (-124,-77,'编篱里'),(-229,9,'萌芽林'),(-154,144,'树脂院'),
                       (8,92,'环市'),(110,6,'药草庭'),(62,-53,'鹿冠圆厅'),
                       (158,183,'接穗圃'),(-56,201,'迎客栎'),(250,-104,'东门'),(40,239,'南门')):
        out.append(label(x, z, name, 10.5, INK, 'middle', '700'))
    for x, z, title in ((-262,-246,'+8 / +3'), (-266,-80,'+4 / +2'), (-267,-7,'0 / 0'),
                        (-269,230,'−2 / 0'),(-21,-5,'−3 / −1')):
        out.append(label(x, z, title, 9, '#4f6d55'))
    out += [f'<path d="M256 -230L264 -262L272 -230L264 -236Z" fill="{INK}"/>',
            label(264, -268, '北', 10, INK, 'middle'),
            line([(-264,264),(-164,264)], INK, 2), line([(-214,264),(-164,264)], PAPER, 1.2),
            label(-264, 279, '0', 9), label(-214, 279, '50', 9, align='middle'),
            label(-164, 279, '100 格', 9, align='middle'), '</g>']
    for y, title in ((163, '01    三次转向'), (427, '02    九处柜台'), (664, '03    两种地势'), (873, '04    预留接口')):
        out += [label(990, y, title, 24, weight='700'), line([(990,y+17),(1450,y+17)], '#adb79f', 1)]
    for y, note in ((213, '南门先见迎客栎，左右两条弧路都通环市。'),
                    (247, '从药草庭北上，过蜂房和书图铺，再登树台。'),
                    (281, '桥西进圆厅上层。下到溪边，沿水回到市集。'),
                    (342, '红虚线标出预留视线，红框内为局部样段。'),
                    (373, '圆斑含屋檐和滴水线，浅黄线为地面街道。'),
                    (612, '围树货道穿过桥底，居民在地面通勤。'),
                    (714, '坡线标高按 A 林地 / B 疏林排列，单位为格。'),
                    (747, '北脊逐级抬升，溪线从北侧浅谷流入市池。'),
                    (780, '两版桥面均为 +12，桥下道路保持 ±0。'),
                    (813, '疏林用独立木架和育苗圃，保留通行接口。'),
                    (926, 'Ⅰ　晒枝棚　　西林原材经树脂院转入市集。'),
                    (961, 'Ⅱ　接驳亭　　东门客商在圃外卸货、歇脚。'),
                    (1008, '两块场地各 16 × 16，首建只铺地和接路。')):
        out.append(label(990, y, note, 18 if y not in (342,373,612) else 17))
    for i, title in enumerate(('农贸','商会','兑换','铁匠','马厩','旅馆','王室工坊','珠宝','书图')):
        x, y = 1004 + (i%3)*155, 480 + (i//3)*39
        out += [f'<circle cx="{x}" cy="{y-5}" r="13" fill="{INK}"/>',
                label(x, y, str(i+1), 14, PAPER, 'middle'), label(x+23, y+1, title, 18)]
    out += [line([(42,1041),(1450,1041)], '#adb79f', 1),
            label(43, 1072, '本地坐标　 ·　右为 +X，下为 +Z　　/　　37 处建筑用地　　9 个区　　2 个入口', 17),
            label(1450, 1072, '规划示意　 ·　尚未落入世界', 17, '#7a512e', 'end')]
    save('plan.svg', '林环堡街区、坡线与桥口', (1500,1100), out)


def silhouette(p):
    """South elevation, preserving the openings between steps, beams and floor."""
    projected = {(x-OAK[0], -y-1) for x, y, z in p.cells}
    runs = []
    for y in range(-31, 1):
        x = -23
        while x <= 36:
            if (x, y) not in projected:
                x += 1
                continue
            a = x
            while (x, y) in projected:
                x += 1
            runs.append(f'M{a} {y}h{x-a}v1h{a-x}Z')
    return f'<path fill="#303735" d="{"".join(runs)}"/>'


def elevations():
    out = [label(38, 55, '从桥下看林环堡', 32, weight='700'),
           label(1230, 53, '围树货道　 /　南向去色投影　 ·　每格 9 像素', 18, align='end')]
    for i, variant in enumerate('AB'):
        dx = 42 + 620*i
        p = section(variant)
        out += [label(dx, 107, ('A　老栎树台', 'B　苗圃木架')[i], 21, weight='700'),
                f'<g transform="translate({dx+207} 390) scale(9)">',
                line([(-23,-13),(36,-13)], '#b1b3aa', .12, '.75 .65'),
                line([(-23,0),(36,0)], '#9ca49a', .16), silhouette(p), '</g>',
                label(dx, 424, '圆厅桥头', 15), label(dx+177, 424, '回转梯', 15),
                label(dx+425, 424, '药草圆屋', 15, align='middle')]
    out += [line([(38,459),(1230,459)], '#b5b4a8', 1),
            label(38, 505, '从街面到藏箱', 24, weight='700'),
            label(38, 541, '剖切在 Z −28，向北看。浅灰色标出截面后两格的支柱和横撑。', 17)]
    p = section('A')
    out.append('<g transform="translate(508 911) scale(20)">')
    for x, y, z in sorted(p.cells):
        if z == -30 and 1 <= y <= 11 and 89 <= x <= 118:
            out.append(f'<rect x="{x-112}" y="{-y-1}" width="1" height="1" fill="#d4d1c6"/>')
    for x, y, z in sorted(p.cells):
        if z != -28 or y > 15 or x > 118:
            continue
        color = '#678366' if y <= 0 else '#927353' if y < 12 else '#61472d'
        out.append(f'<rect x="{x-112}" y="{-y-1}" width="1" height="1" fill="{color}"/>')
    out += [line([(-22,-13.2),(4,-13.2)], '#bf5525', .2),
            line([(-15,-1.2),(-11,-1.2)], '#315b75', .2),
            '</g>', label(42, 620, '上层 +13', 16, '#953c23'),
            label(236, 876, '地面 +1', 16, '#315b75', 'middle'),
            label(745, 600, '上层回环　　130 步，累计上升 12 格', 20, weight='700'),
            label(745, 643, '每次转向前都有平台。到顶先向东看鹿角，', 18),
            label(745, 678, '再向西过桥，顺圆厅外侧楼梯回到街面。', 18),
            label(745, 745, '地面回环　　192 步，全程同高', 20, weight='700'),
            label(745, 788, '货道净宽五格，通往书图铺的支路净宽三格。', 18),
            label(745, 823, '桥中段断开，仍可从地面到达床边与工位。', 18),
            label(745, 889, '两版使用相同的路口、楼梯、柜台和床位。', 18),
            line([(38,946),(1230,946)], '#b5b4a8', 1),
            label(38, 982, '方块几何投影　 ·　只含已试作的样段，左端是圆厅接口　 /　步数按相邻格计算，未测游戏内耗时。', 17)]
    save('section.svg', '树台短桥与药草圆屋的南向投影和桥下剖面', (1270,1010), out)


if __name__ == '__main__':
    atlas()
    elevations()
