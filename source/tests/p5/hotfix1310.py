"""Verification suite for 1.3.10 hotfixes (CompatMixinPlugin, Human.aimArrow, TownFeature)."""
from pathlib import Path
import argparse, os, sys, tempfile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'tests'))
import quiet

def run_jvm_checks():
    plugin_src = (ROOT / 'src/java/realm/kingdoms/mixin/CompatMixinPlugin.java').read_text(encoding='utf8')
    if 'Class.forName' in plugin_src:
        raise AssertionError('CompatMixinPlugin must not call Class.forName')
    quiet.QA.mkdir(parents=True, exist_ok=True)
    out = quiet.QA / 'hotfix1310-jvm'
    out.mkdir(parents=True, exist_ok=True)
    libs = quiet.CLASSPATH
    quiet.compile_to(
        [ROOT / 'src/java/realm/kingdoms/mixin/CompatMixinPlugin.java',
         Path(__file__).with_name('Hotfix1310Checks.java')],
        out, libs,
    )
    cp = os.pathsep.join(map(str, [out, *libs]))
    quiet.run([str(quiet.J17), '-Dfile.encoding=UTF-8', '-Djava.awt.headless=true',
               '-XX:ActiveProcessorCount=2', '-Xmx256M', '-cp', cp,
               'realm.kingdoms.mixin.Hotfix1310Checks'])

def run_forge_checks(with_ice=False):
    quiet.QA = quiet.CACHE / 'hotfix1310'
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
        quiet.compile_to([Path(__file__).with_name('hotfix1310') / 'ForgeCheck.java'], out / 'suite', [dev] + libs)
        quiet.pack(out / 'suite', quiet.QA / 'suite.jar')
        quiet.remap(quiet.QA / 'suite.jar', quiet.QA / 'suite-srg.jar', 'named', 'srg',
                    quiet.CACHE / 'official.jar', quiet.CACHE / 'forge.jar', dev)
        modes = [False, True] if with_ice else [False]
        for ice in modes:
            quiet.launch(ice, 'hotfix1310')
            scene = quiet.QA / ('hotfix1310' + ('ice' if ice else ''))
            log_text = (scene / 'Check.log').read_text(encoding='utf8', errors='replace')
            for forbidden in ('Critical problem', 'was loaded too early', 'Invalid entity rotation: NaN'):
                if forbidden in log_text:
                    raise AssertionError(f'Found forbidden log pattern {forbidden!r} in {scene / "Check.log"}')
            print(f'PASS Forge headless log audit (ice={ice}): zero Critical problem / loaded too early / NaN rotation')

if __name__ == '__main__':
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--jvm-only', action='store_true')
    p.add_argument('--ice', action='store_true', help='Also run headless Forge with Ice and Fire from INST/mods')
    a = p.parse_args()
    run_jvm_checks()
    if not a.jvm_only:
        run_forge_checks(with_ice=a.ice)
