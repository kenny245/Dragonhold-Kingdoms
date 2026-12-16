"""Draw the trial blocks as two orthographic projections and a cut at x=11."""
from pathlib import Path

from citycheck import block
from .trial import section

INK = '#1b3050'
CEDAR = '#865537'
SPRUCE = '#bb8552'


def colour(state):
    name = block(state)
    if name.endswith('glass'):
        return '#f8ad4d' if name.startswith('orange') else '#acdae1'
    if name in ('lantern', 'shroomlight', 'flower_pot'):
        return '#ed9526'
    if name.startswith('stripped') or name == 'spruce_planks':
        return '#c8915f'
    if name.startswith('spruce'):
        return SPRUCE
    if name.startswith('dark_oak'):
        return '#563729'
    if name.startswith(('deepslate', 'dark_prismarine', 'blue')):
        return '#34506a'
    return {'chain': INK, 'chest': '#b66327', 'birch_log': '#f2d2a5',
            'polished_andesite': '#849292', 'chiseled_stone_bricks': '#657479'}.get(name, '#a7afa8')


def elevation(cells, left, base, scale, *, silhouette=False):
    """Draw the nearest block at each pixel, with directional stair profiles."""
    parts = [f'<g transform="translate({left} {base}) scale({scale})">']
    projected = {}
    for (x, y, z), state in sorted(cells.items(), key=lambda row: row[0][2]):
        projected[x, -y-1] = state
    if silhouette:
        for x, y in projected:
            # Silhouettes include only occupied pixels, including openings.
            projected[x, y] = 'solid'
    for y in sorted({y for x, y in projected}):
        xs = [i for i, j in projected if y == j]
        x = min(xs)
        while x <= max(xs):
            state = projected.get((x, y))
            if not state:
                x += 1
                continue
            end = x+1
            while projected.get((end, y)) == state:
                end += 1
            fill = '#373c41' if silhouette else colour(state)
            name = block(state)
            if name.endswith('_stairs') and ('facing=east' in state or 'facing=west' in state):
                sx = 'facing=west' in state
                sy = 'half=top' in state
                for i in range(x, end):
                    move = f'translate({i+sx} {y+sy}) scale({-1 if sx else 1} {-1 if sy else 1})'
                    parts.append(f'<path transform="{move}" d="M0 1V.5H.5V0H1V1Z" fill="{fill}"/>')
            else:
                h = .5 if name.endswith('_slab') else 1
                top = y if 'type=top' in state else y+1-h
                if name in ('lantern', 'chain', 'flower_pot'):
                    for i in range(x, end):
                        w = .16 if name == 'chain' else .6
                        parts.append(f'<rect x="{i+.5-w/2:g}" y="{top}" width="{w}" height="1" fill="{fill}"/>')
                else:
                    parts.append(f'<rect x="{x}" y="{top}" width="{end-x}" height="{h}" fill="{fill}"/>')
            x = end
    parts.append('</g>')
    return '\n'.join(parts)


def diagram():
    p = section('A')
    hall = {q: v for q, v in p.cells.items() if -10 <= q[2] <= 10}
    market = {q: v for q, v in p.cells.items() if 14 <= q[2] <= 28}
    cut = {(z, y, 0): v.replace('facing=north', 'facing=west') for (x, y, z), v in hall.items()
           if x == 11 and 0 <= y <= 13}
    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="1480" height="1050" viewBox="0 0 1480 1050" lang="zh-CN" fill="{INK}" font-size="17" font-family="Microsoft YaHei,Noto Sans CJK SC,sans-serif">
<title>寒枝堡的两段木架试作</title>
<desc>用样件 A 的真实方块投影，左为长厅剖开的两跨，右为带顶交易廊和东楼梯纵剖。下面用相同比例比较无雪剪影。</desc>
<rect width="1480" height="1050" fill="#f8f6ef"/>
<text x="54" y="63" font-size="33" font-weight="bold">寒枝堡　·　沿着木料刻记上梁</text>
<text x="1428" y="59" text-anchor="end">霜杉王国　01　/　P4　木架样件　·　A 版方块投影</text>
<path d="M54 92H1426M795 120V837M835 490H1426M54 860H1426" stroke="#a1b0b6" stroke-width="1.5"/>
<g font-size="23" font-weight="bold">
  <text x="55" y="144">重檐长厅　/　两跨</text>
  <text x="835" y="144">带顶交易廊　/　两跨</text>
  <text x="835" y="540">东阶　/　纵剖</text>
</g>
<g fill="#587177">
  <text x="55" y="177">由南向北看，宽 45 格</text>
  <text x="1425" y="145" text-anchor="end">宽 25 格，主道净空 7 × 5 格</text>
  <text x="1425" y="540" text-anchor="end">x = 11　北在左　每级向北升一格</text>
</g>
{elevation(hall, 410, 804, 14)}
{elevation(market, 1123, 418, 14)}
{elevation(cut, 1120, 804, 18)}
<g fill="none" stroke="#5a7275" stroke-width="1.5">
  <path d="M55 805H764M837 419H1425M837 805H1425"/>
  <path d="M184 291H302L345 315M75 500H153L215 532M618 375H570L537 428"/>
  <path d="M850 310H930L992 356M1408 311H1308L1272 387"/>
</g>
<g font-size="17.5">
  <text x="183" y="277">抬高中厅</text>
  <text x="73" y="486">侧廊披屋</text>
  <text x="618" y="381">高窗与柱列</text>
  <text x="850" y="297">店主卧间</text>
  <text x="1408" y="297" text-anchor="end">木料架</text>
  <text x="410" y="835" text-anchor="middle">檐廊　　西阶　　　长桌　·　炉床　·　长桌　　　东阶　　檐廊</text>
  <text x="1133" y="456" text-anchor="middle">柜台向冬道开口，东侧另留三格回程。</text>
</g>
<path d="M1292 762H1256L1076 582H1030" fill="none" stroke="#08726c" stroke-width="3.5" stroke-linejoin="round"/>
<path d="M1016 582L1034 575V589Z" fill="#08726c"/>
<text x="990" y="586" fill="#08726c" text-anchor="end">梁上步道</text>
<text x="1384" y="766" fill="#08726c" text-anchor="end">长桌旁</text>
<text x="945" y="833" text-anchor="middle">北</text><text x="1306" y="833" text-anchor="middle">南</text>
{elevation(hall, 145, 1021, 3.2, silhouette=True)}
{elevation(market, 298, 1021, 3.2, silhouette=True)}
<g transform="translate(390 912)">
  <text font-size="21" font-weight="bold">去色轮廓　/　同尺度</text>
  <text y="40">外廊、侧廊、中厅分三次起坡。长厅两侧楼梯接同一条横梁，东侧开窗俯看分木庭。</text>
  <text y="77" fill="#587177">图按方块位置绘制。投影简化了光照、栏杆和材质细节，未做客户端实景验证。</text>
</g>
</svg>
"""


if __name__ == '__main__':
    Path(__file__).with_name('sections.svg').write_bytes(diagram().encode('utf-8'))
