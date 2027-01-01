"""Local Forge GameTestServer regression checks for the 1.5 charter. No installed game or user worlds."""
from pathlib import Path
import argparse, os, sys, tempfile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'tests'))
import quiet

def run_forge_checks(with_ice=False):
    quiet.QA = quiet.CACHE / 'crowns'
    quiet.QA.mkdir(parents=True, exist_ok=True)
    libs = quiet.setup()
    dev = quiet.CACHE / 'main-dev.jar'
    with tempfile.TemporaryDirectory(dir=quiet.QA) as tmp:
        out = Path(tmp)
        target = ROOT / 'tests/p5/history/TestTarget.java'
        if not target.is_file():
            target = ROOT / 'tests/TestTarget.java'
        quiet.compile_to([target], out / 'launch', libs)
        quiet.pack(out / 'launch', quiet.QA / 'tests.jar', True)
        cases = sorted(Path(__file__).with_name('crowns').glob('*.java'))
        quiet.compile_to([*cases, ROOT/'tests/forge/FixtureHost.java'], out / 'suite', [dev] + libs)
        quiet.pack(out / 'suite', quiet.QA / 'suite.jar')
        quiet.remap(quiet.QA / 'suite.jar', quiet.QA / 'suite-srg.jar', 'named', 'srg',
                    quiet.CACHE / 'official.jar', quiet.CACHE / 'forge.jar', dev)
        # Only the role fixture gets a modified test-only Mixin manifest.
        quiet.launch(False, 'crownAuthority')
        modes = [False, True] if with_ice else [False]
        for ice in modes:
            quiet.launch(ice, 'sovereignty')
            scene = quiet.QA / ('sovereignty' + ('ice' if ice else ''))
            log_text = (scene / 'Check.log').read_text(encoding='utf8', errors='replace')
            for forbidden in ('Critical problem', 'was loaded too early', 'Invalid entity rotation: NaN'):
                if forbidden in log_text:
                    raise AssertionError(f'Found forbidden log pattern {forbidden!r} in {scene / "Check.log"}')
            print(f'PASS Forge headless log audit (ice={ice}): zero Critical problem / loaded too early / NaN rotation')
        if with_ice:
            # Separate from the exact production mixin manifest above.
            # This run needs GameTestServer to recognize one integrated owner.
            quiet.launch(True, 'crownRider')

if __name__ == '__main__':
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--ice', action='store_true', help='Also run headless Forge with Ice and Fire from INST/mods')
    a = p.parse_args()
    run_forge_checks(with_ice=a.ice)
