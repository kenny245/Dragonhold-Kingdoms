"""Kingdom of the Stag. Local geometry only, P4 public city contract."""
from .capital import capital


def build(p,kind,variant):
    if variant not in ('A','B'):
        raise ValueError(('unknown stag variant',variant))
    if kind=='capital':
        capital(p)
    else:
        raise ValueError(('unknown stag settlement',kind))
