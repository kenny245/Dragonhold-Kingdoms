"""Migrate the published HMCL starter (1.3.7, 1.3.8, 1.3.9 or 1.3.10), never an installed game or user save."""
import argparse, collections, copy, gzip, hashlib, io, json, os, re, tempfile, zipfile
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

WORLD = "minecraft/saves/Northwind_Seven_140/"
BASE_WORLD = "minecraft/saves/Northwind_Seven_137/"
LAYOUT = "data/dragonkingdoms_continent/plan.dat"
TITLE = "龙冠堡 · 七国市集 1.4.0"
OLD_WYVERNS = "minecraft/mods/TriuneWyverns-MC-2.0.0-forge-1.20.1.jar"
WYVERNS = "minecraft/mods/TriuneWyverns-MC-2.1.0-forge-1.20.1.jar"
DELIGHT = "minecraft/mods/FarmersDelight-1.20.1-1.3.4.jar"
NOTICE = "minecraft/Dragonhold/LICENSE-FarmersDelight.txt"
EXTRA = {
    WYVERNS: "ce26110cc6e7ab236ab14289e20136c25f9fee2075b748b51b01712b319db255",
    DELIGHT: "34f03eb671ea1ca579b00c98e4541404cb96d1a292014aed9cc5eb45ad8afbce",
    NOTICE: "840e5e14746c96a1e5501c2c1a0c085e48add1cdccbd299a6c2b713e0c3d3b2a",
}

