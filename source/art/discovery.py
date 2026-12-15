"""Regenerate the chest tables and verify the monetary envelope of each compiled design."""
from collections import Counter
from io import BytesIO
import argparse
import json
from pathlib import Path
import struct

RES=Path(__file__).resolve().parents[1]/'src/resources'
FOLDER=RES/'data/dragonkingdoms/loot_tables/discovery'
PLANS=RES/'realm/kingdoms/cities'
LOCAL=('oak_planks','spruce_log','paper','bread','honeycomb','cod','orange_dye',
       'coal','glow_berries','string','leather')
SAMPLE=('lantern','beam_cap','star_tile','wheat_tile','bough_screen','copper_frame',
        'clay_mosaic','iron_chandelier','book','compass','spyglass')
COPPER={'supply':(1,2),'local':(0,2),'explore':(2,4),'rare':(1,3)}


def stack(name,low=1,high=1,chance=1):
    if ':' not in name:
        name='minecraft:'+name
    entry=dict(type='minecraft:item',name=name)
    if (low,high)!=(1,1):
        count=low if low==high else dict(type='minecraft:uniform',min=low,max=high)
        entry['functions']=[{'function':'minecraft:set_count','count':count}]
    pool=dict(rolls=1,entries=[entry])
    if chance<1:
        pool['conditions']=[dict(condition='minecraft:random_chance',chance=chance)]
    return pool


def table(h,tier):
    pools=[stack('dragonkingdoms:copper_coin',*COPPER[tier])]
    if tier=='supply':
        pools.extend([stack('bread',1,2),stack('torch',2,5)])
        if h>=8:
            pools.append(stack(LOCAL[h],1,2))
    elif tier=='local':
        pools.append(stack(LOCAL[h],1,3))
    else:
        special=('dragonkingdoms:' if 0<h<8 else '')+SAMPLE[h]
        sample=stack(special,chance=1 if tier=='rare' else .16)
        if tier=='rare':
            # A named keepsake tells visitors where they can buy the plain
            # version. It is not a second currency or a repeatable order.
            sample['entries'][0]['functions']=[
                {'function':'minecraft:set_name','name':{'translate':f'dragonkingdoms.discovery.{h}','color':'gold','italic':False}},
                {'function':'minecraft:set_lore','lore':[{'translate':'dragonkingdoms.discovery.note','color':'gray','italic':False}]},
            ]
        pools.append(sample)
        pools.append(stack(LOCAL[h],1,2))
        if tier=='rare':
            pools.append(stack('dragonkingdoms:silver_coin',chance=.06))
    return {'type':'minecraft:chest','pools':pools}


def rewards(path):
    data=BytesIO(path.read_bytes())
    def u(fmt):
        return struct.unpack('>'+fmt,data.read(struct.calcsize('>'+fmt)))
    def text():
        return data.read(u('H')[0]).decode('ascii')
    magic,h,kind,v,n=u('4sBBBH')
    assert magic==b'DKC1'
    for _ in range(n):
        text()
    found=Counter()
    for _ in range(u('H')[0]):
        what,_,value,_=text(),text(),text(),text()
        u('6hB')
        if what=='loot':
            found[value]+=1
    return found,kind


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check',action='store_true')
    verify=parser.parse_args().check
    for h in range(1,11):
        tiers=COPPER if h<=7 else ('supply','local') if h==8 else ('supply',)
        for tier in tiers:
            data=(json.dumps(table(h,tier),ensure_ascii=False,indent=1)+'\n').encode('utf8')
            path=FOLDER/str(h)/(tier+'.json')
            if verify:
                assert path.read_bytes()==data,path
            else:
                path.parent.mkdir(exist_ok=True,parents=True)
                path.write_bytes(data)
    for path in sorted(PLANS.glob('*.dki')):
        counts,kind=rewards(path)
        assert len(counts.keys()-COPPER.keys())==0
        assert (12,3,1)[kind]<=sum(counts.values())<=(18,5,3)[kind],path
        assert counts['rare']<=1,path
        low=sum(n*COPPER[t][0] for t,n in counts.items())
        high=sum(n*COPPER[t][1] for t,n in counts.items())
        assert high<=54
        print(path.stem,dict(counts),'copper',low,high,'silver at 6%',counts['rare'])
