"""House 5. The two capital plans share their dry streets but have different waterfronts."""
from .capital import capital


def build(p, kind, variant):
    if p.h != 5 or p.variant != variant:
        raise ValueError(('tide plan', p.h, variant))
    if kind == 'capital' and variant in ('A', 'B'):
        capital(p)
    else:
        raise ValueError(('tide layout', kind, variant))

