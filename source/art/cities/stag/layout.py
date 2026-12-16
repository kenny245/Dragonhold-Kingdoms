"""Stag site plan in local (east, south) blocks. Numbers include eaves and aprons."""
OAK = (112, 0, -32)
SHOP = (25, 0, 0)  # offset from the oak

# Finished roof and porch envelopes, including the drip line. The ten-block
# radius of the herbarium comes directly from the built study.
PLOTS = {
    'ring': (
        ('market', -23, 135, 14), ('guild', -41, 111, 12), ('exchange', -41, 80, 10),
        ('smith', -82, 86, 13), ('stable', -86, 135, 15), ('inn', 45, 179, 13),
        ('royal', 0, 26, 15), ('gems', 41, 105, 10)),
    'herbs': (
        ('books', OAK[0]+SHOP[0], OAK[2]+SHOP[2], 10), ('honey', 136, 16, 10),
        ('drying', 78, 21, 9), ('infirmary', 125, 48, 11)),
    'boughs': (
        ('court', 70, -28, 18), ('archive', 5, -49, 11), ('council', 74, -105, 12)),
    'gates': (
        ('traveller', -28, 238, 11), ('wayhouse', 229, -108, 13), ('waystore', 221, -34, 10)),
    'grove': (
        ('reed', -144, -5, 10), ('basket', -120, -48, 13), ('clay', -149, -66, 9),
        ('weaver', -85, -38, 10), ('hide', -200, -22, 11)),
    'songs': (
        ('oath', -42, -126, 22), ('choir', 5, -139, 12), ('scribe', -17, -210, 10)),
    'craft': (
        ('splitter', -136, 69, 11), ('resin', -155, 96, 14), ('binder', -194, 91, 9),
        ('joiner', -133, 21, 10)),
    'coppice': (
        ('stool', -250, 36, 12), ('racks', -250, 87, 13), ('charcoal', -115, -250, 13)),
    'nursery': (
        ('seed', 253, -6, 11), ('graft', 199, 85, 10),
        ('basket_shed', 263, 137, 11), ('potter', 195, 145, 13))
}

# Roads are centre lines, ordered from the southern approach and the east.
# The two eastern ends at (112,-8) and (112,-45) plug into the study.
ROADS = {
    'south': ((0, 278), (0, 220), (0, 211), (-18, 209), (-22, 194), (-18, 176), (-8, 157), (0, 157)),
    'shade': ((0, 211), (20, 204), (20, 177), (8, 157), (0, 157)),
    'ring': ((0, 157), (-38, 157), (-62, 129), (-62, 75), (-34, 47),
             (34, 47), (62, 75), (62, 129), (36, 157), (0, 157)),
    'herbs': ((62, 75), (84, 49), (100, 33), (112, 18), (112, -8)),
    'court': ((70, -9), (70, 1), (44, 25), (34, 47)),
    'brook': ((50, -28), (8, -28), (-38, -20), (-59, 0), (-50, 28), (-34, 47)),
    'east': ((281, -56), (188, -56), (112, -56), (112, -45)),
    'timber': ((-62, 75), (-117, 45), (-158, 41), (-188, 64), (-239, 64), (-275, 64)),
    'grove': ((-158, 41), (-176, 0), (-175, -62), (-139, -102),
              (-81, -108), (-52, -94), (-52, -80), (-38, -20)),
    'songs': ((-81, -108), (-91, -147), (-57, -181), (-7, -186),
              (34, -147), (34, -92), (34, -80), (4, -69), (-52, -80)),
    'ridge': ((34, -147), (82, -177), (142, -161), (189, -120), (188, -56)),
    'north': ((34, -80), (76, -76), (112, -56)),
    'coppice': ((-57, -181), (-59, -185), (-59, -197), (-93, -222), (-94, -270)),
    'nursery': ((188, -56), (177, -18), (184, 37), (220, 69), (245, 97), (245, 164)),
    'graft': ((184, 37), (145, 64), (94, 94), (62, 129)),
    'wattle': ((-176, 0), (-161, -25), (-120, -24), (-86, -17), (-59, 0)),
    'resin': ((-117, 45), (-112, 80), (-130, 102), (-153, 122),
              (-198, 117), (-239, 118), (-275, 95), (-275, 64)),
    'seed': ((281, -56), (281, 4), (245, 44), (220, 69)),
    'orchard': ((245, 97), (180, 120), (128, 161), (84, 165), (36, 157))
}

