"""Read-only Dragonhold census preflight. Python 3.10+, nbtlib 2.0.4.
No implicit instance, world discovery, or writes to the supplied directory.
"""
from collections import Counter
from pathlib import Path
import argparse, gzip, io, json, struct, uuid, zlib
import nbtlib as nbt

ROSTER = Path(__file__).resolve().parents[1]/"src/resources/realm/kingdoms/people.txt"
HUMAN = "dragonkingdoms:human"
VILLAGER = "minecraft:villager"


def identifier(tag):
    return str(uuid.UUID(bytes=struct.pack(">4i", *tag)))


def entities(raw):
    if not raw:
        return
    if len(raw) < 8192:
        raise ValueError("Truncated entity header")
    used = {0, 1}
    for index, (word,) in enumerate(struct.iter_unpack(">I", raw[:4096])):
        if not word:
            continue
        start, count = word >> 8, word & 255
        sectors = range(start, start+count)
        if used.intersection(sectors) or not count or len(raw) < (start+count)*4096:
            raise ValueError(f"Overlapping or missing sector #{index}")
        used.update(sectors)
        off = start*4096
        size, codec = struct.unpack_from(">IB", raw, off)
        if not 1 < size <= count*4096 - 4 or codec not in (1, 2, 3):
            raise ValueError(f"Unsupported entity storage #{index}")
        data = raw[off+5:off+4+size]
        if codec != 3:
            stream = zlib.decompressobj(31 if codec == 1 else 15)
            data = stream.decompress(data, 16*1024*1024)
            if not stream.eof:
                raise ValueError(f"Invalid entity compression #{index}")
        chunk = nbt.File.parse(io.BytesIO(data))
        yield index, chunk


def nested(tags, mounted=False):
    for tag in tags:
        yield tag, mounted
        yield from nested(tag.get('Passengers', ()), True)


def register(world):
    file = world/'data/dragonkingdoms.dat'
    roster = {}
    if (world/'data/dragonhold.guard').is_file():
        for line in ROSTER.read_text(encoding='utf8').splitlines():
            roster[line.split()[0]] = ('royal', 0)
    if file.exists():
        book = nbt.load(file)['data']
        if int(book.get('DistrictEdition', 1)) != 1:
            raise ValueError('Unknown district edition')
        for lot in (*book.get('Residents', ()), *book.get('Lots', ())):
            if 'Resident' not in lot:
                continue
            key = identifier(lot['Resident'])
            if key in roster:
                raise ValueError('Conflicting registrations '+key)
            if 'Address' in lot:
                address = str(lot['Address'])
                slot = ('lot/'+address, int(address.split('/')[1]))
            else:
                i = int(lot['Slot'])
                slot = ('home/'+str(i), i//12 if i < 512 else 128+(i-512)//8)
            roster[key] = slot
    return roster


def proven(tag, key):
    if not key:
        return False
    address, site = key
    data = tag.get('ForgeData', {})
    if address == 'royal':
        return not any(k in data for k in ('DragonholdSettler','DragonholdHome','DragonholdLot'))
    # nbtlib 2.x formats str(Int(120)) as 'Int(120)'. Convert actual NBT
    # integer tags only, without accepting text that happens to look numeric.
    if site >= 128:
        slot = data.get('DragonholdSettler')
        return (isinstance(slot, nbt.Int) and 'DragonholdHome' not in data and 'DragonholdLot' not in data
                and address == 'home/'+str(int(slot)))
    if ('DragonholdSettler' in data or not isinstance(data.get('DragonholdSite'), nbt.Int)
            or int(data['DragonholdSite']) != site):
        return False
    if address.startswith('lot/'):
        return ('DragonholdHome' not in data and isinstance(data.get('DragonholdLot'), nbt.String)
                and address == 'lot/'+str(data['DragonholdLot']))
    slot = data.get('DragonholdHome')
    return (isinstance(slot, nbt.Int) and 'DragonholdLot' not in data and address == 'home/'+str(int(slot)))


def audit(world):
    version = int(nbt.load(world/'level.dat')['Data']['DataVersion'])
    if version not in (2975, 3465):
        raise ValueError(f'Expected 1.18.2 or 1.20.1, got data version {version}')
    roster = register(world)
    rows, seen, conflicts = {}, {}, []
    for file in sorted(world.rglob("entities/r.*.*.mca")):
        rel = file.relative_to(world).as_posix()
        for index, chunk in entities(file.read_bytes()):
            for tag, mounted in nested(chunk['Entities']):
                category = str(tag['id'])
                if category not in (VILLAGER, HUMAN):
                    continue
                uid = identifier(tag['UUID'])
                path = f'{rel}#{index}'
                if uid in seen:
                    conflicts.append([uid, seen[uid], path])
                seen[uid] = path
                key = roster.get(uid)
                if not key and category != HUMAN:
                    continue
                if not proven(tag, key) and category == VILLAGER:
                    status = 'unknown-owner'
                elif category == HUMAN:
                    status = 'human'
                elif file.parent != world/'entities':
                    status = 'other-dimension'
                elif 'SleepingX' in tag or mounted or any(tag.get(k) for k in ('ForgeCaps','Passengers','Leash','DeathTime')) or float(tag['Health']) <= 0:
                    status = 'defer'
                else:
                    status = 'ready'
                rows[uid] = (status, path, key, str(tag.get('VillagerData',{}).get('profession','')))
    for uid in roster.keys() - rows.keys():
        rows[uid] = ('unseen', None, roster[uid], None)
    sim_file = world/'data/dragonkingdoms_frontier.dat'
    economy = {}
    if sim_file.exists():
        sim = json.loads(nbt.load(sim_file)['data']['History'].tobytes())
        if sim['edition'] > 21:
            raise ValueError('Unknown frontier edition')
        economy = dict(edition=sim['edition'], turn=sim['turn'],
                       realms=[{k:r[k] for k in ('id','grain','wood','stone','men')} | {'coins':r['treasury']} for r in sim['realms']],
                       service=[t['service'] for t in sim['towns'] if t.get('service')],
                       wars=[(v['id'],v.get('people')) for v in sim['wars']],
                       journeys=[(v['id'],v.get('people')) for v in sim['journeys']])
    return dict(version=version, counts=Counter(r[0] for r in rows.values()),
                people=rows, conflicts=conflicts, economy=economy)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('world', type=Path)
    opts = parser.parse_args()
    report = audit(opts.world.resolve(strict=True))
    print(json.dumps(report, indent=2, sort_keys=True))
    if report['conflicts']:
        raise SystemExit(2)
