"""Independent read-back for completed CP7 GameTestServer runs.

Only inspects test cases under source/.build/history. Prints no player data
from any Minecraft installation. Tests have fixed artificial names and UUIDs.
"""
from pathlib import Path
from collections import Counter
import hashlib, json, struct, sys
import nbtlib as nbt
from history import LAB, VERSIONS, WRITERS, old_jar, candidate
from citizens import audit, entities, identifier, nested, VILLAGER, HUMAN, MARKET_EDITION
from prepare_citizens import manifest, digest

PRIVATE = '00000000-0001-716f-0000-00011f018be6'


def inventory(tags):
    result=Counter()
    for item in tags:result[str(item['id'])]+=int(item['Count'])
    return dict(result)


def people(world):
    out={}
    for path in world.glob('entities/r.*.*.mca'):
        for _,chunk in entities(path.read_bytes()):
            for entity,_ in nested(chunk['Entities']):
                kind=str(entity['id'])
                if kind not in (VILLAGER,HUMAN):continue
                uid=identifier(entity['UUID'])
                assert uid not in out
                offer,=entity['Offers']['Recipes']
                name=json.loads(str(entity['CustomName']))
                out[uid]=dict(kind=kind, health=float(entity['Health']), xp=int(entity['Xp']),
                    name=name if isinstance(name,str) else name['text'],
                    job=str(entity['VillagerData']['profession']), level=int(entity['VillagerData']['level']),
                    age=int(entity['Age']), position=[float(n) for n in entity['Pos']],
                    inventory=inventory(entity['Inventory']),
                    offer=dict(buy=inventory([offer['buy']]), sell=inventory([offer['sell']]),
                        uses=int(offer['uses']), maximum=int(offer['maxUses']), xp=int(offer['xp'])))
    return out


def tickets(world):
    seats=[]
    for path in world.glob('poi/r.*.*.mca'):
        for _,chunk in entities(path.read_bytes()):
            for section in chunk['Sections'].values():
                for seat in section['Records']:
                    xyz=list(map(int,seat['pos']))
                    if xyz in ([-920,132,32],[-920,132,38]):
                        seats.append([xyz,str(seat['type']),int(seat['free_tickets'])])
    assert sorted(seats)==[[[-920,132,32],'minecraft:farmer',0],[[-920,132,38],'minecraft:home',0]]
    return sorted(seats)


def books(world):
    folder=world/'data'
    ledger=nbt.load(folder/'dragonkingdoms.dat')['data']
    buyer=nbt.load(folder/'cp7-buyer.nbt')
    mark=int(buyer['ForgeData']['PlayerPersisted']['DragonholdTrade']['Trade'])
    items=inventory(buyer['Inventory'])
    assert mark==1 and items=={'dragonkingdoms:copper_coin':84,'minecraft:bread':6}
    identity=identifier(ledger['Residents'][0]['Resident'])
    assert len(ledger['Residents'])==1 and int(ledger['Residents'][0]['Slot'])==120
    profiles=json.loads(ledger['People'].tobytes())['records'] if 'People' in ledger else []
    assert len(profiles)<=1
    if profiles:
        profile,=profiles
        assert profile['site']==10 and profile['health']==13 and profile['name']=='方晴 · 粮商'
        assert profile['epoch']>=2 and profile['died']==-1 and profile['id']==identity
    sites=sorted(map(int,ledger.get('ShopSites',{}).get('JOB',())))
    market=(folder/'dragonkingdoms_market.dat').read_bytes()
    magic,edition=struct.unpack('>II',market[:8])
    assert magic==0x444b4d54
    return dict(keeper=identity,profiles=len(profiles),epoch=profiles[0]['epoch'] if profiles else 0,
                edition=edition,workplaces=sites,buyer=items,receipt=mark)


