"""Write a CP2 regency in a disposable world, then admit only a copy for GOV-01."""
import hashlib,shutil,sys,tempfile
from pathlib import Path
from types import SimpleNamespace
import quiet

if len(sys.argv)!=2:
    raise SystemExit('Pass the original CP2 JAR. Never pass a world.')
old=Path(sys.argv[1]).resolve()
if hashlib.sha256(old.read_bytes()).hexdigest()!='8327397e99e2f1f1ffa03100391dadfc72cfd91db3996d88ba82fa583622c223':
    raise SystemExit('Expected the unmodified CP2 build from 9acf7e4.')
candidate=quiet.JAR
quiet.assemble_tests()

def hashes(root):
    return {p.relative_to(root):hashlib.sha256(p.read_bytes()).digest() for p in root.rglob('*') if p.is_file()}

with tempfile.TemporaryDirectory(prefix='royal-upgrade-',dir=quiet.QA) as work:
    original=Path(work)/'source'
    original.mkdir()
    quiet.JAR=old
    try:
        quiet.launch(False,'crownVacancy',SimpleNamespace(name=original))
    finally:
        quiet.JAR=candidate
    expected=hashes(original)
    copy=shutil.copytree(original,Path(work)/'copy')
    (copy/'before-dynasties').touch()
    for phase in ('crownDeputy','crownAccession','crownReopen'):
        quiet.launch(False,phase,SimpleNamespace(name=copy))
    if not expected or expected!=hashes(original):
        raise SystemExit('Original synthetic CP2 world changed.')
    print('GOV-01 original world unchanged:',len(expected),'files. One known successor after the old regency.')
