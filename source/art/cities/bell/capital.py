"""Placement and walking circuits for Starbell. Buildings never decide market or reward rules."""
from marches import step
from .bazaar import bazaar
from .inlay import inlay, western
from .masonry import BOOKS, COURT, DIAL, INLAY, LANE, PAPER, POST
from .outskirts import caravan, paper
from .scholars import scholars
from .stars import stars
from .streets import grade, roads, shoulder_gardens


def foot(p, x, z):
    return x, grade(p.variant, x, z)+1, z


def watch(p):
    for key, role, district, x, z, a, b in (
            ('south_watch', 0, POST, 2, 188, 2, 178),
            ('post_watch', 1, POST, -2, 166, -2, 148),
            ('book_watch', 2, BOOKS, -2, 73, -2, 103),
            ('dial_watch', 0, DIAL, 17, 18, 17, -18),
            ('court_watch', 1, COURT, -79, -76, -59, -76),
            ('kiln_watch', 2, INLAY, 115, 38, 115, 53),
            ('lane_watch', 0, LANE, -133, 0, -133, 23),
            ('paper_watch', 1, PAPER, -195, 36, -221, 36)):
        p.guard(key, role, foot(p, x, z), foot(p, a, b), district)


def tours(p):
    def waypoint(node):
        if type(node) is tuple:
            return foot(p, *node)
        # A caller can wrap the authoring pass in p.here for a rotation regression.
        x, y, z = p.markers[node].stand
        a, h, b, r = p.o
        u, v = step(x-a, z-b, -r)
        return u, y-h, v

    def route(name, *points):
        p.route(name, *(waypoint(q) for q in points))

    route('paper_trade', (0, 202), 'south', (0, 140), 'counter_inn', 'visitor_bed', 'inn_door',
          (0, 140), (0, 117), 'traveller_relief', (-8, 103), 'market_door', 'counter_market',
          'market_door', (-8, 103), (-8, 92), (-8, 79), 'guild_door',
          'counter_guild', 'folio_dispatch', 'guild_door', (0, 79), 'counter_exchange',
          'exchange_door', 'book_sellers', 'counter_books', 'books_door', (8, 92),
          (48, 92), 'counter_gems', (64, 92), (66, 62), (137, 62), 'smith_door', 'counter_smith',
          'smith_bench', 'smith_door', (137, 62), 'counter_royal', 'royal_loft', 'royal_door',
          (137, 62), (113, 62), (113, 119), (46, 119), (46, 152), (8, 152), 'counter_stable',
          'relay_horse', 'stable_door', (0, 152), 'south', (0, 202))

    route('starlight', (0, 60), 'star_iwan', 'iwan_books', 'iwan_map', (0, 25), 'brass_noon',
          (-28, 0), (-28, -20), (0, -24), 'tower_door', 'plummet', 'indices', 'ephemeris',
          'drafting', 'clock', 'star_belfry', 'drafting', 'bridge_head', 'sky_bridge',
          'meridian_arc', 'first_light', 'east_stair', 'arc_tables', 'arc_record',
          'meridian_gate', (55, -17), (55, 16), (75, 16), 'scriptorium', 'ink_tables',
          'binding_press', 'scriptorium', (75, 16), (55, 16), (55, 38), (55, 62), (0, 62), (0, 60))

    route('mulberry', 'west', 'paper_bales', 'drying_frames', 'beating_house', 'pulp_vat',
          (-239, 38), (-239, -7), (-133, -7), (-133, -22), (-52, -22), (-52, 0),
          'codex_hall', 'library_tables', 'book_stair', 'codex_gallery', 'zodiac_leaves',
          'lower_stacks', 'sealed_indices', 'codex_hall', (-52, 0), (-52, -74),
          'almanac_door', 'calendar_seat', 'court_window', 'almanac_door',
          (-86, -74), (-86, -45), (-152, -45), (-152, 38), 'west')

    route('glass_caravan', (113, 62), 'inlay_freight', 'pack_exchange', 'pack_shelter',
          (245, 62), (264, 62), (264, 90), 'sling_deck', 'lift_ledger', (264, 90),
          (264, 62), (245, 62), (245, 12), (190, 12), (162, 12),
          'glass_cooling', (162, 24), (137, 24), 'smith_intake', 'smith_door', (137, 62), (113, 62))


def capital(p):
    roads(p)
    stars(p)
    scholars(p)
    bazaar(p)
    western(p)
    inlay(p)
    paper(p)
    caravan(p)
    shoulder_gardens(p)
    watch(p)
    tours(p)
