"""Check CP4 model and loot references without loading a game or optional art libraries."""
from pathlib import Path
import hashlib,json,struct

res=Path(__file__).resolve().parents[1]/'src/resources'
assets=res/'assets/dragonkingdoms'
data=res/'data/dragonkingdoms'
items=('copper_coin','silver_coin','gold_coin','route_chart')
samples=('beam_cap','frost_shingle','star_tile','astral_window','wheat_tile','arcade_trim','bough_screen',
         'resin_lamp','copper_frame','tide_paving','clay_mosaic','clay_lattice','iron_chandelier','forged_panel')
def read(file):return json.loads(file.read_bytes())
en=read(assets/'lang/en_us.json')
zh=read(assets/'lang/zh_cn.json')
assert en.keys()==zh.keys()
for key in zh:
    assert en[key] and zh[key] and en[key].count('%s')==zh[key].count('%s'),key
hashes=set()
for name in (*items,*samples):
    kind='item' if name in items else 'block'
    assert f'{kind}.dragonkingdoms.{name}' in en
    png=(assets/f'textures/{kind}/{name}.png').read_bytes()
    assert png[:8]==b'\x89PNG\r\n\x1a\n' and struct.unpack_from('>II',png,16)==(16,16)
    hashes.add(hashlib.sha256(png).hexdigest())
    path=f'dragonkingdoms:{kind}/{name}'
    item=read(assets/f'models/item/{name}.json')
    if name in items:
        assert item['textures']['layer0']==path
        continue
    assert item['parent']==path
    states=read(assets/f'blockstates/{name}.json')['variants']
    assert set(states)=={''} or set(states)=={f'facing={d}' for d in ('north','east','south','west')}
    assert all(target['model']==path for target in states.values())
    model=read(assets/f'models/block/{name}.json')
    assert set(model['textures'].values())=={path}
    for shape in model.get('elements',()):
        assert all(0<=a<b<=16 for a,b in zip(shape['from'],shape['to'],strict=True))
        assert set(shape['faces'])=={'down','up','north','south','east','west'}
        assert all(face['texture']=='#skin' for face in shape['faces'].values())
    pools=read(data/f'loot_tables/blocks/{name}.json')['pools']
    assert len(pools)==1 and pools[0]['rolls']==1
    assert pools[0]['entries']==[dict(type='minecraft:item',name='dragonkingdoms:'+name)]
assert len(hashes)==len(items+samples)
for sub in res.glob('data/*'):
    for folder in ('recipes','tags/items'):
        for file in (sub/folder).rglob('*.json'):
            assert all('dragonkingdoms:'+name not in file.read_text('utf8') for name in items[:3]),file
print('CP4 mint: 3 coins, 1 chart, 14 sample models & self-drops, two locales, no coin recipes or material tags')