BROOK = ((-66, -225), (-74, -185), (-81, -142), (-72, -102), (-57, -64),
         (-56, -28), (-29, -6), (-23, 20), (-17, 64), (-12, 73))
GATES = {'south': (0, 232), 'east': (250, -56)}
EXTENSIONS = {'industry': (-222, 89), 'service': (210, 33)}

# Heading of each door, then the road tie-in. A caller may specify one or
# more corners for a spur. The first two metres always continue straight.
# 0 faces south. +1 rotates towards the west.
PORCHES = {
    'market': (0, (-23,157)), 'guild': (1, (-62,111)), 'exchange': (1, (-62,80)),
    'smith': (3, (-62,86)), 'stable': (3, (-57,135)), 'inn': (2, (45,159)),
    'royal': (0, (0,47)), 'gems': (3, (62,105)), 'books': (0, (137,-19)),
    'honey': (1, (112,16)), 'drying': (1, (48,21)), 'infirmary': (0, (125,76)),
    'court': (0, (70,-9)), 'archive': (0, (5,-28)), 'council': (0, (74,-76)),
    'traveller': (3, (0,238)), 'wayhouse': (0, (229,-56)), 'waystore': (2, (221,-56)),
    'reed': (2, (-144,-25)), 'basket': (0, (-120,-24)), 'clay': (1, (-175,-66)),
    'weaver': (0, (-85,-17)), 'hide': (3, (-176,-22)),
    'oath': (0, (-42,-81)), 'choir': (3, (34,-139)), 'scribe': (0, (-17,-185)),
    'splitter': (3, (-113,69)), 'resin': (0, (-155,122)), 'binder': (0, (-194,117)),
    'joiner': (0, (-133,43)), 'stool': (0, (-250,64)), 'racks': (2, (-250,64)),
    'charcoal': (3, (-94,-250)), 'seed': (3, (281,-6)), 'graft': (0, (199,113)),
    'basket_shed': (1, (245,137)), 'potter': (2, (195,115))
}

# Additional walkways: a second side of the beekeepers' shop, a mill stream
# bypass, and links between timber lots. Lanes approach from two directions.
LANES = {
    'bee_walk': ((84,49), (87,33), (107,6), (122,6), (136,6), (136,-19)),
    'hive': ((136,6), (148,6), (148,16), (148,26), (136,29), (119,27), (112,18)),
    'press': ((145,16), (148,16)),
    'balm': ((136,29), (148,36), (145,64)),
    'return': ((70,1), (92,-11), (108,-11)),
    'court_road': ((50,-28), (55,-28)),
    'wash': ((-62,129), (-57,135)),
    'brookside': ((-38,-20), (-49,-8), (-40,15), (-34,47)),
    'pool': ((-34,47), (-34,62), (-27,72), (-24,100), (9,122),
             (26,103), (26,77), (13,53), (0,47)),
    'mill': ((-239,64), (-222,64), (-222,89)),
    'relay': ((184,37), (194,33), (210,33)),
    'choir': ((-42,-148), (-42,-182)),
    'oath_west': ((-64,-126), (-86,-126)),
    'oath_east': ((-20,-126), (-10,-126), (-10,-102), (16,-90), (34,-92)),
    'kiln': ((-175,-62), (-175,-73)),
    'timber_steps': ((-158,41), (-166,56), (-166,71), (-178,85), (-194,77), (-194,64)),
    'herbal': ((112,18), (112,-19), (137,-19)),
    'copse': ((-94,-270), (-96,-267), (-115,-267), (-134,-258)),
}

