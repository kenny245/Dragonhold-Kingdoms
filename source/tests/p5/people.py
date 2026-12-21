"""Compile the domain checks without Forge or a game world."""
from pathlib import Path
import sys, os
root = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(root / 'tests'))
from quiet import QA, CLASSPATH, compile_to, run, J17
QA.mkdir(exist_ok=True, parents=True)
gson = next(p for p in CLASSPATH if p.name.startswith('gson-'))
src = root / 'src/java/realm/kingdoms'
out = QA / 'p5-person'
tests = [Path(__file__).with_name(f) for f in ['PeopleChecks.java','BodyChecks.java','PopulationScale.java','EconomyChecks.java']]
compile_to([src/'People.java',src/'Cooperative.java', src/'Body.java', src/'Temper.java',src/'Memories.java', *tests], out, [gson])
for test in tests:
    run([J17,'-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx384M',
         '-cp',os.pathsep.join(map(str,(out,gson))),'realm.kingdoms.'+test.stem]+
         ([os.environ["DRAGONHOLD_REPLAYS"]] if test.stem=="EconomyChecks" and "DRAGONHOLD_REPLAYS" in os.environ else []))
