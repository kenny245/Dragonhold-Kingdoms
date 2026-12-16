"""Coldbranch. Turning points include real interactions, ascents and descents."""
from .halls import assembly, court
from .homes import house_rows, old_store
from .industry import additions, depot, logging, yard
from .streets import crossing_lights, edge, lights, streets
from .timber import level
from .trade import arcade, money_houses, relay, workshops
from .yards import frontage, merchant_courts, west_courts


def routes(p):
    def loop(key, *points):
        p.route(key,*((x,level(p.variant,z)+1+sum(extra),z) for x,z,*extra in points))

    # Physically enter all nine shops and return through the lumber yard.
    loop('market',
         (0,268),(0,165),(0,137),(-20,137),(-20,119),(-24,119),(-20,119),
         (-20,126),(-34,126),(-34,121),(-44,121),(-44,124),(-44,121),(-34,121),
         (-34,84),(-44,84),(-44,87),(-44,84),(-34,84),(-34,101),(-59,101),
         (-59,83),(-70,83),(-70,86),(-70,83),(-59,83),(-59,101),(-34,101),(-34,98),(-20,98),
         (-20,62),(20,62),(20,78),(23,78),(20,78),(20,62),
         (46,62),(46,78),(49,78),(46,78),(46,62),
         (71,62),(71,78),(74,78),(71,78),(71,62),
         (88,62),(88,101),(65,101),(65,116),(68,116),(65,116),(65,101),
         (24,101),(24,115),(27,115),(24,115),(24,101),
         (88,101),(88,230),(68,230),(-32,230),(-32,239),(-32,230),
         (-61,230),(-61,272),(0,272),(0,268))
    loop('beams',
         (-20,62),(-20,42),(0,42),(0,28),(0,8),(-11,8),(-11,7),
         (-11,-5,10),(-12,-5,10),(14,-5,10),(11,-5,10),(11,7),(11,8),
         (18,8),(32,8),(32,-4),(57,-4),(80,-4),(80,-59),
         (96,-59),(102,-59),(102,-62),(102,-59),(80,-59),(80,-90),
         (44,-90),(44,-108),(44,-135),(44,-90),(-32,-90),(-32,42),(-20,42),(-20,62))
    loop('resin',
         (-160,42),(-87,42),(-87,-236),(-87,-250),(-82,-250),(-82,-257,-6),
         (-86,-257,-6),(-86,-254,-6),(-94,-254,-6),(-86,-254,-6),
         (-86,-257,-6),(-82,-257,-6),(-82,-250),(-87,-250),(-87,-236),
         (-32,-236),(-32,-98),(-47,-98),(-68,-98),(-68,-106),(-68,-114),(-62,-114),
         (-62,-120,5),(-70,-120,5),(-70,-116,5),(-72,-116,5),(-72,-109,5),
         (-75,-109,5),(-72,-109,5),(-72,-116,5),(-70,-116,5),(-70,-120,5),
         (-62,-120,5),(-62,-114),(-68,-114),(-68,-98),(-52,-98),(-52,42),(-160,42))


def capital(p):
    streets(p)
    frontage(p)
    edge(p)
    assembly(p)
    court(p)
    arcade(p)
    money_houses(p)
    workshops(p)
    relay(p)
    house_rows(p)
    old_store(p)
    yard(p)
    logging(p)
    depot(p)
    additions(p)
    west_courts(p)
    merchant_courts(p)
    lights(p)
    crossing_lights(p)
    routes(p)
