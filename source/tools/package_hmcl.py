"""Migrate the published HMCL starter (1.3.7, 1.3.8, 1.3.9 or 1.3.10), never an installed game or user save."""
import argparse, collections, copy, hashlib, io, json, os, re, tempfile, zipfile
from pathlib import Path

SOURCES = {
    "2fffa50a83ac1326b92910d7be018d0991a90901d634cfd2efffb1d9be4f3996": "1.3.10",
    "7afee7541b85825af8006684f5af9924cf27c3176808e51857c60152bc229440": "1.3.7",
    "92af83d24149079ed602fd7e19e14eb1cc445d0f0c74de03a38b5591ce50f0f2": "1.3.8",
    "44ec4500df66f1386e7e08590e6b3c1b5c933ef2a50a235bd08db61bfe4194fe": "1.3.9",
}
SOURCE = "7afee7541b85825af8006684f5af9924cf27c3176808e51857c60152bc229440"
TARGET = "1.4.0"
SHADER = "minecraft/shaderpacks/Dragonhold_AmberTide_1.20.1.zip"
PROPS = "shaders/shaders.properties"
MANIFEST = "SHA256SUMS.txt"
NEW = "minecraft/mods/DragonholdKingdoms-" + TARGET + "-forge-1.20.1.jar"
OUTPUT = "Dragonhold-Kingdoms-" + TARGET + "-MC1.20.1-HMCL.zip"
BOOL = {"SHADOW":2,"SH_SKYLIGHT":1,"TAAU":3,"BLOOM":42,
        "DOF":3,"MOTION_BLUR":3,"FXAA":3,"COLORED_LIGHTS":7}
TITLES = {"1.3.7":"自由拓境与王国财政", "1.3.8":"长局民生与边境勘址修复",
          "1.3.9":"状态码双语守护与门禁加固", "1.3.10":"冰火兼容与生成期热修复", "1.4.0":"七国市集与行商"}
RULE = re.compile(r"^([ \t]*program\.[\w./-]+\.enabled[ \t]*=[ \t]*)([A-Z][A-Z_0-9]*)[ \t]*$")

def digest(data):
    return hashlib.sha256(data).hexdigest()

def rewired(text):
    # Shader switches are presence macros; Oculus replaces a bare enabled
    # switch on the right of "=" with numeral 1, not the literal Boolean true.
    # Keep disabled alternatives too; changing a preset must not fix a stage on.
    bodies, count = [], collections.Counter()
    for line in text.splitlines(keepends=True):
        match = RULE.match(line.rstrip("\r\n"))
        if not match or match[2] not in BOOL:
            bodies.append(line)
            continue
        name, token = match.groups()
        eol = "\r\n" if line.endswith("\r\n") else "\n"
        count[token] += 1
        bodies.append(eol.join(("#ifdef "+token,name+"true","#else",name+"false","#endif","")))
    if count != BOOL:
        raise ValueError(f"Unexpected shader stage list: {count}")
    return "".join(bodies)

def is_rewired(text):
    if RULE.search(text):
        return False
    return all(("#ifdef "+flag) in text for flag in BOOL)

def replace_shader(data):
    src, target = io.BytesIO(data), io.BytesIO()
    with zipfile.ZipFile(src) as old, zipfile.ZipFile(target, "w") as new:
        new.comment = old.comment
        if len(set(old.namelist())) != len(old.namelist()) or PROPS not in old.namelist():
            raise ValueError("Ambiguous shader properties")
        for i in old.infolist():
            b = old.read(i)
            if i.filename == PROPS:
                b = rewired(b.decode("utf-8")).encode("utf-8")
            new.writestr(copy.copy(i), b)
    return target.getvalue()

def checked(z):
    names = z.namelist()
    if len(set(names)) != len(names):
        raise ValueError("Duplicate HMCL member")
    listed = {}
    for line in z.read(MANIFEST).decode().splitlines():
        h, name = line.split("  ", 1)
        if name in listed or not re.fullmatch(r"[a-f0-9]{64}",h):
            raise ValueError("Invalid digest or duplicate checksum")
        listed[name] = h
    if set(listed) != set(names)-{MANIFEST}:
        raise ValueError("Incomplete HMCL checksum manifest")
    for name, h in listed.items():
        if digest(z.read(name)) != h:
            raise ValueError("HMCL checksum mismatch: "+name)
    return listed

