"""Run isolated Forge integration scenarios for issue #22; never an installed or private world."""
from pathlib import Path
from types import SimpleNamespace
import argparse,hashlib,shutil,tempfile,sys,zipfile
ROOT=Path(__file__).resolve().parents[2]
sys.path[:0]=[str(ROOT/'tests'),str(ROOT/'tools')]
import quiet

def run(old=None,hmcl=None,production=False):
    quiet.QA=quiet.CACHE/'hotfix22'
    quiet.QA.mkdir(parents=True,exist_ok=True)
    libs=quiet.setup();dev=quiet.CACHE/'main-dev.jar'
    with tempfile.TemporaryDirectory(dir=quiet.QA) as tmp:
        out=Path(tmp);target=ROOT/'tests/p5/history/TestTarget.java'
        if not target.is_file():target=ROOT/'tests/TestTarget.java'
        quiet.compile_to([target],out/'launch',libs);quiet.pack(out/'launch',quiet.QA/'tests.jar',True)
        quiet.compile_to([Path(__file__).with_name('issue22')/'ForgeCheck.java'],out/'suite',[dev]+libs)
        quiet.pack(out/'suite',quiet.QA/'suite.jar')
        quiet.remap(quiet.QA/'suite.jar',quiet.QA/'suite-srg.jar','named','srg',quiet.CACHE/'official.jar',quiet.CACHE/'forge.jar',dev)
        if hmcl is not None:
            if not quiet.FORGE.startswith('1.20.1-'):raise ValueError('HMCL is the 1.20.1 edition')
            from package_hmcl import checked, NEW
            scene=quiet.QA/'issue22pack';mods=scene/'mods';copied=[]
            mods.mkdir(parents=True,exist_ok=True)
            arena=out/'pack-test';world=arena/'court';world.mkdir(parents=True)
            try:
                with zipfile.ZipFile(hmcl) as z:
                    checked(z)
                    if z.read(NEW)!=(quiet.CACHE/quiet.JAR).read_bytes():raise ValueError('HMCL candidate mismatch')
                    for n in z.namelist():
                        if n.startswith('minecraft/saves/Northwind_Seven_137/'):
                            rel=Path(n.removeprefix('minecraft/saves/Northwind_Seven_137/'))
                            if rel.is_absolute() or '..' in rel.parts:raise ValueError(n)
                            to=world/rel;to.parent.mkdir(parents=True,exist_ok=True);to.write_bytes(z.read(n))
                        elif n.startswith('minecraft/mods/') and n.endswith('.jar') and n!=NEW:
                            if Path(n).name.startswith(('embeddium-','oculus-','xaerominimap-','xaeroworldmap-')):continue
                            to=mods/Path(n).name;to.write_bytes(z.read(n));copied.append(to)
                        elif n.startswith('minecraft/config/'):
                            rel=Path(n.removeprefix('minecraft/'))
                            if rel.is_absolute() or '..' in rel.parts:raise ValueError(n)
                            to=scene/rel;to.parent.mkdir(parents=True,exist_ok=True);to.write_bytes(z.read(n))
                quiet.launch(False,'issue22pack',SimpleNamespace(name=str(arena)))
            finally:
                for f in copied:f.unlink(missing_ok=True)
            return
        if old is None:
            if production:
                for phase in ('issue22production','issue22pantry'):quiet.launch(False,phase)
            else:quiet.launch(False,'issue22')
            return
        expected={'1.20.1':'0dbc7a0c8a02fc9298df4bb2998c6fe346521c30b57052e52c4105459a15e977',
                  '1.18.2':'21468c21c5763d722d799e17ecc2f9baba03195b1f87021a18eb4961fecd9a7e'}
        def digest(p):return hashlib.sha256(p.read_bytes()).hexdigest()
        if digest(old)!=expected[quiet.FORGE.split('-')[0]]:raise ValueError('Expected official 1.3.7')
        original=out/'original';original.mkdir();upgrade=out/'upgrade';candidate=quiet.JAR
        try:
            quiet.JAR=old.resolve();quiet.launch(False,'issue22archiveWrite',SimpleNamespace(name=str(original)))
            protected={p.relative_to(original):digest(p) for p in original.rglob('*') if p.is_file()}
            shutil.copytree(original,upgrade);quiet.JAR=candidate
            for phase in ('issue22archiveRead','issue22archiveAgain'):
                quiet.launch(False,phase,SimpleNamespace(name=str(upgrade)))
            if protected!={p.relative_to(original):digest(p) for p in original.rglob('*') if p.is_file()}:raise ValueError('Original changed')
        finally:quiet.JAR=candidate

if __name__=='__main__':
    p=argparse.ArgumentParser()
    modes=p.add_mutually_exclusive_group()
    modes.add_argument('--old',type=Path);modes.add_argument('--hmcl',type=Path);modes.add_argument('--production',action='store_true')
    a=p.parse_args();run(a.old,a.hmcl,a.production)
