"""Project the in-memory trial onto architectural views. No game textures or screenshots."""
from collections import defaultdict
from itertools import groupby
from pathlib import Path

from citycheck import block
from .sample import GATE_Z, LEVELS, TOWER_Z, assembly, walk

COLORS = {
    'polished_diorite': 'a19d9c', 'calcite': 'e0d5ba', 'bricks': 'ad7161',
    'quartz_bricks': 'c4b9a3', 'chiseled_quartz_block': 'e4c99f',
    'purple_terracotta': '75416b', 'purple_concrete': '673274',
    'blue_terracotta': '433857', 'cyan_terracotta': '4b7f89',
    'yellow_terracotta': 'cd9247', 'dark_oak_log': '473633',
    'dark_oak_planks': '745844', 'spruce_planks': '946e4f',
    'sea_lantern': 'ffdd82', 'lantern': 'ffdd82', 'waxed_cut_copper': 'c77b45',
    'light_blue_stained_glass': '94c4d1', 'magenta_stained_glass': 'ac6490',
    'quartz_stairs': 'b4aa92', 'dark_oak_fence': '66503b',
    'chest': 'e8ae48', 'bookshelf': '8b5341', 'bell': 'e3ab4e',
}


def mosaic(tiles, left, top, size):
    """Combine adjacent equal cells on each scanline to keep the SVG editable."""
    rows, paths = defaultdict(dict), defaultdict(list)
    for (x, y), state in tiles.items():
        rows[y][x] = COLORS.get(block(state), '403651')
    for y, row in sorted(rows.items()):
        for color, group in groupby(range(min(row), max(row)+1), key=row.get):
            xs = list(group)
            if color:
                paths[color].append(f'M{xs[0]} {y}h{len(xs)}v1H{xs[0]}Z')
    yield f'<g transform="translate({left} {top}) scale({size})">'
    for color, body in sorted(paths.items()):
        yield f'<path fill="#{color}" d="{"".join(body)}"/>'
    yield '</g>'


def project(p):
    high = LEVELS[p.variant][1]
    gate, tower, section = {}, {}, {}
    for (x, y, z), state in sorted(p.cells.items(), key=lambda pair: pair[0][2]):
        h = y-high
        if abs(z-GATE_Z) <= 6:
            gate[x+14, 28-h] = state
        if abs(z-TOWER_Z) <= 13:
            tower[x+13, 66-h] = state
            if x == 0:
                section[z-TOWER_Z+13, 66-h] = state
    yield from mosaic(gate, 68, 243, 11)
    yield from mosaic(tower, 540, 154, 8)
    yield from mosaic(section, 949, 154, 8)
    for level, name in ((65, '冠灯'), (46, '钟腔'), (40, '眺台'), (30, '校时室'),
                        (20, '制图室'), (10, '档案层'), (0, '铅垂线基座')):
        y = 158+(66-level)*8
        yield f'<path d="M1178 {y}h36" stroke="#967a88"/>'
        yield f'<text x="1225" y="{y+6}">+{level}　{name}</text>'


def routes(p):
    high = LEVELS[p.variant][1]
    trail = walk(p.cells, p.routes['trial'])
    for i, label in enumerate(('校尺 · 东阶', '档架 · 南阶', '制图 · 西阶', '校时 · 北阶', '钟台 · 南望')):
        left, top, level = 64+274*i, 789, high+10*i
        # Remove roofs, show furnishings and occupied treads through this floor only.
        room = {}
        for (x, y, z), state in sorted(p.cells.items(), key=lambda pair: pair[0][1]):
            if abs(z-TOWER_Z) <= 13 and (level <= y <= level+1 or
                    level+1 < y <= level+10 and block(state) == 'quartz_stairs'):
                room[x+13, z-TOWER_Z+13] = state
        yield from mosaic(room, left, top, 7)
        dots = [f'M{x+13.5} {z-TOWER_Z+13.5}h.01' for x, y, z in trail
                if level < y <= level+10 and abs(z-TOWER_Z) <= 13]
        yield (f'<path transform="translate({left} {top}) scale(7)" stroke="#f8e474" '
               f'stroke-width=".8" stroke-linecap="round" d="{"".join(dots)}"/>')
        yield f'<text x="{left+95}" y="1012" text-anchor="middle">+{10*i}　{label}</text>'


def drawing():
    p = assembly('A')
    yield '<svg xmlns="http://www.w3.org/2000/svg" width="1440" height="1070" viewBox="0 0 1440 1070" lang="zh-CN">'
    yield '<title>星钟小样 · 南立面、钟楼中剖面与五层步行线</title>'
    yield '<desc>由小样方块包络投影。上图右栏为正中纵切，下图黄色点为脚部坐标。</desc>'
    yield '<rect width="1440" height="1070" fill="#f9f6ee"/>'
    yield '<g font-family="Microsoft YaHei, Noto Sans CJK SC, sans-serif" fill="#322641" font-size="18">'
    yield '<text x="52" y="63" font-size="34" font-weight="bold">星门与辰星钟楼</text>'
    yield '<text x="1388" y="61" text-anchor="end">云钟王国　/　两件装配小样　·　局部地坪记为 0</text>'
    yield '<path d="M52 90H1388M52 721H1388" stroke="#705582" stroke-width="2"/>'
    yield '<text x="60" y="128">星门南立面　·　向北望</text>'
    yield '<text x="540" y="128">钟楼南立面　·　东侧为桥头</text>'
    yield '<text x="945" y="128">钟楼正中纵剖　·　左北右南</text>'
    yield from project(p)
    yield '<text x="68" y="608">三道拱沿进深收窄，最内净宽 11 格。</text>'
    yield '<text x="68" y="641">拱肩星纹呼应校时室的十二道刻度。</text>'
    yield '<text x="68" y="674">两侧读图龛从门内进入。</text>'
    yield '<text x="52" y="758">楼层平面　·　黄点为无跳跃试走轨迹，向上为北。楼梯按上行起点归层。</text>'
    yield from routes(p)
    yield '<text x="52" y="1052" font-size="16">取自 A 小样。每格按完整方块绘制，配色仅区分材料，局部放大星门。灯光与可见距离仍需游戏内实测。</text>'
    yield '</g></svg>'


if __name__ == '__main__':
    Path(__file__).with_name('study.svg').write_bytes(('\n'.join(drawing())+'\n').encode('utf-8'))
