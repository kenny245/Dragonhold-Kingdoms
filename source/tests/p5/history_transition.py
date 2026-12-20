"""Offline upgrade matrix. Uses synthetic, typed NBT and optional *test copies*
of a pre- and post-conversion city. All results stay in .build/history."""
import argparse, hashlib, io, json, re, struct, subprocess, sys, tempfile, uuid, zlib
from pathlib import Path
import nbtlib as nbt

ROOT=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT/'tools'))
from citizens import audit, entities, identifier, nested, HUMAN, VILLAGER, MARKET_EDITION
from prepare_citizens import prepare, manifest

LAB=ROOT/'.build/history'

def uid(number):
    return str(uuid.UUID(int=number))

def profile(number,source,site,died=-1):
    body=dict(energy=710,stamina=810,fatigue=100,pain=0,shock=0,stress=0,reward=0,lonely=100)
    return dict(id=uid(number),source=source,site=site,died=died,health=20 if died<0 else 0,
                epoch=2,last=340,body=body,memory=dict(friends=[],recent=[]))

def market(path,edition):
    # Valid empty v4, v6 and v7 layouts. Non-empty historical accounts are
    # covered separately by the Java writer and two independent reopenings.
    raw=struct.pack('>II5q?5i?2i',0x444b4d54,edition,1,2,0,0,0,False,0,0,0,0,0,False,0,0)
    if edition>=5:raw+=bytes(4+11*8)
    if edition>=6:
        for h in range(11):raw+=struct.pack('>i2q2i',h,0,0,0,0)
        raw+=bytes(8)
    if edition>=7:raw+=bytes(8)+(bytes(24)+b'\xff\xff'+bytes(11*8))*11
    path.write_bytes(raw+struct.pack('>I',zlib.crc32(raw)))

def fixture(world,version,edition):
    data=world/'data';data.mkdir(parents=True)
    (world/'entities').mkdir()
    nbt.File({'Data':nbt.Compound(DataVersion=nbt.Int(version))}).save(world/'level.dat',gzipped=True)
    people=[profile(2,'district/forge/1',0),profile(3,'child/'+uid(3),0),
            profile(5,'outfarm/1/0',4),profile(6,'army/'+uid(6),-1),profile(7,'district/forge/1',0,300)]
    people[1].update(first=uid(2),second=uid(7),adult=48300)
    def save(profiles):
        body=nbt.Compound(Beds=nbt.LongArray([0,1<<56]),Roads=nbt.LongArray([]),When=nbt.Long(1),
            Battles=nbt.Int(0),News=nbt.String(''),Relief=nbt.List[nbt.Compound](),Readers=nbt.List[nbt.Compound](),
            Residents=nbt.List[nbt.Compound]([nbt.Compound(Slot=nbt.Int(120),Resident=nbt.IntArray([0,0,0,1]))]),
            People=nbt.ByteArray(list(json.dumps(dict(edition=1,sequence=8,records=profiles)).encode())))
        nbt.File({'data':body}).save(data/'dragonkingdoms.dat',gzipped=True)
    save(people)
    market(data/'dragonkingdoms_market.dat',edition)
    def entities(kinds,legacy=False):
        villagers=[]
        for n,kind in enumerate(kinds,1):
            evidence=nbt.Compound(DragonholdHome=nbt.Int(120),DragonholdSite=nbt.Int(10)) if n==1 else nbt.Compound()
            if legacy and n==1:
                del evidence['DragonholdHome']
            villagers.append(nbt.Compound(id=nbt.String(kind),UUID=nbt.IntArray([0,0,0,n]),Health=nbt.Float(20),
                Age=nbt.Int(-110 if n==3 else 0),ForgeData=evidence,
                VillagerData=nbt.Compound(profession=nbt.String('minecraft:farmer'))))
        chunk=nbt.File({'Entities':nbt.List[nbt.Compound](villagers),'Position':nbt.IntArray([0,0]),
                        'DataVersion':nbt.Int(version)})
        stream=io.BytesIO();chunk.write(stream)
        payload=zlib.compress(stream.getvalue())
        sector=struct.pack('>IB',len(payload)+1,2)+payload
        assert len(sector)<4096
        raw=struct.pack('>I',513).ljust(8192,b'\0')+sector.ljust(4096,b'\0')
        (world/'entities/r.0.0.mca').write_bytes(raw)
    entities([VILLAGER,HUMAN,HUMAN,VILLAGER])
    return people,save,entities

def reject(src,dst,error):
    before=manifest(src)
    try:prepare(src,dst)
    except ValueError as caught:
        assert error in str(caught),caught
        assert manifest(src)==before and not dst.exists()
        return
    raise AssertionError('Unexpectedly accepted '+error)

