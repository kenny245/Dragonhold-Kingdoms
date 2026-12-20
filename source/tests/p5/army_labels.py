"""Static key and placeholder parity for military screens. No client classes."""
from pathlib import Path
import json, re

source = Path(__file__).resolve().parents[2]/'src'
code = source/'java/realm/kingdoms'
lang = source/'resources/assets/dragonkingdoms/lang'
prefix = 'dragonkingdoms.army.'

def unique(pairs):
    assert len(pairs) == len(dict(pairs)), 'Duplicate localization key'
    return dict(pairs)

def read(locale):
    data = json.loads((lang/(locale+'.json')).read_text(encoding='utf8'), object_pairs_hook=unique)
    return {k[len(prefix):]: v for k, v in data.items() if k.startswith(prefix)}

zh, en = read('zh_cn'), read('en_us')
assert zh.keys() == en.keys()
for key, sentence in zh.items():
    assert sentence and en[key] and sentence.count('%s') == en[key].count('%s'), key
    for line in (sentence, en[key]):
        assert '%' not in line.replace('%%','').replace('%s',''), key

groups = {'Army': ['Task', 'State'], 'Expedition': ['Duty','Kind','Stage','Fate','Result','Signal']}
for owner, names in groups.items():
    definitions = (code/(owner+'.java')).read_text(encoding='utf8')
    for name in names:
        suffix = 'action' if name == 'Signal' else name.lower()
        values = re.search(r'enum '+name+r'\s*\{([^}]+)\}', definitions).group(1)
        for symbol in values.split(','):
            key = suffix+'.'+symbol.strip()
            assert key in en, key
for view in ['WarRoom','FieldWheel','SandTable']:
    content = (code/'client'/(view+'.java')).read_text(encoding='utf8')
    for key in re.findall(r'\bwords\("([^"]+)"\s*[,)]', content):
        assert key in en, (view, key)
print('P5 military bilingual labels and enum coverage PASS', len(en))
