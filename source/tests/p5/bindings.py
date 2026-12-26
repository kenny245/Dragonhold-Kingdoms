"""Offline Forge registration and navigation checks for the merged P5 trees.
Run from source. Pass a historical Git revision to reproduce the collision.
No client, world, launcher or mod configuration is opened.
"""
from pathlib import Path
import re
import subprocess
import sys

root=Path(__file__).resolve().parents[2]
package=Path("src/java/realm/kingdoms")
if len(sys.argv)==2:
    ref=sys.argv[1]
    paths=subprocess.check_output(['git','ls-tree','-r','--name-only',ref,'--',package.as_posix()],cwd=root).decode().splitlines()
    files={Path(p).stem:subprocess.check_output(['git','show',ref+':source/'+p],cwd=root).decode() for p in paths
           if p.endswith('.java') and ('/client/' in p or p.endswith(('Wire.java','TradeView.java','Reputation.java','Chronicle.java','Gazette.java','Provision.java','MilitaryDesk.java')))}
else:
    files={p.stem:p.read_text(encoding='utf8') for p in (root/package).rglob('*.java')}

# Forge resolves wrapper names from the package, simple declaring class,
# method and simple event class. Nested classes can collide across files.
tokens=re.compile(r'\b(?:class|enum|record|interface)\s+(\w+)|@SubscribeEvent(?:\([^)]*\))?\s+'
                  r'(?:(?:public|private|protected|static|final)\s+)*void\s+(\w+)\s*\(\s*([\w$.]+)|([{}])')
def listeners(source):
    pkg=re.search(r'package\s+([\w.]+);',source)[1]
    code=re.sub(r'/\*.*?\*/|//[^\n]*|"(?:[^"\\]|\\.)*"|\'(?:[^\'\\]|\\.)*\'','',source,flags=re.S)
    pending=None
    blocks=[]
    for m in tokens.finditer(code):
        cls,method,event,brace=m.groups()
        if cls:pending=cls
        elif method:
            owner=next(k for k in reversed(blocks) if k)
            yield f'{pkg}.__{owner}_{method}_{event.split(".")[-1]}'
        elif brace=='{':blocks.append(pending);pending=None
        elif brace=='}':blocks.pop()
def unique(found,key,entry):
    if key in found:raise AssertionError(f'collision {key}: {found[key]} and {entry}')
    found[key]=entry

callbacks={}
keys={}
defaults={}
channels={}
messages={}
for name,code in files.items():
    if '@SubscribeEvent' in code:
        seen=list(listeners(code))
        assert len(seen)==len(re.findall(r'@SubscribeEvent\b',code)),name
        for wrapper in seen:unique(callbacks,wrapper,name)
    for key,physical in re.findall(r'new KeyMapping\("([^"]+)",GLFW\.GLFW_KEY_(\w+),',code):
        unique(keys,key,name)
        if physical!='UNKNOWN':unique(defaults,physical,key)
    if 'newSimpleChannel(' in code:
        channel=re.search(r'newSimpleChannel\(\s*ResourceLocation\.tryParse\(Kingdoms\.ID\+"(:\w+)"',code)
        if not channel:channel=re.search(r'newSimpleChannel\(\s*new ResourceLocation\(Kingdoms\.ID,"(\w+)"',code)
        assert channel,name
        unique(channels,channel[1].lstrip(':'),name)
        route=name
    elif name=='MarchWire':route='MilitaryWire'
    else:continue
    for n,kind in re.findall(r'registerMessage\((\d+),(\w+)\.class',code):
        unique(messages,(route,n),name+'.'+kind)

for key,letter in [('atlas','J'),('inspect','K'),('orders','V')]:
    assert defaults[letter]=='key.dragonkingdoms.'+key
assert 'FieldWheel.registerKeys(' in files['Compass']
assert 'new Regency(' in files['Compass'] and 'new Almanac(' in files['Compass']
for name in ('Regency','Conversation','Planner','WarRoom','SandTable'):
    assert 'Compass.key.matches(' in files[name],name
    assert 'Compass.key.matchesMouse(' in files[name] or 'extends PaperScreen' in files[name],name
