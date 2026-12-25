"""Check the exact upstream notice and each byte of the published release set."""
import hashlib
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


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
                if "modpack.json" not in contents or "SHA256SUMS.txt" not in contents:
                    raise ValueError("Invalid HMCL pack layout: " + name)
            elif archive.read(notice) != license_text:
                raise ValueError("Changed licence text: " + name)
            if jar:
                if b'license="MITNC-1.0"' not in archive.read("META-INF/mods.toml"):
                    raise ValueError("Wrong Forge metadata: " + name)
                if any(s.endswith(("Visit.class","ForgeCheck.class","EvidenceEncoder.class")) and "$" not in s for s in contents):
                    raise ValueError("Contains a test entry point: " + name)
            print(name, expected, "OK" if hmcl else "notice OK")
    if sum(s.endswith(".jar") for s in names) != 2 or sum(s.endswith("world-upgrade.zip") for s in names) != 1:
        raise ValueError("Expected two mod files and a shared world upgrade kit")


if __name__ == "__main__":
    verify(Path(sys.argv[1]))
