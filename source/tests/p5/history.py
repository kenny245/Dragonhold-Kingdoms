"""CP7 offline audit. Write an old world from pinned source, then verify two opens and a rollback.

  python -B tests/p5/history.py entity  # write with 1.3.2, reopen twice without conversion
  python -B tests/p5/history.py build
  python -B tests/p5/history.py candidate --ref HEAD
  python -B tests/p5/history.py run --ref HEAD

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
    'e913be5':'e913be50af2ac5dcb255608ee4c818270befd68a',
}
# Sampled with javac 21.0.9 --release 17. The 66a8089 work branch carries
# the old release's SHA256SUMS, so its own reproducible jar must be pinned.
WRITERS = {
    'f140432':'743717f1fe41bdb1eeaefdf17c289cf43babad81b868d9113176c1f21e547d87',
    '66a8089':'01a129f751e362dd072d48190d3a7900f1d5ccbc8fe0230d099954c540f358c0',
    'c135eb6':'3bea800c198117b675d47c98c984b2b25f164c9051a04ac8f4203a80712f9d3a',
    'e913be5':'3fe0f96771fc42c917ddd8d1ed92c30404b24a03520c990da195e2f76b070cfd',
}
HERE = Path(__file__).resolve().parent
LAB = quiet.CACHE/'history'
CACHE_FILES = ('forge.jar','forge.tiny','official.jar','tiny-remapper-0.10.4-fat.jar')
MC = quiet.FORGE.split('-')[0]
P5 = quiet.CACHE/quiet.JAR

def git(*args):
    return sp.check_output(['git',*args],cwd=ROOT.parent).decode('utf8').strip()

def old_source(short):
    commit = VERSIONS[short]
    assert git('rev-parse',commit)==commit
    return LAB/'writers'/short/'source'

def build_tree(commit,target,expected=None):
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
    if json.loads((target/'build-inputs.json').read_text(encoding='utf8')) != json.loads((ROOT/'build-inputs.json').read_text(encoding='utf8')):
        raise ValueError('Reference inputs differ from the current Minecraft / Forge branch')
    print('PINNED BUILD',commit,flush=True)
    quiet.run([sys.executable,'-B','build.py'],cwd=target)
    jar,=cache.glob('DragonholdKingdoms-*-forge-'+MC+'.jar')
    metadata={'git':commit,'jar':jar.name,'sha256':digest(jar),'dev':digest(cache/'main-dev.jar')}
    if expected is not None and metadata['sha256']!=expected:
        raise ValueError('Historical jar differs. Check JDK and library hashes before comparing '+commit)
    (target.parent/'identity.json').write_text(json.dumps(metadata,indent=2)+'\n',encoding='utf8')
    return metadata

def old_jar(short):
    jar,=(old_source(short)/'.build').glob('DragonholdKingdoms-*-forge-'+MC+'.jar')
    return jar

def suite(dev,qa,modern,outcomes=False):
    quiet.QA=qa
    qa.mkdir(parents=True,exist_ok=True)
    libs=quiet.setup()
    with tempfile.TemporaryDirectory(dir=qa,prefix='compile-') as tmp:
        out=Path(tmp)
        quiet.compile_to([ROOT/'tests/TestTarget.java'],out/'launch',libs)
        quiet.pack(out/'launch',qa/'tests.jar',True)
        java=[ROOT/'tests/forge/Household.java',HERE/'history/ForgeCheck.java']
        if modern:java.extend([HERE/'history/HumanProof.java',HERE/'history/HandoverProof.java'])
        if outcomes:java.append(HERE/'history/Outcome.java')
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

def candidate(commit):
    if not commit:
        return P5,quiet.CACHE/'main-dev.jar'
    tree=LAB/'candidates'/commit
    card=json.loads((tree/'identity.json').read_text(encoding='utf8'))
    cache=tree/'source/.build'
    jar=cache/card['jar']
    dev=cache/'main-dev.jar'
    if card['git']!=commit or digest(jar)!=card['sha256'] or digest(dev)!=card['dev']:
        raise ValueError('Rebuild the named candidate before running the history fixture')
    return jar,dev

def fixture(short,commit):
    new,development=candidate(commit)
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
    suite(development,newqa,True)
    second=launch(new,newqa,'archiveP5',after)
    third=launch(new,newqa,'archiveP5Again',after)
    assert manifest(original)==prior
    restored=trial/'restored'
    shutil.copytree(before,restored)
    assert manifest(restored/'court')==prior
    fourth=launch(old,oldqa,'archiveRollback',restored)
    assert manifest(original)==prior
    print('PASS',short,flush=True)
    proof=dict(old=signature,p5=digest(new),candidate=commit,write=first,upgrade=second,reopen=third,rollback=fourth)
    (trial/'proof.json').write_text(json.dumps(proof,indent=2,sort_keys=True)+'\n',encoding='utf8')

def entity():
    # 1.3.2 already wrote dragonkingdoms:human. Changing its superclass
    # must not require the pre-1.3 villager converter or a world edit.
    tag='v1.3.2' if MC=='1.18.2' else 'v1.3.2-forge-1.20.1'
    commit=git('rev-parse',tag+'^{commit}')
    expected=next(s.split()[0] for s in git('show',tag+':SHA256SUMS').splitlines() if MC in s)
    tree=LAB/'writers'/commit/'source'
    writer=build_tree(commit,tree,expected)
    trial=LAB/'entity'
    suite(tree/'.build/main-dev.jar',trial/'old',False)
    suite(quiet.CACHE/'main-dev.jar',trial/'new',True)
    with tempfile.TemporaryDirectory(dir=trial) as tmp:
        previous=Path(tmp)/'before'
        previous.mkdir()
        launch(tree/'.build'/writer['jar'],trial/'old','archiveWriteHuman',previous)
        prior=manifest(previous/'court')
        current=Path(tmp)/'copy'
        shutil.copytree(previous,current)
        for phase in ('archiveP5Entity','archiveP5EntityAgain'):
            launch(P5,trial/'new',phase,current)
        assert manifest(previous/'court')==prior
    print('PASS 1.3.2 -> independent human, two real opens',MC,digest(P5),flush=True)

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('operation',choices=['build','candidate','run','entity'])
    parser.add_argument('versions',nargs='*')
    parser.add_argument('--ref',help='Git revision for the isolated candidate')
    args=parser.parse_args()
    if not __debug__:raise SystemExit('Assertions must remain enabled for history checks')
    if args.operation=='entity':
        if args.ref or args.versions:raise SystemExit('entity uses the pinned release and current build')
        return entity()
    if args.operation=='build' and args.ref:raise SystemExit('Use --ref only with candidate or run')
    commit=git('rev-parse','--verify','--end-of-options',args.ref+'^{commit}') if args.ref else None
    if args.operation=='candidate':
        if not commit or args.versions:raise SystemExit('Use candidate --ref <commit>')
        build_tree(commit,LAB/'candidates'/commit/'source')
        return
    for name in args.versions or VERSIONS:
        if name not in VERSIONS:raise SystemExit('Unknown input '+name)
        if args.operation=='build':build_tree(VERSIONS[name],old_source(name),WRITERS[name])
        else:fixture(name,commit)

if __name__=='__main__':main()
