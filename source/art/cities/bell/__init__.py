"""Cloudbell Kingdom, house 2. Only the shared compiler writes game assets."""
from .capital import capital
from .charter import border
from .settlements import keep, village


def build(p, kind, variant):
    plans = {'capital': capital, 'village': village, 'keep': keep}
    if kind not in plans or variant not in ('A', 'B'):
        raise ValueError(('unknown Cloudbell plan', kind, variant))
    plans[kind](p)
