# CP10 图形性能取样与复算

以下试验只用 [隔离图形客户端](README.md)。所有计时零点都在加载存档之后。冷到访指新世界中第一次来到该区域，不包含 JVM 启动时间。热测在视野稳定后开始。每次试验用独立进程和新建世界，保留失败记录，重跑换名。

## 三组对照

| 序列 | 用途 | 可比范围 |
|---|---|---|
| `perf_old` 与 `perf_city` | 1.2.3 和 P4 分别到日穗城与铁脊堡。当地正午取样，切到门外，再返回同处取夜景 | 同种子、同朝向、相同时间和时长。城市布局变化，比较的是同类街市。门外与返回用受控机位 |
| `perf_terrain` | 两版使用完全相同的三处世界坐标、朝向和昼间时刻 | 前两处在种子 42 的 P4 两城上方，1.2.3 同址为野地。第三处在 (16384, 174, 16384)，检查两版均无王都时的表现。结合实际截图与所在地点判断，不能直接相减当成某个函数的开销 |
| `perf_walk` | P4 日穗城南田回路。第一次进城，再走三次同一白昼路线，最后夜行一次 | 起点摆位后使用生存输入，进城、出门、返回都看逐格轨迹。初访及末次夜行各自列出，只把中间三次当热重复 |
| `gscore`、`across` | P4 受控上马后骑行，或连续两轮七国交易后重开世界 | 另开进程，两个场景分开报告。七城以 `serve` 的收据和随后 `OBS` 为准 |

旧版图形测试只用 `look`、`camera`、`profile` 和 `observe`。这些指令使用 1.2.3 已有的地点及世界接口。旧包没有 P4 的街区变体、商铺和钱币分支，本页的步行、骑马与七国序列只在 P4 运行。任何时候都不要用旧包回写新版世界。

### 同机复跑

从 `source` 工作目录执行。按 [README](README.md) 准备 P4 包与驱动，另将 SHA-256 为 `71a1011c4b2cd3ecbf28f3d5fdbbdcf026d37bb6553d986ceafdb3d7e9d035f7` 的 CP0 包 `DragonholdKingdoms-1.2.3-forge-1.18.2.jar` 放在 `.build`。用同一 Java 17、模组组合、画质和硬件。留存处理器、显卡和驱动、物理内存、运行时、电源模式与并发工作记录。同组期间避免其他试跑或构建占用资源。试验目录是临时副本，不接入个人存档。

```powershell
$env:P4_SEED='42'
$env:P4_WIDTH='1600'
$env:P4_HEIGHT='900'
$env:P4_VIEW='10'
$env:P4_SCALE='2'
$env:P4_LANG='zh_cn'
$env:P4_PEACEFUL='true'
Remove-Item Env:P4_REOPEN -ErrorAction SilentlyContinue
python -B tests/visits/visit.py compile
if ($LASTEXITCODE) { throw 'Compile the visitor before measuring' }

function Invoke-DragonholdVisit([string]$Plan, [string]$Name, [bool]$Legacy) {
    $env:P4_LEGACY=$Legacy.ToString().ToLowerInvariant()
    Copy-Item -LiteralPath "tests/visits/$Plan.txt" -Destination ".build/visits/$Name.txt"
    python -B -u tests/visits/visit.py game $Name 2>&1 |
        Set-Content -LiteralPath ".build/visits/$Name.log" -Encoding utf8
    if ($LASTEXITCODE) { throw "Inspect the isolated visit $Name" }
}
foreach ($i in 1,2,3) {
    Invoke-DragonholdVisit perf_old "old$i" $true
    Invoke-DragonholdVisit perf_city "city$i" $false
    Invoke-DragonholdVisit perf_terrain "landA$i" $true
    Invoke-DragonholdVisit perf_terrain "landB$i" $false
}
python -B tests/visits/timings.py city1 city2 city3 --baseline old1 old2 old3 --out .build/city-timing
python -B tests/visits/timings.py landB1 landB2 landB3 --baseline landA1 landA2 landA3 --out .build/land-timing
```

