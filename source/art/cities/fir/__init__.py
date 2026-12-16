"""Frostfir, house 1. Legacy construction remains in the shared Charter."""
from .border import border
from .capital import capital
from .satellites import keep, village

__all__=('build','border')


def build(p,kind,variant):
    if kind=='capital' and variant in ('A','B'):
        capital(p)
    elif kind=='village' and variant=='A':
        village(p)
    elif kind=='keep' and variant=='A':
        keep(p)
    else:
        raise ValueError(('unknown Frostfir plan',kind,variant))