def starter(src, rel):
    """Only the pinned blank starter: never operate on a directory or a played world."""
    import nbtlib as nbt
    raw = gzip.decompress(src.read(BASE_WORLD + rel))
    root = nbt.File.parse(io.BytesIO(raw))
    if rel == "level.dat":
        if root["Data"]["LevelName"] != "龙冠堡 · 自由拓境 1.3.7":
            raise ValueError("Unexpected starter title")
        root["Data"]["LevelName"] = nbt.String(TITLE)
    elif rel == LAYOUT:
        # Each record is house, type, x, y, z, rotation, variant (Continent.open).
        # The public starter contains only the capital area. Never upgrade a
        # district if even one of its surrounding region files is present.
        rows = root["Sites"].copy()
        if len(rows) != 31*7 or root["Format"] != 2:
            raise ValueError("Unexpected Northwind plan")
        pending = {(h,t) for h in range(1,8) for t in (1,2)}
        for i in range(0,len(rows),7):
            h,t,x,_,z,_,variant = map(int,rows[i:i+7])
            if (h,t) not in pending:
                continue
            if variant != 1 or not int(root["Districts"]) & (1 << (3*h+t)):
                raise ValueError("Unexpected starter district")
            for a in range((x-128)//512,(x+128)//512+1):
                for b in range((z-128)//512,(z+128)//512+1):
                    if BASE_WORLD + f"region/r.{a}.{b}.mca" in src.namelist():
                        raise ValueError("Already generated district")
            rows[i+6] = 2
            pending.remove((h,t))
        if pending:
            raise ValueError("Incomplete starter map")
        root["Sites"] = rows
    else:
        raise ValueError(rel)
    stream = io.BytesIO()
    root.write(stream)
    return gzip.compress(stream.getvalue(),mtime=0)

def notes(raw,version):
    text = raw.decode().replace(version,TARGET).replace(TITLES[version],TITLES[TARGET])
    intro, tail = text.split("新建同种子世界",1)
    intro = intro.split("进入单人游戏",1)[0]
    text = (intro + "进入单人游戏，选择「" + TITLE + "」。\n"
            "七国的七座村庄和七座前哨使用新市集。午间去井边和摊位找人，右击交易，按 T 转交谈。\n"
            "整合包内含农夫乐事 1.3.4 和三相飞龙方块版 2.1.0。\n新建同种子世界" + tail)
    text = text.replace("single-player world instead of creating a new one.",
                        "world with the castle and 14 new market districts. Farmer's Delight is included.")
    text = text.replace("v"+TARGET+"-forge-1.20.1/source","v"+TARGET+"/source")
    text = text.replace("三相飞龙方块版 2.0.0","三相飞龙方块版 2.1.0")
    text = text.replace("Dragonhold Amber Tide /",
                        "https://github.com/kenny245/Triune-Wyverns/releases/tag/v2.1.0\n"
                        "Farmer's Delight / 农夫乐事 1.3.4 · vectorwing · MIT · LICENSE-FarmersDelight.txt\n"
                        "https://modrinth.com/mod/farmers-delight/version/SiIpcZzM\n"
                        "https://github.com/vectorwing/FarmersDelight/tree/1.20\n"
                        "Dragonhold Amber Tide /")
    if any(s not in text for s in (TITLES[TARGET],TITLE,"LICENSE-FarmersDelight.txt","三相飞龙方块版 2.1.0")):
        raise ValueError("Unsupported starter notes")
    return text.encode()

def run(source, jar, out, delight, wyverns):
    extras = {DELIGHT:delight.read_bytes(), WYVERNS:wyverns.read_bytes(),
              NOTICE:Path(__file__).with_name("LICENSE-FarmersDelight.txt").read_bytes()}
    if {k:digest(v) for k,v in extras.items()} != EXTRA:
        raise ValueError("Expected the pinned Farmer's Delight, MIT notice and Triune Wyverns MC binaries")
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
            if not {old, OLD_WYVERNS, SHADER, BASE_WORLD+LAYOUT, BASE_WORLD+"level.dat"} <= old_hashes.keys():
                raise ValueError("Public mod pack layout changed")
            lines=[]
            dst.comment=src.comment
            for i in src.infolist():
                n,info,b=i.filename,copy.copy(i),src.read(i)
                if n==MANIFEST:continue
                if n==old:info.filename=NEW;b=jar.read_bytes()
                elif n==OLD_WYVERNS:info.filename=WYVERNS;b=extras[WYVERNS]
                elif n.startswith(BASE_WORLD):
                    rel=n.removeprefix(BASE_WORLD)
                    info.filename=WORLD+rel
                    if rel in (LAYOUT,"level.dat"):b=starter(src,rel)
                elif n==SHADER:
                    if version=="1.3.7":
                        b=replace_shader(b)
                    else:
                        with zipfile.ZipFile(io.BytesIO(b)) as shader:
                            if not is_rewired(shader.read(PROPS).decode("utf-8")):
                                raise ValueError("Published shader is not in rewired form")
                elif n=="minecraft/pack.json":
                    previous="1.20.1-Forge-Dragonhold-"+version
                    if json.loads(b)["id"]!=previous or b.count(previous.encode())!=1:raise ValueError("Unknown profile metadata")
                    b=b.replace(previous.encode(),previous.replace(version,TARGET).encode())
                elif n=="modpack.json":
                    doc=json.loads(b)
                    if doc["version"]!=version:raise ValueError("Unknown pack version")
                    doc.update(name="龙冠诸国 · 七国市集与行商",version=TARGET,
                               description="Minecraft 1.20.1 · Forge 47.4.23 · Java 17 · 6 GiB\n"
                               "请导入新实例，进入「"+TITLE+"」。含预建王城、14 座新版市集、农夫乐事和琥珀潮光影。\n"
                               "J 政务 · K 交谈 · 长按 V 军令 · M 地图 · I 光影\n"
                               "地图模组作者 Xaero96，组件来源与许可见 Dragonhold/README.txt。")
                    b=(json.dumps(doc,ensure_ascii=False,indent=2)+"\n").encode()
                elif n=="minecraft/Dragonhold/README.txt":
                    b=notes(b,version)
                dst.writestr(info,b)
                lines.append(f"{digest(b)}  {info.filename}\n")
            for key in (DELIGHT,NOTICE):
                dst.writestr(zipfile.ZipInfo(key,(2026,12,26,0,0,0)),extras[key],compress_type=zipfile.ZIP_DEFLATED)
                lines.append(f"{EXTRA[key]}  {key}\n")
            dst.writestr(copy.copy(src.getinfo(MANIFEST)),"".join(lines).encode())
        with zipfile.ZipFile(tmp) as z:
            current=checked(z)
            for k,h in old_hashes.items():
                if k in (old,OLD_WYVERNS,SHADER,"modpack.json","minecraft/pack.json","minecraft/Dragonhold/README.txt",
                         BASE_WORLD+LAYOUT,BASE_WORLD+"level.dat"):continue
                if current.get(k.replace(BASE_WORLD,WORLD))!=h:
                    raise ValueError("Unexpected change to baseline pack: "+k)
            if any(current.get(k)!=h for k,h in EXTRA.items()):
                raise ValueError("Missing bundled mod or notice")
            if z.read(NEW)!=jar.read_bytes():raise ValueError("Embedded JAR differs")
        h=digest(tmp.read_bytes()); dest=out/OUTPUT
        os.replace(tmp,dest)
        (out/(OUTPUT+".sha256")).write_bytes(f"{h}  {OUTPUT}\n".encode())
        print(f"{h}  {OUTPUT}")

if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("source",type=Path);p.add_argument("jar",type=Path);p.add_argument("out",type=Path)
    p.add_argument("--delight",type=Path,required=True)
    p.add_argument("--wyverns",type=Path,required=True)
    a=p.parse_args();run(a.source,a.jar,a.out,a.delight,a.wyverns)
