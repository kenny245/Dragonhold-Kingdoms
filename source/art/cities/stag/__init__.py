"""Kingdom of the Stag. Local geometry only, P4 public city contract."""
from .border import border
from .capital import capital
from .settlements import keep, village


def build(p,kind,variant):
    if variant not in ('A','B'):
        raise ValueError(('unknown stag variant',variant))
    if kind=='capital':
        capital(p)
    elif kind=='village':
        village(p)
    elif kind=='keep':
        keep(p)
    else:
        raise ValueError(('unknown stag settlement',kind))
