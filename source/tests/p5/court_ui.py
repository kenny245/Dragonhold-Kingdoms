"""Offline contract checks. Does not assert pixels or simulate a live client."""
from pathlib import Path
import json
import re

root = Path(__file__).resolve().parents[2] / 'src'
java = root / 'java/realm/kingdoms'
languages = root / 'resources/assets/dragonkingdoms/lang'

def unique(pairs):
    assert len(pairs) == len(dict(pairs)), "duplicate language key"
    return dict(pairs)

def messages(locale):
    values = json.loads((languages/(locale+'.json')).read_text('utf8'), object_pairs_hook=unique)
    return {k:v for k,v in values.items() if k.startswith(
        ('dragonkingdoms.talk.', 'dragonkingdoms.works.', 'dragonkingdoms.realm.',
         'key.dragonkingdoms.inspect', 'dragonkingdoms.market.talk'))}

en, zh = (messages(lang) for lang in ('en_us','zh_cn'))
assert en.keys() == zh.keys()
for key in en:
    assert en[key] and zh[key] and en[key].count('%s') == zh[key].count('%s'), key
    assert not any('%' in v.replace('%s','') for v in (en[key],zh[key])), key

def source(name):
    return (java/(name+'.java')).read_text('utf8')

def values(file, name):
    body = re.search('enum '+name+r'\s*\{([^;}]+)',source(file)).group(1)
    return re.findall(r'\b[A-Z_]{2,}\b',body)

def required(prefix, keys):
    for key in keys:
        full='dragonkingdoms.'+prefix+str(key).lower()
        assert full in en, full

for owner,prefix,method in [('Conversation','talk.','talk'),('Planner','works.','tr'),('Regency','realm.','tr')]:
    required(prefix,re.findall(r'\b'+method+r'\("([^"]+)"\s*[,)]', source('client/'+owner)))
for group,n in [('realm.tab.',8),('realm.group.',6),('realm.state.',4),('realm.store.',3),('works.tab.',5),
                ('works.face.',4),('works.policy.',3),('works.rank.',3),('talk.pioneer.',8),('talk.guard.',3)]:
    required(group,range(n))
required('talk.reply.', values('ParleyWire','Reply'))
required('talk.act.', set(values('ParleyWire','Act')) - {'LOOK','CLOSE'})
required('works.kind.',values('Works','Kind'))
required('works.use.',values('Works','Kind'))
required('works.reason.',values('Works','Reason'))
required('works.phase.',values('Works','Phase'))
required('works.confirm.',set(values('BuildingWire','Action'))-{'CLOSE','LIST','PREVIEW','AREA'})
for width,height in [(1280,720),(1920,1080),(854,480),(640,360),(320,240)]:
    for gui in range(1,6):
        if gui>1 and (width//gui<320 or height//gui<240):
            continue
        w,h=(width+gui-1)//gui,(height+gui-1)//gui
        fit=min((w-6)/540,(h-6)/300)
        scale=min(fit,max(1,int(fit*gui))/gui)
        assert 540*scale<=w and 300*scale<=h
        assert 18*scale*gui>=10
print(f"P5 court: {len(en)} bilingual keys, 8 top tabs, all replies, blueprints and bounded outer frame PASS")
