"""Rebuild the two monochrome block projections in section.svg."""
from collections import defaultdict
from pathlib import Path

from cityplan import CityPlan
from .courts import workshops


def projection(variant, cut, y0):
    p = CityPlan(6, variant=variant)
    workshops(p, variant)
    visible = {}
    for (x,y,z), state in p.cells.items():
        if z <= cut and z > visible.get((x,y), (-100,))[0]:
            visible[x,y] = z, state.split()[0]

    # The darker the cut, the closer the masonry is to the reader. Small
    # fixtures are represented as dots rather than full-height parapets.
    shades = defaultdict(list)
    details = []
    for (x,y), (z, name) in sorted(visible.items()):
        depth = cut-z
        shade = min(220, 57+depth*10) if cut < 0 else min(186, 65+depth*4)
        if name == 'lantern':
            details.append(f'<circle cx="{x+.5}" cy="{y+.5}" r=".32" fill="#393939"/>')
            continue
        if name == 'water':
            shade = 168
        elif name.endswith('_glass'):
            shade = 236
        elif name.endswith(('_log', '_planks', '_wall')) or name == 'bricks':
            shade = max(27, shade-34)
        elif name.endswith(('_carpet', '_slab')):
            continue
        shades[shade].append(f'M{x} {y}h1v1h-1Z')

    parts = []
    for y, label in ((1,'街面'), (8,'横桥'), (15,'晒台')):
        h = y0-16*y
        parts.append(f'<text x="30" y="{h+5}">{label} {y}</text>')
        parts.append(f'<path d="M100 {h}H1080" stroke="#aaa" stroke-dasharray="4 4"/>')
    parts.append(f'<g transform="translate(532 {y0}) scale(16 -16)">')
    for tone, tiles in sorted(shades.items()):
        shade = f'{tone:02x}'*3
        parts.append(f'<path fill="#{shade}" d="{"".join(tiles)}"/>')
    return '\n'.join(parts+details+['</g>'])


def sheet():
    return f"""<svg xmlns="http://www.w3.org/2000/svg" width="1120" height="938" viewBox="0 0 1120 938" lang="zh-CN">
<title>赫日城双院 · 南立面与过渠横剖</title>
<rect width="1120" height="938" fill="#fff"/>
<g font-family="Microsoft YaHei, sans-serif" font-size="15" fill="#303030">
<text x="30" y="40" font-size="24" font-weight="bold">赫日城双院　/　南立面与过渠横剖</text>
<text x="30" y="72">A　从南向北投影。西侧转入高晒台，东侧留低顶与晒棚。虚线标示脚部高度，每格 16 像素。</text>
{projection('A', 17, 394)}
<text x="30" y="478" font-size="18">B　从 Z = −4 向北剖开。深色为近处墙体和横梁，浅色为剖面后方。渠底比 A 多下一格。</text>
{projection('B', -4, 816)}
<text x="30" y="904">只绘小样的方块投影。灯具用圆点表示，略去地毯与台阶板。楼梯按占用格表示。实景细部和遮光须另行在客户端核对。</text>
</g></svg>
"""


if __name__ == '__main__':
    Path(__file__).with_name('section.svg').write_bytes(sheet().encode('utf8'))
