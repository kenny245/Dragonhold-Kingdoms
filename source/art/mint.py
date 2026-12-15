"""Original 16px artwork & block geometry for CP4. Run from any directory.
All pixels below are authored here. The build only needs the checked-in output.
"""
from pathlib import Path
from random import Random
import json
from PIL import Image, ImageDraw

ROOT=Path(__file__).resolve().parents[1]/'src/resources'
MOD='dragonkingdoms'
ASSET=ROOT/'assets'/MOD
LOOT=ROOT/'data'/MOD/'loot_tables/blocks'

def output(path,obj):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(obj,ensure_ascii=False,indent=1 if 'elements' not in obj else None)+'\n',encoding='utf8',newline='\n')

def texture(path,image):
    dst=ASSET/'textures'/path
    dst.parent.mkdir(parents=True,exist_ok=True)
    image.save(dst)

def sprite(name,image):
    texture('item/'+name+'.png',image)
    output(ASSET/f'models/item/{name}.json',dict(parent='minecraft:item/generated',textures=dict(layer0=f'{MOD}:item/{name}')))

def coin(name,palette,shape,glyph):
    im=Image.new('RGBA',(16,16))
    d=ImageDraw.Draw(im)
    ink,edge,dark,body,rim,light,glint=['#'+v for v in palette.split()]
    d.polygon([(x,y+1) for x,y in shape],fill=dark,outline=ink)
    d.polygon(shape,fill=body,outline=ink)
    d.line(shape[:len(shape)//2+1],fill=edge)
    d.ellipse((2,1,13,12),fill=rim)
    d.arc((2,1,13,12),145,306,fill=light)
    d.ellipse((3,2,12,11),fill=dark)
    d.ellipse((4,3,11,10),fill=body)
    if name=='silver_coin':
        for x,y in [(7,1),(10,2),(12,4),(13,7),(11,10),(8,12),(5,11),(3,9),(2,6),(3,3)]:
            d.point((x,y),fill=edge)
    if name=='gold_coin':
        d.line((6,13,9,13),fill=rim)
        for x in (3,6,9,12):
            d.point((x,12 if x in (3,12) else 14),fill=light)
    for layer in (1,0):
        for y,row in enumerate(glyph):
            for x,v in enumerate(row):
                if v!='.':d.point((4+x,3+y+layer),fill=dark if layer else (glint if v=='*' else light))
    d.line((4,2,5,2),fill=glint)
    d.point((3,3),fill=glint)
    d.point((11,10),fill=glint)
    sprite(name,im)

coin('copper_coin','532922 733626 984431 cb663c e58c56 f9b778 ffdcad',
     [(1,5),(3,2),(6,0),(10,0),(14,4),(14,9),(10,13),(5,13),(1,9)],
     ['........','..*##...','.##..#..','.##..#..','.#####..','..###...','........'])
coin('silver_coin','283449 384861 596779 8294a2 b4c5cb e4ebea fffffd',
     [(1,3),(5,0),(10,0),(14,3),(14,10),(10,13),(5,13),(1,10)],
     ['...*....','...##...','..####..','.*#####.','..####..','...##...','...#....'])
coin('gold_coin','59331d 864723 b76d22 e09b2b f4c443 ffee89 fff9cf',
     [(0,5),(5,0),(10,0),(15,5),(15,9),(10,14),(5,14),(0,9)],
     ['........','...*....','.*.##.#.','.######.','..####..','..####..','........'])

def diagram():
    im=Image.new('RGBA',(16,16))
    d=ImageDraw.Draw(im)
    d.polygon([(1,4),(5,2),(10,4),(14,2),(14,12),(10,14),(5,12),(1,14)],fill='#e8d2a6',outline='#493732')
    d.line([(5,3),(5,11)],fill='#bb8b66')
    d.line([(10,5),(10,13)],fill='#fff2be')
    d.polygon([(1,4),(5,2),(6,5),(3,8),(1,7)],fill='#4b847b')
    d.line([(2,10),(5,8),(9,9),(12,7)],fill='#88453a')
    d.ellipse((8,1,15,8),fill='#3b494d',outline='#543322')
    d.line([(9,5),(14,4)],fill='#d9a350')
    d.line([(11,2),(12,7)],fill='#fff2b0')
    d.point((11,4),fill='#e05239')
    sprite('route_chart',im)
diagram()

def block(name,image,parts=None,panel=False):
    texture('block/'+name+'.png',image)
    model=f'{MOD}:block/{name}'
    if parts is None:
        data=dict(parent='minecraft:block/cube_all',textures=dict(all=model))
    else:
        elements=[]
        for x,y,z,u,v,w in parts:
            elements.append({'from':[x,y,z],'to':[u,v,w],
                             'faces':{face:{'texture':'#skin'} for face in ('up','down','north','south','east','west')}})
        data=dict(parent='minecraft:block/block',textures=dict(particle=model,skin=model),elements=elements)
    variants={f'facing={face}':dict(model=model,y=i*90) for i,face in enumerate(('north','east','south','west'))} if panel else {'':dict(model=model)}
    output(ASSET/f'models/block/{name}.json',data)
    output(ASSET/f'models/item/{name}.json',dict(parent=model))
    output(ASSET/f'blockstates/{name}.json',dict(variants=variants))
    entry=dict(type='minecraft:item',name=f'{MOD}:{name}')
    output(LOOT/(name+'.json'),dict(type='minecraft:block',pools=[dict(rolls=1,entries=[entry],conditions=[dict(condition='minecraft:survives_explosion')])]))

def base(name,colors):
    c=['#'+x for x in colors.split()]
    im=Image.new('RGB',(16,16))
    rng=Random('P4:'+name)
    for y in range(16):
        for x in range(16):im.putpixel((x,y),tuple(bytes.fromhex(rng.choice(c[1:4])[1:])))
    return im,ImageDraw.Draw(im),c

def line(d,c,points):
    d.line([(x,y+1) for x,y in points],fill=c[0])
    d.line(points,fill=c[-1])

def band(d,c):
    d.rectangle((0,0,15,15),outline=c[0])
    d.line([(1,14),(1,1),(14,1)],fill=c[4])
    d.line([(2,14),(14,14),(14,2)],fill=c[1])
    for x in (1,14):
        for y in (1,14):d.point((x,y),fill=c[-1])

im,d,c=base('beam','251d22 462c29 57332d 653a2c a56943 e1a966')
band(d,c)
for flip in (False,True):
    for side in (False,True):
        line(d,c,[(15-x if flip else x,15-y if side else y) for x,y in [(3,5),(4,4),(5,5),(5,6),(4,7),(3,6),(3,4),(4,3),(6,3),(7,4),(7,7)]])
d.rectangle((6,6,9,9),fill=c[0],outline=c[4])
block('beam_cap',im)
im,d,c=base('shingle','1b2635 283a51 364a60 405871 678398 97afbd')
for y in (1,6,11):
    for x in range(-6 if y==6 else -2,16,8):
        d.line([(x,y-2),(x,y+2),(x+1,y+3),(x+6,y+3),(x+7,y+2),(x+7,y-2)],fill=c[0])
        d.line([(x+1,y),(x+1,y+2),(x+6,y+2)],fill=c[4])
        d.line([(x+1,y+2),(x+2,y+2)],fill=c[5])
block('frost_shingle',im)
im,d,c=base('star','261d42 302856 362e65 392e68 62548b f3d68b')
band(d,c)
for i,r in enumerate((6,4,2)):
    points=[(8,8-r),(9,6),(8+r,8),(9,9),(8,8+r),(6,9),(8-r,8),(6,6)]
    d.polygon(points,outline=c[-1] if i==0 else '#6fbeda',fill=c[4] if i==0 else c[1])
d.rectangle((7,7,8,8),fill='#fff5c3')
for x in (3,12):
    for y in (3,12):d.point((x,y),fill='#dfc7ff')
block('star_tile',im)
im,d,c=base('wheat','673d28 88482d 9e5b31 a96b37 d39349 ffda76')
band(d,c)
line(d,c,[(7,13),(7,4)])
for y in (6,9,12):
    d.polygon([(4,y-3),(6,y-2),(6,y),(4,y-1)],fill=c[5])
    d.polygon([(11,y-3),(9,y-2),(9,y),(11,y-1)],fill=c[5])
d.rectangle((7,3,8,5),fill='#fff0b1')
block('wheat_tile',im)
im,d,c=base('tide','152f43 205165 286075 387a87 79beb6 e8ebd5')
for y in (0,8):
    for x in (0,8):
        d.line([(x,y+7),(x,y),(x+7,y)],fill=c[0])
        line(d,c,[(x,y+5),(x+1,y+4),(x+2,y+3),(x+4,y+3),(x+5,y+4),(x+4,y+5)])
        d.point((x+6,y+2),fill=c[4])
        d.point((x+2,y+5),fill=c[4])
block('tide_paving',im)
im,d,c=base('clay','5a261e a14226 b84c2c cd6a39 eeaf58 fff1c9')
band(d,c)
d.polygon([(8,2),(13,7),(8,13),(2,7)],fill='#146875',outline=c[-1])
d.rectangle((5,5,10,10),outline=c[-1])
d.rectangle((7,7,8,8),fill=c[-2])
for x in (3,12):
    for y in (3,12):d.rectangle((x,y,x+1,y+1),fill=c[-2])
block('clay_mosaic',im)

def rail(x,y,u,v):return x,y,6,u,v,10
frame=[rail(0,0,2,16),rail(14,0,16,16),rail(2,0,14,2),rail(2,14,14,16)]
panels=[
('astral_window','241a39 493367 453364 553a71 70a9c8 ffde89',
 [rail(7,2,9,14),rail(2,7,14,9),rail(4,5,6,11),rail(10,5,12,11),rail(6,10,10,12),rail(6,4,10,6)]),
('arcade_trim','3a201b 673021 7f442b 94512d c78a4d f3d582',
 [rail(2,8,4,14),rail(12,8,14,14),rail(4,11,6,14),rail(10,11,12,14),rail(6,13,10,14)]),
('bough_screen','26201b 493923 604325 5c3d26 789c44 efc661',
 [rail(7,2,9,14),rail(5,5,7,7),rail(4,6,5,8),rail(9,8,11,10),rail(11,9,12,12),rail(4,11,7,13)]),
('copper_frame','35372d 3c6b62 48786b 538b74 d17a44 fbc180',
 [rail(3,3,4,13),rail(12,3,13,13),rail(3,3,13,4),rail(3,12,13,13),rail(7,4,9,12)]),
('clay_lattice','7e3822 b14f29 ca6839 d68240 e6a359 ffde9a',
 [rail(x,2,x+1,14) for x in (5,10)]+[rail(2,y,14,y+1) for y in (5,10)]+[rail(7,6,9,10)]),
('forged_panel','161823 242331 363844 40414b 7b8491 f7b05e',
 [rail(x,2,x+2,14) for x in (4,10)]+[rail(2,y,14,y+2) for y in (4,10)]+[rail(7,6,9,10)])]
for name,colors,parts in panels:
    im,d,c=base(name,colors)
    band(d,c)
    for s in (3,7,11):
        for x,y in ((s,1),(s,14),(1,s),(14,s)):d.point((x,y),fill=c[5])
    for y in (5,10):d.line((2,y,13,y),fill=c[4])
    for x in (4,11):d.line((x,2,x,13),fill=c[4])
    d.rectangle((7,7,8,8),fill=c[5])
    block(name,im,frame+parts,True)

im,d,c=base('amber','39261d 7d381b ad581d c87823 ffa831 fff19c')
d.rectangle((3,3,12,13),fill=c[4])
d.ellipse((5,4,10,13),fill=c[5])
for r in (3,7,12):d.line((r,2,r,13),fill=c[2])
d.line((2,12,13,12),fill=c[0])
block('resin_lamp',im,[(2,0,2,14,2,14),(3,2,3,13,12,13),(2,12,2,14,14,14),(6,14,6,10,15,10)])
im,d,c=base('iron','151723 2d2c39 41404a 534b51 c5773a ffcc70')
for x in (1,11):d.rectangle((x,7,x+3,12),fill=c[4]);d.rectangle((x+1,8,x+2,11),fill='#fff2ae')
d.rectangle((5,6,10,12),fill=c[5])
d.rectangle((6,7,9,11),fill='#fff3c3')
d.line((7,0,7,6),fill='#887e7a')
d.line((1,13,14,13),fill=c[0])
d.line((2,14,13,14),fill=c[3])
parts=[(7,9,7,9,16,9),(5,3,5,11,10,11),(4,2,4,12,4,12),(4,9,4,12,10,12),
       (1,3,7,15,5,9),(7,3,1,9,5,15)]
for x,z in ((1,6),(11,6),(6,1),(6,11)):
    parts.extend([(x,4,z,x+4,8,z+4),(x,8,z,x+4,9,z+4)])
block('iron_chandelier',im,parts)
