"""Build the Northwind starter without opening or copying any save. Python 3.10+, standard library."""
from __future__ import annotations
import gzip,io,struct,zipfile
from pathlib import Path

SEED=-5377699103830758403

def tag(fmt,size):
    return lambda n:(size,struct.pack('>'+fmt,n))
byte=tag('b',1)
integer=tag('i',3)
long=tag('q',4)
def utf(value):
    data=value.encode('utf-8')
    return struct.pack('>H',len(data))+data
def text(val):return (8,utf(val))
def compound(**obj):return (10,b''.join(bytes([kind])+utf(key)+raw for key,(kind,raw) in obj.items())+b'\x00')
def dimension(kind,preset):
    loc='minecraft:'+kind
    bs=compound(type=text('minecraft:the_end'),seed=long(SEED)) if kind=='the_end' else compound(type=text('minecraft:multi_noise'),preset=text('minecraft:'+preset))
    return compound(type=text(loc),generator=compound(type=text('minecraft:noise'),seed=long(SEED),settings=text('minecraft:'+('end' if kind=='the_end' else preset)),biome_source=bs))
def world():
    dims=compound(**{'minecraft:overworld':dimension('overworld','overworld'),
                     'minecraft:the_nether':dimension('the_nether','nether'),
                     'minecraft:the_end':dimension('the_end','end')})
    settings=compound(seed=long(SEED),generate_features=byte(1),bonus_chest=byte(0),dimensions=dims)
    version=compound(Name=text('1.18.2'),Id=integer(2975),Snapshot=byte(0),Series=text('main'))
    level=compound(DataVersion=integer(2975),version=integer(19133),Version=version,
        LevelName=text('龙冠诸国 · 新境 / Northwind'),GameType=integer(0),Difficulty=byte(2),
        DifficultyLocked=byte(0),hardcore=byte(0),allowCommands=byte(0),initialized=byte(0),
        Time=long(0),DayTime=long(0),LastPlayed=long(0),WorldGenSettings=settings,
        DataPacks=compound(Enabled=(9,b'\x08'+struct.pack('>i',1)+utf('vanilla')),Disabled=(9,b'\x08'+struct.pack('>i',0))))
    raw=b'\x0a\x00\x00'+compound(Data=level)[1]
    return gzip.compress(raw,mtime=0)
def make(out):
    # All-zero marker enables the frontier but does not declare a private spawn-protection zone.
    entries={'Northwind/level.dat':world(),'Northwind/data/dragonhold.guard':bytes(672*672//8)}
    with zipfile.ZipFile(out,'x') as z:
        for key,blob in entries.items():
            z.writestr(zipfile.ZipInfo(key,(2026,12,14,0,0,0)),blob,compress_type=zipfile.ZIP_DEFLATED)
if __name__=='__main__':
    make(Path('Northwind-Starter-1.2.51.zip'))
