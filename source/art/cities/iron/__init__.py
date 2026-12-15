"""P4 country 7. All coordinates and marker strings belong to the compiled site."""
from . import capital


def build(p, kind, variant):
    if kind=='capital':
        return capital.build(p,variant)
    raise ValueError(kind)
