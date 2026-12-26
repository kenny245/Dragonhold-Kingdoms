"""Pure CP4 rule checks. No Minecraft world, registry or native client required."""
import os,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from quiet import compile_to,QA,ROOT,J17,run,CLASSPATH
gson=next(p for p in CLASSPATH if p.name.startswith('gson-'))

QA.mkdir(exist_ok=True,parents=True)
source=ROOT/'src/java/realm/kingdoms'
models=('Wallet','Goods','MarketGoods','TradeNetwork','Stockroom','Guild','LandGrid')
cases=sorted((ROOT/'tests/economy').glob('*Checks.java'))
out=QA/'economy'
compile_to([source/(name+'.java') for name in models]+cases,out,[gson])
for case in cases:
    run([J17,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx300M','-cp',
         os.pathsep.join(map(str,[out,gson,ROOT/'src/resources'])),'realm.kingdoms.'+case.stem])
