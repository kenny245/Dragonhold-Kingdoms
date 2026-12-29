"""Migrate the published HMCL starter (1.3.7–1.5.1), never an installed game or user save."""
import argparse, collections, copy, gzip, hashlib, io, json, os, re, tempfile, zipfile
from pathlib import Path

SOURCES = {
    "0c6b046c9d9ebd7b91d0d06782d92f6b199add95571b7c363172afe41c405539": "1.5.1",
    "4dca31f4e2aaf87f0d58b09efba33f885d75b5989c670e07b50fa920f0b6f8de": "1.5.0",
    "b661ad47e47c2e34fa6fc53b2764a11b25823a8718bab60d9a267fbfcb1a0408": "1.4.0",
    "2fffa50a83ac1326b92910d7be018d0991a90901d634cfd2efffb1d9be4f3996": "1.3.10",
    "7afee7541b85825af8006684f5af9924cf27c3176808e51857c60152bc229440": "1.3.7",
    "92af83d24149079ed602fd7e19e14eb1cc445d0f0c74de03a38b5591ce50f0f2": "1.3.8",
    "44ec4500df66f1386e7e08590e6b3c1b5c933ef2a50a235bd08db61bfe4194fe": "1.3.9",
}
SOURCE = "7afee7541b85825af8006684f5af9924cf27c3176808e51857c60152bc229440"
TARGET = "1.6.0"
SHADER = "minecraft/shaderpacks/Dragonhold_AmberTide_1.20.1.zip"
PROPS = "shaders/shaders.properties"
MANIFEST = "SHA256SUMS.txt"
NEW = "minecraft/mods/DragonholdKingdoms-" + TARGET + "-forge-1.20.1.jar"
OUTPUT = "Dragonhold-Kingdoms-" + TARGET + "-MC1.20.1-HMCL.zip"
BOOL = {"SHADOW":2,"SH_SKYLIGHT":1,"TAAU":3,"BLOOM":42,
        "DOF":3,"MOTION_BLUR":3,"FXAA":3,"COLORED_LIGHTS":7}
TITLES = {"1.3.7":"自由拓境与王国财政", "1.3.8":"长局民生与边境勘址修复",
          "1.3.9":"状态码双语守护与门禁加固", "1.3.10":"冰火兼容与生成期热修复", "1.4.0":"七国市集与行商", "1.5.0":"王旗与龙骑", "1.5.1":"初入王国", "1.6.0":"治国有道"}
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

BLOCKS = "shaders/block.properties"

def rice_states(data):
    # Farmer's Delight uses distinct block ids for stalk and panicles.
    for ref in (b"farmersdelight:rice:half=lower", b"farmersdelight:rice_panicles:half=upper"):
        item=ref.split(b":half=")[0]
        found=re.findall(rb"(?<!\S)"+re.escape(item)+rb"(?=[:\s]|$)\S*",data)
        if found==[item]:
            continue
        if found!=[ref]:
            raise ValueError("Unexpected rice block mapping")
        data=data.replace(ref,item)
    return data

def replace_shader(data):
    src, target = io.BytesIO(data), io.BytesIO()
    with zipfile.ZipFile(src) as old, zipfile.ZipFile(target, "w") as new:
        new.comment = old.comment
        if len(set(old.namelist())) != len(old.namelist()) or not {PROPS,BLOCKS}<=set(old.namelist()):
            raise ValueError("Ambiguous shader properties")
        for i in old.infolist():
            b = old.read(i)
            if i.filename == PROPS and not is_rewired(b.decode("utf-8")):
                b = rewired(b.decode("utf-8")).encode("utf-8")
            if i.filename == BLOCKS:
                b = rice_states(b)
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

WORLD = "minecraft/saves/Northwind_Seven_160/"
FIRST_WORLD = "minecraft/saves/Northwind_Seven_151/"
CROWN_WORLD = "minecraft/saves/Northwind_Seven_150/"
MARKET_WORLD = "minecraft/saves/Northwind_Seven_140/"
BASE_WORLD = "minecraft/saves/Northwind_Seven_137/"
LAYOUT = "data/dragonkingdoms_continent/plan.dat"
MARKET_STARTERS = {"1.4.0":MARKET_WORLD, "1.5.0":CROWN_WORLD, "1.5.1":FIRST_WORLD}
TITLE = "龙冠堡 · " + TITLES[TARGET] + " " + TARGET
OLD_WYVERNS = "minecraft/mods/TriuneWyverns-MC-2.0.0-forge-1.20.1.jar"
WYVERNS = "minecraft/mods/TriuneWyverns-MC-2.1.0-forge-1.20.1.jar"
DELIGHT = "minecraft/mods/FarmersDelight-1.20.1-1.3.4.jar"
NOTICE = "minecraft/Dragonhold/LICENSE-FarmersDelight.txt"
EXTRA = {
    WYVERNS: "ce26110cc6e7ab236ab14289e20136c25f9fee2075b748b51b01712b319db255",
    DELIGHT: "34f03eb671ea1ca579b00c98e4541404cb96d1a292014aed9cc5eb45ad8afbce",
    NOTICE: "840e5e14746c96a1e5501c2c1a0c085e48add1cdccbd299a6c2b713e0c3d3b2a",
}

