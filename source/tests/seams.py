"""Compare generation order or two market outcomes on copies of a synthetic world."""
from pathlib import Path
from types import SimpleNamespace
import hashlib
import os
import shutil
import sys
import tempfile
import quiet

def snapshot(root):
    return {f.relative_to(root):hashlib.sha256(f.read_bytes()).digest() for f in root.rglob('*') if f.is_file()}

if __name__=='__main__':
    if 'reuse' not in sys.argv:quiet.assemble_tests()
    with tempfile.TemporaryDirectory(dir=quiet.QA,prefix='seams-') as trial:
        base=Path(trial)/'source'
        base.mkdir()
        market='market' in sys.argv
        quiet.launch(False,'worldMarketFork' if market else 'worldMap',SimpleNamespace(name=base))
        original=snapshot(base)
        hashes=[]
        orders=('Broken','Peaceful') if market else ('Forward','Reverse','Random','Joined')
        for order in orders:
            dest=shutil.copytree(base,base.parent/order)
            config=SimpleNamespace(name=dest)
            if market:
                quiet.launch(False,'worldMarket'+order,config)
                continue
            if order=='Joined':quiet.launch(False,'worldSeamLeft',config)
            quiet.launch(False,'worldSeam'+order,config)
            hashes.append((dest/'structure.sha256').read_text(encoding='ascii'))
        if snapshot(base)!=original:raise AssertionError('changed source')
        if market:
            print('LOOT-01 preserved source after both market visits PASS')
            sys.exit(0)
        if len(set(hashes))!=1:
            raise AssertionError(('unstable terrain or source',hashes))
        print('BLD-01',os.environ.get('DK_TEST_SEED','42'),hashes[0],'four orders PASS')
