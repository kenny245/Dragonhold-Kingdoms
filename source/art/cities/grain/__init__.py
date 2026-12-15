"""Goldgrain. The generator is deterministic and records local interaction positions."""
from .court import royal_quarter
from .fields import outskirts
from .houses import neighborhoods
from .market import market
from .production import old_granary, race, stables, watermill, windmill
from .settlements import border, keep, village
from .streets import entrances, grade, ground


def capital(p):
    def y(z):
        return grade(p.variant, z)

    def at(x, z, r=0):
        return p.here(x, y(z), z, r)

    def feet(x, z, floor=0):
        return x, y(z)+1+floor, z

    ground(p)
    market(p)
    entrances(p)
    race(p, y)
    with at(-34, 115):
        old_granary(p)
    with at(32, 107):
        stables(p)
    with at(-76, 228):
        watermill(p)
    with at(212, 101):
        windmill(p, 'east_mill', 'east_fields', True)
    with at(-226, -103):
        windmill(p, 'west_mill', 'orchards')
    with at(113, 233):
        windmill(p, 'south_mill', 'farms')
    royal_quarter(p, y(-104))
    neighborhoods(p, y)
    outskirts(p, y)
    p.mark('road', 'grain_road', feet(0, 278), 'cart', district='farms')
    p.mark('road', 'cart_crossing', feet(0, 72), 'cart', district='yard')
    p.mark('road', 'east_road', feet(272, 0), 'cart', district='east_fields')
    p.route('grain',
            feet(0, 278), feet(0, 274), feet(-51, 274), feet(-51, 243), feet(-76, 243),
            feet(-76, 239), feet(-76, 218), feet(-63, 220), feet(-63, 207),
            feet(-51, 207), feet(-51, 153),
            feet(-34, 153), feet(-34, 138), feet(-40, 133), feet(-34, 97),
            feet(-34, 72), feet(0, 72), feet(0, 24), feet(-6, 13), feet(0, 0),
            feet(182, 0), feet(212, 0), feet(212, 110), feet(201, 101, 21),
            feet(212, 116), feet(154, 116), feet(154, 156), feet(32, 156),
            feet(32, 112), feet(26, 110), feet(0, 141), feet(0, 184), feet(0, 278))
    p.route('court',
            feet(-182, 0), feet(-113, 0), feet(-113, -43), feet(-113, -72),
            feet(-38, -72), feet(-38, -92), feet(-38, -120), feet(-38, -137),
            feet(-21, -137), feet(0, -129), feet(0, -125, 40), feet(0, -129),
            feet(21, -130), feet(21, -81), feet(0, -81), feet(0, -110),
            feet(0, -81), feet(113, -72), feet(113, -43), feet(113, 0),
            feet(0, 0), feet(-182, 0))
    p.route('corners',
            feet(0, 184), feet(0, 72), feet(0, 24), feet(-6, 13), feet(0, -31),
            *(p.markers['shop_'+k].stand for k in
              ('guild', 'exchange', 'royal', 'gems', 'smith', 'books', 'inn', 'stable')),
            feet(32, 136), feet(0, 136), feet(0, 184))


def build(p, kind, variant):
    if variant not in ('A', 'B'):
        raise ValueError(('unknown grain terrain', variant))
    if kind == 'capital':
        capital(p)
    elif kind == 'village':
        village(p)
    elif kind == 'keep':
        keep(p)
    else:
        raise ValueError(('unknown grain settlement', kind))
