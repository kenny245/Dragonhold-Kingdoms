"""Create a *new* P5 world, using a closed and readable legacy copy as input.
Usage: python -B tools/prepare_citizens.py INPUT OUTPUT
No in-place updates. Repeat the same command to resume a verified partial copy.
"""
from pathlib import Path
import argparse, hashlib, io, json, os, shutil, struct, zlib
from citizens import audit, entities, nested, identifier, VILLAGER, HUMAN

MARKER = '.dragonhold-p5-migration.json'


def digest(path):
    with path.open('rb') as src:
        h = hashlib.sha256()
        for data in iter(lambda: src.read(1 << 20), b''):
            h.update(data)
    return h.hexdigest()


def manifest(src):
    files = {}
    for file in sorted(src.rglob('*')):
        if file.is_symlink() or getattr(file.stat(), 'st_file_attributes', 0) & 1024:
            raise ValueError('Links are not supported in a world: '+str(file))
        if file.is_file() and file.name not in ('session.lock', MARKER):
            files[file.relative_to(src).as_posix()] = digest(file)
    return files


def converted(path, expected):
    """Retain all untouched sectors. Rewrite one changed chunk at a time.
    The old file remains authoritative throughout this operation."""
    raw = path.read_bytes()
    out = bytearray(raw)
    changed = set()
    for index, chunk in entities(raw):
        edits = []
        for tag, _ in nested(chunk['Entities']):
            if str(tag['id']) == VILLAGER and identifier(tag['UUID']) in expected:
                edits.append(tag)
        if not edits:
            continue
        for tag in edits:
            tag['id'] = type(tag['id'])(HUMAN)
            changed.add(identifier(tag['UUID']))
        stream = io.BytesIO()
        chunk.write(stream)
        payload = zlib.compress(stream.getvalue())
        encoded = struct.pack('>IB',len(payload)+1,2)+payload
        size = (len(encoded)+4095)//4096
        if size>255:
            raise ValueError('External entity chunk required, leaving source untouched')
        start = int.from_bytes(raw[index*4:index*4+3], 'big')
        if raw[index*4+3]<size:
            start = (len(out)+4095)//4096
            out.extend(bytes(start*4096-len(out)))
        struct.pack_into('>I',out,index*4,(start<<8)|size)
        out[start*4096:(start+size)*4096]=encoded.ljust(size*4096,b'\0')
    if changed!=expected:
        raise ValueError('Wrong number of converted residents')
    # Keep just one before/after chunk pair while checking a busy city.
    for (n,original),(m,copy) in zip(entities(raw),entities(out),strict=True):
        for tag, _ in nested(copy['Entities']):
            if str(tag['id'])==HUMAN and identifier(tag['UUID']) in changed:
                tag['id']=type(tag['id'])(VILLAGER)
        a,b=io.BytesIO(),io.BytesIO()
        original.write(a)
        copy.write(b)
        if n!=m or a.getvalue()!=b.getvalue():
            raise ValueError(f'Entity state changed at {path}#{n}')
    return out


def write_new(path, data, *, publish=True):
    path.parent.mkdir(parents=True,exist_ok=True)
    expected=hashlib.sha256(data).hexdigest()
    if path.exists():
        if digest(path) != expected:
            raise ValueError('Existing partial file differs: '+str(path))
        return path
    temp=path.with_name(path.name+'.p5-writing')
    if not temp.exists():
        with temp.open('xb') as stream:
            stream.write(data)
            stream.flush()
            os.fsync(stream.fileno())
    if temp.is_symlink() or not temp.is_file() or digest(temp)!=expected:
        raise OSError('Incomplete staging file. Keep the original, use a fresh output: '+str(temp))
    if not publish:
        return temp
    temp.rename(path)
    return path


def prepare(source, target, stop=None):
    src=source.resolve(strict=True)
    dst=target.resolve()
    if dst==src or dst.is_relative_to(src) or src.is_relative_to(dst) or target.is_symlink():
        raise ValueError('Source and output must be separate world folders')
    info=audit(src)
    if info['conflicts'] or info['counts'].get('unknown-owner'):
        raise ValueError('Resolve ambiguous owners first. Run citizens.py to see affected UUIDs.')
    groups={}
    for uid, (status, path, _, _) in info['people'].items():
        if status=='ready':
            groups.setdefault(path.rsplit('#',1)[0],set()).add(uid)
    files=manifest(src)
    job=json.dumps(dict(edition=1,inputs=files,map=info['people']),sort_keys=True).encode()
    journal=dst/MARKER
    if dst.exists():
        if not journal.is_file() or journal.read_bytes()!=job:
            raise FileExistsError('Use a new output directory: '+str(dst))
        if (dst/'level.dat').exists():
            raise FileExistsError('Completed copy will not be modified: '+str(dst))
        previous=manifest(dst)
        for key in previous.keys()-files.keys():
            original=key.removesuffix('.p5-writing')
            if original==key or original not in files or original in previous:
                raise FileExistsError('Unexpected files in partial output. Choose a fresh path.')
    else:
        dst.mkdir(parents=True)
        write_new(journal,job)
    if stop=='prepared':
        return
    for key,sha in files.items():
        # No playable level is published until all entity records and other
        # files, including mod-specific data and private inventories, agree.
        if key in ('level.dat','level.dat_old'):
            continue
        data=converted(src/key,groups[key]) if key in groups else (src/key).read_bytes()
        if key not in groups and hashlib.sha256(data).hexdigest()!=sha:
            raise ValueError('Source changed during copy')
        write_new(dst/key,data)
        if key in groups and stop=='transferred':
            return
    # Check the complete unpublished copy, including the staged level header.
    # A crash at this point leaves no world that can be entered by mistake.
    staged={}
    for name in ('level.dat','level.dat_old'):
        if name in files:
            staged[name]=write_new(dst/name,(src/name).read_bytes(),publish=False)
            if digest(staged[name])!=files[name]:
                raise ValueError('Changed level header during copy')
    result=audit(dst,level_file=staged['level.dat'])
    expected={uid:(('human' if row[0]=='ready' else row[0]),*row[1:]) for uid,row in info['people'].items()}
    if (result['conflicts'] or result['people']!=expected or info['version']!=result['version'] or
            info['market']!=result['market'] or info['economy']!=result['economy']):
        raise ValueError('Verification failed before publication. Retain original world.')
    if manifest(src)!=files:
        raise ValueError('Source changed while open, close the game and retry with a fresh target')
    if stop=='verified':
        return
    for name in ('level.dat_old','level.dat'):
        if name in staged and staged[name]!=dst/name:
            staged[name].rename(dst/name)
    return sum(map(len,groups.values())),result['counts']


if __name__=='__main__':
    args=argparse.ArgumentParser(description=__doc__)
    args.add_argument('world',type=Path)
    args.add_argument('output',type=Path)
    options=args.parse_args()
    try:
        changed,counts=prepare(options.world,options.output)
    except (ValueError,OSError,EOFError,KeyError) as reason:
        args.exit(2,'Cannot prepare a playable copy. '+str(reason)+'\n')
    print(json.dumps(dict(converted=changed,counts=counts),sort_keys=True))
