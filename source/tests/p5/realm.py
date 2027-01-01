"""Run the 1.6 realm checks in an isolated GameTestServer, never in an installed world."""
from pathlib import Path
import argparse
import os
import sys
import tempfile
import hashlib
import zipfile
from types import SimpleNamespace

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT/'tests'))
import quiet as q

def run(seed,starter,links,job,balcony=False):
    q.QA = q.CACHE/'realm-checks'
    q.QA.mkdir(parents=True, exist_ok=True)
    libs = q.setup()
    dev = q.CACHE/'main-dev.jar'
    with tempfile.TemporaryDirectory(dir=q.QA) as tmp:
        work = Path(tmp)
        if starter or job:q.QA=work
        q.compile_to([ROOT/'tests/TestTarget.java'], work/'launch', libs)
        q.pack(work/'launch', q.QA/'tests.jar', True)
        cases = sorted(Path(__file__).with_name('realm').glob('*.java'))
        q.compile_to([*cases, ROOT/'tests/forge/FixtureHost.java', ROOT/'tests/forge/NoiseWorld.java'],
                     work/'suite', [dev, *libs])
        q.pack(work/'suite', work/'checks.jar')
        q.remap(work/'checks.jar', q.QA/'suite-srg.jar', 'named', 'srg',
                q.CACHE/'official.jar', q.CACHE/'forge.jar', dev)
        os.environ['DK_TEST_SEED'] = str(seed if seed is not None else 42)
        if job:
            import shutil
            origin=job.resolve(strict=True)
            visits=(q.CACHE/'market-visits').resolve()
            if origin.parent.parent.parent!=visits or not (origin.parent.parent/'sandbox').is_file():
                raise ValueError('Expected a closed graphical fixture under market-visits')
            folder=work/'route';folder.mkdir()
            if balcony:(folder/'balcony').touch()
            source=origin/'data'
            for name in ('dragonkingdoms.dat','dragonkingdoms_frontier.dat','dragonkingdoms_continent/plan.dat'):
                data=(source/name).resolve(strict=True)
                if not data.is_relative_to(origin):raise ValueError(name)
                shutil.copyfile(data,folder/data.name)
            target=work/'court/region';target.mkdir(parents=True)
            for region in (origin/'region').glob('r.*.*.mca'):
                if not region.resolve().is_relative_to(origin):raise ValueError(region.name)
                shutil.copyfile(region,target/region.name)
            try:
                q.launch(False,'crownBuilderRoute',SimpleNamespace(name=str(work)))
            finally:
                log=work/'crownBuilderRoute/Check.log'
                if log.is_file():(work.parent/'crownBuilderRoute.log').write_bytes(log.read_bytes())
        elif starter:
            with starter.open('rb') as stream:
                if hashlib.file_digest(stream,'sha256').hexdigest()!='0c6b046c9d9ebd7b91d0d06782d92f6b199add95571b7c363172afe41c405539':
                    raise ValueError('Use the unmodified 1.5.1 starter')
            fixture=work/'historical'
            fixture.mkdir()
            records=['dragonkingdoms_continent/plan.dat','dragonkingdoms_frontier.dat']
            with zipfile.ZipFile(starter) as pack:
                # Match the published biome set. Keep the renderer, clients,
                # profiles, player inventories and region files out of the JVM.
                mods=work/'crownChart/mods'
                mods.mkdir(parents=True)
                for name in pack.namelist():
                    filename=Path(name).name
                    if name.startswith('minecraft/mods/') and filename.lower().startswith(
                            ('citadel-','alexscaves-','alexsmobs-','iceandfire-','farmersdelight-','dragonholdward-','triunewyverns-')):
                        (mods/filename).write_bytes(pack.read(name))
                for name in records:
                    out=fixture/name
                    out.parent.mkdir(parents=True,exist_ok=True)
                    out.write_bytes(pack.read('minecraft/saves/Northwind_Seven_151/data/'+name))
            before=[(fixture/name).read_bytes() for name in records]
            try:
                q.launch(False,'crownChart',SimpleNamespace(name=str(work)))
            finally:
                log=work/'crownChart/Check.log'
                if log.is_file():(work.parent/'crownChart.log').write_bytes(log.read_bytes())
            assert before==[(fixture/name).read_bytes() for name in records]
        else:
            if not links:q.launch(False, 'crownVillageLive' if seed is not None else 'crownVillage')
            if seed is None:q.launch(False,'crownSupplyLink')

if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--seed', type=int, help='Opt into the generated Jadeport and its real public stores')
    parser.add_argument('--starter',type=Path,help='Check the public starter plan and convoy endpoints without loading a player')
    parser.add_argument('--links-only',action='store_true',help='Only test a purchase followed by two kinds of depot withdrawal')
    parser.add_argument('--job',type=Path,help='Replay the final reserved civic order on a copy of the test terrain')
    parser.add_argument('--balcony',action='store_true',help='Exercise the Jadeport rail fixture with shifted depots, obstruction and contention')
    args=parser.parse_args()
    if args.job and (args.links_only or args.seed is not None or args.starter):parser.error('Use a single source for the job')
    if args.balcony and not args.job:parser.error('--balcony requires the closed Jadeport --job fixture')
    if args.seed is not None and args.starter:parser.error('Choose a fresh survey or the starter')
    if args.links_only and (args.starter or args.seed is not None):parser.error('Use a separate realm for receipts')
    run(args.seed,args.starter,args.links_only,args.job,args.balcony)
