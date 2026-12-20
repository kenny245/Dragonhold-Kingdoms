"""Stop the real offline copy at three durable boundaries. Use generated
CP7 samples in the build cache only. The old worlds stay read-only."""
import json, shutil, struct, subprocess as sp, sys, tempfile, zlib
from pathlib import Path
import nbtlib as nbt
from history import ROOT, LAB, VERSIONS
from prepare_citizens import prepare, manifest
from citizens import audit

CHILD = """
from pathlib import Path
from prepare_citizens import prepare
import os, sys
src,dst,stage=sys.argv[1:]
prepare(Path(src),Path(dst),stop=stage)
print('EXPECTED STOP '+stage,flush=True)
os._exit(86)
"""


def verify_error(source,output,reason):
    old=manifest(source)
    try:prepare(source,output)
    except (OSError,ValueError) as error:
        assert reason in str(error),(reason,error)
        assert not (output/'level.dat').exists()
        assert manifest(source)==old
        return
    raise AssertionError('accepted '+reason)


def damaged(original,arena):
    # Never write to a retained writer output. Even the bad input is a copy.
    src=arena/'adversarial'
    shutil.copytree(original,src)
    book=src/'data/dragonkingdoms.dat'
    trade=src/'data/dragonkingdoms_market.dat'
    target=arena/'rejected'
    saved=book.read_bytes()
    record=nbt.load(book)
    record['data']['Residents'][0]['Slot']=nbt.Int(121)
    record.save()
    verify_error(src,target,'Household missing from index')
    record['data']['Beds']=nbt.LongArray([0,1 << (121-64)])
    record.save()
    verify_error(src,target,'ambiguous owners')
    book.write_bytes(saved)
    record=nbt.load(book)
    record['data']['Residents'].append(nbt.Compound(Slot=nbt.Int(120),Vacant=nbt.Long(100)))
    record.save()
    verify_error(src,target,'Duplicate household')
    book.write_bytes(saved)
    archive=bytearray(trade.read_bytes())
    archive[-1]^=1
    trade.write_bytes(archive)
    verify_error(src,target,'market checksum')
    struct.pack_into('>I',archive,4,99)
    struct.pack_into('>I',archive,len(archive)-4,zlib.crc32(archive[:-4]))
    trade.write_bytes(archive)
    verify_error(src,target,'Unknown market')
    shutil.copyfile(original/'data'/trade.name,trade)
    registration,=audit(src)['people'].values()
    file=src/registration[1].rsplit('#',1)[0]
    shutil.copyfile(file,file.with_name('r.555.777.mca'))
    assert audit(src)['conflicts']
    verify_error(src,target,'ambiguous owners')
    assert not target.exists()


def test(name):
    done=max((LAB/'cases'/name).glob('run-*/proof.json'),key=lambda p:p.stat().st_mtime_ns)
    case=done.parent
    src=case/'before/court'
    prior=json.loads((case/'before.json').read_text(encoding='utf8'))
    assert manifest(src)==prior
    with tempfile.TemporaryDirectory(prefix='crash-',dir=LAB) as directory:
        temp=Path(directory)
        dst=temp/'candidate'
        for stage in ('prepared','transferred','verified'):
            result=sp.run([sys.executable,'-B','-c',CHILD,str(src),str(dst),stage],cwd=ROOT/'tools',
                stdout=sp.PIPE,stderr=sp.STDOUT,encoding='utf8')
            assert result.returncode==86 and result.stdout.strip()=='EXPECTED STOP '+stage,result.stdout
            assert manifest(src)==prior and not (dst/'level.dat').exists()
            print(name,'cut',stage,'exit',result.returncode,'published=False',flush=True)
        # A completed temporary file is reused by hash, never recopied as a
        # second household or published before the final audit.
        assert (dst/'level.dat.p5-writing').is_file()
        assert prepare(src,dst)==(1,{'human':1})
        good=manifest(dst)
        try:prepare(src,dst)
        except FileExistsError:pass
        else:raise AssertionError('existing completed output was writable')
        assert good==manifest(dst)
        clean=temp/'control'
        assert prepare(src,clean)==(1,{'human':1})
        assert good==manifest(clean)
        # Compare every non-entity file to its writer's exact input bytes.
        changed=[path for path in prior if prior[path]!=good[path]]
        assert len(changed)==1 and changed[0].startswith('entities/'),changed
        assert audit(src)['market']==audit(dst)['market']
        incomplete=temp/'partial'
        prepare(src,incomplete,stop='verified')
        staged=incomplete/'level.dat.p5-writing'
        staged.write_bytes(b'truncated')
        verify_error(src,incomplete,'Incomplete staging file')
        assert staged.read_bytes()==b'truncated'
        stolen=temp/'changed'
        prepare(src,stolen,stop='transferred')
        (stolen/changed[0]).write_bytes(b'changed')
        verify_error(src,stolen,'Existing partial file differs')
        damaged(src,temp)
        assert manifest(src)==prior
        print('CP7 interrupted/clean identical, protected target, corrupt copy, double home, wrong site, bad CRC, future edition, duplicate UUID PASS',name)


if __name__=='__main__':
    if not __debug__:raise SystemExit('Assertions must remain enabled for history checks')
    names=sys.argv[1:] or list(VERSIONS)
    if not set(names)<=VERSIONS.keys():raise SystemExit('Unknown CP7 test case')
    for name in names:test(name)
