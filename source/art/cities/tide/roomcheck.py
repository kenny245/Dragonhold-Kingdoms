"""Confirm the interior pass preserves tested destinations and static walking lines.

Capture the touched blocks as the single plan is drawn. This avoids holding two
cities at once. Camera probes count first-hit voxels, not rendered pixels.
"""
from collections import Counter, defaultdict
from hashlib import sha256
from math import cos, sin, tan, radians, floor
from unittest.mock import patch

from citycheck import block, clear, floor as footing
from citypack import Writer, metadata
from cityplan import CityPlan
from marches import jobs
from . import build, houses, interiors, landmarks, yards
from .verify import DOORS, segment


# Local coordinates and look directions from the first in-game review (coast6 60..93).
CAMERAS = {
    'seal_room': (-31,4,-62,146,8),
    'audience_hall': (6,10,-102,225,2),
    'copper_studio': (34,4,-65,45,8),
    'map_house': (72,4,-80,236,8),
    'tide_school': (115,4,-73,292,8),
    'tidal_clock': (119,1,-20,158,8),
    'copyists': (74,1,-28,158,8),
    'rib_shed': (65,1,62,101,8),
    'nail_house': (70,1,96,315,8),
    'oarmaker': (116,1,104,236,8),
    'winch_house': (117,1,65,292,8),
    'lantern_makers': (66,1,172,259,8),
    'beacon': (39,1,164,281,8),
    'watch_lodge': (-41,1,147,68,8),
    'pilot_inn': (-70,1,148,191,8),
    'horse_court': (-103,1,147,34,8),
    'ice_house': (-106,1,115,79,8),
    'fish_hall': (-67,1,109,135,8),
    'brining_house': (-67,1,84,236,8),
    'exchange_house': (-63,1,60,112,8),
    'warehouse': (-30,1,65,191,8),
    'net_house': (-34,1,112,315,8),
    'post_house': (-74,4,186,349,8),
    'corner_store': (-110,1,56,124,8),
    'sealed_store': (-115,1,20,124,8),
    'inlayer': (-120,3,-26,45,8),
    'weavers': (-98,3,-33,281,8),
    'sun_house': (-87,4,-70,191,8),
    'well_house': (-125,4,-69,146,8),
    'guild_hall': (-65,1,25,124,8),
    'basket_shop': (-228,1,50,214,8),
    'salt_barn': (-256,1,57,158,8),
    'yardstick': (248,1,34,338,8),
    'log_store': (255,1,17,158,2),
}


class Review(CityPlan):
    def __init__(self,variant):
        self.dressing = False
        self.pre = {}
        self.rooms = defaultdict(set)
        super().__init__(5,variant=variant)

    def mark(self,kind,id,*args,**kwargs):
        assert not self.dressing
        if kind=='door':
            self.last_room = id
        return super().mark(kind,id,*args,**kwargs)

    def set(self,x,y,z,state):
        if self.dressing:
            assert abs(x)<self.w and abs(z)<self.d, (self.last_room,x,y,z,self.w,self.d)
            assert 0 <= y < 12 or self.last_room=='ice_house' and -6 < y < 0
            q = self.at(x,y,z)
            self.pre.setdefault(q,self.cells.get(q,'air'))
            self.rooms[self.last_room].add(q)
        super().set(x,y,z,state)


class Recorder:
    def __getattr__(self,key):
        def record(p):
            # The side window and the opposite central window fix the interior
            # footprint in the same local orientation as the furniture.
            p.w = (10 if p.last_room=='warehouse' else
                   next(i for i in range(6,15) if p.get(i,2,0)==p.pane))
            p.d = next(i for i in range(6,15) if p.get(0,2,-i)==p.pane)
            p.dressing = True
            try:
                getattr(interiors,key)(p)
            finally:
                p.dressing = False
        return record


def touched(variant):
    p = Review(variant)
    record = Recorder()
    with patch.object(houses,'decor',record),patch.object(yards,'decor',record),patch.object(landmarks,'decor',record):
        build(p,'capital',variant)
    return p


def first_hits(cells,pose):
    """A conservative occlusion approximation. 36 by 20 directions at eye level."""
    x,y,z,yaw,pitch = pose
    a,b = radians(yaw),radians(pitch)
    for i in range(36):
        du = (i-17.5)/10*tan(radians(30))
        for j in range(20):
            dv = (j-9.5)/10*tan(radians(30))
            dx = -sin(a)*(cos(b)+dv*sin(b))-du*cos(a)
            dy = -sin(b)+dv*cos(b)
            dz = cos(a)*(cos(b)+dv*sin(b))-du*sin(a)
            for n in range(1,81):
                px,py,pz = x+.5+dx*n/4,y+1.62+dy*n/4,z+.5+dz*n/4
                q = (floor(px),floor(py),floor(pz))
                state = cells.get(q)
                if not state:
                    continue
                name = block(state)
                level = py-q[1]
                radius = max(abs(px-q[0]-.5),abs(pz-q[2]-.5))
                if name.endswith('_carpet') and level > 1/16:
                    continue
                if name.endswith('_slab') and ('type=top' in state) != (level>=.5):
                    continue
                if name.endswith('_trapdoor') and radius < .31:
                    continue
                if (name.endswith('_fence') or name in ('lantern','chain','flower_pot')) and radius>.25:
                    continue
                yield q
                break


