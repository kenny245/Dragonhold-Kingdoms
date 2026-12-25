# 1.3.9｜状态码双语守护、协议对齐与门禁加固

适用：Minecraft Java 1.20.1 / Forge 47.4.23（与 1.18.2 主线 / Forge 40.3.12 同步发布）。本版不要求重建 1.3.x 世界，不改动玩法数值。

## 本版变化

| 项目 | 现在会怎样 |
|---|---|
| 物流自动调拨 | 王国仓库自动调拨常驻生效，沙盘移除仓库点列表，仓库与本地仓的守恒、锁定仓位和按需集货仍由回归覆盖。 |
| 状态码本地化 | 服务端原因/状态改为强类型 `StatusNote` 状态码 + 参数，客户端不再用裸中文 `switch` 精确匹配；中英文渲染穷举编译并新增 107 个状态码守护测试，参数化门槛/数量不再写死在键里。旧存档只有中文 `Writ.reason` / `Town.reason` 时按集中兜底表还原状态码。 |
| 协议号与文档 | `source/README.md` 中英文协议号对齐源码：拓境志 19、商铺 8、声望 7、王廷 4、对话 4、营建 5、民政 4、军务 4、大陆图志 6；`bindings.py` 新增源码-文档一致性校验，防止再次漏改。 |
| CI 门禁 | `check.yml` 增加 `pull_request`（`main`、`forge-1.20.1`、`dev/*`）与 `push` 到 `main`，保留 `dev/1.3.8-*` 并增加 `dev/1.3.9-*`；按分支/PR 并发取消过期任务，PR 只读 `contents: read` 且不上传产物。接入本地化守护、`tests/economy.py`、`tests/rules.py` 等纯 JVM 检查。 |
| Mixin 必选/可选拆分 | 5 个原版类硬依赖 Mixin 留在 `dragonkingdoms.mixins.json`（`required: true`、`defaultRequire: 1`）；冰火传说兼容的 `SurfaceSpacing` 拆到 `dragonkingdoms.compat.mixins.json`（`required: false`、`defaultRequire: 0`），由 `CompatMixinPlugin` 按目标类是否存在决定加载，未装 Ice and Fire 时不刷告警。`build.py` 与 `tests/quiet.py` 已同步。 |
| 协作模板 | 新增 `CONTRIBUTING.md` 与 `.github/ISSUE_TEMPLATE/`（Bug 反馈、功能建议）。 |

## 兼容性

- 拓境志协议由 18 升至 **19**：`Expanse` 快照的 `Writ` / `Town` 新增可选状态码与参数；客户端与服务端必须同版本。
- 声望通道由 6 升至 **7**：`Reputation.Row` 改为发送状态码枚举与结构化备注，不再发送中文 `rank` / `recent` / `thanks` 文本。
- 其余通道与账本版本不变：拓境账本 24、司法账本 2、商业账本 7，私人交接账本读写第 2 版并兼容第 1 版。
- 1.3.8 旧存档可正常读取：缺失 `reasonCode` 或参数时由 `StatusNote.fromLegacyWritReason` / `fromLegacyFreezeReason` 兜底，`Writ.valid` 与 `Town` 校验保持兼容。
- 1.20.1 适配版已同步本次全部修复，界面层改用 1.20.1 的 `GuiGraphics` 签名；构建产物为 `DragonholdKingdoms-1.3.9-forge-1.20.1.jar`，整合包为 `Dragonhold-Kingdoms-1.3.9-MC1.20.1-HMCL.zip`。
- 两版协议号、账本版本与存档格式一致，可互相同步 1.3.9 的修复说明。

## 复核入口（在 `source/` 下，Java 17）

```sh
python -B tests/p5/bindings.py
python -B tests/p5/localization.py
python -B tests/p5/cities.py
python -B build.py
python -B tests/p5/expansion.py
python -B tests/p5/people.py
python -B tests/p5/supply.py
python -B tests/economy.py
python -B tests/rules.py
python -B tests/links.py
```

## 安装或回退

退出游戏/停服，备份整个世界、配置及旧模组，再在客户端和服务端替换同一 Minecraft 版本的 JAR。1.3.x 之间不需要运行旧转档器。回退时同时还原备份的整个世界和旧 JAR。
