"""Local authoring coordinates are block positions. Walkable points are at the feet.
A location owns its layout irrespective of its current flag. No plan writes a world."""
from contextlib import contextmanager
from dataclasses import dataclass
from importlib import import_module
import re
from marches import Plan, jobs
from frontier import Charter

NATIONS = {1:'fir', 2:'bell', 3:'grain', 4:'stag', 5:'tide', 6:'clay', 7:'iron'}
KINDS = ('capital','village','keep')
SERVICES = ('market','smith','inn','stable','books','guild','gems','royal','exchange')
LOOT = ('supply','local','explore','rare')
MARKS = ('gate','court','shop','guest','paddock','loot','door','sight','road','dock',
         'delivery','relief','landmark','extension','home','guard','upgrade')
RADII = (292,38,29)


@dataclass(frozen=True)
class Mark:
    kind: str
    id: str
    at: tuple
    profile: str
    stand: tuple
    district: str
    phase: int


class Markers:
    def mark(self, kind, id, at, profile='', stand=None, district='main'):
        if not re.fullmatch('[a-zA-Z0-9_]{1,32}',id) or id in self.markers:
            raise ValueError(('invalid or duplicate marker',id))
        if kind not in MARKS or (kind=='shop' and profile not in SERVICES) or (kind=='loot' and profile not in LOOT):
            raise ValueError((id,kind,profile))
        # The persisted address format in Census includes this exact district segment.
        if not re.fullmatch('[a-zA-Z0-9_]{1,48}',district):
            raise ValueError(('invalid district',district,id))
        at=self.at(*at)
        stand=at if stand is None else self.at(*stand)
        m=Mark(kind,id,at,profile,stand,district,self.rank)
        self.markers[id]=m
        return m


class CityPlan(Markers,Plan):
    def __init__(self,h,kind='capital',variant='A'):
        super().__init__(h,KINDS.index(kind))
        self.variant=variant
        self.r=RADII[self.kind]
        self.edge=self.r-9
        self.rank=0
        self.markers={}
        self.routes={}
        self.extensions={}

    def overlay(self):
        pass  # No default ground or cross-shaped road. Untouched columns stay wild.

    def home(self,id,job,stand,bed,desk,district='main'):
        if job not in jobs or not stand[1]==bed[1]==desk[1]:
            raise ValueError(('home',id,job,stand,bed,desk))
        m=self.mark('home',id,bed,job,stand,district)
        x,y,z=m.stand
        a,_,b=self.at(*desk)
        self.beds.append((job,x,y-1,z,m.at[0],m.at[2],a,b))

    def guard(self,id,role,at,to,district='main'):
        if role not in (0,1,2) or at[1]!=to[1]:
            raise ValueError(('guard',id,role,at,to))
        m=self.mark('guard',id,at,str(role),to,district)
        x,y,z=m.at
        self.posts.append((role,x,y-1,z,m.stand[0],m.stand[2]))

    def route(self,id,*xyz):
        if id in self.routes or len(xyz)<2:
            raise ValueError(('route',id,xyz))
        self.routes[id]=[self.at(*q) for q in xyz]

    @contextmanager
    def extension(self,n):
        if n not in (1,2) or self.rank:
            raise ValueError(('extension',n))
        base=self.cells
        self.cells=self.extensions.setdefault(n,{})
        self.rank=n
        try:
            yield self
        finally:
            self.cells=base
            self.rank=0


class BorderPlan(Markers,Charter):
    """The six old phases and their roles remain available to the country's author."""
    def __init__(self,h):
        super().__init__(h)
        self.markers={}
        self.camp()
        self.farms()
        self.yard()
        self.market()
        self.walls()
        self.finish()


def make(h,kind='capital',variant='A'):
    if kind in ('village','keep') and variant=='B':
        from boroughs import build
        return build(CityPlan(h,kind,variant))
    nation=import_module('cities.'+NATIONS[h])
    if kind=='border':
        p=BorderPlan(h)
        nation.border(p)
    else:
        p=CityPlan(h,kind,variant)
        nation.build(p,kind,variant)
    return p
