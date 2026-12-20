"""Fork the twice-opened migration case. Check one real public withdrawal
and a death. 'late' restores only pre-death entity data in a second fork.
Use --ref with the same candidate commit as history.py run, or (for late)
with a corrected candidate to compare against an already recorded death."""
import argparse, json, shutil, tempfile
from pathlib import Path
import nbtlib as nbt
from history import LAB, VERSIONS, candidate, git, launch, suite
from history_report import inventory, people, PRIVATE
from citizens import audit
from prepare_citizens import manifest, digest


def inspect(world,uid,private):
    data=world/'data'
    census=nbt.load(data/'dragonkingdoms.dat')['data']
    home,=census['Residents']
    profile,=[item for item in json.loads(census['People'].tobytes())['records'] if item['id']==uid]
    lost=int(home['Vacant'])
    assert int(home['Slot'])==120 and 'Resident' not in home and profile['health']==0
    assert lost==profile['died'] and lost>=0
    assert people(world)=={PRIVATE:private}
    buyer=nbt.load(data/'cp7-buyer.nbt')
    bag=inventory(buyer['Inventory'])
    assert bag=={'dragonkingdoms:copper_coin':84,'minecraft:bread':6,'minecraft:wheat':17}
    slip=buyer['ForgeData']['PlayerPersisted']['DragonholdDepot']
    ledger=nbt.load(data/'dragonkingdoms_frontier.dat')['data']
    assert int(slip['Id'])==int(ledger['Transferred'])==1 and not len(ledger.get('DepotHolds',[]))
    return dict(died=lost,vacant=120,profile=uid,old_body_absent=True,private_unchanged=True,
                original_bread_in_shop=30,warehouse_debit=17,distant_taken=0,remaining_wheat=0,
                player_inventory=bag,depot_receipt=1)


def main():
    args=argparse.ArgumentParser(description=__doc__)
    args.add_argument('mode',choices=['run','late'])
    args.add_argument('writer',choices=VERSIONS)
    args.add_argument('--ref',required=True)
    opts=args.parse_args()
    if not __debug__:raise SystemExit('Assertions must remain enabled')
    commit=git('rev-parse','--verify','--end-of-options',opts.ref+'^{commit}')
    jar,dev=candidate(commit)
    key=opts.writer
    case=max((LAB/'cases'/key).glob('run-*/proof.json'),key=lambda path:path.stat().st_mtime_ns).parent
    base=json.loads((case/'proof.json').read_text(encoding='utf8'))
    assert base['old']['git']==VERSIONS[key]
    upgraded=case/'upgraded/court'
    old=manifest(upgraded)
    expected=json.loads((case/'before.json').read_text(encoding='utf8'))
    uid,=audit(upgraded)['people']
    assert manifest(case/'before/court')==expected
    private=people(upgraded)[PRIVATE]
    target=Path(tempfile.mkdtemp(dir=case,prefix=opts.mode+'-'))
    print('BRANCH',target,flush=True)
    world=target/'game/court'
    qa=target/'qa'
    suite(dev,qa,True,outcomes=True)
    report=dict(git=commit,candidate_jar=digest(jar),original_jar=base['old']['sha256'])
    if opts.mode=='run':
        assert base['candidate']==commit and digest(jar)==base['p5']
        shutil.copytree(upgraded,world)
        write=launch(jar,qa,'archiveOutcome',target/'game')
        first=inspect(world,uid,private)
        revisit=launch(jar,qa,'archiveOutcomeReturn',target/'game')
        assert first==inspect(world,uid,private)
        report.update(first,readback=True)
        for rows in [write,revisit]:
            assert any(row.startswith('P5 DEATH '+uid+' ') for row in rows)
            assert any(row.startswith('P5 DEPOT near=17 distant=0 stock=0 transfer=1') for row in rows)
    else:
        normal=max(case.glob('run-*/outcome.json'),key=lambda path:path.stat().st_mtime_ns).parent
        saved=normal/'game/court'
        prior=manifest(saved)
        first=inspect(saved,uid,private)
        shutil.copytree(saved,world)
        region=audit(upgraded)['people'][uid][1].rsplit('#',1)[0]
        shutil.copyfile(upgraded/region,world/region)
        assert audit(world)['counts']=={'unknown-owner':1}
        rows=launch(jar,qa,'archiveOutcomeLate',target/'game')
        assert 'P5 LATE NoAI=1 ordinary=1 damageBeforeTick=blocked' in rows
        assert 'P5 LATE no duplicate drops, vacancy preserved' in rows
        assert first==inspect(world,uid,private) and prior==manifest(saved)
        report.update(first,late_chunk=region,old_region_sha256=old[region],deceased_census_sha256=prior['data/dragonkingdoms.dat'],
            stale_body_rejected=True,normal_ai_removed_after=1,no_ai_removed_after=1,hit_before_tick_blocked=True,
            duplicate_loot=False)
    assert manifest(upgraded)==old and manifest(case/'before/court')==expected
    (target/'outcome.json').write_bytes((json.dumps(report,sort_keys=True,indent=2)+'\n').encode())
    print('PASS',opts.mode,uid,flush=True)


if __name__=='__main__':main()
