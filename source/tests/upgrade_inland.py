"""Open only an isolated CP10 test copy. Use the matching original game JAR."""
from pathlib import Path
from types import SimpleNamespace
from hashlib import sha256
import os, shutil, tempfile
import quiet
from seams import snapshot

if __name__ == '__main__':
    old='DragonholdKingdoms-1.2.3-p4-cp10-forge-1.18.2.jar'
    if sha256((quiet.CACHE/old).read_bytes()).hexdigest()!='91a648fa8d888aade1668eedeec48c52f74e073b9eb20317b848135918a59f88':
        raise SystemExit('Expected the reviewed CP10 build')
    os.environ['DK_TEST_SEED']='6358373658552508828'
    with tempfile.TemporaryDirectory(dir=quiet.QA) as tmp:
        original=Path(tmp)/'original'
        original.mkdir()
        current=quiet.JAR
        quiet.JAR=old
        try:
            quiet.launch(False,'worldMapRidge',SimpleNamespace(name=original))
        finally:
            quiet.JAR=current
        first=snapshot(original)
        copy=shutil.copytree(original,Path(tmp)/'upgraded')
        quiet.launch(False,'worldMapRidgeBack',SimpleNamespace(name=copy))
        chart=Path('court/data/dragonkingdoms_continent/plan.dat')
        assert first==snapshot(original) and sha256((copy/chart).read_bytes()).digest()==first[chart]
        print('Unchanged CP10 files',len(first),'chart',first[chart].hex())
