# 龙冠堡同机采样 · Forge 1.20.1

[复验条件和解释](../../../RELEASE-1.3.md#同机路线与读回) · [测量](../TownVisit.java) · [汇总](../town_timings.py) · [实体、物资和田块读回](../town_audit.py)

* `baseline-1` 到 `baseline-3` 使用 1.2.54 和原始龙冠堡开局。`measure-1` 到 `measure-3` 使用已修正远田交接的 1.3 候选与同一起点的已迁移副本。编号为这两组内的顺序。两份实际受测 JAR 和探针的 SHA-256 见 `worlds.json`，正式版摘要见仓库根目录。
* 每个压缩文件解开后，每行一个纳秒数。`server` 是集成服务器刻，`frame` 是渲染帧之间的间隔，二者独立测量。正式采样前有两分钟预热。`timing.json` 保留采样点与偏移、每次的结果、三次中位数和保存后文件大小。
* `worlds.json` 中的 `worlds` 数组按测量顺序排列，只读回新版副本。`before_bytes` 为起始目录和各账本长度。实体数量与户籍列表的覆盖范围不同。尚未实地遇见的原住户仍可在实体区块中找到。
* 本目录不含世界、运行库或玩家文件。以下命令在 1.20.1 源码的 `source/tests/p5` 目录执行，使用 Python 标准库复算全部十二份原始数据，无需运行游戏。

```python
import gzip, json
from pathlib import Path
from town_timings import summary

root = Path("results-1.3")
report = json.loads((root / "timing.json").read_text("utf8"))
for group, runs in report["samples"].items():
    for number, run in enumerate(runs, 1):
        for part in ("server", "frame"):
            with gzip.open(root / f"{group}-{number}-{part}.ns.gz", "rt") as records:
                assert summary(list(map(int, records))) == run[part]
print("OK")
```
