"""Run the 1.6 realm checks in an isolated GameTestServer, never in an installed world."""
from pathlib import Path
import argparse
import os
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT/'tests'))
import quiet as q

def run(seed):
    q.QA = q.CACHE/'realm-checks'
    q.QA.mkdir(parents=True, exist_ok=True)
    libs = q.setup()
    dev = q.CACHE/'main-dev.jar'
    with tempfile.TemporaryDirectory(dir=q.QA) as tmp:
        work = Path(tmp)
        q.compile_to([ROOT/'tests/TestTarget.java'], work/'launch', libs)
        q.pack(work/'launch', q.QA/'tests.jar', True)
        cases = sorted(Path(__file__).with_name('realm').glob('*.java'))
        q.compile_to([*cases, ROOT/'tests/forge/FixtureHost.java', ROOT/'tests/forge/NoiseWorld.java'],
                     work/'suite', [dev, *libs])
        q.pack(work/'suite', work/'checks.jar')
        q.remap(work/'checks.jar', q.QA/'suite-srg.jar', 'named', 'srg',
                q.CACHE/'official.jar', q.CACHE/'forge.jar', dev)
        os.environ['DK_TEST_SEED'] = str(seed if seed is not None else 42)
        q.launch(False, 'crownVillageLive' if seed is not None else 'crownVillage')

if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--seed', type=int, help='Opt into the generated Jadeport and its real public stores')
    run(parser.parse_args().seed)
