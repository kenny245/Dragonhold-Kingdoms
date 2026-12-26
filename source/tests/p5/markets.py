"""Isolated GameTestServer checks for the 1.20.1 market. No player world or client.
Use --delight path/to/FarmersDelight.jar to also check the optional registry.
Use --old path/to/1.3.9.jar for the previous-version write/read test."""
from pathlib import Path
from types import SimpleNamespace
import argparse, hashlib, os, shutil, sys, tempfile, zipfile
ROOT=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT/'tests'))
import quiet as q

def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def test(delight=None,old=None):
    cache=q.CACHE/'markets'
    cache.mkdir(parents=True,exist_ok=True)
    libs=q.setup()
    dev=q.CACHE/'main-dev.jar'
    current=q.JAR
    with tempfile.TemporaryDirectory(dir=cache) as tmp:
        work=Path(tmp)
        q.QA=work
        q.compile_to([ROOT/'tests/p5/history/TestTarget.java'],work/'launch',libs)
        q.pack(work/'launch',work/'tests.jar',True)
        def compile_suite(folder):
            code=Path(__file__).with_name('markets')/folder
            q.compile_to(sorted(code.glob('*.java')),work/folder,[dev,*libs])
            q.pack(work/folder,work/'suite.jar')
            q.remap(work/'suite.jar',work/'suite-srg.jar','named','srg',q.CACHE/'official.jar',q.CACHE/'forge.jar',dev)
        def launch(phase,saved=None):
            print('GameTestServer',phase,flush=True)
            scene=work/phase
            mods=scene/'mods'
            if phase=='marketDelight':
                with zipfile.ZipFile(delight) as z:
                    assert b'farmersdelight' in z.read('META-INF/mods.toml')
                mods.mkdir(parents=True)
                shutil.copyfile(delight,mods/delight.name)
                print('FD',delight.name,digest(delight),flush=True)
            try:
                q.launch(False,phase,SimpleNamespace(name=str(saved)) if saved else None)
            finally:
                if (scene/'Check.log').is_file():shutil.copyfile(scene/'Check.log',cache/(phase+'.log'))
            with zipfile.ZipFile(q.CACHE/q.JAR) as source,zipfile.ZipFile(mods/'check.jar') as jar:
                assert all(jar.read(n)==source.read(n) for n in source.namelist())
        if old:
            assert digest(old)=='bbe7b105d7468043cc5c3c15fb1b7ccb66ca6cecba942b4b69f29634f86677a7'
            original=work/'before';original.mkdir()
            compile_suite('legacy')
            try:
                q.JAR=old.resolve()
                launch('marketWrite',original)
            finally:
                q.JAR=current
            after=work/'after'
            shutil.copytree(original,after)
        compile_suite('current')
        launch('marketVanilla')
        if delight:launch('marketDelight')
        if old:launch('marketUpgrade',after)

if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('--delight',type=Path,default=os.environ.get('DK_FD_JAR'))
    parser.add_argument('--old',type=Path)
    args=parser.parse_args()
    test(args.delight,args.old)