以下仅在 P4 运行。请将 `$jar` 指向上面测试时使用的同一份 P4 JAR。输出按名称取最新指针，完成后在覆盖指针前复算并留存结果。

```powershell
$env:P4_LEGACY='false'
python -B tests/visits/routes.py 3 capital B grain --no-jumps --packed $jar
if ($LASTEXITCODE) { throw 'Failed to prepare the grain circuit' }
Invoke-DragonholdVisit perf_walk warm_walk $false
Invoke-DragonholdVisit gscore mounted $false
Invoke-DragonholdVisit across two_rounds $false
python -B tests/visits/timings.py warm_walk mounted two_rounds --out .build/motion-timing
```

## 如何读结果

`timings.py` 仅依赖 Python 标准库。可用 `--root` 指定另一个构建树的 `.build/visits` 目录。用 `python -B tests/visits/test_timings.py` 检查分位数与阈值边界，测试值不属于游戏测量。

- `runs.csv` 记录种子、Java、Forge、堆参数、分辨率和视距。原始包散列来自安装测试观察者前的 `PROBE`，按临时目录与包名核对。未能对应时留空，禁止把加入观察者后的副本散列当作原包散列。
- `steps.csv` 按单次进程和命令分行。帧和服刻各列出样本数、P50、P95、P99、最长值、总微秒数和超过 50 毫秒的次数。排序后按从零开始的下标 `n × p // 100` 取值，和 `Tour.append` 的上中位数及分位数一致。逐条核对原日志。每帧记录两次渲染结束的间隔，客户端限制 40 FPS。服刻只记从本刻开始到结束的工作时间，不能把每刻耗时求和当成墙钟时间。
- `wall_ms` 是该命令的计时区间，含末张截图与短暂收尾。`look` 和 `camera` 包括摆位及等待区块稳定。`profile` 在单独的观察与强制回收后重新清零，目标 305 秒。五分钟标记还检查实际墙钟、累计帧间隔和服刻数据。`walk` 的整段采样包括抵达起点和摆位，另记 `walk_ms` 为实际走动耗时。`horse` 与 `boat` 从骑乘成功时重新计时。`serve` 包括受控跨区、尝试交互、等候及成交，`trade` 只在原地交易。两者都记录尝试次数与成交核对，不把总时长解释成首帧可用等待。首个可用入口、开店瞬间和逐分片耗时不能从这些文件精确恢复。
- `comparison.csv` 只比较完整五分钟的 `profile`。按命令行顺序逐对给出结果，再分别对各侧的逐次 P95 取中位数。每对和中位数分别标记帧耗时 P95 恶化达到 30% 及新包服刻 P95 严格超过 50 毫秒的情形。单次尖峰仍留在 `steps.csv`。预警需要核对场景、硬件、后台负载与原始分布。没有传入 `--baseline` 时只输出逐次数据，不作跨版判断。
- `observations.csv` 单独记录 `OBS`。区块实体 `tiles` 统计附近已加载区块，`entities`、`residents` 等是当前主世界已加载的实体。城市设计户数、登记数与当前可见数分别为 `designed`、`leased`、`present`。`construction`、`yards`、`notices` 是不同种类的待办量，`cached` 为城市分片缓存，`reports` 为当时的图志字节数。`heap` 与 `used` 均为已使用字节数，前者在请求 GC 前取得，后者在请求后取得，停顿可参考 `gcCount` 和 `gcMillis` 的变化。对照两轮进入同城时的读数，短测不能证明长期没有泄漏。
- `samples.zip` 只留每次的原始 `sequence.txt`、`frame.tsv` 和 `server.tsv`。完整运行日志、指令参数、测试存档、游戏文件均不打包。图形记录之外仍须分别核验远方推演的五次批均测量、六个存档与报文规模采样点以及远方区块请求数。
