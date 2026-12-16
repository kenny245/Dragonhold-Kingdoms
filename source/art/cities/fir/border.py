"""Six additive stages. The Charter keeps its workers, production, gates and patrols."""
from marches import lamp, stair
from .frames import CHALK, chest, pendulum, pier
from .timber import BLUE, FACING, SIDES, SILL, STAVE, TIE, roof


def border(p):
    p.rank=1
    chest(p,'camp_bread','camp','supply',-8,0,'east')
    p.line(5,1,0,8,0,TIE)
    p.line(6,2,0,7,0,CHALK)
    p.set(8,2,0,lamp(False))

    p.rank=2
    # A lean-to against the farmyard. The canal, grain handoff and house door stay open.
    for x in (-17,-12):
        pier(p,x,4,5)
        p.line(x,5,2,x,5,SILL)
    p.line(-17,5,4,-12,4,TIE)
    p.line(-16,1,4,-14,4,TIE)
    p.line(-16,2,4,-15,4,CHALK)
    chest(p,'pitch_pot','farm','local',-13,4,'south')
    for k in range(4):
        p.line(-17,6+k,2+k,-12,2+k,stair('deepslate_tile','south'))
        if k:
            p.line(-17,5+k,2+k,-12,2+k,TIE)
    pendulum(p,-14,4,5)

    p.rank=3
    # A measuring rack on the far side of the stone transfer, clear of z=18.
    for x in (9,16):
        pier(p,x,19,6)
        p.line(x,6,17,x,19,SILL)
    p.line(9,6,19,16,19,TIE)
    for k in range(3):
        p.line(9,7+k,19-k,16,19-k,stair('spruce','north'))
        if k:
            p.line(9,6+k,19-k,16,19-k,TIE)
    for x in (10,12,14):
        p.set(x,5,19,CHALK)
    pendulum(p,15,19,6,2)

    p.rank=4
    # Carry the paired merchants' canvas below a broad shared winter roof.
    for s in SIDES:
        for z in (1,3):
            p.post(s*9,z,5,7,STAVE)
        p.line(s*9,6,0,s*9,5,SILL)
    p.line(-9,7,2,9,2,TIE)
    with p.here(0,0,3,1):
        roof(p,3,0,7,9)
    for x in (-9,9):
        p.line(x,6,4,x,5,SILL)
        pendulum(p,x,5,6,2)
    p.mark('shop','winter_trade',(-7,1,3),'market',(-7,1,4),'winter_arcade')

    p.rank=5
    # A wooden outer gate at the end of the old stone vault.
    for s in SIDES:
        pier(p,s*4,27,7)
        p.line(s*4,7,26,s*4,28,SILL)
        p.set(s*4,6,28,lamp())
    p.line(-4,7,27,4,27,TIE)
    for k in range(5):
        for s in SIDES:
            x=s*(4-k)
            p.line(x,8+k,27,x,28,SILL)
            p.line(x,9+k,27,x,28,stair('deepslate_tile','east' if s<0 else 'west'))
    p.set(0,13,28,BLUE)

    p.rank=6
    # A final nested gable hangs from the keep. The front stays clear to both side lanes.
    for s in SIDES:
        p.post(s*4,-7,9,11,STAVE)
        for k in range(7):
            x=s*(6-k)
            p.fill(x,9+k,-7,x,10+k,-6,SILL)
            p.line(x,11+k,-7,x,-6,stair('dark_prismarine','east' if s<0 else 'west'))
            if k>=3:
                p.post(x,-7,10,8+k,FACING)
            if k>=4:
                p.set(x,8+k,-6,CHALK)
    p.line(-4,10,-7,4,-7,TIE)
    p.line(-4,9,-7,4,-7,BLUE)
    p.post(0,-6,13,16,STAVE)
    chest(p,'winter_seal','court','explore',-6,-18,'east')
