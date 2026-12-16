"""Cloudbell Kingdom, house 2. Only the shared compiler writes game assets."""
from .capital import capital


def build(p, kind, variant):
    if kind != 'capital' or variant not in ('A', 'B'):
        raise ValueError(('unknown Cloudbell plan', kind, variant))
    capital(p)