def starter(src, world, rel):
    """Only the pinned blank starter: never operate on a directory or a played world."""
    import nbtlib as nbt
    raw = gzip.decompress(src.read(world + rel))
    root = nbt.File.parse(io.BytesIO(raw))
    if rel == "level.dat":
        expected = {FIRST_WORLD:"龙冠堡 · 初入王国 1.5.1", CROWN_WORLD:"龙冠堡 · 王旗与龙骑 1.5.0", MARKET_WORLD:"龙冠堡 · 七国市集 1.4.0",
                    BASE_WORLD:"龙冠堡 · 自由拓境 1.3.7"}[world]
        if root["Data"]["LevelName"] != expected:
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
            if variant != (2 if world in MARKET_STARTERS.values() else 1) or not int(root["Districts"]) & (1 << (3*h+t)):
                raise ValueError("Unexpected starter district")
            for a in range((x-128)//512,(x+128)//512+1):
                for b in range((z-128)//512,(z+128)//512+1):
                    if world + f"region/r.{a}.{b}.mca" in src.namelist():
                        raise ValueError("Already generated district")
            rows[i+6] = 2
            pending.remove((h,t))
        if pending:
            raise ValueError("Incomplete starter map")
        if world in MARKET_STARTERS.values():
            return src.read(world + rel)  # Its 14 signed market layouts are already correct.
        root["Sites"] = rows
    else:
        raise ValueError(rel)
    stream = io.BytesIO()
    root.write(stream)
    return gzip.compress(stream.getvalue(),mtime=0)

def notes(raw,version):
    # Keep all upstream notices and credits from the verified public package.
    tail = raw.decode().split("This player-made pack",1)[1]
    for prefix in ("Dragonhold Kingdoms ","https://github.com/kenny245/Dragonhold-Kingdoms/tree/v"):
        tail=tail.replace(prefix+version,prefix+TARGET)
    text = f"""龙冠诸国 {TARGET}　{TITLES[TARGET]}
Dragonhold Kingdoms | Minecraft Java 1.20.1 | Forge 47.4.23

把完整 ZIP 拖入 HMCL，以新实例名安装。首次安装需要联网补齐游戏与 Forge。
推荐 64 位 Java 17，分配 6 GiB 内存。

开局选国　单人游戏中创建新的默认主世界，开启生成结构。选择国度、政体与龙蛋后登基。
预建王城　选择「{TITLE}」。地图保留王城、原住民和 14 座市集，沿用原有王国，不会重新选国或补发龙蛋。
新建同种子世界不会带入预建王城。预建地图为生存模式，死亡不掉落默认关闭。
按 J 看要务和实收，在「交代国事」中签发托管。签工程前可查看本次用料对下一支开拓队的影响。
按 Shift + J 打开图志，图志内按 N 切换疆域，军事页按 H 查看军种，长按 V 下令。
图志内按 C 找附近商铺。金框标出入口，绿框标出柜台。右击店主交易，T 转交谈，K 当面交谈。M 世界地图，I 开关光影。
升级 1.20.1 旧档请先退出游戏或停服，备份整个世界、原模组和配置，再同步更换两端的龙冠 JAR。
请勿将预建地图覆盖到已有存档。回退时恢复整份备份。
https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v{TARGET}

First launch
Import the ZIP as a new HMCL instance. Use Java 17 and allocate 6 GiB.
Create a default Overworld with structures enabled for coronation and a starting egg.
Open the included castle world for its original kingdom, residents and 14 markets.
The castle map and existing saves skip coronation and receive no new starter items.
Press J to review deliveries, delegate public works and check how a project affects your next expedition.
Shift + J opens the atlas. Press N in the atlas, H in Military or hold V for orders.
C in the atlas finds a nearby counter. K starts a conversation. M opens the map and I toggles shaders.
Back up the entire world, mods and configuration before upgrading. Update both sides together.
To roll back, restore the complete backup. Do not open a new ledger in an older version.
This player-made pack""" + tail
    text = text.replace("v"+TARGET+"-forge-1.20.1/source","v"+TARGET+"/source")
    text = text.replace("三相飞龙方块版 2.0.0","三相飞龙方块版 2.1.0")
    if version not in MARKET_STARTERS:
        text = text.replace("Dragonhold Amber Tide /",
                            "https://github.com/kenny245/Triune-Wyverns/releases/tag/v2.1.0\n"
                            "Farmer's Delight / 农夫乐事 1.3.4 · vectorwing · MIT · LICENSE-FarmersDelight.txt\n"
                            "https://modrinth.com/mod/farmers-delight/version/SiIpcZzM\n"
                            "https://github.com/vectorwing/FarmersDelight/tree/1.20\n"
                            "Dragonhold Amber Tide /")
    if any(s not in text for s in (TITLES[TARGET],TITLE,"LICENSE-FarmersDelight.txt","三相飞龙方块版 2.1.0")):
        raise ValueError("Unsupported starter notes")
    return text.encode()

def run(source, jar, out, delight=None, wyverns=None):
    version = SOURCES.get(digest(source.read_bytes()))
    if version is None:
        raise ValueError("Use a pinned public HMCL download (1.3.7 through 1.5.1), never your installed instance")
    modern = version in MARKET_STARTERS
    world = MARKET_STARTERS.get(version, BASE_WORLD)
    if modern:
        if delight or wyverns:
            raise ValueError("This starter already contains the signed optional components")
        with zipfile.ZipFile(source) as z:
            extras = {name:z.read(name) for name in EXTRA}
    else:
        if not delight or not wyverns:
            raise ValueError("Earlier packs require --delight and --wyverns")
        extras = {DELIGHT:delight.read_bytes(), WYVERNS:wyverns.read_bytes(),
                  NOTICE:Path(__file__).with_name("LICENSE-FarmersDelight.txt").read_bytes()}
    if {k:digest(v) for k,v in extras.items()} != EXTRA:
        raise ValueError("Expected the pinned Farmer's Delight, MIT notice and Triune Wyverns MC binaries")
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
            if not {old, WYVERNS if modern else OLD_WYVERNS, SHADER, world+LAYOUT, world+"level.dat"} <= old_hashes.keys():
                raise ValueError("Public mod pack layout changed")
            lines=[]
            dst.comment=src.comment
            for i in src.infolist():
                n,info,b=i.filename,copy.copy(i),src.read(i)
                if n==MANIFEST:continue
                if n==old:info.filename=NEW;b=jar.read_bytes()
                elif n==OLD_WYVERNS:info.filename=WYVERNS;b=extras[WYVERNS]
                elif n.startswith(world):
                    rel=n.removeprefix(world)
                    info.filename=WORLD+rel
                    if rel in (LAYOUT,"level.dat"):b=starter(src,world,rel)
                elif n==SHADER:
                    b=replace_shader(b)
                    with zipfile.ZipFile(io.BytesIO(b)) as shader:
                        if not is_rewired(shader.read(PROPS).decode("utf-8")):
                            raise ValueError("Shader flags not in rewired form")
                elif n=="minecraft/pack.json":
                    previous="1.20.1-Forge-Dragonhold-"+version
                    if json.loads(b)["id"]!=previous or b.count(previous.encode())!=1:raise ValueError("Unknown profile metadata")
                    b=b.replace(previous.encode(),previous.replace(version,TARGET).encode())
                elif n=="modpack.json":
                    doc=json.loads(b)
                    if doc["version"]!=version:raise ValueError("Unknown pack version")
                    doc.update(name="龙冠诸国 · "+TITLES[TARGET],version=TARGET,
                               description="Minecraft 1.20.1 · Forge 47.4.23 · Java 17 · 6 GiB\n"
                               "导入新实例。新建默认世界可选国、政体与龙蛋。预建「"+TITLE+"」沿用原有王国，保留 14 座市集。\n"
                               "J 总览与托管 · Shift + J 图志 · C 找商铺（图志内） · K 交谈 · 长按 V 军令\n"
                               "地图模组作者 Xaero96，组件来源与许可见 Dragonhold/README.txt。")
                    b=(json.dumps(doc,ensure_ascii=False,indent=2)+"\n").encode()
                elif n=="minecraft/Dragonhold/README.txt":
                    b=notes(b,version)
                dst.writestr(info,b)
                lines.append(f"{digest(b)}  {info.filename}\n")
            for key in (() if modern else (DELIGHT,NOTICE)):
                dst.writestr(zipfile.ZipInfo(key,(2026,12,26,0,0,0)),extras[key],compress_type=zipfile.ZIP_DEFLATED)
                lines.append(f"{EXTRA[key]}  {key}\n")
            dst.writestr(copy.copy(src.getinfo(MANIFEST)),"".join(lines).encode())
        with zipfile.ZipFile(tmp) as z:
            current=checked(z)
            for k,h in old_hashes.items():
                if k in (old,OLD_WYVERNS,SHADER,"modpack.json","minecraft/pack.json","minecraft/Dragonhold/README.txt",
                         world+LAYOUT,world+"level.dat"):continue
                if current.get(k.replace(world,WORLD))!=h:
                    raise ValueError("Unexpected change to baseline pack: "+k)
            if modern and current[WORLD+LAYOUT] != old_hashes[world+LAYOUT]:
                raise ValueError("Do not rewrite an existing market layout")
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
    p.add_argument("--delight",type=Path)
    p.add_argument("--wyverns",type=Path)
    a=p.parse_args();run(a.source,a.jar,a.out,a.delight,a.wyverns)
