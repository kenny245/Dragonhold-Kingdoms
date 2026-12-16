"""Upgrade only throwaway copies written by the two reviewed development builds."""
import hashlib,os,shutil,sys,tempfile
from pathlib import Path
from types import SimpleNamespace
import quiet
from seams import snapshot

if len(sys.argv)!=3:
    raise SystemExit('Pass the P2.5-D JAR and P3-CP8 JAR, in that order.')
compat,crown=(Path(p).resolve() for p in sys.argv[1:])
for jar,expected in [(compat,'c170d8c7b48c0d2316814451f6a740509a7d98c64b248849b5fbe59d175ddde4'),
                     (crown,'f09c9789a5cf2ec2eeca4081b057487cc615f6eec28e3ca471fd8dfb3ad7f8b1')]:
    if hashlib.sha256(jar.read_bytes()).hexdigest()!=expected:
        raise SystemExit('Unexpected branch build: '+str(jar))
current=quiet.JAR
quiet.assemble_tests()

def upgrade(previous,writer,phases,starter=False):
    with tempfile.TemporaryDirectory(prefix='branch-',dir=quiet.QA) as tmp:
        source=Path(tmp)/'before'
        source.mkdir()
        if starter:quiet.starter(source)
        print('Writer',previous.name,writer,flush=True)
        quiet.JAR=previous
        quiet.launch(False,writer,SimpleNamespace(name=source))
        original=snapshot(source)
        saved=shutil.copytree(source,Path(tmp)/'after')
        quiet.JAR=current
        for phase in phases:
            quiet.launch(False,phase,SimpleNamespace(name=saved))
        assert original and snapshot(source)==original
        print("MIG-01 unchanged",writer,len(original),"files",flush=True)

for jar,seed in [(compat,42),(crown,-5377699103830758403)]:
    os.environ['DK_TEST_SEED']=str(seed)
    upgrade(jar,'worldBranchWrite',['worldBranchRead','worldBranchDeliver','worldBranchReopen'],jar==crown)
upgrade(crown,'crownVacancy',['crownDeputy','crownAccession','crownReopen'])
