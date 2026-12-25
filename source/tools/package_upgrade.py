"""Build the same source-only migration kit for both Minecraft versions."""
from pathlib import Path
import hashlib
import zipfile

ROOT = Path(__file__).resolve().parents[1]
FILES = {
    "README.md": "../docs/guides/P5-13-HISTORY.md",
    "LICENSE": "LICENSE",
    "tools/choose_world.pyw": "tools/choose_world.pyw",
    "tools/citizens.py": "tools/citizens.py",
    "tools/prepare_citizens.py": "tools/prepare_citizens.py",
    "src/resources/realm/kingdoms/people.txt": "src/resources/realm/kingdoms/people.txt",
}


def content(rel):
    path = (ROOT / rel).resolve()
    if rel.endswith("P5-13-HISTORY.md"):
        # Players need the same instructions on both branches. The rest of
        # this file covers rebuilding one particular historical test tree.
        guide, section, _ = path.read_text("utf8").partition("## 开发复验")
        if not section:
            raise ValueError("Missing boundary between player and development notes")
        return (guide.rstrip() + "\n").encode("utf8")
    return path.read_bytes()


def package():
    path = ROOT / ".build" / "DragonholdKingdoms-1.3.10-world-upgrade.zip"
    path.parent.mkdir(exist_ok=True)
    with zipfile.ZipFile(path, "w") as kit:
        for name, rel in FILES.items():
            kit.writestr(zipfile.ZipInfo(name, (2026, 12, 20, 0, 0, 0)), content(rel),
                         compress_type=zipfile.ZIP_DEFLATED)
    with zipfile.ZipFile(path) as kit:
        for name, rel in FILES.items():
            if kit.read(name) != content(rel):
                raise ValueError("Migration kit differs from " + rel)
    print(hashlib.sha256(path.read_bytes()).hexdigest(), path.name)


if __name__ == "__main__":
    package()
