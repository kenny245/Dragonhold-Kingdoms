# 参与贡献 · Contributing to Dragonhold Kingdoms

感谢你帮助《龙冠诸国》保持稳定。请先阅读 `README.md` 与 `source/README.md`，了解当前版本、构建入口和兼容性约束。

Thanks for helping Dragonhold Kingdoms stay stable. Read `README.md` and `source/README.md` first for the current release, build entry points and compatibility rules.

## 分支与提交 / Branches and commits

- `main`：Forge 1.18.2 主线，发布 tag 为 `v1.3.x`。
- `forge-1.20.1`：Forge 1.20.1 适配分支；修复请同时说明是否需要同步到该分支。
- 功能与修复从 `main`（或对应适配分支）切出 `fix/...`、`feat/...` 或 `dev/1.3.x-*`，通过 Pull Request 合并。
- 提交保持聚焦：一个提交只做一类改动，不夹带无关格式化，不改写已发布历史。
- `main`: Forge 1.18.2 mainline, tagged `v1.3.x`.
- `forge-1.20.1`: Forge 1.20.1 port; note in each PR whether it needs a cherry-pick there.
- Branch from `main` (or the matching port) as `fix/...`, `feat/...` or `dev/1.3.x-*`, and open a pull request.
- Keep commits focused and never rewrite published history.

## 构建 / Build

在 `source/` 目录执行。需要 JDK 17+、Python 3、本地 Minecraft/Forge 输入（路径与校验见 `source/README.md` 与 `build-inputs.json`）。

Run from `source/`. Requires JDK 17+, Python 3 and local Minecraft/Forge inputs (see `source/README.md` and `build-inputs.json`).

```powershell
$env:JAVA_HOME = '<JDK 17+ home>'
$env:MC_HOME = '<Minecraft root with libraries and versions>'
$env:DK_INSTANCE = '1.18.2-Forge-Dragonhold'
python -B build.py inputs
python -B build.py
```

## 测试 / Tests

提交前至少运行与改动相关的检查；CI 还会运行 `tests/p5/fiscal.py` 与 `tests/p5/issue22_runtime.py`。

Run the checks relevant to your change; CI also runs `tests/p5/fiscal.py` and `tests/p5/issue22_runtime.py`.

```powershell
python -B tests/p5/bindings.py       # 注册表、通道协议号与 README 一致性
python -B tests/p5/localization.py   # 状态码中英文映射与旧存档兼容守护
python -B tests/p5/cities.py
python -B tests/p5/expansion.py
python -B tests/p5/people.py
python -B tests/p5/supply.py
python -B tests/rules.py             # 无头逻辑回归（可选，耗时较长）
```

- 修改网络包或持久化字段时，请同步递增对应 `SimpleChannel` 协议号并更新 `source/README.md`；旧存档必须可读。
- 修改 `dragonkingdoms.mixins.json` / `dragonkingdoms.compat.mixins.json` 时，同步更新 `build.py` 与 `tests/quiet.py`。
- 玩家可见文案必须同时覆盖中文与英文，禁止在客户端用裸中文 `switch` 匹配服务端状态；使用 `StatusNote`。
- Bump the `SimpleChannel` protocol number and update `source/README.md` when wire formats or persisted fields change; keep old saves readable.
- Update `build.py` and `tests/quiet.py` whenever the Mixin manifests change.
- Player-facing text must cover both Chinese and English; use `StatusNote` instead of raw Chinese `switch` labels.

## 问题反馈 / Issues

使用 `.github/ISSUE_TEMPLATE/` 中的模板，附上游戏版本、Forge/模组列表、复现步骤与日志。安全问题请勿公开披露。

Use the templates in `.github/ISSUE_TEMPLATE/` and include game version, Forge/mod list, reproduction steps and logs. Do not disclose security issues publicly.
