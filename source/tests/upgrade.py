"""Optional release comparison. Never reads an existing world.
The fixtures create new GameTest worlds, then upgrade only their copies."""
import hashlib,shutil,sys,tempfile
from pathlib import Path
from types import SimpleNamespace
import quiet
from seams import snapshot

if len(sys.argv)!=2:
    raise SystemExit("Pass the path of the original 1.2.2 JAR to run this optional upgrade comparison.")
old=Path(sys.argv[1]).resolve()
if hashlib.sha256(old.read_bytes()).hexdigest()!='d6a95ba76b4ae1d7e69d50151d5647970fb9446a6314927a5e079ac085522f42':
    raise SystemExit("Expected the official 1.2.2 release.")
current=quiet.JAR
quiet.assemble_tests()
for jar in (old,current):
    quiet.JAR=jar
    print("Measuring",Path(jar).name,flush=True)
    quiet.launch(False,'scale')

for write,checks in [('cut',['sign','deliver','receipt']),
                     ('obstruct',['resumeTown','completedTown']),
                     ('vacancyStart',['vacancyDue','vacancyClosed']),
                     ('departed',['returned','arrive','arrived'])]:
    with tempfile.TemporaryDirectory(prefix='upgrade-',dir=quiet.QA) as folder:
        original=Path(folder)/'original'
        original.mkdir()
        quiet.JAR=old
        quiet.launch(False,write,SimpleNamespace(name=original))
        before=snapshot(original)
        saved=shutil.copytree(original,Path(folder)/'copy')
        quiet.JAR=current
        for phase in checks:
            quiet.launch(False,phase,SimpleNamespace(name=saved))
        assert before and snapshot(original)==before
        print('MIG-01 old writer unchanged',write,len(before),'files',flush=True)
