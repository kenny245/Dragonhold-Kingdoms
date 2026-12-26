"""Read-only Dragonhold census preflight. Python 3.10+, nbtlib 2.0.4.
No implicit instance, world discovery, or writes to the supplied directory.
"""
from collections import Counter
from pathlib import Path
import argparse, gzip, io, json, re, struct, uuid, zlib
try:
    import nbtlib as nbt
except ModuleNotFoundError as missing:
    if missing.name != 'nbtlib':
        raise
    raise SystemExit('Install the migration dependency first: python -m pip install nbtlib==2.0.4') from None

ROSTER = Path(__file__).resolve().parents[1]/"src/resources/realm/kingdoms/people.txt"
HUMAN = "dragonkingdoms:human"
VILLAGER = "minecraft:villager"
MARKET_EDITION = 9
FRONTIER_EDITION = 26


def read_book(path):
    """Force the gzip trailer just like BookIO.checkEnvelope. nbtlib
    finishes on TAG_End even when the compressed file is truncated."""
    try:
        with path.open('rb') as raw:
            if raw.peek(2)[:2] != b'\x1f\x8b':
                return nbt.File.parse(raw)
            with gzip.GzipFile(fileobj=raw) as stream:
                book = nbt.File.parse(stream)
                if stream.read(1):
                    raise ValueError('Trailing NBT in '+path.name)
                return book
    except (gzip.BadGzipFile, EOFError, zlib.error) as error:
        raise ValueError('Incomplete or corrupt '+path.name) from error


def identifier(tag):
    if not isinstance(tag, nbt.IntArray) or len(tag) != 4:
        raise ValueError('Expected UUID in four NBT integers')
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


def current_people(book, roster):
    """A saved Human may be a member of a new household. Use People for
    these identities only. Never turn its UUID into permission to recruit a
    vanilla entity. Active foreign work crews and soldiers have no saved body."""
    if 'People' not in book:
        return
    if not isinstance(book['People'], nbt.ByteArray):
        raise ValueError('Invalid population register')
    people = json.loads(book['People'].tobytes())
    if (people.get('edition') != 1 or not isinstance(people.get('records'), list)
            or not isinstance(people.get('sequence'), int) or people['sequence'] < 0):
        raise ValueError('Unknown population register')
    known, active = set(), set()
    for row in people['records']:
        uid = str(uuid.UUID(row['id']))
        source, site, died = row['source'], row['site'], row['died']
        if (uid in known or not isinstance(source, str) or not source.strip()
                or type(site) is not int or type(died) is not int or died < -1):
            raise ValueError('Invalid or duplicate person '+uid)
        known.add(uid)
        prior = roster.get(uid)
        if died >= 0:
            # The template roster is fixed, not a right to revive a person.
            if prior and prior[0] != 'royal':
                raise ValueError('Deceased occupant still registered '+uid)
            roster[uid] = ('deceased', site)
            continue
        if source in active:
            raise ValueError('Duplicate active post '+source)
        active.add(source)
        if prior:
            if prior[1] != site or source.startswith(('district/', 'child/', 'outfarm/')):
                raise ValueError('Conflicting registrations '+uid)
            continue
        if site < 0 or source.startswith('outfarm/'):
            continue
        if (source == 'child/'+uid or source.startswith('district/') and site == 0):
            roster[uid] = (source, site)
        elif source.startswith(('district/', 'child/')):
            raise ValueError('Mismatched household '+uid)


