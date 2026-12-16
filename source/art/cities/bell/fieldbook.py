"""Produce the site visit sheet and a grayscale roof / route proof from the plan itself."""
from collections import defaultdict
from itertools import groupby
from pathlib import Path

from cityplan import make
from .sightlines import subjects, angles
from .streets import grade
from .walking import trace

FOLDER = Path(__file__).parent
KINDS = {'capital': '星钟城', 'village': '雾铃村', 'keep': '远音关'}
DISTRICTS = {
    'bell_dial': '星庭', 'bell_post': '南驿', 'bell_bazaar': '书市', 'bell_inlay': '镶工街',
    'bell_almanac': '校历院', 'bell_west': '西里', 'bell_meridian': '观测院',
    'bell_paper': '桑纸场', 'bell_caravan': '东驿', 'mistbell': '雾铃合院', 'far_chime': '远音钟廊',
}
ROOMS = {
    'tower_door': '辰星钟楼 · 校尺 / 档架 / 制图 / 校时 / 钟台',
    'meridian_gate': '子午弧台 · 比对室 / 星表架 / 露天观象',
    'codex_hall': '星纹书库 · 地下册库 / 阅读厅 / 夹层',
    'almanac_door': '校历王廷 · 朝堂 / 王座 / 悬廊',
    'intercalary': '闰月簿库与住屋', 'epoch': '纪年绘图室 / 二层书案 / 阳台',
    'seal_room': '印信文书房', 'scriptorium': '抄写院 · 采光桌 / 二层装订台',
    'lunar_records': '月相记录房 / 上层书案 / 阳台', 'ink_mixer': '调墨房与住屋',
    'inn_door': '旅店 · 接待 / 客床 / 二层餐室', 'stable_door': '马厩 · 鞍具柜 / 草料栏 / 交割场',
    'market_door': '农贸厅与瓜果摊', 'books_door': '书铺 / 楼上图架', 'guild_door': '商会 / 对账夹层',
    'exchange_door': '兑换所与衡杆', 'gems_door': '珠宝铺与玻璃展台',
    'parcel_depot': '驿仓与看守房', 'wayfarer': '驿使住屋 / 制图间 / 阳台',
    'rag_binder': '装订坊 · 纸料前廊与压书案', 'atlases': '地图匠住屋',
    'purple_rag': '紫绢坊 / 楼上抄写户 / 阳台', 'sumac_leaf': '皮纸匠住屋',
    'wood_forms': '纸模木作间 / 楼上料样', 'loom_house': '织帘间与住屋',
    'old_letters': '藏书人住屋 / 楼上绘图户 / 阳台', 'reed_pen': '芦笔匠住屋',
    'rose_ink': '墨花药房 / 楼上试样 / 阳台', 'saffron': '伙房与住屋',
    'smith_door': '铁匠铺 · 炉间 / 验样前室 / 量具层', 'royal_door': '王室工坊 · 拼窗 / 验样前室 / 样架层',
    'gauges': '刻度匠住屋', 'annealing_hall': '退火作坊 · 双炉与冷却台',
    'glass_cutter': '裁窗房 / 楼上料样 / 阳台', 'tesserae': '砖样与花窗厅',
    'beating_house': '桑纸坊 · 浸料槽与捶打台', 'dispatch': '行包栈 / 楼上样架 / 阳台',
    'ink_manifest': '货单登记房', 'veil': '帘布织户', 'mulberry': '桑农住屋',
    'copyist': '抄写户 / 夹层与阳台', 'reed_frame': '制帘户', 'paper_broker': '纸行 / 楼上绘图间',
    'copy_hall': '村书铺', 'pass_store': '旅人补给铺', 'relay_chart': '路图房 / 上层与阳台',
}
ROUTES = {
    'paper_trade': ('九柜商路', '#a04a26'), 'starlight': ('循星登塔', '#773988'),
    'mulberry': ('桑纸校历', '#086860'), 'glass_caravan': ('琉璃车路', '#246194')
}


def xyz(q):
    return ','.join(map(str, q))


def table(titles):
    yield '| ' + ' | '.join(titles) + ' |'
    yield '|' + '---|'*len(titles)


def coordinates(p):
    return [(m.id, m.stand, m.at) for m in p.markers.values()]


