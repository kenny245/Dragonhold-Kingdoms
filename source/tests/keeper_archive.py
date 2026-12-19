"""Compile only a file-format check. No launcher, player profile or world is opened."""
from pathlib import Path
import os, sys, tempfile
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from quiet import compile_to,run,QA,ROOT,J17,CACHE
from build import CLASSPATH
QA.mkdir(parents=True,exist_ok=True)
deps=[CACHE/'main-dev.jar',CACHE/'forge.jar',CACHE/'official.jar',*CLASSPATH]
with tempfile.TemporaryDirectory(dir=QA) as tmp:
    out=Path(tmp)
    compile_to([ROOT/'tests/KeeperArchive.java'],out,deps)
    run([J17,'-Djava.awt.headless=true','-Dfile.encoding=UTF-8','-XX:ActiveProcessorCount=2','-Xmx192m','-cp',
         os.pathsep.join(map(str,[out,*deps])),'realm.kingdoms.KeeperArchive',tmp])
