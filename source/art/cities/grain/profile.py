"""Draw actual roof heights from the committed plans, using only the standard library."""
from pathlib import Path
from cityplan import make


def skyline(cells, radius, left, baseline, scale):
    """Project onto a vertical plane, from the south. Every x contributes one column."""
    high = {}
    for x, y, z in cells:
        high[x] = max(high.get(x, -32), y)
    start, end = min(high), max(high)
    points = [f'M{start},0']
    last = 0
    for x in range(start, end+1):
        h = high.get(x, 0)
        if h != last:
            points.append(f'H{x}V{-h}')
            last = h
    points.append(f'H{end+1}V0Z')
    return (f'<path transform="translate({left+radius*scale} {baseline}) scale({scale})" '
            f'fill="#433f39" d="{"".join(points)}"/>')


def diagram():
    out = ['<svg xmlns="http://www.w3.org/2000/svg" width="1230" height="720" lang="zh-CN">',
           '<title>日穗城及其腹地 · 南向去色轮廓</title>',
           '<rect width="1230" height="720" fill="#fcf8ec"/>',
           '<g font-family="Microsoft YaHei, sans-serif" fill="#433f39" font-size="17">',
           '<text x="45" y="45" font-size="28">日穗城　·　南向去色轮廓</text>',
           '<text x="45" y="76">每列取最高方块。平原与坡地同尺度，保留树冠、风帆与旗杆。此图仅核对蓝图轮廓。</text>']
    for variant, baseline in (('A', 260), ('B', 470)):
        p = make(3, 'capital', variant)
        out.append(f'<text x="45" y="{baseline-130}">日穗城　{variant}　·　每格 2 像素</text>')
        out.append(skyline(p.cells, p.r, 31, baseline, 2))
        out.append(f'<path d="M45 {baseline}H1185" stroke="#9f998c" stroke-dasharray="4 4"/>')
    for name, kind, x in (('磨溪村', 'village', 55), ('谷风垒', 'keep', 545), ('六期边镇', 'border', 915)):
        p = make(3, kind, 'A')
        out.append(f'<text x="{x}" y="542">{name}　·　每格 5 像素</text>')
        out.append(skyline(p.cells, p.r, x, 682, 5))
    out.append('</g></svg>')
    Path(__file__).with_name('silhouette.svg').write_bytes(('\n'.join(out)+'\n').encode())


if __name__ == '__main__':
    diagram()
