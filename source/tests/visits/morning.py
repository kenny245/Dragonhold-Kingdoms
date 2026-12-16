"""Walk in through each actual south gate and buy a loaf from its market.

The test client picks the variant from its own world. No coordinates or
special city names have to be supplied for a different seed.
"""
from pathlib import Path
from zipfile import ZipFile
from argparse import ArgumentParser
from routes import emit, packed_plan


def prepare(jar, target):
    with ZipFile(jar) as z:
        keys = z.read('realm/kingdoms/cities/index.txt').decode('ascii').splitlines()
    result = set()
    for key in keys:
        h, kind, form = key.split('-')
        if kind != '0':
            continue
        house = int(h)
        plan = packed_plan(jar,house,'capital',form)
        door = plan.markers['south'].stand
        x,y,z = door
        desk, = [m.stand for m in plan.markers.values()
                 if m.kind=='shop' and m.profile=='market' and not m.phase]
        plan.routes['morning'] = [(x,y,z+6),door,(x,y,z-3),desk]
        emit(plan,house,'capital',form,'morning',target/'routes',True)
        result.add(house)
        del plan
    if result != set(range(1,8)):
        raise ValueError('The test requires all seven kingdoms')
    steps = ['fund wallet 0 0']
    for h in sorted(result):
        steps.extend([f'walk gate{h} {h} 0 morning 4200',
                      f'trade loaf{h} {h} 0 market buy_bread 1',
                      f'observe city{h} {h} 0 gc'])
    (target/'morning.txt').write_text('\n'.join(steps)+'\n',encoding='ascii')


if __name__=='__main__':
    parser=ArgumentParser(description=__doc__)
    parser.add_argument('jar',type=Path)
    parser.add_argument('--out',type=Path,default=Path(__file__).resolve().parents[2]/'.build/visits')
    options=parser.parse_args()
    prepare(options.jar,options.out)
