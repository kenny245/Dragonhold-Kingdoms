"""Standing camera locations in the actual plan. Angles use Minecraft yaw and pitch."""
from math import atan2, degrees, floor, hypot

from citycheck import block, clear
from .streets import grade


def subjects(p):
    """Each target is a real material cell. Step heights are independent of the camera floor."""
    if p.kind == 1:
        yield '雾铃村南口', (0, 1 if p.variant == 'A' else -1, 37), (0, 11 if p.variant == 'A' else 9, 34)
        yield '合院与纸架', (0, 1, 6), (6, 3, 14)
        yield '共用灶房', (-8, 1, -16), (-8, 1, -19)
        return
    if p.kind == 2:
        yield '远音关南道', (0, 1 if p.variant == 'A' else -1, 28), (0, 10, 21)
        yield '关上钟亭', (0, 12, 21), (0, 17, 18)
        yield '西侧登廊阶', (-19, 1, 3), (-19, 2, 6)
        return
    low = grade(p.variant, 0, 62)
    south = grade(p.variant, 0, 183)
    high = grade(p.variant, 0, 0)
    top = grade(p.variant, -67, -96)
    yield '南道远望钟冠', (0, south+1, 206), (0, high+65, -40)
    yield '南门正面', (0, south+1, 201), (0, south+17, 187)
    yield '南门近景', (2, south+1, 191), (6, south+7, 187)
    yield '南门洞内', (0, south+1, 183), (0, high+24, 43)
    yield '桑纸场西缘林梢', (-274, high+1, 38), (-270, high+4, 29)
    yield '西路远景', (-242, high+1, 38), (-180, high+15, 38)
    yield '西门中景', (-204, high+1, 38), (-180, high+8, 44)
    yield '西门近景', (-188, high+1, 36), (-180, high+5, 31)
    yield '低书廊', (-8, low+1, 85), (-11, low+2, 86)
    yield '农贸前厅', (-15, low+1, 106), (-21, low+1, 106)
    yield '西南装订间', (-44, low+1, 102), (-43, low+2, 101)
    yield '夜间岔口', (0, low+1, 79), (8, low+3, 78)
    yield '星门望冠灯', (0, low+1, 60), (0, high+65, -40)
    yield '入庭见星盘', (0, high+1, 26), (0, high, 0)
    yield '铅垂线与校尺', (-5, high+1, -40), (0, high+7, -40)
    yield '钟楼东梯', (10, high+1, -47), (10, high+3, -43)
    yield '制图案', (4, high+21, -38), (6, high+22, -36)
    yield '钟台俯瞰', (0, high+41, -28), (0, high, 0)
    yield '桥上观测弧', (28, high+21, -40), (54, high+32, -40)
    yield '桥下横街', (31, high+1, -52), (28, high+18, -43)
    yield '抄写桌', (75, high+1, -1), (73, high+2, 1)
    yield '书库中厅', (-62, high+1, 0), (-68, high+8, 6)
    yield '书库夹层', (-75, high+7, 0), (-72, high+7, 9)
    yield '地下书架', (-70, high-5, 8), (-72, high-3, 8)
    yield '校历王廷', (-67, top+1, -91), (-67, top+4, -106)
    yield '西里住屋', (-124, high+1, 19), (-115, high+1, 19)
    yield '西里门廊', (-133, high+1, 13), (-130, high+4, 16)
    yield '封闭炉膛', (143, low+1, 48), (143, low+3, 46)
    yield '王室镶窗', (132, low+1, 76), (132, low+3, 78)
    yield '东驿收口', (267, low+1, 62), (250, low+15, 89)


def aim(foot, target):
    """Sight the exposed face, including the top surface of paving seen at a grazing angle."""
    x, y, z = foot
    a, b, c = target
    if b < y:
        return a+.5, b+.9999, c+.5
    if abs(a-x) > abs(c-z):
        return a+(.0001 if a > x else .9999), b+.5, c+.5
    return a+.5, b+.5, c+(.0001 if c > z else .9999)


def angles(foot, target):
    x, y, z = foot
    a, b, c = aim(foot, target)
    yaw = degrees(atan2(x+.5-a, c-z-.5))
    pitch = degrees(atan2(y+1.62-b, hypot(a-x-.5, c-z-.5)))
    return round(yaw, 1), round(pitch, 1)


def visible(cells, foot, target):
    """Sample the ray to the exposed block face. Treat props as full blocks."""
    start = foot[0]+.5, foot[1]+1.62, foot[2]+.5
    if target not in cells:
        return ('missing target', target)
    end = aim(foot, target)
    for i in range(1025):
        q = tuple(floor(a+(b-a)*i/1024) for a, b in zip(start, end))
        if q == target:
            return None
        state = cells.get(q, 'air')
        if not clear(state) and not block(state).endswith('_glass'):
            return ('occluded', q, state)
    return ('missed', target)


def verify(p, seen):
    for name, foot, target in subjects(p):
        assert foot in seen, (name, foot)
        failure = visible(p.cells, foot, target)
        assert not failure, (name, foot, failure)
