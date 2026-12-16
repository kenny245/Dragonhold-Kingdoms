"""House 6. Blueprints only. The common compiler owns encoding and registration."""
from marches import step
from .streets import ground, roads, channels, vault_walk, grade
from .towers import palace, public_works
from .medina import shade, guilds, caravan, craftsmen, wells, roof_crossing, guards
from .outskirts import kilns, groves, yards
from .settlements import village, keep, border
from .gardens import high_gardens, low_gardens


def tours(p):
    def street(x,z):
        return x, grade(p.variant,z)+1, z

    def stand(key):
        # Markers are already transformed. Routes take plan-local coordinates.
        a,b,c,r=p.o
        x,y,z=p.markers[key].stand
        u,v=step(x-a,z-c,-r)
        return u,y-b,v

    south=stand('saffron_road')
    p.route('courtyard_market',south,stand('south'),street(-31,221),
            street(-14,221),stand('shade_well'),stand('money_weigher_counter'),
            street(-14,182),street(-31,182),street(-31,130),stand('ceramic_stall'),
            stand('pottery_dispatch'),street(28,110),street(28,51),
            stand('caravan_factor_counter'),stand('caravan_scales'),
            stand('stone_polisher_counter'),street(78,51),street(78,146),
            stand('inn_host_counter'),stand('guest_couch'),stand('horse_master_counter'),
            stand('packhorse_yard'),street(78,146),street(78,232),street(-31,232),south)
    bridge=street(-31,130)
    p.route('water_to_sun',bridge,street(-31,70),street(-31,-5),street(-31,-74),
            stand('canal_atlas_counter'),street(-31,-110),
            stand('inspection_vault'),stand('underflow'),stand('level_staff'),
            street(23,-110),stand('seal_cutter_counter'),stand('terrace_approach'),
            stand('sun_hearing'),stand('western_script'),stand('sun_wheel'),
            stand('west_palace_view'),stand('sun_fragment'),stand('sun_hearing'),
            stand('north_weir'),street(23,-244),street(75,-244),street(75,-172),
            street(108,-172),street(108,-74),stand('drip_clock'),
            street(-40,-74),street(-40,70),stand('dye_door'),stand('dye_vats'),
            stand('sun_swatch'),stand('vat_bridge'),stand('glass_bridge'),
            stand('caravan_bridge'),(48,8,126),stand('inn_host_counter'),bridge)
    east=stand('clay_caravans')
    p.route('ochre_cart',east,stand('east'),street(151,-5),street(151,51),
            stand('ochre_bank'),stand('bottle_kilns'),stand('bisque_racks'),
            stand('kiln_smith_counter'),street(151,97),street(28,97),
            stand('glass_cart'),stand('clay_yard'),stand('firing_mouth'),
            stand('drying_table'),stand('clay_bench'),stand('ceramic_stall'),
            street(-31,68),street(-69,68),street(-69,31),street(-141,31),
            stand('jar_well'),street(-141,31),street(-141,110),
            street(-221,110),stand('palm_sluice'),stand('date_press'),
            street(-141,134),street(-125,134),stand('date_hostel'),
            street(-125,232),street(-31,232),street(-14,221),street(-14,182),
            street(-31,182),street(-31,-5),east)


def capital(p):
    ground(p)
    high_gardens(p)
    roads(p)
    channels(p)
    low_gardens(p)
    vault_walk(p)
    shade(p)
    craftsmen(p)
    guilds(p)
    caravan(p)
    roof_crossing(p)
    wells(p)
    kilns(p)
    groves(p)
    public_works(p)
    palace(p)
    yards(p)
    guards(p)
    tours(p)


def build(p,kind,variant):
    if variant not in ('A','B') or p.variant!=variant:
        raise ValueError(('unknown clay terrain',variant))
    if kind=='capital':
        capital(p)
    elif kind=='village':
        village(p)
    elif kind=='keep':
        keep(p)
    else:
        raise ValueError(('unknown clay settlement',kind))