def run(source, jar, out):
    version = SOURCES.get(digest(source.read_bytes()))
    if version is None:
        raise ValueError("Use an unmodified public 1.3.7, 1.3.8, 1.3.9 or 1.3.10 HMCL download; do not use your installed instance")
    old = f"minecraft/mods/DragonholdKingdoms-{version}-forge-1.20.1.jar"
    if jar.name != Path(NEW).name:
        raise ValueError("Expected the Forge 1.20.1 " + TARGET + " JAR")
    with zipfile.ZipFile(jar) as j:
        toml=j.read("META-INF/mods.toml").decode()
        if f'version="{TARGET}"' not in toml or "1.20.1" not in toml:
            raise ValueError("Incompatible mod metadata")
    out.mkdir(parents=True,exist_ok=True)
    with tempfile.TemporaryDirectory(dir=out) as temp:
        tmp=Path(temp)/OUTPUT
        with zipfile.ZipFile(source) as src, zipfile.ZipFile(tmp,"w") as dst:
            old_hashes=checked(src)
            if old not in old_hashes or NEW in old_hashes or SHADER not in old_hashes:
                raise ValueError("Public mod pack layout changed")
            lines=[]
            dst.comment=src.comment
            for i in src.infolist():
                n,info,b=i.filename,copy.copy(i),src.read(i)
                if n==MANIFEST:continue
                if n==old:info.filename=NEW;b=jar.read_bytes()
                elif n==SHADER:
                    if version=="1.3.7":
                        b=replace_shader(b)
                    else:
                        with zipfile.ZipFile(io.BytesIO(b)) as shader:
                            if not is_rewired(shader.read(PROPS).decode("utf-8")):
                                raise ValueError("Published shader is not in rewired form")
                elif n in ("modpack.json","minecraft/pack.json"):
                    doc=json.loads(b)
                    attr, previous=("version",version) if n=="modpack.json" else ("id","1.20.1-Forge-Dragonhold-"+version)
                    if doc[attr]!=previous or b.count(previous.encode())!=1:raise ValueError("Unknown profile metadata")
                    b=b.replace(previous.encode(),previous.replace(version,TARGET).encode())
                elif n=="minecraft/Dragonhold/README.txt":
                    text=b.decode()
                    if version=="1.3.7":
                        text=text.replace(version,TARGET).replace(TITLES[version],TITLES[TARGET])
                        # Keep ALL starter files and its in-game title unchanged.
                        text=text.replace("龙冠堡 · 自由拓境 "+TARGET+"」","龙冠堡 · 自由拓境 1.3.7」（沿用原厂预建存档名称，模组为 "+TARGET+"）")
                    else:
                        text=text.replace(version,TARGET).replace(TITLES[version],TITLES[TARGET])
                    if TARGET not in text or TITLES[TARGET] not in text:
                        raise ValueError("Starter notes were not updated")
                    text=text.replace("releases/tag/v"+TARGET,"releases")
                    text+="\n体验新版完整市集请创建默认主世界，预建存档保留旧城。农夫乐事需另行安装。\n"
                    text+="Create a fresh Overworld for the new market layouts. The included world keeps its old towns. Farmer's Delight is optional and installed separately.\n"
                    b=text.encode()
                dst.writestr(info,b)
                lines.append(f"{digest(b)}  {info.filename}\n")
            dst.writestr(copy.copy(src.getinfo(MANIFEST)),"".join(lines).encode())
        with zipfile.ZipFile(tmp) as z:
            current=checked(z)
            for k,h in old_hashes.items():
                if k not in (old,SHADER,"modpack.json","minecraft/pack.json","minecraft/Dragonhold/README.txt") and current.get(k)!=h:
                    raise ValueError("Unexpected change to baseline pack: "+k)
            if z.read(NEW)!=jar.read_bytes():raise ValueError("Embedded JAR differs")
        h=digest(tmp.read_bytes()); dest=out/OUTPUT
        os.replace(tmp,dest)
        (out/(OUTPUT+".sha256")).write_text(f"{h}  {OUTPUT}\n",encoding="utf8")
        print(f"{h}  {OUTPUT}")

if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("source",type=Path);p.add_argument("jar",type=Path);p.add_argument("out",type=Path)
    a=p.parse_args();run(a.source,a.jar,a.out)
