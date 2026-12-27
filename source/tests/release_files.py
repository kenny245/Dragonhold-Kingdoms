"""Check the exact upstream notice and each byte of the published release set."""
import hashlib
import json
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT / "source/tools"))
import package_hmcl as pkg


def check_pack(archive, folder, expected):
    members = pkg.checked(archive)
    if json.loads(archive.read("modpack.json"))["version"] != pkg.TARGET:
        raise ValueError("Incorrect HMCL version")
    if json.loads(archive.read("minecraft/pack.json"))["id"] != "1.20.1-Forge-Dragonhold-"+pkg.TARGET:
        raise ValueError("Incorrect Forge profile")
    if archive.read(pkg.NEW) != (folder / Path(pkg.NEW).name).read_bytes():
        raise ValueError("Standalone and HMCL JARs differ")
    for name, digest in pkg.EXTRA.items():
        if members.get(name) != digest:
            raise ValueError("Wrong bundled component: " + name)
    for key in (pkg.NEW, pkg.DELIGHT, pkg.WYVERNS):
        prefix = key.rsplit("/",1)[0] + "/" + Path(key).name.split("-")[0] + "-"
        if [n for n in members if n.startswith(prefix)] != [key]:
            raise ValueError("Unexpected mod version: " + key)
    if [n for n in members if n.endswith("/level.dat")] != [pkg.WORLD+"level.dat"]:
        raise ValueError("Expected exactly one public starter")
    if len([n for n in members if n.startswith("minecraft/mods/") and n.endswith(".jar")])!=13:
        raise ValueError("Expected exactly 13 bundled mods")
    guide=archive.read("minecraft/Dragonhold/README.txt").decode("utf8")
    if pkg.TITLE not in guide or "skip coronation" not in guide or "新建" not in guide:
        raise ValueError("Missing distinct new-world and castle instructions")
    if archive.read("minecraft/Dragonhold/LICENSE-Dragonhold.txt")!=(ROOT/"LICENSE").read_bytes():
        raise ValueError("Incorrect bundled project notice")
    if (folder / (pkg.OUTPUT+".sha256")).read_text("utf8") != f"{expected}  {pkg.OUTPUT}\n":
        raise ValueError("Incorrect HMCL sidecar checksum")


def verify(folder):
    license_text = (ROOT / "LICENSE").read_bytes()
    if (ROOT / "source/LICENSE").read_bytes() != license_text or not license_text.startswith(
        b"MIT + NO CLAUDE License (MITNC-1.0)\nSPDX-License-Identifier: LicenseRef-MITNC-1.0\n"
    ):
        raise ValueError("Incorrect project notice")
    manifest = (ROOT / "SHA256SUMS").read_text("utf8")
    if (folder / "SHA256SUMS").read_text("utf8") != manifest:
        raise ValueError("Text of local and release checksums differs")
    names = set()
    for record in manifest.splitlines():
        expected, name = record.split("  ", 1)
        if name != Path(name).name or name in names:
            raise ValueError("Not a unique asset name")
        names.add(name)
        asset = folder / name
        if hashlib.sha256(asset.read_bytes()).hexdigest() != expected:
            raise ValueError("Wrong release artifact: " + name)
        with zipfile.ZipFile(asset) as archive:
            jar = name.endswith(".jar")
            hmcl = name.endswith("-HMCL.zip")
            notice = "META-INF/LICENSE" if jar else "LICENSE"
            contents = archive.namelist()
            if archive.testzip() or len(contents) != len(set(contents)):
                raise ValueError("Invalid archive: " + name)
            if hmcl:
                check_pack(archive,folder,expected)
            elif archive.read(notice) != license_text:
                raise ValueError("Changed licence text: " + name)
            if jar:
                toml = archive.read("META-INF/mods.toml")
                if b'license="MITNC-1.0"' not in toml or f'version="{pkg.TARGET}"'.encode() not in toml:
                    raise ValueError("Wrong Forge metadata: " + name)
                if any(s.endswith(("Visit.class","ForgeCheck.class","EvidenceEncoder.class")) and "$" not in s for s in contents):
                    raise ValueError("Contains a test entry point: " + name)
            print(name, expected, "OK" if hmcl else "notice OK")
    if names != {Path(pkg.NEW).name, pkg.OUTPUT, f"DragonholdKingdoms-{pkg.TARGET}-world-upgrade.zip"}:
        raise ValueError("Expected the Forge 1.20.1 mod, HMCL starter and migration kit")


if __name__ == "__main__":
    verify(Path(sys.argv[1]))
