"""Prepare every capital circuit and the two local walks for a single country.
Use the variant selected by the test seed. Does not launch a game."""
from pathlib import Path
import argparse
from routes import packed_plan, emit
from cityplan import KINDS


def prepare(jar, house, form, target):
    directory=target/'routes'
    label=f'walk{house}{form}'
    days=(6200,14700,2900,10500)
    lines=[]
    for i,kind in enumerate(KINDS):
        v='A' if i else form
        plan=packed_plan(jar,house,kind,v)
        if len(plan.routes)<(1 if i else 3):
            raise ValueError((kind,'missing walk',plan.routes.keys()))
        for j,name in enumerate(plan.routes):
            emit(plan,house,kind,v,name,directory,True)
            lines.append(f'walk h{house}_{i}_{name} {house} {i} {name} {days[j%len(days)]}')
        lines.append(f'observe h{house}_{kind}_end {house} {i} gc')
        del plan
    path=target/(label+'.txt')
    path.write_text('\n'.join(lines)+'\n',encoding='ascii')
    print('Use visit.py game',label)
    return lines


if __name__=='__main__':
    args=argparse.ArgumentParser(description=__doc__)
    args.add_argument('jar',type=Path)
    args.add_argument('house',type=int,choices=range(1,8))
    args.add_argument('form',choices='ABC')
    args.add_argument('--out',type=Path,default=Path(__file__).resolve().parents[2]/'.build/visits')
    opts=args.parse_args()
    prepare(opts.jar,opts.house,opts.form,opts.out)
