"""Exercise nbtlib's real typed tags, including ambiguous household evidence."""
from pathlib import Path
import sys
import nbtlib as nbt
sys.path.insert(0, str(Path(__file__).resolve().parents[2]/'tools'))
from citizens import proven


def check(key, expected, **tags):
    entity=nbt.Compound({'ForgeData':nbt.Compound(tags)})
    assert proven(entity,key)==expected,(key,tags,expected)


fixed=('home/120',10)
border=('home/520',129)
lot='1/10/farm/grain'
lease=('lot/'+lot,10)
check(fixed,True,DragonholdHome=nbt.Int(120),DragonholdSite=nbt.Int(10))
check(fixed,False,DragonholdHome=nbt.Int(119),DragonholdSite=nbt.Int(10))
check(fixed,False,DragonholdHome=nbt.String('120'),DragonholdSite=nbt.Int(10))
check(fixed,False,DragonholdHome=nbt.Int(120),DragonholdSite=nbt.String('10'))
check(fixed,False,DragonholdHome=nbt.Int(120),DragonholdSite=nbt.Int(10),DragonholdLot=nbt.String(lot))
check(border,True,DragonholdSettler=nbt.Int(520))
check(border,False,DragonholdSettler=nbt.Int(520),DragonholdHome=nbt.Int(120))
check(border,False,DragonholdSettler=nbt.Long(520))
check(lease,True,DragonholdLot=nbt.String(lot),DragonholdSite=nbt.Int(10))
check(lease,False,DragonholdLot=nbt.String(lot),DragonholdSite=nbt.Int(11))
check(lease,False,DragonholdLot=nbt.String(lot),DragonholdSite=nbt.Int(10),DragonholdHome=nbt.Int(120))
check(('royal',0),True)
check(('royal',0),False,DragonholdSettler=nbt.Int(520))
check(None,False,DragonholdHome=nbt.Int(120),DragonholdSite=nbt.Int(10))
print('CP7 typed NBT addresses: fixed, settler, leased, royal, unregistered and conflicts PASS')
