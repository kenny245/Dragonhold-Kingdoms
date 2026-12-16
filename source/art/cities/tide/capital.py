"""District order, patrols and public routes for the two versions of the port."""
from .streets import ground, streetscape
from .harbour import harbour
from .houses import gate_quarter, fish_market, accounts, well_court, book_street, shipyard, rope_walk
from .landmarks import lighthouse_jetty, north_court
from .yards import yards


def patrols(p):
    for key, role, district, x, h, z, u, v in (
            ('land_watch',0,'gate',-88,1,159,-88,136),
            ('fish_patrol',1,'fish',-28,1,97,-54,97),
            ('quay_patrol',1,'scales',-11,1,54,-11,89),
            ('cradle_watch',2,'slip',98,1,64,98,104),
            ('garden_watch',1,'garden',-141,1,5,-141,55),
            ('library_watch',2,'basin',100,4,-90,100,-51),
            ('assembly_watch',0,'court',-5,10,-98,5,-98),
            ('beacon_round',2,'sound',41,1,132,80,132)):
        p.guard(key,role,(x,h,z),(u,h,v),district)


def walks(p):
    # Coordinate triples use feet. Every named stop is the exact room, counter
    # or berth the visitor can use. Points stay local when this district rotates.
    crossing = (0,7,132) if p.variant=='A' else (0,1,132)
    p.route('nine_counters',
            (-88,4,174), (-88,1,151), (-106,1,151), (-69,1,146),
            (-88,1,96), (-63,1,109), (-68,1,58), (-71,1,20),
            (-88,1,-3), (-121,3,-24), (-107,3,-29), (-88,4,-54),
            (31,4,-63), (55,4,-54), (77,4,-79), (99,1,22),
            (72,1,97), (98,1,132), crossing, (-88,1,132), (-88,4,174))
    p.route('lantern',
            (-11,1,96), (-17,1,64), (-35,1,64), (-71,1,20),
            (-48,1,40), (0,7,40), (48,1,40), (50,1,79),
            (48,1,132), (39,1,150), (39,1,156), (43,25,165),
            (39,49,155), (39,1,150), crossing, (-69,1,146),
            (-63,1,109), (-11,1,96))
    p.route('old_manifest',
            (-164,1,72), (-141,1,72), (-88,1,72), (-88,1,64),
            (-49,1,64), (-35,1,64), (-19,7,69), (-15,7,64),
            (-17,1,64), (-11,1,40), (-40,1,-5), (-39,1,-43),
            (0,1,-43), (0,1,-3), (0,10,-117), (16,16,-117),
            (0,4,-54), (-83,16,-76), (-107,3,-29), (-141,1,72), (-164,1,72))
    p.route('freight',
            (-252,1,65), (-252,1,72), (-164,1,72), (-51,1,72),
            (-51,1,40), (0,7,40), (99,1,40), (99,1,22),
            (208,1,22), (254,1,22), (254,1,19), (208,1,48),
            (141,1,22), (141,4,-54), (0,4,-54), (-141,4,-54),
            (-164,1,72), (-204,1,32), (-252,1,65))


def capital(p):
    ground(p)
    harbour(p)
    streetscape(p)
    gate_quarter(p)
    fish_market(p)
    accounts(p)
    well_court(p)
    book_street(p)
    shipyard(p)
    rope_walk(p)
    lighthouse_jetty(p)
    north_court(p)
    yards(p)
    patrols(p)
    walks(p)
