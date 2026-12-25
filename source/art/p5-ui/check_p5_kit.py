#!/usr/bin/env python3
"""Automated integrity & copy-redline validator for the P5 UI & Copy Kit."""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
ZH_FILE = ROOT / "p5-lang.zh_cn.json"
EN_FILE = ROOT / "p5-lang.en_us.json"
BIBLE_FILE = ROOT.parents[2] / "docs" / "dev" / "P5-COPY-BIBLE.md"

# 12 banned ChatGPT defensive-disclaimer & engineer-jargon substrings in player-facing zh_cn copy
BANNED_ZH_SUBSTRINGS = [
    "未扣除物品",
    "未扣款",
    "物品和余额未变",
    "自定义数据",
    "原有建筑随世界保留",
    "存档主人",
    "远方推演",
    "未找到可归因",
    "待核查状态",
    "上位任务占用",
    "感知来源",
    "第 12.7 节",
    "尚无亲历记录",
    "暂无待裁事项",
    "不自动派兵",
]

PLACEHOLDER_RE = re.compile(r"%(?:%|s)")
STRAY_PERCENT_RE = re.compile(r"%(?![%s])")
CJK_RE = re.compile(r"[\u4e00-\u9fff]")


def load_json(path: Path) -> dict:
    with path.open("r", encoding="utf-8") as fh:
        data = json.load(fh)
    if not isinstance(data, dict):
        raise ValueError(f"{path.name} root must be a JSON object")
    return data


def check_lang_packs() -> list[str]:
    errors: list[str] = []
    zh = load_json(ZH_FILE)
    en = load_json(EN_FILE)

    zh_keys = set(zh.keys())
    en_keys = set(en.keys())

    missing_en = sorted(zh_keys - en_keys)
    missing_zh = sorted(en_keys - zh_keys)
    if missing_en:
        errors.append(f"Missing in en_us ({len(missing_en)}): {missing_en[:8]}")
    if missing_zh:
        errors.append(f"Missing in zh_cn ({len(missing_zh)}): {missing_zh[:8]}")

    for key in sorted(zh_keys & en_keys):
        zv = zh[key]
        ev = en[key]
        if not isinstance(zv, str) or not zv.strip():
            errors.append(f"Empty zh_cn value for {key}")
            continue
        if not isinstance(ev, str) or not ev.strip():
            errors.append(f"Empty en_us value for {key}")
            continue

        if STRAY_PERCENT_RE.search(zv):
            errors.append(f"Malformed '%' in zh_cn[{key}]: {zv}")
        if STRAY_PERCENT_RE.search(ev):
            errors.append(f"Malformed '%' in en_us[{key}]: {ev}")

        zc = zv.count("%s")
        ec = ev.count("%s")
        if zc != ec:
            errors.append(f"%s count mismatch on {key}: zh={zc} vs en={ec}")

        if CJK_RE.search(ev):
            errors.append(f"Unexpected CJK character in en_us[{key}]: {ev}")

        for bad in BANNED_ZH_SUBSTRINGS:
            if bad in zv:
                errors.append(f"Banned engineer/disclaimer phrase '{bad}' in zh_cn[{key}]: {zv}")

    print(f"[OK] Checked {len(zh_keys)} zh_cn keys & {len(en_keys)} en_us keys")
    return errors


def check_assets() -> list[str]:
    errors: list[str] = []
    if not BIBLE_FILE.is_file():
        errors.append(f"Missing copy bible: {BIBLE_FILE}")

    html_files = sorted(ROOT.glob("*.html"))
    expected = {
        "index.html",
        "option-1-oak-craft.html",
        "option-2-open-air.html",
        "option-3-war-desk.html",
    }
    found = {p.name for p in html_files}
    if not expected.issubset(found):
        errors.append(f"Missing expected HTML files: {sorted(expected - found)}")

    # Verify local src/href paths in HTML files
    ref_re = re.compile(r'(?:src|href)="([^"]+)"')
    checked_refs = 0
    for hf in html_files:
        text = hf.read_text(encoding="utf-8")
        for ref in ref_re.findall(text):
            if ref.startswith(("http://", "https://", "#", "data:", "javascript:")) or "${" in ref:
                continue
            target = (hf.parent / ref).resolve()
            checked_refs += 1
            if not target.is_file():
                errors.append(f"Broken relative asset in {hf.name}: {ref} -> {target}")

    # Verify TEX + "..." assets in p5-data.js
    data_js = ROOT / "p5-data.js"
    if not data_js.is_file():
        errors.append("Missing p5-data.js")
    else:
        js_text = data_js.read_text(encoding="utf-8")
        tex_m = re.search(r'const\s+TEX\s*=\s*"([^"]+)"', js_text)
        if not tex_m:
            errors.append("Could not find TEX base path in p5-data.js")
        else:
            tex_base = tex_m.group(1)
            for fname in re.findall(r'TEX\s*\+\s*"([^"]+)"', js_text):
                target = (ROOT / tex_base / fname).resolve()
                checked_refs += 1
                if not target.is_file():
                    errors.append(f"Broken TEX asset in p5-data.js: {tex_base}{fname} -> {target}")

    print(f"[OK] Checked {len(html_files)} HTML prototypes and {checked_refs} relative asset references")
    return errors


def main() -> int:
    errors = []
    errors.extend(check_lang_packs())
    errors.extend(check_assets())
    if errors:
        print("\n[FAIL] P5 Kit validation failed:")
        for e in errors:
            print("  -", e)
        return 1
    print("[PASS] All P5 UI & Copy Kit checks passed cleanly!")
    return 0


if __name__ == "__main__":
    sys.exit(main())
