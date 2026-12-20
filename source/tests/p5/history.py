"""CP7 offline audit. The only inputs are three fixed Git trees, not saves.

  python -B tests/p5/history.py build
  python -B tests/p5/history.py run

Uses Java 17 GameTestServer in separate processes. The production archives
stay pristine. Only quiet.launch's isolated check.jar receives test classes.
"""
from pathlib import Path
from types import SimpleNamespace
import argparse, json, shutil, subprocess as sp, sys, tempfile, zipfile

ROOT = Path(__file__).resolve().parents[2]
sys.path[:0] = [str(ROOT/'tests'), str(ROOT/'tools')]
import quiet
from citizens import audit
from prepare_citizens import prepare, manifest, digest

VERSIONS = {
    'f140432':'f14043204ac73dbf81198d5cd32506afb851f38c',
    '66a8089':'66a808919a5aab33a64c68516b8c0547ede443ec',
    'c135eb6':'c135eb6d455d224946ccd16f528ca6efca59fd4b',
}
# Sampled with javac 21.0.9 --release 17. The 66a8089 work branch carries
# the old release's SHA256SUMS, so its own reproducible jar must be pinned.
WRITERS = {
    'f140432':'743717f1fe41bdb1eeaefdf17c289cf43babad81b868d9113176c1f21e547d87',
    '66a8089':'01a129f751e362dd072d48190d3a7900f1d5ccbc8fe0230d099954c540f358c0',
    'c135eb6':'3bea800c198117b675d47c98c984b2b25f164c9051a04ac8f4203a80712f9d3a',
}
HERE = Path(__file__).resolve().parent
LAB = quiet.CACHE/'history'
CACHE_FILES = ('forge.jar','forge.tiny','joined.jar','official.jar','tiny-remapper-0.10.4-fat.jar')
P5 = quiet.CACHE/quiet.JAR

def git(*args):
    return sp.check_output(['git',*args],cwd=ROOT.parent).decode('utf8').strip()

def old_source(short):
    commit = VERSIONS[short]
    assert git('rev-parse',commit)==commit
    return LAB/'writers'/short/'source'

def old_build(short):
    commit = VERSIONS[short]
    target = old_source(short)
    target.parent.mkdir(parents=True,exist_ok=True)
    archive = target.parent/'pinned.zip'
    git('archive','--format=zip','--output='+str(archive),commit,'--',
        'source/build.py','source/build-inputs.json','source/LICENSE','source/src')
    with zipfile.ZipFile(archive) as z:
        for f in z.namelist():
            if not (target.parent/f).resolve().is_relative_to(target.resolve()):
                raise ValueError('Invalid archived path')
        z.extractall(target.parent)
    # Prohibit a stray unpinned source or resource in a re-used cache.
    with zipfile.ZipFile(archive) as z:
        actual={p.relative_to(target.parent).as_posix() for p in (target/'src').rglob('*') if p.is_file()}
        if actual!={n for n in z.namelist() if n.startswith('source/src/') and not n.endswith('/')}:
            raise ValueError('Extra files under historical src')
        for n in actual:
            if (target.parent/n).read_bytes()!=z.read(n):raise ValueError('Changed archive entry '+n)
    cache=target/'.build'
    cache.mkdir(exist_ok=True)
    for name in CACHE_FILES:
        shutil.copyfile(quiet.CACHE/name,cache/name)
    print('PINNED WRITER',commit,flush=True)
    quiet.run([sys.executable,'-B','build.py'],cwd=target)
    jar=old_jar(short)
    metadata={'git':commit,'jar':jar.name,'sha256':digest(jar),'dev':digest(cache/'main-dev.jar')}
    if metadata['sha256']!=WRITERS[short]:
        raise ValueError('Historical jar differs. Check JDK and library hashes before comparing '+short)
    (target.parent/'identity.json').write_text(json.dumps(metadata,indent=2)+'\n',encoding='utf8')
    return metadata

def old_jar(short):
    jar,=(old_source(short)/'.build').glob('DragonholdKingdoms-*-forge-1.18.2.jar')
    return jar

