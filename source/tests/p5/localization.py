"""Localization guard for typed server status codes.

1. Compiles and runs StatusNoteChecks on a plain JVM (no Forge or game assets).
2. Statically proves every StatusNote.Code is handled by both the canonical
   server text and the bilingual renderer, with no default passthrough.
3. Rejects raw Chinese switch labels in the three client status screens.
"""
from pathlib import Path
import json,os,re,sys
root=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(root/'tests'))
from quiet import QA,ROOT,CLASSPATH,J17,compile_to,run

QA.mkdir(parents=True,exist_ok=True)
out=QA/'localization'
src=ROOT/'src/java/realm/kingdoms'
gson=next(p for p in CLASSPATH if p.name.startswith('gson-'))
models=('Justice Crown Survey Fiscal TownWork LandGrid AtlasFrames Geography Convoys Outworks Expanse Army Expedition '
        'Warehouse Outfarm Mandate Peerage StatusNote Manors Accounts Decree Writ Development Petition Service '
        'Succession Annals Diplomacy Wallet Goods MarketGoods Stockroom Guild PlotSearch PublicDock Stewardship CourtPost People '
        'Body Temper Memories Cooperative').split()
tests=[Path(__file__).with_name('StatusNoteChecks.java')]
compile_to([src/(x+'.java') for x in models]+tests,out,[gson])
run([J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx384M',
     '-cp',os.pathsep.join(map(str,[out,ROOT/'src/resources',gson])),'realm.kingdoms.StatusNoteChecks'])

note=(src/'StatusNote.java').read_text(encoding='utf8')
body=re.search(r'enum\s+Code\s*\{(.*?)\}',note,re.S)
assert body,'missing StatusNote.Code'
codes=set(re.findall(r'\b[A-Z][A-Z0-9_]+\b',re.sub(r'//[^\n]*|/\*.*?\*/','',body[1],flags=re.S)))
assert 'NONE' in codes and 'LEGACY_TEXT' in codes and len(codes)>80,codes
server=note[note.index('public String server(){'):note.index('/** Exhaustive bilingual UI prose')]
render=note[note.index('public String render(boolean english){'):note.index('public static String answer(')]
for name,block in (('server()',server),('render()',render)):
    assert not re.search(r'\bdefault\s*->',block),f'{name} must not use default passthrough'
    missing=[c for c in sorted(codes) if not re.search(r'\bcase\s+'+re.escape(c)+r'\s*->',block)]
    assert not missing,f'{name} missing codes: {missing}'
    print(name,'covers',len(codes),'status codes')

client=src/'client'
for name in ('Council.java','Standing.java','FrontierBook.java'):
    text=(client/name).read_text(encoding='utf8')
    assert 'StatusNote' in text,f'{name} does not use typed StatusNote'
    raw=re.findall(r'case\s*"[^"\n]*[\u4e00-\u9fff][^"\n]*"',text)
    assert not raw,f'{name} still matches raw Chinese labels: {raw[:3]}'
    assert not re.search(r'default\s*->\s*(?:s|reason|label|text)\s*;',text),f'{name} has a passthrough default'
print('PASS typed status localization: all codes bilingual, no client raw-Chinese switch')

from build import VERSION
for locale in ('zh_cn','en_us'):
    strings=json.loads((ROOT/'src/resources/assets/dragonkingdoms/lang'/(locale+'.json')).read_text(encoding='utf8'))
    for key in ('atlas.district.square','atlas.landmark.well','atlas.delivery.supply','market.factor','market.porter'):
        assert strings.get('dragonkingdoms.'+key,'').strip(),(locale,key)
    assert VERSION in strings['dragonkingdoms.codex.subtitle'],locale
print('PASS market points, caravan roles and codex version in both languages')

# Crown GUI: dynamic translation keys must agree in names and placeholders.
locales=[json.loads((ROOT/'src/resources/assets/dragonkingdoms/lang'/(loc+'.json')).read_text(encoding='utf8'))
         for loc in ('zh_cn','en_us')]
prefixes=tuple('dragonkingdoms.'+p for p in ('founding.','rule.','founded','atlas.motto.','frontier.emigrant','status.','border.','siege.','forces.','aerie.','war_alarm.','army.kind.STANDARD','frontier.news','egg.','atlas.shop.','realm.','talk.','army.','works.','atlas.gate.','depot.','codex.c2.','mail.','market.local_welcome','codex.c3.','codex.c1.','codex.c5.'))
keys=[{k for k in loc if k.startswith(prefixes)} for loc in locales]
for locale in locales:
    for k in ('entity.dragonkingdoms.dragon_knight','entity.dragonkingdoms.guardian_dragon'):
        assert locale.get(k,'').strip(),k
    branches=re.search(r'public enum Branch\s*\{([A-Z, ]+)\}',(src/'WarMounts.java').read_text('utf8'))[1]
    for branch in branches.split(','):
        k='dragonkingdoms.forces.'+branch.strip().lower()
        assert locale.get(k,'').strip(),k
