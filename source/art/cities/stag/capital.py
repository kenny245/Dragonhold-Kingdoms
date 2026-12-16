"""The street plan is shared between forest ridge and nursery terrain."""
from .canopy import boughs
from .commons import commissions, gateway, guest_oak, oath_circle
from .hall import round_hall
from .layout import GATES, OAK, PLOTS, PORCHES
from .rooms import roundhouse
from .lodges import LODGE, acorn_court, lodge
from .roundhouse import herbarium
from .sample import approach
from .yards import yards
from .woodland import forest
from .streets import grade, streets, wayside


def districts(p):
    for district, plots in PLOTS.items():
        for name,x,z,r in plots:
            level=grade(p.variant,z)
            if not level==grade(p.variant,z-r)==grade(p.variant,z+r):
                raise ValueError(('house on a stair',name))
            with p.here(x,level,z,PORCHES[name][0]):
                if name=='court':
                    round_hall(p)
                elif name=='books':
                    herbarium(p)
                elif name=='oath':
                    oath_circle(p)
                elif name in LODGE:
                    lodge(p,name,district,r)
                elif name=='acorn_court':
                    acorn_court(p)
                else:
                    roundhouse(p,name,district,r,trade=name if district=='ring' else None)
    with p.here(*OAK):
        boughs(p,p.variant)
        approach(p)
        p.mark('road','cart_underpass',(-13,1,4),'cart',district='herbs')
        p.mark('landmark','hive_lookout',(-4,1,9),'hive_lookout',district='herbs')
    with p.here(0,0,195):
        guest_oak(p,p.variant=='B')
    for name,(x,z) in GATES.items():
        with p.here(x,grade(p.variant,z),z,0 if name=='south' else 3):
            gateway(p,name,'gates',1 if name=='south' else 2)
    commissions(p)


def travel(p):
    def at(x,z):
        return (x,grade(p.variant,z)+1,z)

    def stop(key):
        return p.markers[key].stand

    for key,x,z,district in (
        ('pilgrim_way',0,275,'gates'),('seed_road',276,-56,'nursery'),
        ('log_road',-274,64,'coppice'),('charcoal_way',-94,-266,'coppice'),
        ('market_fork',0,157,'ring'),('salve_way',84,49,'herbs'),
        ('burn_bridge',-38,-20,'boughs'),('choir_path',34,-139,'songs'),
    ):
        p.mark('road',key,at(x,z),'cart',district=district)
    for key,rank,x,z,a,b,district in (
        ('south_watch',0,2,226,2,246,'gates'),('south_riders',1,-2,226,-2,246,'gates'),
        ('east_riders',1,237,-55,264,-55,'gates'),('court_watch',0,68,-6,68,1,'boughs'),
        ('guild_watch',2,-62,119,-62,87,'ring'),('branch_watch',2,186,-56,164,-56,'herbs'),
        ('grove_watch',1,-234,64,-207,64,'coppice'),('pot_watch',2,245,114,245,139,'nursery'),
    ):
        p.guard(key,rank,at(x,z),at(a,b),district)
    p.route('ring_market',stop('pilgrim_way'),stop('south'),at(0,211),at(-22,194),
            at(-18,176),at(-8,157),at(1,157),stop('acorn_arcade'),at(-24,95),stop('desk_market'),stop('desk_stable'),stop('antler_paddock'),
            stop('desk_guild'),stop('desk_smith'),stop('desk_exchange'),stop('desk_royal'),
            at(62,75),at(84,49),at(112,18),stop('books'),at(112,-8),at(100,33),
            at(62,75),stop('desk_gems'),stop('desk_inn'),at(36,157),at(8,157),at(20,177),
            at(20,204),at(0,211),stop('south'),stop('pilgrim_way'))
    p.route('antler_bridge',at(62,75),at(84,49),at(112,18),stop('door_honey'),
            at(136,17),at(148,16),at(148,6),at(136,6),at(136,-19),at(112,-19),at(108,-28),
            (116,4,-28),(116,7,-36),(108,10,-36),stop('tree_deck'),stop('bough_store'),
            stop('hall_landing'),(84,13,-28),(81,13,-23),(81,7,-32),(76,7,-32),
            (76,1,-23),stop('antler_audience'),at(50,-28),at(8,-28),at(-38,-20),
            at(-49,-8),at(-40,15),at(-34,47),at(0,47),at(34,47),at(62,75))
    p.route('timber',stop('log_road'),stop('door_stool'),stop('door_racks'),stop('branch_drier'),
            at(-222,64),at(-188,64),at(-158,41),stop('door_joiner'),at(-176,0),at(-161,-25),
            stop('door_reed'),stop('door_basket'),at(-86,-17),at(-59,0),at(-50,28),at(-34,47),
            at(-62,75),at(-117,45),stop('door_splitter'),at(-130,102),stop('door_resin'),
            at(-153,122),at(-198,117),at(-239,118),at(-275,95),stop('log_road'))
    p.route('oath_walk',stop('east'),at(188,-56),at(189,-120),at(142,-161),at(82,-177),
            at(34,-147),at(-7,-186),stop('door_scribe'),at(-57,-181),stop('door_charcoal'),
            at(-57,-181),at(-91,-147),at(-86,-126),stop('oath_ring'),at(-42,-81),at(4,-69),
            at(34,-80),stop('door_council'),at(76,-76),at(112,-56),at(188,-56),stop('east'))


def capital(p):
    bed = streets(p)
    districts(p)
    yards(p)
    wayside(p,bed)
    forest(p)
    travel(p)
