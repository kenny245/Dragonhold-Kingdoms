"""House 5. The two capital plans share their dry streets but have different waterfronts."""
from .capital import capital
from .settlements import village, keep
from .outpost import border

__all__ = ('build', 'border')


def build(p, kind, variant):
    if p.h != 5 or p.variant != variant:
        raise ValueError(('tide plan', p.h, variant))
    if kind == 'capital' and variant in ('A', 'B'):
        capital(p)
    elif kind == 'village' and variant == 'A':
        village(p)
    elif kind == 'keep' and variant == 'A':
        keep(p)
    else:
        raise ValueError(('tide layout', kind, variant))
