"""Build first. Check bilingual desk labels and the relief reason codec without starting Forge."""
import json
import os
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
data = ROOT/'src/resources'
src = ROOT/'src/java/realm/kingdoms'
prefix = 'dragonkingdoms.atlas.desk.'

def unique(items):
    assert len(dict(items)) == len(items), 'Duplicate translation key'
    return dict(items)

def labels(locale):
    path = data/'assets/dragonkingdoms/lang'/(locale+'.json')
    content = json.loads(path.read_text(encoding='utf8'),object_pairs_hook=unique)
    return {k:v for k,v in content.items() if k.startswith((prefix,'dragonkingdoms.relief.'))}

en,zh = labels('en_us'),labels('zh_cn')
assert en.keys()==zh.keys()
for key in en:
    assert en[key] and zh[key] and en[key].count('%s')==zh[key].count('%s'),key
    for value in (en[key],zh[key]):
        assert '%' not in value.replace('%%','').replace('%s',''),(key,value)
for name in ('Almanac','Standing','FrontierBook','Council','TradeRoads','YardBook','RoyalBook','TradeScreen'):
    code = (src/'client'/(name+'.java')).read_text(encoding='utf8')
    for key in re.findall(r'\bui\("([^"]+)"\s*[,)]',code):
        assert prefix+key in en,(name,key)
    assert 'key.matches(' in code and 'key.matchesMouse(' in code,name
groups = {'season':range(4),'climate':range(10),'goods':range(1,5),'mission':range(1,5),
          'stage':range(1,7),'work':range(1,7),'waiting':range(1,6),'law.guide':range(12),
          'tab':range(3),'keys':range(3),'court.tab':range(5)}
for group,owner,enum in [('launch','Expanse','Launch'),('mandate','Mandate','Mandate'),
                         ('court.writ','Writ','State'),('cargo','Expanse','State')]:
    text = (src/(owner+'.java')).read_text(encoding='utf8')
    entries = re.search('enum '+enum+r'\s*\{([^;}]+)',text).group(1)
    groups[group] = set(re.findall(r'[A-Z_]{2,}',entries))-{'EMPTY'}
for key,suffixes in groups.items():
    for suffix in suffixes:
        assert prefix+key+'.'+str(suffix) in en,(key,suffix)

if sys.argv[1:]==['--labels-only']:
    print('Verified',len(en),'bilingual labels and keyboard/mouse binding references on eight screens')
    raise SystemExit()

from quiet import CACHE, QA, J17, INST, ID, compile_to, run, setup
out = QA/'desks'
out.mkdir(parents=True,exist_ok=True)
cp = list(dict.fromkeys([CACHE/'main-dev.jar',data,CACHE/'official.jar',*setup(),INST/(ID+'.jar')]))
compile_to([ROOT/'tests/DeskChecks.java'],out,cp)
result = run([J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2',
              '-cp',os.pathsep.join(map(str,[out,*cp])),'realm.kingdoms.DeskChecks'],cwd=out)
keys = {k for k in en if k.startswith('dragonkingdoms.relief.advice.')}
for line in result.stdout.decode('utf8').splitlines():
    if line.startswith('dragonkingdoms.relief.advice.'):
        key,arity = line.split()
        assert en[key].count('%s')==int(arity),key
        keys.remove(key)
assert not keys,keys
print('Verified',len(en),'bilingual labels, first grants, public timers, town notices and malformed advice rejection')