assert 'Parley.duty(' in files['MilitaryDesk'] and 'Life.enlist(' not in files['MilitaryDesk']
assert 'waiting' in files['FieldWheel'] and 'words("timeout")' in files['FieldWheel']
assert 'Heightmap.Types.WORLD_SURFACE' in files['PlotMap'] and 'MOTION_BLOCKING_NO_LEAVES' not in files['Planner']

if len(sys.argv)==1:
    # Keep every SimpleChannel protocol number and ledger edition aligned with README.md.
    versions={}
    for name,code in files.items():
        if 'newSimpleChannel(' not in code:continue
        found=re.search(r'newSimpleChannel\(\s*(?:ResourceLocation\.tryParse\(Kingdoms\.ID\+"(:[a-z]+)"\)|'
                        r'new ResourceLocation\(Kingdoms\.ID,"([a-z]+)"\))\s*,\s*\(\)\s*->\s*(?:"(\d+)"|([A-Za-z_]\w*))',code)
        assert found,name
        channel=(found[1] or found[2]).lstrip(':')
        version=found[3]
        if not version:
            constant=re.search(r'\b'+re.escape(found[4])+r'\s*=\s*"(\d+)"',code)
            assert constant,(name,found[4])
            version=constant[1]
        versions[channel]=version
    expected_channels={'frontier','atlas','trade','accord','royal','parley','build','civic','military'}
    assert set(versions)==expected_channels,('channels changed',sorted(versions))
    readme=(root/'README.md').read_text(encoding='utf8')
    protocol_labels={
        'frontier':('拓境志协议','frontier protocol'),
        'atlas':('大陆图志协议','map protocol'),
        'trade':('商铺通道','shop protocol'),
        'accord':('声望通道','accord protocol'),
        'royal':('王廷通道','royal protocol'),
        'parley':('对话通道','parley protocol'),
        'build':('营建通道','build protocol'),
        'civic':('民政通道','civic protocol'),
        'military':('军务通道','military protocol'),
    }
    for channel,(zh,en) in protocol_labels.items():
        for label in (zh,en):
            found=re.search(re.escape(label)+r'\s*(\d+)',readme)
            assert found,('README missing protocol label',label)
            assert found[1]==versions[channel],('README protocol drift',channel,label,found[1],versions[channel])
    def constant(name,pattern):
        match=re.search(pattern,(root/'src/java/realm/kingdoms'/name).read_text(encoding='utf8'))
        assert match,name
        return match[1]
    ledgers={
        'frontier':(constant('Expanse.java',r'\bEDITION\s*=\s*(\d+)'),'拓境账本','frontier ledger'),
        'justice':(constant('Justice.java',r'\bEDITION\s*=\s*(\d+)'),'司法账本','justice ledger'),
        'commercial':(constant('TradeBook.java',r'\bEDITION\s*=\s*(\d+)'),'商业账本','commercial ledger'),
    }
    for key,(value,zh,en) in ledgers.items():
        for label in (zh,en):
            found=re.search(re.escape(label)+r'\s*(\d+)',readme)
            assert found,('README missing ledger label',label)
            assert found[1]==value,('README ledger drift',key,label,found[1],value)
    audit=(root/'tools/citizens.py').read_text(encoding='utf8')
    for label,edition in [('MARKET_EDITION',ledgers['commercial'][0]),('FRONTIER_EDITION',ledgers['frontier'][0])]:
        value=re.search(r'^'+label+r'\s*=\s*(\d+)\s*$',audit,re.M)
        assert value and value[1]==edition,('offline auditor version mismatch',label,edition)
    print('Verified',len(versions),'channel protocols and',len(ledgers),'ledger editions against README.md')
print(f'PASS {len(callbacks)} event listeners, {len(keys)} keys, {len(channels)} channels and {len(messages)} routed messages')