def fieldbook():
    yield '# 云钟王国 · 静态取景与逐户清单'
    yield ''
    yield ('由 `python -B -m cities.bell.fieldbook` 按实际方块和标记生成。每个坐标按 X,Y,Z 排列。'
           '脚位比脚下地面高一格，箱、床和工位写实物格。人物站在脚位水平中心，视点高 1.62 格。'
           '朝向为本地 yaw 与 pitch，向南为 0°，向东为 −90°，俯视取正。'
           '按地点旋转顺时针每转一次加 90°。这些是取景建议，不是实机照片。')
    yield ''
    yield ('表中 A、B 两版共用 X、Z。王都在正式打包入口提供两版，村哨的 B 为离线坡地回归。'
           '取景列列出 A 版目标格，B 的目标 Y 随本地标高变化，角度由两版各自的实物位置计算。'
           '远景需要足够的渲染距离。自然树冠、天气和区块写入结果请在实机复核。')
    for kind, title in KINDS.items():
        frames = {}
        for v in 'BA':
            p = make(2, kind, v)
            frames[v] = list(subjects(p))
            if v == 'B':
                points = {key: (stand, at) for key, stand, at in coordinates(p)}
                del p
        yield ''
        yield f'## {title} · 人眼机位'
        yield ''
        yield from table(['位置', 'A 脚位', 'A / B 地面 Y', 'A 目标格', 'A 角度', 'B 角度'])
        for (name, q, target), (other, r, aim) in zip(frames['A'], frames['B'], strict=True):
            assert name == other and q[::2] == r[::2]
            yield (f'| {name} | {xyz(q)} | {q[1]-1} / {r[1]-1} | {xyz(target)} | '
                   f'{xyz(angles(q, target))} | {xyz(angles(r, aim))} |')
        yield ''
        yield f'### {title} · 通行与交互'
        yield ''
        yield from table(['标记', '类型与用途', 'A 脚位', 'B 脚 Y', 'A 实物格'])
        for m in p.markers.values():
            if m.kind not in ('gate', 'landmark', 'shop', 'delivery', 'court', 'loot',
                              'guest', 'paddock', 'extension', 'relief'):
                continue
            q, at = points[m.id]
            assert q[::2] == m.stand[::2] and at[::2] == m.at[::2]
            actual = '同脚位' if m.at == m.stand else xyz(m.at)
            yield f'| `{m.id}` | {m.kind} {m.profile} | {xyz(m.stand)} | {q[1]} | {actual} |'
        yield ''
        yield f'### {title} · 各栋入口'
        yield ''
        yield from table(['街区', '用途与可达空间', '入口 ID', 'A 脚位', 'B 脚 Y'])
        for m in p.markers.values():
            if m.kind == 'door':
                q = points[m.id][0]
                yield f'| {DISTRICTS[m.district]} | {ROOMS[m.id]} | `{m.id}` | {xyz(m.stand)} | {q[1]} |'
        yield ''
        yield f'### {title} · 登记床岗'
        yield ''
        yield from table(['户位', '职业', 'A 脚位', 'A 床头', 'A 工位', 'B 同层 Y'])
        beds = (m for m in p.markers.values() if m.kind == 'home')
        for m, (job, x, y, z, bx, bz, a, b) in zip(beds, p.beds, strict=True):
            q = points[m.id][0]
            yield f'| `{m.id}` | {job} | {xyz(m.stand)} | {xyz(m.at)} | {xyz((a,y+1,b))} | {q[1]} |'
        yield ''
        yield f'### {title} · A 版折点'
        yield ''
        yield '按相邻折点之间的可走路径连接。实体和玩家可另选绕行。B 版完整折点保存在生成计划的 `p.routes`。'
        for key, route in p.routes.items():
            yield ''
            yield '**'+key+'**　'+' → '.join('('+xyz(q)+')' for q in route)
        del p


def bands(rows, color, unit):
    for k, row in sorted(rows.items()):
        for shade, group in groupby(sorted(row), key=lambda i: row[i]):
            values = list(group)
            for _, sequence in groupby(enumerate(values), key=lambda pair: pair[1]-pair[0]):
                segment = list(sequence)
                x, end = segment[0][1]*unit, (segment[-1][1]+1)*unit
                color[shade].append(f'M{x} {k*unit}H{end}v{unit}H{x}Z')


