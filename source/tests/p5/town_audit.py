"""Offline read-back for visit.py measure, never a live player directory."""
from collections import Counter, defaultdict
from pathlib import Path
import argparse, json, sys
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'tools'))
from citizens import audit, entities, read_book

CROPS = {5:'wheat', 7:'carrots', 8:'potatoes', 9:'beetroots'}


def blocks(section, y):
    states=section['block_states']
    palette=states['palette']
    width=max(4,(len(palette)-1).bit_length())
    per=64//width
    ids=states.get('data')
    for cell in range((y%16)*256,(y%16+1)*256):
        which=0 if ids is None else (int(ids[cell//per]) >> ((cell%per)*width)) & ((1<<width)-1)
        state=palette[which]
        yield str(state['Name']).removeprefix('minecraft:'), int(state.get('Properties',{}).get('age',-1))


def land_profile(world,land):
    regions=defaultdict(dict)
    for page in land['pages'].values():
        if not page['squares']:
            continue
        x,z=page['x'],page['z']
        regions[x//32,z//32][(z%32)*32+x%32]=page
    summary=Counter()
    for (rx,rz),pages in regions.items():
        region=world/'region'/f'r.{rx}.{rz}.mca'
        for index,chunk in entities(region.read_bytes()):
            if index not in pages:
                continue
            page=pages.pop(index)
            y=page['y']
            section=next(s for s in chunk['sections'] if int(s['Y'])==y//16)
            actual=list(blocks(section,y))
            for i,square in enumerate(page['squares']):
                block,age=actual[square]
                crop=CROPS[page['crop'][i]]
                summary['registered']+=1
                summary['harvests']+=page['season'][i]
                if crop=='wheat':
                    summary['wheat_harvests']+=page['season'][i]
                # A suspended field can still be in its proven on-disk state.
                if block not in ('air',crop):
                    summary['changed_by_others']+=1
                elif age==page['age'][i]:
                    summary['current']+=1
                elif age in (page['before'][i],page.get('departure',page['before'])[i]):
                    summary['pending_projection']+=1
                else:
                    summary['unexpected_age']+=1
        if pages:
            raise ValueError('Missing saved field chunk')
    summary['refused']=len(land['refused'])
    return summary


def sample(folder):
    if not (folder/'.test-only').is_file() or 'DKP5 PASS measure' not in (folder/'client.log').read_text('utf8',errors='replace'):
        raise ValueError('A completed test copy is required')
    world=folder/'saves/Northwind_Seven_1201'
    record=audit(world)
    original=json.loads((world/'.dragonhold-p5-migration.json').read_text('utf8'))['map']
    identities=record['people']
    if record['conflicts'] or record['counts'].get('unknown-owner'):
        raise ValueError('Check ownership before interpreting population totals')
    residents=json.loads(read_book(world/'data/dragonkingdoms.dat')['data']['People'].tobytes())
    local=[r for r in residents['records'] if r['site']==0 and r['died']<0]
    account=read_book(world/'data/dragonkingdoms_frontier.dat')['data']
    logs=json.loads(account['Production'].tobytes())
    sim=json.loads(account['History'].tobytes())
    crown=sim['realms'][0]
    result=dict(turn=sim['turn'], registered_originals=len(original),
                originals_present=sum(identities.get(uid,[None])[0]=='human' for uid in original),
                humans_on_disk=record['counts']['human'], confirmed_city=len(local),
                newcomers=sum(p['source'].startswith('district/') for p in local),
                born=sum(bool(p.get('first')) for p in local),
                seen_lessons=sum(p.get('lessons',0)>0 for p in local),
                contacts=sum(bool(p['memory']['friends']) for p in local),
                meals=crown['grain'],
                stored_wheat=sum(b['bins'][5] for b in crown['warehouse']['bays']),
                carried_wheat=sum(b['goods'][5] for b in logs['carriers'].values() if b['house']==0),
                fields=land_profile(world,logs['land']))
    return result


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('directories',nargs='+',type=Path)
    args=parser.parse_args()
    for directory in args.directories:
        print(json.dumps(sample(directory),sort_keys=True),flush=True)