def record(key):
    cases=LAB/'cases'/key
    selected=[file for file in cases.glob('run-*/proof.json') if 'buy_bread' in file.read_text(encoding='utf8')]
    if not selected:raise ValueError('Run the complete bread fixture first: '+key)
    done=max(selected,key=lambda p:p.stat().st_mtime_ns)
    case=done.parent
    log=json.loads(done.read_text(encoding='utf8'))
    assert log['old']['git']==VERSIONS[key] and log['old']['sha256']==WRITERS[key]==digest(old_jar(key))
    before,after,restored=[case/phase/'court' for phase in ('before','upgraded','restored')]
    expected=json.loads((case/'before.json').read_text(encoding='utf8'))
    assert manifest(before)==expected
    files_hash=hashlib.sha256(json.dumps(expected,sort_keys=True,separators=(',',':')).encode()).hexdigest()
    prior,upgraded,back=map(books,(before,after,restored))
    assert log['p5']==digest(candidate(log.get('candidate'))[0])
    assert prior==back and prior['profiles']==0 and upgraded['profiles']==1 and upgraded['edition']==MARKET_EDITION
    assert prior['keeper']==upgraded['keeper']
    assert prior['edition']==(3 if key in ('f140432','66a8089') else 4)
    if key=='f140432':assert prior['workplaces']==[]
    else:assert prior['workplaces'] and prior['workplaces']==upgraded['workplaces']
    uid=prior['keeper']
    actual=people(before)
    assert actual==people(restored) and set(actual)=={PRIVATE,uid}
    assert actual[uid]['kind']==VILLAGER and actual[PRIVATE]['kind']==VILLAGER
    assert actual[uid]['health']==13 and actual[uid]['xp']==37 and actual[uid]['offer']['uses']==2
    assert actual[uid]['inventory']=={'minecraft:potato':11,'minecraft:carrot':7}
    assert actual[PRIVATE]['xp']==23 and actual[PRIVATE]['offer']['uses']==1
    actual[uid]['kind']=HUMAN
    assert actual==people(after)
    assert tickets(before)==tickets(after)==tickets(restored)
    receipt='Receipt[id=1, turn=0, site=10, stall=0, owner=3, origin=3, product=buy_bread, lots=2, units=6, debit=16, tax=0, before=12, after=10]'
    for phase in ('write','upgrade','reopen','rollback'):
        rows=log[phase]
        assert rows[-1]=='FINISHED' and any(row.startswith('IDENTITY '+uid+' ') for row in rows)
        assert {row.split(' wallet=')[0] for row in rows if row.startswith('RECEIPT ')}=={'RECEIPT '+receipt}
        if phase in ('upgrade','reopen'):
            epoch=1 if phase=='upgrade' else 2
            assert any(row.startswith('P5 FILE '+uid+' epoch='+str(epoch)+' ') for row in rows)
            assert 'P5 MARKETS old personal quote restored twice lots=10 bread=30 receipts=1' in rows
    assert audit(before)['counts']=={'ready':1} and audit(after)['counts']=={'human':1}
    return dict(git=VERSIONS[key],candidate_git=log.get('candidate'),original_jar=log['old']['sha256'],candidate_jar=log['p5'],
        original_files=len(expected),original_manifest=files_hash,source_unchanged=True,
        original_market=prior['edition'],new_market=upgraded['edition'],keeper=uid,
        previous_jobs=len(prior['workplaces']),preserved_jobs=len(upgraded['workplaces']),
        people=actual,occupied_tickets=tickets(after),buyer=prior['buyer'],receipt=receipt,
        reopen_epochs=[1,2],rollback_verified=True,
        stock_probe={'visits':4,'lots':10,'bread':30,'receipts':1})


if __name__=='__main__':
    if not __debug__:raise SystemExit('Assertions must remain enabled for history checks')
    names=sys.argv[1:] or list(VERSIONS)
    if not set(names)<=VERSIONS.keys():raise SystemExit('Use one of '+str(list(VERSIONS)))
    report={key:record(key) for key in names}
    assert len({case['candidate_jar'] for case in report.values()})==1
    output=LAB/'evidence.json'
    output.write_bytes((json.dumps(report,sort_keys=True,ensure_ascii=False,indent=2)+'\n').encode())
    print('CP7 verified independent NBT, tickets, private inventory, receipts and rollback',names,output)