def transition(tmp,version,edition):
    work=tmp/(str(version)+'-'+str(edition))
    source=work/'mixed';target=work/'converted'
    people,save,entities=fixture(source,version,edition)
    before=manifest(source)
    scan=audit(source)
    assert scan['market']==edition and scan['counts']=={'ready':1,'human':2}
    assert scan['people'][uid(2)][2]==('district/forge/1',0)
    assert scan['people'][uid(3)][2]==('child/'+uid(3),0)
    assert prepare(source,target)==(1,{'human':3}) and manifest(source)==before
    assert audit(target)['market']==edition and prepare(target,work/'again')==(0,{'human':3})
    assert manifest(target)==manifest(work/'again')
    assert [k for k,v in before.items() if manifest(target)[k]!=v]==['entities/r.0.0.mca']
    denied=work/'deny'
    for path in [source/'level.dat',source/'data/dragonkingdoms.dat']:
        full=path.read_bytes()
        for cut in (1,4,8):
            path.write_bytes(full[:-cut])
            reject(source,denied,'Incomplete or corrupt')
        path.write_bytes(full)
    guard=source/'data/dragonhold.guard'
    guard.write_bytes(b'')
    reject(source,denied,'world seed')
    guard.unlink()
    entities([VILLAGER,HUMAN,HUMAN,VILLAGER],legacy=True)
    assert audit(source)['counts']=={'ready':1,'human':2}
    assert prepare(source,work/'legacy')==(1,{'human':3})
    save(people+[people[0]])
    reject(source,denied,'duplicate person')
    save(people+[profile(8,'district/forge/1',0)])
    reject(source,denied,'Duplicate active post')
    save(people+[profile(1,'resident/'+uid(1),9)])
    reject(source,denied,'Conflicting registrations')
    save(people)
    entities([VILLAGER,HUMAN,VILLAGER,VILLAGER])
    reject(source,denied,'ambiguous owners')
    entities([VILLAGER,HUMAN,HUMAN,HUMAN])
    reject(source,denied,'ambiguous owners')
    save(people+[profile(4,'child/'+uid(4),0,200)])
    entities([VILLAGER,HUMAN,HUMAN,VILLAGER])
    reject(source,denied,'ambiguous owners')
    market(source/'data/dragonkingdoms_market.dat',MARKET_EDITION+1)
    reject(source,denied,'Unknown market')
    print('PASS typed transition',version,edition,'one household, district and child retained, private villager untouched')

def commands(tmp):
    def run(tool,*args,code=0):
        result=subprocess.run([sys.executable,'-B',str(ROOT/'tools'/tool),*map(str,args)],
            stdout=subprocess.PIPE,stderr=subprocess.PIPE,encoding='utf8')
        assert result.returncode==code,result.stderr
        return json.loads(result.stdout) if result.stdout else {}
    world=tmp/'input world';target=tmp/'new world'
    _,_,write=fixture(world,3465,7)
    before=manifest(world)
    assert run('citizens.py',world)['counts']=={'ready':1,'human':2}
    assert run('prepare_citizens.py',world,target)=={'converted':1,'counts':{'human':3}}
    result=manifest(target)
    run('prepare_citizens.py',world,target,code=2)
    run('prepare_citizens.py',world,world,code=2)
    assert before==manifest(world) and result==manifest(target)
    write([VILLAGER,HUMAN,VILLAGER,VILLAGER])
    assert run('citizens.py',world,code=2)['counts']['unknown-owner']==1
    print('PASS command line: closed source, separate output, existing target, invalid owner')

def city(tmp,old,converted):
    source=manifest(old);prior=manifest(converted)
    assert len(source)==len(prior) and source.keys()==prior.keys()
    before=audit(old);after=audit(converted)
    assert before['counts']=={'ready':84} and after['counts']=={'human':84}
    assert not before['conflicts'] and not after['conflicts']
    assert before['version']==after['version']==3465 and before['economy']==after['economy']
    target=tmp/'fresh'
    assert prepare(old,target)==(84,{'human':84})
    fresh=manifest(target)
    assert fresh['level.dat']==source['level.dat']
    assert {p for p in prior if prior[p]!=fresh[p]} <= {'level.dat'}
    # The packaged preview has a distinct display name. No other data in
    # its header is allowed to differ from the unrenamed upgraded world.
    original=nbt.load(target/'level.dat')
    labeled=nbt.load(converted/'level.dat')
    renamed=original['Data']['LevelName']!=labeled['Data']['LevelName']
    labeled['Data']['LevelName']=original['Data']['LevelName']
    lhs,rhs=io.BytesIO(),io.BytesIO()
    original.write(lhs);labeled.write(rhs)
    assert lhs.getvalue()==rhs.getvalue()
    assert prepare(converted,tmp/'again')==(0,{'human':84}) and manifest(tmp/'again')==prior
    assert manifest(old)==source and manifest(converted)==prior
    def private_villagers(world):
        private={}
        for path in world.glob('entities/r.*.*.mca'):
            for _,chunk in entities(path.read_bytes()):
                for tag,_ in nested(chunk['Entities']):
                    if tag['id']==VILLAGER and identifier(tag['UUID']) not in before['people']:
                        data=io.BytesIO()
                        tag.write(data)
                        private[identifier(tag['UUID'])]=data.getvalue()
        return private
    private=private_villagers(old)
    assert len(private)==11 and private==private_villagers(target)
    def checksum(data):
        return hashlib.sha256(json.dumps(data,sort_keys=True,separators=(',',':')).encode()).hexdigest()
    proof=dict(data_version=before['version'],ready=84,human=84,repeated_conversions=0,private_villagers_unchanged=len(private),
        original_manifest=checksum(source),converted_manifest=checksum(fresh),reference_manifest=checksum(prior),
        files=len(source),changed_files=[name for name in source if source[name]!=fresh[name]],
        reference_title_changed=renamed,all_other_data_identical=True,no_input_modified=True)
    assert all(name.startswith('entities/') for name in proof['changed_files'])
    (LAB/'city-proof.json').write_bytes((json.dumps(proof,indent=2,sort_keys=True)+'\n').encode())
    print('PASS city reference: 84 original UUIDs, two conversions, only reference display name may differ')

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--city',nargs=2,type=Path,metavar=('OLD','CONVERTED'))
    args=parser.parse_args()
    if not __debug__:raise SystemExit('Run without -O')
    LAB.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory(dir=LAB,prefix='transition-') as folder:
        archive=(ROOT/'src/java/realm/kingdoms/TradeBook.java').read_text('utf8')
        assert int(re.search(r'\bEDITION=(\d+)',archive)[1])==MARKET_EDITION
        commands(Path(folder))
        for version in (2975,3465):
            for edition in (4,6,7):transition(Path(folder),version,edition)
        if args.city:city(Path(folder),*args.city)
