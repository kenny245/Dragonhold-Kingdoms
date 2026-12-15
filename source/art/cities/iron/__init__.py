"""P4 country 7. All coordinates and marker strings belong to the compiled site."""
from . import capital, satellites
from .satellites import border

__all__ = ['build', 'border']


def build(p, kind, variant):
    {'capital': capital.build, 'village': satellites.village, 'keep': satellites.keep}[kind](p, variant)