def diff(p):
    return {q for q,state in p.pre.items() if p.cells.get(q,'air')!=state}


def materials(p,changed):
    # This is deliberately an allow-list for the added set, not a list of
    # unsafe items. In particular neither real inventories nor jobs belong here.
    suffixes = ('_log','_wood','_planks','_stairs','_slab','_wool','_concrete',
                '_carpet','_terracotta','_stained_glass','_stained_glass_pane',
                '_trapdoor','_fence')
    simple = {'dark_prismarine','lantern','sea_lantern','shroomlight','bricks',
              'calcite','chain','iron_bars','polished_basalt','polished_blackstone',
              'polished_blackstone_bricks','polished_andesite','deepslate_tiles',
              'flower_pot','potted_cornflower','smooth_sandstone','cut_sandstone','bookshelf'}
    before = Counter(block(p.pre[q]) for q in changed)
    after = Counter(block(p.cells.get(q,'air')) for q in changed)
    more = after-before
    assert all(s in simple or s.endswith(suffixes) for s in more),more
    assert not any('copper' in s or 'gold' in s or 'diamond' in s or 'emerald' in s for s in more)
    for q in changed:
        x,y,z = q
        state = p.cells.get(q,'air')
        name = block(state)
        assert name not in jobs.values() and block(p.pre[q]) not in jobs.values()
        if name=='lantern' or name.startswith('potted_') or name=='flower_pot' or name.endswith('_carpet'):
            hanging = 'hanging=true' in state
            support = p.get(x,y+(1 if hanging else -1),z)
            assert block(support) not in ('air','water','lantern'),(q,state,support)
            if '_slab' in support:
                assert ('type=top' in support)!=hanging,(q,state,support)
            assert '_stairs' not in support,(q,state,support)
    for m in p.markers.values():
        for x,y,z in (m.stand,m.at):
            assert not any((x,h,z) in changed for h in (y-1,y,y+1)),m
    for _,x,h,z,bx,bz,jx,jz in p.beds:
        for a,b in ((x,z),(bx,bz),(jx,jz)):
            assert not any((a,h+n,b) in changed for n in range(3))
    print(' ',sum(more[s] for s in ('lantern','sea_lantern','shroomlight')),'new light sources')
    print(' ',before['air']-after['air'],'net blocks,',len(changed),'changed coordinates')


def view(p,changed):
    assert set(p.rooms)==set(CAMERAS)-{'audience_hall','beacon'}
    shared,entries = [],[]
    for label,pose in CAMERAS.items():
        x,y,z = pose[:3]
        assert footing(p.get(x,y-1,z)) and clear(p.get(x,y,z)) and clear(p.get(x,y+1,z)),label
        if label not in p.rooms:
            continue
        targets = p.rooms[label] & changed
        hits = [a for a in first_hits(p.cells,pose) if a in targets]
        assert hits,('details hidden at previous review position',label)
        shared.append((len(hits),len(set(hits)),label))
        face, = (side for side,keys in DOORS.items() if label in keys.split())
        yaw = {'south':180,'north':0,'east':90,'west':270}[face]
        entry = (*p.markers[label].stand,yaw,3)
        visible = [a for a in first_hits(p.cells,entry) if a in targets]
        assert visible,('details hidden at entrance',label)
        entries.append((len(visible),len(set(visible)),label))
    print(' ',len(shared),'rooms visible, smallest changed silhouette',min(shared))
    print(' ',len(entries),'doorways visible, smallest changed silhouette',min(entries))


def trails(p):
    result = {}
    for key,path in p.routes.items():
        trail = [path[0]]
        for a,b in zip(path,path[1:]):
            trail.extend(segment(p.cells,a,b)[1:])
        result[key] = trail
    return result


def compare(variant):
    p = touched(variant)
    changed = diff(p)
    out = Writer()
    metadata(out,p)
    print(variant,'metadata SHA-256',sha256(out.getvalue()).hexdigest())
    view(p,changed)
    materials(p,changed)
    now = trails(p)
    # Reconstruct the earlier room state in this plan. Require exactly the same
    # ordered footsteps, rather than just equal lengths or common endpoints.
    for q,state in p.pre.items():
        if state=='air':
            p.cells.pop(q,None)
        else:
            p.cells[q] = state
    assert now == trails(p)
    print('  unchanged ordered footsteps', {k:len(v)-1 for k,v in now.items()})


if __name__=='__main__':
    if not __debug__:
        raise RuntimeError('Run without -O')
    for v in 'AB':
        compare(v)
