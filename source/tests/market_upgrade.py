"""Read pinned historical jars, never a user world. Real old and new Forge
writers take turns on disposable fixtures; rollback uses the entire old copy.
"""
import hashlib,shutil,sys,tempfile
from pathlib import Path
from types import SimpleNamespace
import quiet

allowed={
    'd6a95ba76b4ae1d7e69d50151d5647970fb9446a6314927a5e079ac085522f42':'1.2.2',
    'c170d8c7b48c0d2316814451f6a740509a7d98c64b248849b5fbe59d175ddde4':'P2.5-D',
    'f09c9789a5cf2ec2eeca4081b057487cc615f6eec28e3ca471fd8dfb3ad7f8b1':'P3-CP8',
    '71a1011c4b2cd3ecbf28f3d5fdbbdcf026d37bb6553d986ceafdb3d7e9d035f7':'1.2.3'}
def digest(path):return hashlib.sha256(path.read_bytes()).hexdigest()
def snapshot(path):
    return {f.relative_to(path):digest(f) for f in path.rglob('*') if f.is_file()}
jars=[Path(p).resolve() for p in sys.argv[1:] if p!='reuse']
if not jars:raise SystemExit('Pass original 1.2.2, P2.5-D, P3-CP8 or 1.2.3 jar paths')
if 'reuse' not in sys.argv:quiet.assemble_tests()
current=quiet.JAR
for old in jars:
    label=allowed.get(digest(old))
    if label is None:raise SystemExit('Unexpected old package '+str(old))
    with tempfile.TemporaryDirectory(prefix='market-upgrade-',dir=quiet.QA) as folder:
        base=Path(folder)/'before';base.mkdir()
        print('MIG-01 old writer',label,digest(old),flush=True)
        quiet.JAR=old
        quiet.launch(False,'crownPriorMarketWrite',SimpleNamespace(name=base))
        original=snapshot(base)
        copy=shutil.copytree(base,Path(folder)/'after')
        quiet.JAR=current
        for phase in ('crownTradeUpgrade','crownTradeUpgradeAgain'):
            quiet.launch(False,phase,SimpleNamespace(name=copy))
        assert snapshot(base)==original
        restore=shutil.copytree(base,Path(folder)/'restore')
        quiet.JAR=old
        quiet.launch(False,'crownPriorMarketRestore',SimpleNamespace(name=restore))
        assert snapshot(base)==original
        print('MIG-01 verified copy, upgrade, reopen and matching rollback',label,flush=True)
