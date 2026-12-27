"""Exercise the pinned package's actual Oculus preprocessor without a GPU."""
import argparse,io,os,re,sys,tempfile,subprocess,zipfile
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2]
sys.path[:0]=[str(ROOT),str(ROOT/"tools")]
from build import CLASSPATH
import package_hmcl as pkg

def run(baseline,updated):
    version=pkg.SOURCES.get(pkg.digest(baseline.read_bytes()))
    if version is None:raise ValueError('Expected a supported official starter')
    with tempfile.TemporaryDirectory() as tmp,zipfile.ZipFile(baseline) as base,zipfile.ZipFile(updated) as new:
        root=Path(tmp); jars=[]
        with zipfile.ZipFile(io.BytesIO(base.read(pkg.SHADER))) as a,zipfile.ZipFile(io.BytesIO(new.read(pkg.SHADER))) as b:
            if a.namelist()!=b.namelist():raise ValueError('Shader members changed')
            for n in a.namelist():
                if n==pkg.BLOCKS:
                    before=a.read(n).split()
                    after=b.read(n).split()
                    swapped={b"farmersdelight:rice:half=lower":b"farmersdelight:rice",
                             b"farmersdelight:rice_panicles:half=upper":b"farmersdelight:rice_panicles"}
                    if [swapped.get(x,x) for x in before]!=after or any(after.count(key)!=1 for key in swapped.values()):
                        raise ValueError('Invalid rice mapping')
                    if pkg.rice_states(b.read(n))!=b.read(n):raise ValueError('Non-idempotent rice mapping')
                elif n!=pkg.PROPS and a.read(n)!=b.read(n):raise ValueError(n)
            original=a.read(pkg.PROPS).decode();patched=b.read(pkg.PROPS).decode()
        if version!="1.3.7":
            if original!=patched:raise ValueError('Shader properties changed')
            if not pkg.is_rewired(patched):raise ValueError('Shader is not in rewired form')
            # Derive the input switches from an already rewired starter
            # and exercise all 256 combinations in the real preprocessor.
            branches=re.compile(r"(?m)^#ifdef (\w+)\r?\n([ \t]*program\.[\w./-]+\.enabled[ \t]*=[ \t]*)true\r?\n#else\r?\n\2false\r?\n#endif(?=\r?$)")
            original=branches.sub(lambda m:m[2]+m[1] if m[1] in pkg.BOOL else m[0],original)
        if patched!=pkg.rewired(original):raise ValueError("Unspecified shader transform")
        old=root/'old';out=root/'new';keys=root/'keys'
        old.write_text(original,encoding='utf8');out.write_text(patched,encoding='utf8')
        mapped=[]
        for line in original.splitlines():
            match=pkg.RULE.match(line)
            if match and match[2] in pkg.BOOL:mapped.append(match[1].split('=')[0].strip()+' '+match[2])
        keys.write_text('\n'.join(mapped),encoding='utf8')
        oc=root/'oculus.jar';oc.write_bytes(base.read("minecraft/mods/oculus-mc1.20.1-1.8.0.jar"));jars.append(oc)
        with zipfile.ZipFile(oc) as z:
            for name in z.namelist():
                if name.startswith("META-INF/jars/") and name.endswith(".jar"):
                    p=root/Path(name).name;p.write_bytes(z.read(name));jars.append(p)
        jars.extend(CLASSPATH)
        cp=os.pathsep.join(str(p) for p in jars);jdk=Path(os.environ["JAVA_HOME"])/"bin"
        src=Path(__file__).with_name('issue22')/'ShaderFlags.java'
        env=dict(os.environ);env['CLASSPATH']=cp
        subprocess.run([jdk/'javac','--release','17','-proc:none','-d',root,src],env=env,check=True)
        env['CLASSPATH']=str(root)+os.pathsep+cp
        subprocess.run([jdk/'java','-Xmx384M','ShaderFlags',old,out,keys],cwd=root,env=env,check=True)

if __name__=="__main__":
    p=argparse.ArgumentParser();p.add_argument('baseline',type=Path);p.add_argument('updated',type=Path)
    a=p.parse_args();run(a.baseline,a.updated)
