"""Public district geometry and atlas projection, using only the local named classes.
Run build.py first. No Forge application, world, renderer or native game window is started.
"""
import json
import os
import re
from quiet import CACHE, QA, ROOT, J17, INST, ID, compile_to, run, setup

data = ROOT/'src/resources'
lang = data/'assets/dragonkingdoms/lang'
roster = json.loads((data/'realm/kingdoms/crowns.json').read_text(encoding='utf8'))
prefix = 'dragonkingdoms.atlas.'
labels = []
for code in ('en_us','zh_cn'):
    table = json.loads((lang/(code+'.json')).read_text(encoding='utf8'))
    labels.append({k[len(prefix):]: v for k,v in table.items() if k.startswith(prefix)})
en, cn = labels
assert not any('\u3000' in v for lang_text in labels for v in lang_text.values()), '1.18 renders ideographic space as a missing glyph'
assert set(en) == set(cn) and all(v.count('%s')==cn[k].count('%s') for k,v in en.items())
for name in ['AtlasNames','AtlasRoutes','AtlasCanvas','Almanac','Compass','TradeRoads','YardBook']:
    code = (ROOT/'src/java/realm/kingdoms/client'/(name+'.java')).read_text(encoding='utf8')
    for key in re.findall(r'\btr\("([^"]+)"\s*[,)]', code):
        assert key in en, (name, 'untranslated key', key)
for h,country in enumerate(roster):
    assert cn[f'realm.{h}']==country['name'] and cn[f'badge.{h}']==country['badge']
    for i,name in enumerate(country['places']):
        assert cn[f'place.{h*3+i}']==name
print('Bilingual atlas keys',len(cn), 'sites',sum(len(c['places']) for c in roster),flush=True)

out = QA/'streets'
out.mkdir(exist_ok=True,parents=True)
libs = setup()
cp = list(dict.fromkeys([CACHE/'main-dev.jar', data, CACHE/'official.jar', *libs, INST/(ID+'.jar')]))
compile_to([ROOT/'tests/StreetChecks.java', ROOT/'tests/GateChecks.java'],out,cp)
run([J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx440M',
     '-cp',os.pathsep.join(map(str,[out,*cp])),'realm.kingdoms.client.StreetChecks',ROOT/'tests/p5/gate-surfaces.csv'],cwd=out)
