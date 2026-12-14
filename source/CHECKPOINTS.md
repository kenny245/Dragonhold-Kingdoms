# Dragonhold Kingdoms · 源码检查点 / Source checkpoints

每个标签对应一个可独立构建的源码快照。以对应标签的 `source` 目录和 [说明](README.md) 为准。原版发行附件仍可在 [Releases](https://github.com/kenny245/Dragonhold-Kingdoms/releases) 取得。

Each tag identifies a complete snapshot. Build in the matching checkout's `source` folder. For a historical comparison, keep each JAR in a separate test directory. Do not install multiple versions together.

## CP0 · v1.2.1-cp0

- **基线**　与 [1.2.1 正式版](https://github.com/kenny245/Dragonhold-Kingdoms/releases/tag/v1.2.1) 的游戏源码、资源和产物一致。锁定客户端、库、补丁、映射与工具版本。未改动玩法、存档或网络格式。
- **文件**　`DragonholdKingdoms-1.2.1-forge-1.18.2.jar`，23,772,602 字节。
- **SHA-256**　`285f842acc32e5bce0561075bb5dc1ec72f393321dd79bd1d50d11ede6fc2ce6`
- **验证**　全新目录、全新构建缓存、单独的游戏依赖目录。74 个本地输入散列一致。96 个类的 12,245 个链接无缺失。独立规则断言 81 + 264,531 项通过，20,000 轮中的 426 次存读与连续推演一致。Forge 服务端无头验证为基础 388 + 415 项，冰火联动 396 + 421 项。未运行图形客户端。
- **已知边界**　此标签保留原有行为，包括异常账本及同刻死亡的待修问题。它是比较起点。

The reference build reproduces the published v1.2.1 JAR byte for byte from a clean directory. Game code and resource bytes are unchanged. This snapshot preserves the known failure cases for comparison. Checks cover isolated simulation, link verification and headless Forge with and without the optional mods. Client visuals were not retested.