assert keys[0]==keys[1] and {f'dragonkingdoms.rule.{i}' for i in range(4)}<=keys[0]
for key in keys[0]:
    zh,en=(loc[key] for loc in locales)
    assert zh.strip() and en.strip() and not re.search(r'[一-鿿]',en),key
    def slots(text):return sorted(re.findall(r'%(?:[0-9]+[$])?[sd]',text))
    assert slots(zh)==slots(en),key
ui=(client/'FoundingScreen.java').read_text('utf8')
assert 'word("rule."+' in ui
for code in codes:
    if code.startswith(('FOUND_','CONTROL_','ALARM_','BANNER_','RIDER_')):
        assert 'dragonkingdoms.status.'+code.lower() in keys[0],code
print('PASS rule names and bilingual crown messages:',len(keys[0]))

crowns=json.loads((ROOT/'src/resources/realm/kingdoms/crowns.json').read_text(encoding='utf8'))
for i in range(8):
    key=f'dragonkingdoms.atlas.motto.{i}'
    assert locales[0][key]==crowns[i]['motto'] and locales[1][key].strip(),key
# A holder is logical, but a trade source and a surveyed yard are already
# physical. Flipping both a route and its crest sends the map to the wrong seat.
for page,need in {
    'RoyalBook':['Chronicle.current.capital(house)','FLAGS[AtlasNames.banner(h)]','FLAGS[AtlasNames.banner(house)]'],
    'NobleDrawer':['"motto."+AtlasNames.banner(house)','FLAGS[AtlasNames.banner(house)]'],
    'Standing':['SEALS[AtlasNames.banner(index)]'],
    'TradeScreen':['seal(g,AtlasNames.banner(report.owner())','AtlasNames.capital(r.house())'],
    'Regency':['AtlasNames.realm(flow.source())'],
    'YardBook':['houses.indexOf(banner(FrontierBook.realm))'],
}.items():
    content=(client/(page+'.java')).read_text(encoding='utf8')
    for fragment in need:assert fragment in content,(page,fragment)
assert 'Dragonhold King (You)' not in (client/'RoyalBook.java').read_text('utf8')
print('PASS diplomatic offices, sovereign arms, localized mottos and geographic routes')

for filename,enum,stem in [('ShopGuide','State','atlas.shop.'),('Works','Reason','works.reason.')]:
    found=re.search(r'public enum '+enum+r'\s*\{([\w,\s]+)\}',(src/(filename+'.java')).read_text(encoding='utf8'))
    assert found and len(found[1].split(','))>=8,enum
    for name in found[1].split(','):
        key='dragonkingdoms.'+stem+name.strip().lower()
        assert key in keys[0],key
print('PASS all shop and plot result labels')

for locale in locales:
    assert '%%' in locale['dragonkingdoms.army.strategy']
    assert '%%' not in locale['dragonkingdoms.army.strategic_roll']
assert (client/'SandTable.java').read_text('utf8').count('words("strategy",radius,retreat)')==2
assert 'words("strategic_roll",roll.strategic(),page.turn())' in (client/'WarRoom.java').read_text('utf8')

# Dynamic keys and translatable arguments also need the right slot count.
for key,argc in {'market.local_welcome':2,'mail.reserve_gap':3,'army.obstruction':6,'army.roll':4,
                 'army.strategy':2,'army.strategic_roll':2,'works.camp.short':3,'realm.muster':4,
                 'realm.accounts':2,'realm.physical':3,'realm.next_gap':3,'realm.shipment':4,
                 'works.short_party':3,'works.spot':5,'realm.escort':3,'realm.escort_tip':1,
                 'atlas.gate.land':2,'atlas.gate.detour':1,'depot.food_status':1,'atlas.shop.interact':1,'realm.keys':1,'egg.duration':1,'talk.local_shop':1}.items():
    for locale in locales:
        assert len(slots(locale['dragonkingdoms.'+key]))==argc,key

for loc in locales:
    for city,town in [('croft','farm'),('woodlot','forest')]:
        assert loc['dragonkingdoms.works.kind.'+city] != loc['dragonkingdoms.works.kind.'+town]
    for group in ('atlas.shop.category','realm.preset','realm.preset_tip','realm.halt_tip','realm.steward.goal'):
        for n in range(4 if group=='realm.halt_tip' else 3):
            assert loc['dragonkingdoms.'+group+'.'+str(n)].strip()
    for key in ('stock','unverified','transit','empty','changed'):
        assert loc['dragonkingdoms.atlas.shop.'+key].strip()
for key in keys[0]:
    # Positional formats must refer to the same set of arguments in both locales.
    for loc in locales:
        indexed=[int(i) for i in re.findall(r'%([0-9]+)[$][sd]',loc[key])]
        if indexed:
            assert min(indexed)==1 and set(indexed)==set(range(1,max(indexed)+1)),key
assert 'FieldWheel.binding()' in (client/'Regency.java').read_text('utf8')
assert 'tr("keys",Compass.key.getTranslatedKeyMessage()' in (client/'Regency.java').read_text('utf8')
assert 'tr("shop.interact",inspect.getTranslatedKeyMessage()' in (client/'Compass.java').read_text('utf8')
print('PASS travel, delegation, plot scoring, command binding and town vs facility names')