def map_svg(p):
    yield '<svg xmlns="http://www.w3.org/2000/svg" width="1600" height="1320" viewBox="0 0 1600 1320" lang="zh-CN">'
    yield '<title>星钟城　A 版实建用地、步行回路及南向去色轮廓</title>'
    yield '<rect width="1600" height="1320" fill="#faf9f5"/>'
    yield '<g font-family="Microsoft YaHei, Noto Sans CJK SC, sans-serif" fill="#252638">'
    yield '<text x="64" y="59" font-size="32" font-weight="bold">星钟城　|　从低书廊到辰星钟楼</text>'
    yield '<text x="1536" y="57" text-anchor="end" font-size="18">P4　云钟王国　/　A 版　·　蓝图投影</text>'
    yield '<path d="M64 81H1536 M64 1034H1536" stroke="#41354f" stroke-width="2"/>'
    for i, (name, hue) in enumerate(ROUTES.values()):
        x = 64+i*187
        yield f'<path d="M{x} 115h40" stroke="{hue}" stroke-width="5"/>'
        yield f'<text x="{x+50}" y="121" font-size="18">{name}</text>'
    yield '<text x="1536" y="121" text-anchor="end" font-size="17">灰阶越深，屋面越高　·　实心点为入口　·　虚线框为扩建地　·　上北下南</text>'
    rows = defaultdict(dict)
    silhouette = defaultdict(int)
    for x, y, z in p.cells:
        h = y-grade('A', x, z)
        i, k = x//2, z//2
        shade = 0 if h <= 1 else 1 if h <= 5 else 2 if h <= 9 else 3 if h <= 16 else 4
        rows[k][i] = max(rows[k].get(i, 0), shade)
        silhouette[x] = max(silhouette[x], y)
    color = defaultdict(list)
    bands(rows, color, 2)
    yield '<g transform="translate(804 455) scale(2.5)">'
    for k, value in enumerate(('e6e3db', 'c8c7c3', 'a4a3a1', '74747a', '454555')):
        yield f'<path fill="#{value}" d="{"".join(color[k])}"/>'
    for m in p.markers.values():
        x, y, z = m.stand
        if m.kind == 'door':
            yield f'<circle cx="{x}" cy="{z}" r="1.65" fill="#27202b" stroke="white" stroke-width=".6"/>'
    for key, points in p.routes.items():
        path = trace(p.cells, points)
        stops = [path[0]]
        for a, b, c in zip(path, path[1:], path[2:]):
            if a[0]+c[0] != 2*b[0] or a[2]+c[2] != 2*b[2]:
                stops.append(b)
        coords = ' '.join(f'{x},{z}' for x, _, z in stops+[path[-1]])
        yield (f'<polyline points="{coords}" fill="none" stroke="{ROUTES[key][1]}" '
               'stroke-width="1.25" stroke-linejoin="round"/>')
    for x, z in ((-205, 66), (211, 76)):
        yield f'<rect x="{x-7.5}" y="{z-7.5}" width="15" height="15" fill="none" stroke="#a04a26" stroke-dasharray="2 1"/>'
    yield '<g font-size="7.6" text-anchor="middle" font-weight="bold" stroke="#faf9f5" stroke-width="2" paint-order="stroke">'
    for x, z, label in ((-66,-118,'校历王廷'), (-65,-15,'星纹书库'), (0,-56,'辰星钟楼'), (55,-56,'子午弧台'),
                        (76,3,'抄写院'), (1,18,'星庭'), (-129,-49,'西里'), (-222,-13,'桑纸场'),
                        (-176,61,'西门'), (-205,84,'晾纸棚'), (138,6,'镶工街'), (235,6,'东驿'),
                        (211,100,'车马棚'), (-34,98,'书市'), (0,46,'星门'), (-31,144,'旅店'),
                        (27,144,'马厩'), (-2,195,'南门')):
        yield f'<text x="{x}" y="{z}">{label}</text>'
    yield '</g>'
    yield '<path d="M-270 170h64m0 -2v4m-64 -4v4" stroke="#27202b"/>'
    yield '<text x="-238" y="165" text-anchor="middle" font-size="7.5">64 格</text></g>'
    yield '<text x="64" y="1074" font-size="20" font-weight="bold">南向轮廓　|　以每个 X 的最高显式方块为准</text>'
    yield '<text x="1536" y="1074" text-anchor="end" font-size="16">投影不含原生地形、人物、商店窗口及扩建后的上部建筑</text>'
    tops = [f'M{x} 1V{-y}h1V1Z' for x, y in sorted(silhouette.items())]
    yield f'<path transform="translate(804 1271) scale(2.5)" fill="#353447" d="{"".join(tops)}"/>'
    yield '<path d="M64 1274H1536" stroke="#41354f"/>'
    yield '<text x="64" y="1302" font-size="15">上图按 2×2 格取最高屋面色阶。步行线按无跳跃搜索结果投影，上下层会重叠。</text>'
    yield '</g></svg>'


def write(path, lines):
    (FOLDER/path).write_bytes(('\n'.join(lines)+'\n').encode('utf8'))


if __name__ == '__main__':
    write('VISIT.md', fieldbook())
    write('asbuilt.svg', map_svg(make(2)))
