"""Compile only the deterministic P5 production and treasury tests."""
from pathlib import Path
import os, sys
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from quiet import QA, ROOT, CLASSPATH, J17, compile_to, run

QA.mkdir(parents=True,exist_ok=True)
out=QA/'supply'
src=ROOT/'src/java/realm/kingdoms'
models=('Justice Crown Survey Fiscal TownWork LandGrid AtlasFrames Geography Convoys Outworks Expanse Army Expedition Warehouse Outfarm Mandate Peerage '
        'StatusNote Manors Accounts Decree Writ Development Petition Service Succession Annals Diplomacy Wallet Goods MarketGoods Stockroom Guild PlotSearch PublicDock Stewardship CourtPost People Body Temper Memories Cooperative')
gson=next(p for p in CLASSPATH if p.name.startswith('gson-'))
cases=[ROOT/'tests/p5'/(name+'Checks.java') for name in ['Supply','Stores','Shop','Outfarm','Kingdom']]
compile_to([src/(x+'.java') for x in models.split()]+cases,out,[gson])
for case in cases:
    run([J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx240M',
         '-cp',os.pathsep.join(map(str,[out,ROOT/'src/resources',gson])),'realm.kingdoms.'+case.stem]+
         ([os.environ["DRAGONHOLD_REPLAYS"]] if case.stem=="KingdomChecks" and "DRAGONHOLD_REPLAYS" in os.environ else []))
