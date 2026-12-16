"""Isolated scale fixture. Production never imports this test harness."""
from cityplan import CityPlan
from .canopy import RING, SPURS, approach, boughs
from .layout import OAK, SHOP
from .roundhouse import herbarium
from .streets import trace


def section(variant, turn=0):
    p = CityPlan(4, 'capital', variant)
    with p.here(*OAK, turn):
        boughs(p, variant)
        with p.here(*SHOP):
            herbarium(p)
        approach(p)
        # A temporary rail caps the unbuilt hall at the edge of the section.
        # The public checker also needs a local entrance named "south".
        p.line(-22, 13, 3, -22, 5, p.fence)
        p.mark('gate', 'south', (0, 1, 24), district='herbs')
        p.mark('road', 'cart_underpass', (-13, 1, 4), 'cart', district='herbs')
        p.route('ground', (0, 1, 24), (0, 1, 13), (25, 1, 13), (25, 1, 2),
                (23, 1, 2), (23, 1, 1), (23, 1, 2), (25, 1, 2), (25, 1, 13),
                (6, 1, 13), *((x, 1, z) for x, z in reversed(RING[1:-2])),
                (0, 1, 13), (0, 1, 24))
        p.route('canopy', (0, 1, 24), (-4, 1, 24), (-4, 1, 4), (4, 4, 4),
                (4, 7, -4), (-4, 10, -4), (-4, 13, 4), (4, 13, 4), (4, 13, 3),
                (4, 13, 4), (-20, 13, 4), (-20, 1, 21), (-4, 1, 21),
                (-4, 1, 24), (0, 1, 24))
    return p
