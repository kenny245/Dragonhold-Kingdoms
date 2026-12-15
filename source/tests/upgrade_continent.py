"""Real CP0 (unmodified 1.2.3) writers and P4 readers. Only use freshly made fixtures."""
from pathlib import Path
from types import SimpleNamespace
import hashlib,os,shutil,sys,tempfile,subprocess
import quiet

HERE=Path(__file__).resolve().parent
ORIGINAL='71a1011c4b2cd3ecbf28f3d5fdbbdcf026d37bb6553d986ceafdb3d7e9d035f7'
OLD='DragonholdKingdoms-1.2.3-forge-1.18.2.jar'
# World checks use only a private sandbox, never an installed save.
CASES={
    'north':(-5377699103830758403,['worldBaseline'],['worldMapOld','worldMapOld']),
    '42':(42,['worldBaseline'],['worldMapOld','worldMapOld']),
    'town':(42,['worldSurvey','worldVoyage','worldBuild'],['worldFinish','worldReturn']),
    'vanilla':(42,['beforeWorld'],['worldExistingCut','worldExistingResume','worldExistingCheck']),
}

def tree(root):
    return {p.relative_to(root):hashlib.sha256(p.read_bytes()).hexdigest() for p in root.rglob('*') if p.is_file()}


def compare(name,old,folder):
    seed,previous,new=CASES[name]
    os.environ['DK_TEST_SEED']=str(seed)
    start=folder/'original'
    start.mkdir()
    subprocess.run([sys.executable,'-B','-c',
        "import sys;sys.path.insert(0,'tests');import quiet;from types import SimpleNamespace;"+
        "a=SimpleNamespace(name=sys.argv[1]);[quiet.launch(False,s,a) for s in sys.argv[2:]]",
        str(start),*previous],check=True,cwd=old)
    read_copy(name,start,folder)


def read_copy(name,start,folder):
    seed,_,phases=CASES[name]
    os.environ['DK_TEST_SEED']=str(seed)
    original=tree(start)
    target=shutil.copytree(start,folder/'upgrade')
    data=(HERE/'logic/atlas-1.2.3.txt').read_text(encoding='utf8').splitlines()
    sites=[s for s in data if s.startswith('Atlas ')]
    (target/'legacy.txt').write_text('\n'.join(sites[:25] if name=='north' else sites[25:]),encoding='utf8',newline='\n')
    for mode in phases:
        quiet.launch(False,mode,SimpleNamespace(name=target))
    assert original==tree(start)
    print('MIG-01 PASS',name,'preserved',len(original),'original files',flush=True)


if __name__=='__main__':
    if len(sys.argv)<2:raise SystemExit('Provide a compiled P4-CP0 source directory')
    cp0=Path(sys.argv[1]).resolve()
    if hashlib.sha256((cp0/'.build'/OLD).read_bytes()).hexdigest()!=ORIGINAL:
        raise SystemExit('Expected CP0 with original 1.2.3 mod')
    quiet.assemble_tests()
    for name in sys.argv[2:] or CASES:
        with tempfile.TemporaryDirectory(dir=quiet.QA) as folder:
            compare(name,cp0,Path(folder))