def suite(dev,qa,modern):
    quiet.QA=qa
    qa.mkdir(parents=True,exist_ok=True)
    libs=quiet.setup()
    with tempfile.TemporaryDirectory(dir=qa,prefix='compile-') as tmp:
        out=Path(tmp)
        quiet.compile_to([ROOT/'tests/TestTarget.java'],out/'launch',libs)
        quiet.pack(out/'launch',qa/'tests.jar',True)
        java=[ROOT/'tests/forge/Household.java',HERE/'history/ForgeCheck.java']
        if modern:java.append(HERE/'history/HumanProof.java')
        quiet.compile_to(java,out/'tests',[dev]+libs)
        quiet.pack(out/'tests',qa/'suite.jar')
        quiet.remap(qa/'suite.jar',qa/'suite-srg.jar','named','srg',
            quiet.CACHE/'official.jar',quiet.CACHE/'forge.jar',dev)

def launch(jar,qa,phase,world):
    before=digest(jar)
    quiet.QA,quiet.JAR=qa,jar
    try:
        quiet.launch(False,phase,SimpleNamespace(name=str(world)))
    finally:
        if digest(jar)!=before:raise AssertionError('Production jar changed')
    rows=(qa/phase/'Check.log').read_text(encoding='utf8',errors='replace').splitlines()
    return [line[6:] for line in rows if line.startswith('CHECK ')]

def fixture(short):
    old=old_jar(short)
    dev=old_source(short)/'.build/main-dev.jar'
    signature=json.loads((old_source(short).parent/'identity.json').read_text(encoding='utf8'))
    assert signature['git']==VERSIONS[short] and signature['sha256']==WRITERS[short]==digest(old) and signature['dev']==digest(dev)
    base=LAB/'cases'/short
    base.mkdir(parents=True,exist_ok=True)
    trial=Path(tempfile.mkdtemp(dir=base,prefix='run-'))
    print('CASE',trial,flush=True)
    before=trial/'before';before.mkdir()
    original=before/'court'
    oldqa=trial/'old'
    newqa=trial/'new'
    suite(dev,oldqa,False)
    first=launch(old,oldqa,'archiveWrite',before)
    prior=manifest(original)
    (trial/'before.json').write_text(json.dumps(prior,indent=2,sort_keys=True),encoding='utf8')
    state=audit(original)
    print('PREFLIGHT',state['counts'],flush=True)
    assert state['counts']=={'ready':1} and not state['conflicts']
    after=trial/'upgraded'
    target=after/'court'
    for cut in ('prepared','transferred','verified'):
        prepare(original,target,stop=cut)
        assert not (target/'level.dat').exists() and manifest(original)==prior
    changed,counts=prepare(original,target)
    assert changed==1 and counts=={'human':1} and prior==manifest(original)
    print('CONVERTED',short,changed,flush=True)
    suite(quiet.CACHE/'main-dev.jar',newqa,True)
    second=launch(P5,newqa,'archiveP5',after)
    third=launch(P5,newqa,'archiveP5Again',after)
    assert manifest(original)==prior
    restored=trial/'restored'
    shutil.copytree(before,restored)
    assert manifest(restored/'court')==prior
    fourth=launch(old,oldqa,'archiveRollback',restored)
    assert manifest(original)==prior
    print('PASS',short,flush=True)
    proof=dict(old=signature,p5=digest(P5),write=first,upgrade=second,reopen=third,rollback=fourth)
    (trial/'proof.json').write_text(json.dumps(proof,indent=2,sort_keys=True)+'\n',encoding='utf8')

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('operation',choices=['build','run'])
    parser.add_argument('versions',nargs='*')
    args=parser.parse_args()
    if not P5.is_file():raise SystemExit('Build the candidate with python -B build.py first')
    if not __debug__:raise SystemExit('Assertions must remain enabled for history checks')
    for name in args.versions or VERSIONS:
        if name not in VERSIONS:raise SystemExit('Unknown input '+name)
        if args.operation=='build':old_build(name)
        else:fixture(name)

if __name__=='__main__':main()