def register(world):
    file = world/'data/dragonkingdoms.dat'
    roster = {}
    if (world/'data/dragonhold.guard').is_file():
        for line in ROSTER.read_text(encoding='utf8').splitlines():
            roster[line.split()[0]] = ('royal', 0)
    if file.exists():
        book = read_book(file)['data']
        if ('DistrictEdition' in book or 'Lots' in book) and (
                not isinstance(book.get('DistrictEdition'), nbt.Int) or int(book['DistrictEdition']) != 1):
            raise ValueError('Unknown district edition')
        # Java's Census requires every numbered household to be set in Beds.
        beds = book.get('Beds')
        if not isinstance(beds, nbt.LongArray):
            raise ValueError('Missing household index')
        claimed = set()
        for lot in (*book.get('Residents', ()), *book.get('Lots', ())):
            if ('Address' in lot) == ('Slot' in lot) or ('Resident' in lot) == ('Vacant' in lot):
                raise ValueError('Contradictory household record')
            if 'Address' in lot:
                address = str(lot['Address'])
                if not re.fullmatch(r'1/([3-9]|1[0-9]|2[0-3])/[a-zA-Z0-9_]{1,48}/[a-zA-Z0-9_]{1,32}',address):
                    raise ValueError('Invalid district address '+address)
                slot = ('lot/'+address, int(address.split('/')[1]))
            else:
                if not isinstance(lot['Slot'], nbt.Int) or not 0 <= int(lot['Slot']) < 776:
                    raise ValueError('Invalid numbered home')
                i = int(lot['Slot'])
                if i//64 >= len(beds) or not int(beds[i//64]) & (1 << (i%64)):
                    raise ValueError('Household missing from index '+str(i))
                if 'Resident' in lot and not (36 <= i < 512 or 520 <= i < 776 and (i-512) % 8 < 6):
                    raise ValueError('Unsupported occupied slot '+str(i))
                slot = ('home/'+str(i), i//12 if i < 512 else 128+(i-512)//8)
            if slot in claimed:
                raise ValueError('Duplicate household '+slot[0])
            claimed.add(slot)
            if 'Resident' not in lot:
                continue
            key = identifier(lot['Resident'])
            if key in roster:
                raise ValueError('Conflicting registrations '+key)
            roster[key] = slot
        current_people(book, roster)
    return roster


def proven(tag, key):
    if not key:
        return False
    address, site = key
    data = tag.get('ForgeData', {})
    if address == 'deceased':
        return False
    if address.startswith(('district/', 'child/')):
        return (str(tag.get('id')) == HUMAN and
                not any(k in data for k in ('DragonholdSettler','DragonholdHome','DragonholdLot','DragonholdSite')))
    if address == 'royal':
        return (not any(k in data for k in ('DragonholdSettler','DragonholdHome','DragonholdLot'))
                and ('DragonholdSite' not in data or
                     isinstance(data['DragonholdSite'], nbt.Int) and int(data['DragonholdSite']) == 0))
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
    # Old fixed villagers may have the site only. Like Census.identify,
    # use it only after the exact UUID was found in that site's numbered roll.
    if 'DragonholdHome' not in data:
        return address.startswith('home/') and 'DragonholdLot' not in data
    slot = data.get('DragonholdHome')
    return (isinstance(slot, nbt.Int) and 'DragonholdLot' not in data and address == 'home/'+str(int(slot)))


def market(world):
    """Check the TradeArchive envelope without interpreting or replaying a payment."""
    path = world/'data/dragonkingdoms_market.dat'
    if not path.exists():
        return None
    if not 32 <= path.stat().st_size <= 8*1024*1024:
        raise ValueError('Invalid market archive length')
    payload = path.read_bytes()
    magic, version = struct.unpack_from('>II', payload)
    if magic != 0x444b4d54 or not 1 <= version <= MARKET_EDITION:
        raise ValueError('Unknown market archive or edition')
    if zlib.crc32(payload[:-4]) != int.from_bytes(payload[-4:],'big'):
        raise ValueError('Invalid market checksum')
    return version


def audit(world, *, level_file=None):
    header = read_book(level_file or world/'level.dat')['Data']
    version = int(header['DataVersion'])
    if version not in (2975, 3465):
        raise ValueError(f'Expected 1.18.2 or 1.20.1, got data version {version}')
    if ((world/'data/dragonhold.guard').is_file()
            and header.get('WorldGenSettings',{}).get('seed') != -5377699103830758403):
        raise ValueError('The royal roster does not match this world seed')
    roster = register(world)
    court = world/'data/dragonkingdoms_justice.dat'
    if court.exists():
        read_book(court)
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
                if not proven(tag, key):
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
        if roster[uid][0] != 'deceased':
            rows[uid] = ('unseen', None, roster[uid], None)
    sim_file = world/'data/dragonkingdoms_frontier.dat'
    economy = {}
    if sim_file.exists():
        sim = json.loads(read_book(sim_file)['data']['History'].tobytes())
        if type(sim['edition']) is not int or not 2 <= sim['edition'] <= FRONTIER_EDITION:
            raise ValueError('Unknown frontier edition')
        economy = dict(edition=sim['edition'], turn=sim['turn'],
                       realms=[{k:r[k] for k in ('id','grain','wood','stone','men')} | {'coins':r['treasury']} for r in sim['realms']],
                       service=[t['service'] for t in sim['towns'] if t.get('service')],
                       wars=[(v['id'],v.get('people')) for v in sim['wars']],
                       journeys=[(v['id'],v.get('people')) for v in sim['journeys']])
    return dict(version=version, market=market(world), counts=Counter(r[0] for r in rows.values()),
                people=rows, conflicts=conflicts, economy=economy)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('world', type=Path)
    opts = parser.parse_args()
    try:
        report = audit(opts.world.resolve(strict=True))
    except (ValueError,OSError,EOFError,KeyError) as reason:
        parser.exit(2,'Cannot verify the supplied world. '+str(reason)+'\n')
    print(json.dumps(report, indent=2, sort_keys=True))
    if report['conflicts'] or report['counts'].get('unknown-owner'):
        raise SystemExit(2)