# Occupied hillside lodges, the tool store serving the cooper, and the open
# inner exchange. The cooper works from the adjacent press. The arbours around
# the exchange share the main vendor and do not count as additional shops.
PLOTS['songs'] += (('pipes',-115,-144,11),('mews',65,-133,11))
PLOTS['herbs'] += (('honey_press',122,-136,12),('cooper',154,-105,13))
PLOTS['nursery'] += (('cuttings',151,97,12),('medlar',107,131,13),('slips',216,4,13))
PLOTS['ring'] += (('acorn_court',1,95,14),)
PORCHES.update({
    'pipes':(3,(-91,-144)), 'mews':(1,(34,-133)), 'honey_press':(2,(122,-166)),
    'cooper':(3,(189,-105)), 'cuttings':(2,(151,60)), 'medlar':(0,(107,163)),
    'slips':(1,(179,4)), 'acorn_court':(0,(1,157)),
})
LANES.update({
    'apiary':((95,-173),(95,-151),(93,-131),(103,-117),(136,-117),(148,-141),(165,-141)),
    'beekeeper':((65,-170),(65,-150),(90,-151),(122,-151)),
    'mews_walk':((74,-76),(94,-72),(113,-72),(113,-117)),
    'hoops':((113,-100),(136,-100),(136,-117)),
    'fig':((84,165),(84,119),(107,111),(139,118),(146,147)),
    'sapling':((113,83),(130,92),(139,118),(168,117),(183,98),(184,73),(162,52)),
    'fruit':((168,117),(180,120)),
    'reed':((-120,-24),(-111,-2),(-119,14),(-117,45)),
    'dye':((-111,-2),(-86,-17)),
    'tannin':((-176,0),(-210,1),(-234,5),(-266,10),(-270,41),(-250,64)),
    'birch':((-188,64),(-211,64),(-207,22),(-210,1)),
    'malt':((1,95),(26,95)), 'stall':((1,95),(-24,95)),
    'annexe':((1,95),(1,70),(13,53)),
    'western_lease':((-94,-270),(-134,-270),(-147,-244),(-140,-223),(-93,-222)),
})

# Small outside industries. The final coordinate is the point where the yard's
# open side reaches a lane. No shop, resident or extra reward is minted here.
YARDS = (
    ('willows','rods',-104,15,1,(-119,15)),
    ('woad','dye',-78,24,3,(-51,24)),
    ('resin_saws','saws',-191,23,1,(-207,23)),
    ('tan_bark','hides',-226,-17,0,(-226,4)),
    ('stackyard','logs',-225,43,3,(-209,43)),
    ('sap_pots','skep',-247,-10,0,(-247,6)),
    ('felling','rods',-269,-8,0,(-267,9)),
    ('charpit','coal',-132,-234,1,(-144,-234)),
    ('bentwood','saws',-143,-120,0,(-143,-98)),
    ('basket_glaze','kiln',-101,-69,3,(-77,-69)),
    ('amber_carts','logs',-180,140,2,(-180,119)),
    ('dry_racks','dye',-52,184,3,(-20,184)),
    ('horse_line','horses',-102,158,3,(-39,157)),
    ('pilgrims','shelter',36,246,1,(0,246)),
    ('inn_court','horses',49,203,1,(20,203)),
    ('fruit_baskets','fruit',76,183,2,(76,164)),
    ('cider','fruit',166,151,2,(166,131)),
    ('slip_kiln','kiln',226,148,3,(245,148)),
    ('saplings','seedlings',232,27,3,(262,27)),
    ('pots','seedlings',197,-22,1,(179,-22)),
    ('hiveyard','skep',161,18,1,(148,18)),
    ('balm_beds','herbs',103,51,1,(83,51)),
    ('oak_drugs','herbs',164,-37,2,(164,-56)),
    ('cloister','shelter',45,-55,2,(45,-79)),
    ('hill_carts','logs',212,-134,1,(189,-120)),
    ('apple_garth','fruit',166,-72,0,(166,-56)),
    ('bark_steps','shelter',10,-13,2,(10,-28)),
    ('schoolyard','rods',-42,-219,0,(-42,-184)),
    ('honey_bins','skep',100,-104,3,(113,-104)),
    ('press_beds','herbs',86,-124,3,(99,-124)),
    ('sap_store','seedlings',168,84,3,(184,84)),
    ('press_carts','fruit',119,100,0,(119,112)),
)
LANES['colour_walk']=((-77,-69),(-69,-62),(-64,-40),(-59,0))
LANES['hill_carts']=((189,-120),(181,-130))
