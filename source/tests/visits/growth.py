"""Prepare the actual completed settlement for a separate graphical revisit.

All input worlds are created in this run by the headless Forge scenarios.
To inspect the result use the generated name with visit.py on Windows.
"""
import argparse
from pathlib import Path
import os
import shutil
import sys
import tempfile
from types import SimpleNamespace
from hashlib import sha256

HERE=Path(__file__).resolve().parent
sys.path.insert(0,str(HERE.parent))
import quiet


def snapshot(label,source,kind,house):
    """Copy a successful game-test continuation. Never open a launcher save."""
    root=quiet.CACHE/'visits'
    root.mkdir(parents=True,exist_ok=True)
    folder=Path(tempfile.mkdtemp(prefix='screen-',dir=root))
    assert (source/'court/level.dat').is_file()
    shutil.copytree(source/'court',folder/'saves'/'Realm')
    if kind=='yard':
        lines=[f'yard {name}_{view} {house} 0 {name} {dx} {dz} {hour}'
               for name in ('industry','service')
               for view,dx,dz,hour in (('work',16,20,5200),('side',-14,-19,8500))]
    else:
        stamp=(source/'border.txt').read_text(encoding='utf8')
        _,x,z,turn,base,made,cursor=map(int,stamp.split()[:7])
        if made!=6 or cursor!=0:raise ValueError('incomplete border')
        lines=[]
        for name,a,y,b,yaw,pitch,time in [('town',25,26,39,145,27,6100),
                 ('road',0,3,29,180,-6,5400),('back',-34,13,-18,-63,11,10900)]:
            dx,dz=((a,b),(-b,a),(-a,-b),(b,-a))[turn]
            lines.append(f'camera {name}_{house} 0 0 {x+dx} {base+y} {z+dz} {yaw+90*turn} {pitch} {time}')
    (root/(label+'.txt')).write_text('\n'.join(lines)+'\n',encoding='ascii')
    (root/(label+'_base')).write_text(str(folder),encoding='utf8')
    print('Source',folder,'trial',label,flush=True)
    return folder


def prepare(kind,house):
    label=f'{kind}{house}'
    jar=quiet.CACHE/quiet.JAR
    digest=sha256(jar.read_bytes()).hexdigest()
    parts=([f'worldYard{phase}{house}' for phase in ('Start','Resume','Back')] if kind=='yard'
           else [f'worldBorder{house}Step{i}' for i in range(1,9)])
    with tempfile.TemporaryDirectory(dir=quiet.QA,prefix='works-') as tmp:
        arena=Path(tmp)
        for phase in parts:
            quiet.launch(False,phase,SimpleNamespace(name=tmp))
            shutil.copyfile(quiet.QA/phase/'Check.log',arena/(phase+'.log'))
        if digest!=sha256(jar.read_bytes()).hexdigest():raise ValueError('package changed during the run')
        saved=snapshot(label,arena,kind,house)
        for phase in parts:shutil.copyfile(arena/(phase+'.log'),saved/(phase+'.log'))
        (saved/'package.sha256').write_text(digest+'  '+jar.name+'\n',encoding='ascii')
    print("$env:P4_SEED='"+os.environ.get("DK_TEST_SEED","42")+"'")
    print(f"$env:P4_REOPEN='{label}_base'")
    print(f'python -B tests/visits/visit.py game {label}')


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('kind',choices=('yard','border'))
    parser.add_argument('houses',type=int,nargs='+',choices=range(1,8))
    args=parser.parse_args()
    for h in args.houses:prepare(args.kind,h)
