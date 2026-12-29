"""Isolated GameTestServer checks for the 1.20.1 market. No player world or client.
Use --delight path/to/FarmersDelight.jar to also check the optional registry.
Use --old path/to/1.3.9.jar and --prior path/to/1.3.10.jar for real v7 save writers.
Use --baseline with a trusted local build of 1e51025 for the v8 development save.
Use --release with the official 1.4.0 for v9 and frontier v26."""
from pathlib import Path
from types import SimpleNamespace
import argparse, hashlib, os, shutil, sys, tempfile, zipfile
ROOT=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT/'tests'))
import quiet as q

def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def journals(launch,work):
    journal=work/'transfers';journal.mkdir()
    launch('journalWrite',journal)
    for phase in ('journalConflict','journalMiddle'):
        copy=work/(phase+'-world')
        shutil.copytree(journal,copy)
        launch(phase,copy)
    launch('journalRecover',journal)
    launch('journalReopen',journal)

def works(launch,work):
    base=work/'staged';base.mkdir()
    launch('worksStage',base)
    paid=work/'paid'
    shutil.copytree(base,paid)
    launch('worksPay',paid)
    file=Path('court/data/dragonkingdoms_frontier.dat')
    for phase,terrain,ledger in [('worksOldLedger',paid,base),('worksOldTerrain',base,paid),
                                 ('worksSaved',paid,paid),('worksPartial',paid,base)]:
        trial=work/(phase+'-world')
        shutil.copytree(terrain,trial)
        shutil.copyfile(ledger/file,trial/file)
        if phase=='worksPartial':
            region=Path('court/region/r.1.0.mca')
            shutil.copyfile(base/region,trial/region)
        launch(phase,trial)
        if phase=='worksPartial':launch('worksPartialBack',trial)

def test(delight=None,old=None,prior=None,baseline=None,layouts=False,release=None,upgrades_only=False,v151=None):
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
            if phase in ('marketDelight','optionalWrite','optionalBack'):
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
        upgrades=[]
        if old or prior or baseline or release or v151:compile_suite('legacy')
        if v151:
            if digest(v151)!='92b0c04472aff1270c9413a743eed1ec768b5126cebad88da06057a5c2ee24b9':
                raise ValueError('Expected official 1.5.1 writer')
            trial151=work/'signed151';trial151.mkdir()
            try:
                q.JAR=v151.resolve()
                launch('write151',trial151)
            finally:q.JAR=current
        for tag,jar,expected in [
            ('139',old,'bbe7b105d7468043cc5c3c15fb1b7ccb66ca6cecba942b4b69f29634f86677a7'),
            ('1310',prior,'cda747d498a1f6a22e3e374a2361a36e5c96331097c629fa0e740d38cc36b0aa'),
            ('140',baseline,None),
            ('140release',release,'f77c55343ffffbbc646618f8fb35da777df634bc02dd4e2ceec34b20dae35f0a')]:
            if not jar:continue
            checksum=digest(jar)
            if expected:assert checksum==expected,(jar,'wrong previous JAR')
            else:
                # The Java verifier also requires actual v8/v25 output.
                assert checksum!=digest(q.CACHE/current),'using the current build as its own baseline'
            print('Legacy',tag,checksum,flush=True)
            original=work/('before'+tag);original.mkdir()
            try:
                q.JAR=jar.resolve()
                launch('marketWrite'+tag,original)
                if tag=='1310':
                    first=work/'captured-v1';first.mkdir()
                    launch('estateWriteV1',first)
                    split=work/'captured-v1-split';split.mkdir()
                    launch('estateWriteV1Split',split)
                if tag=='140release':
                    estate=work/'captured';estate.mkdir()
                    launch('estateWrite',estate)
                    confirmed=work/'confirmed';confirmed.mkdir()
                    launch('estateWriteAck',confirmed)
            finally:
                q.JAR=current
            archive=original/'court/data/dragonkingdoms_market.dat'
            assert int.from_bytes(archive.read_bytes()[4:8],'big')=={'140':8,'140release':9}.get(tag,7)
            after=work/('after'+tag)
            shutil.copytree(original,after)
            upgrades.append((tag,after))
        compile_suite('current')
        if v151:
            launch('read151',trial151)
            launch('read151again',trial151)
        if prior:
            for name,trial in [('estateV1',first),('estateV1Split',split)]:
                data=trial/'court/data'
                shutil.copyfile(data/'before-last-deposit.dat',data/'dragonkingdoms_frontier.dat')
                launch(name,trial)
        if release:
            data=confirmed/'court/data'
            shutil.copyfile(data/'pending.dat',data/'dragonkingdoms_frontier.dat')
            launch('estateAck',confirmed)
            upgraded=work/'inherited';shutil.copytree(estate,upgraded)
            launch('estateUpgrade',upgraded)
            launch('estateReopen',upgraded)
            # A partial backup must remain recoverable even after an attempted autosave.
            journal='dragonkingdoms_depot.dat'
            cut=work/'interrupted'
            shutil.copytree(estate,cut,ignore=shutil.ignore_patterns(journal))
            data=cut/'court/data'
            frontier=data/'dragonkingdoms_frontier.dat'
            shutil.copyfile(data/'before-last-deposit.dat',frontier)
            before=digest(frontier)
            launch('estateMissing',cut)
            assert digest(frontier)==before and not (data/journal).exists()
            shutil.copyfile(estate/'court/data'/journal,data/journal)
            launch('estateCut',cut)
        if upgrades_only:
            assert (upgrades or v151) and not layouts,'Supply at least one historical writer'
            for tag,after in upgrades:launch('marketUpgrade'+tag,after)
            return
        launch('marketVanilla')
        if layouts:
            if delight:launch('marketDelight')
            return
        launch('marketTitles')
        launch('marketShifts')
        works(launch,work)
        journals(launch,work)
        if delight:
            launch('marketDelight')
            cycle=work/'registry';cycle.mkdir()
            for phase in ('optionalWrite','optionalOff','optionalBack'):
                launch(phase,cycle)
        for tag,after in upgrades:launch('marketUpgrade'+tag,after)

if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('--delight',type=Path,default=os.environ.get('DK_FD_JAR'))
    parser.add_argument('--old',type=Path)
    parser.add_argument('--prior',type=Path)
    parser.add_argument('--baseline',type=Path)
    parser.add_argument('--release',type=Path)
    parser.add_argument('--v151',type=Path,help='Verify actual edition-31 source and reload')
    parser.add_argument('--upgrades-only',action='store_true',help='Only run the specified historical writers and current reader')
    parser.add_argument('--layouts',action='store_true',help='Only exercise the markets and all architecture palettes')
    args=parser.parse_args()
    test(args.delight,args.old,args.prior,args.baseline,args.layouts,args.release,args.upgrades_only,args.v151)
