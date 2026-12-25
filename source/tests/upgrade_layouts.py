"""Use a compiled P4 checkpoint's own writer, then compare direct and staged upgrades."""
from argparse import ArgumentParser
from hashlib import sha256
from pathlib import Path
from types import SimpleNamespace
import os
import re
import shutil
import subprocess
import sys
import tempfile

import quiet
from seams import snapshot

# Each writer or intervening reader must use its own matching Forge test classes.
LAUNCH = """import sys,hashlib
from pathlib import Path
sys.path.insert(0,'tests')
import quiet
from types import SimpleNamespace
records = Path(sys.argv[1]).read_text(encoding='utf8').splitlines()
digest = hashlib.sha256((quiet.CACHE/quiet.JAR).read_bytes()).hexdigest()
if not any(quiet.JAR in line and digest in line for line in records):
    raise SystemExit('Unrecognised checkpoint build '+quiet.JAR)
print('MIG-01',sys.argv[2],quiet.JAR,digest,flush=True)
quiet.launch(False,sys.argv[2],SimpleNamespace(name=sys.argv[3]))
"""
PLAN = Path('court/data/dragonkingdoms_continent/plan.dat')


def launch(source, phase, folder):
    if source is None:
        quiet.launch(False,phase,SimpleNamespace(name=folder))
        return
    if not (source/'.build/checks/suite-srg.jar').is_file():
        raise SystemExit('Compile the original test driver before opening a fixture.')
    subprocess.run([sys.executable,'-B','-u','-c',LAUNCH,str(quiet.ROOT.parent/'docs/dev/P4.md'),phase,str(folder)],
                   cwd=source,check=True,creationflags=quiet.WIN_FLAGS,stdout=sys.stdout,stderr=sys.stderr)


def compare(writer, via, root):
    original = root/'original'
    original.mkdir()
    launch(writer,'worldMap',original)
    prior = snapshot(original)
    for name in (['direct','staged'] if via else ['direct']):
        dest = shutil.copytree(original,root/name)
        # CP1 did not have district plans. Convert only the test's expected
        # text outside the world. Its binary plan and all save files are untouched.
        expected = dest/'locations.txt'
        chart = expected.read_text(encoding='utf8')
        if 'districts=' not in chart:
            chart, count = re.subn(r'(variant=\d+)\]',r'\1, districts=false]',chart)
            assert count == 25
            expected.write_text(chart,encoding='utf8')
        first = via if name=='staged' else None
        for reader in (first,None):
            launch(reader,'worldMapReopen',dest)
            assert sha256((dest/PLAN).read_bytes()).digest() == prior[PLAN]
        assert snapshot(original)==prior
        print('MIG-01',name,'PASS unchanged source files',len(prior),
              'district layouts',chart.count('districts=true'),'plan',prior[PLAN].hex(),flush=True)


if __name__ == '__main__':
    parser=ArgumentParser(description=__doc__)
    parser.add_argument('writer',type=Path,help='Compiled checkpoint source folder')
    parser.add_argument('--via',type=Path,help='Also open a separate copy through this checkpoint')
    args=parser.parse_args()
    os.environ['DK_TEST_SEED']='42'
    with tempfile.TemporaryDirectory(dir=quiet.QA,prefix='layout-upgrade-') as temp:
        compare(args.writer.resolve(),args.via.resolve() if args.via else None,Path(temp))
