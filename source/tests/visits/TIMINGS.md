# CP10 图形性能取样与复算

以下试验只用 [隔离图形客户端](README.md)。报告中各段耗时均从加载存档后的相应步骤起算。冷到访指新世界中第一次来到该区域，不包含 JVM 启动时间。热测在视野稳定后开始。每次试验用独立进程和新建世界，保留失败记录，重跑换名。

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
Remove-Item Env:P4_REOPEN,Env:P4_TERRAIN -ErrorAction SilentlyContinue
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

## 从入城到开单

在 P4 执行 [多世界的进城与购物](README.md#多世界的进城与购物)，也可用上文的 `two_rounds`。例如，执行 `python -B tests/visits/timings.py morning1 morning2 two_rounds --out .build/first-orders`。解读 `access.csv` 时按 `run`、`house` 和 `step` 查找一次实际成交。所有单点列均为从 `start_step` 命令开始到该事件的墙钟毫秒数，跨命令仍使用同一进程的单调时钟。

| 模式 | 计时起点和可以证明的事实 |
|---|---|
| `morning` | 起点为到门外六格的受控摆位命令。`clear_ms` 是客户端首次看到从起点到门内三格各列都已加载、有支撑且足部及头部碰撞检查通过的时刻。它只读现有区块，动态障碍仍看实际行走。`steady_ms` 是视野满足原有稳定条件的时刻。`outside_ms`、`gate_ms`、`inside_ms`、`counter_ms` 分别记录实际到达门外、门口、门内与农贸柜位四个路径点。可用同名步行 TSV 的 `via` 0、1、2、3 复查。|
| `serve` | 起点为直接到柜位的命令。`counter_ms` 是首次观察到角色位于柜位同列、垂直差在 1.5 格内且本区块可读的时刻，另列视野稳定时刻。没有穿门数据。|
| `reach` 或 `trade` | 若上一条命令正好是步行前往同一柜台的 `reach`，计时从这次出发算，`counter_ms` 为实际抵达。单独的 `trade` 从原地交易步骤开始，不猜测角色何时到达。|

`trade_ms` 记录交易命令起点，单步交易和 `serve` 均为 0。`uses` 只算实际右击请求。`retries` 是重试次数，失去准星另列 `aim_lost`。`first_use_ms`、`last_use_ms` 取首末次实际点击，`open_ms` 为点击后首次在客户端刻末看到商铺页，`quote_ms` 为测试客户验证所选商品和余量的时刻。只有有效报价且最终核账通过的试验进入报告。

`confirm_ms` 在第二次确认输入前记录，`receipt_ms` 取客户端首次同时看见成交回执、界面余额与实物钱包符合预期的时刻。`verified_ms` 为原测试流程在输入间隔结束后复核成交的时刻。没有收据不能用总时长代替。首击和末击至开页的两列差值可单独看等候与重试成本。`confirm_to_receipt_ms` 用于看确认后到账耗时。

计时粒度受客户端刻频影响。墙钟时间包含途中等待、截图与脚本输入间隔。门口通行和商铺开页是客户端最早观测值，不能精确定位服务端首次可用的瞬间。新观察者只在相关步骤采集，结束该步骤的服刻与帧采样后再把事件按“步骤名、事件名、相对观察者初始化的微秒数”写入 `access.tsv`。没有这份记录的旧试验不生成入城与开单行。未观察到的位置或门口可通行时刻留空。

## 复查跨区长刻

若首次进城的 `server.tsv` 出现长刻，可在另一个新世界重走同一路线。先按[首次开单](README.md#多世界的进城与购物)生成 `morning.txt`。使用上面的显示和视距设置。下面用两份跨区试验做诊断。

```powershell
$env:P4_LEGACY='false'
$env:P4_PEACEFUL='true'
Remove-Item Env:P4_REOPEN,Env:P4_TERRAIN -ErrorAction SilentlyContinue
$env:P4_TRACE_TICKS='true'
try {
    foreach ($test in 'crossing5 -5186373324478313344','crossing3 0') {
        $name, $env:P4_SEED=$test.Split(' ')
        Copy-Item -LiteralPath .build/visits/morning.txt -Destination ".build/visits/$name.txt"
        python -B tests/visits/visit.py game $name
        if ($LASTEXITCODE) { throw $name }
    }
    $env:P4_SEED='-5186373324478313344'
    python -B tests/visits/visit.py game reapproach
    if ($LASTEXITCODE) { throw 'Check the repeated entry' }
} finally {
    Remove-Item Env:P4_TRACE_TICKS -ErrorAction SilentlyContinue
}
```

`reapproach` 直接到林环堡、碧潮港和铁脊堡。每城刚走到柜位就摆回同一段的门外起点，再走一遍。两次均不交易。对照邻近区块未离开加载范围时，同一通路的摆位和行走会不会再次出现长刻。

客户端渲染结束时，检查整合服当前刻是否已超过 150 毫秒。若还在执行，间隔至少 50 毫秒读取一次该线程的调用栈。用 `tick sample` 和 `long tick` 后的同一编号关联样本和整刻耗时。调用栈中的 SRG 方法名可通过 `.build/forge.tiny` 的 `named` 列复核。渲染线程也停顿时可能完全采不到样本，缺样本的长刻不能据此归因。

采样会影响被测线程。只用这个开关定位长刻。常规性能表、复走、营业高峰与旧版对照均关掉它。主动跨区、等待视野载入、门前步行和营业所需时间分别记录。

## 无头分片诊断

从 `source` 执行。与前面所有对照分开运行。测试入口在七都分别请求正门邻近区块，用原版碰撞移动穿门。记录成功写入据点方块的 `TownFeature.place` 和未命中缓存时的 `CityPlan.read`。仅 `worldSlices` 的临时检查包安装两对计时探针，读写存档和正常游戏不经过探针。

```powershell
$env:DK_TEST_SEED='42'
python -B tests/quiet.py worldSlices
Select-String -LiteralPath .build/checks/worldSlices/Check.log -Pattern '^CHECK SLICE '
```

依次为操作、布局名、区块 X / Z、执行线程和墙钟纳秒。`read` 含该次读取到解压完成的时间，第一片可能同时取回整个压缩资源。`place` 只计装饰函数内的工作，含其触发的解码与相邻收口。保护查询也能触发解码。两组样本存在包含关系，不能相加。各次测量包含调度、回收等停顿，原始数据在工作线程记录，主线程在穿门后统一打印。

## 如何读结果

`timings.py` 仅依赖 Python 标准库。可用 `--root` 指定另一个构建树的 `.build/visits` 目录。用 `python -B tests/visits/test_timings.py` 检查分位数与阈值边界，测试值不属于游戏测量。

- `runs.csv` 记录种子、Java、Forge、堆参数、分辨率和视距。原始包散列来自安装测试观察者前的 `PROBE`，按临时目录与包名核对。未能对应时留空，禁止把加入观察者后的副本散列当作原包散列。
- `steps.csv` 按单次进程和命令分行。帧和服刻各列出样本数、P50、P95、P99、最长值、总微秒数和超过 50 毫秒的次数。排序后按从零开始的下标 `n × p // 100` 取值，和 `Tour.append` 的上中位数及分位数一致。逐条核对原日志。每帧记录两次渲染结束的间隔，客户端限制 40 FPS。服刻只记从本刻开始到结束的工作时间，不能把每刻耗时求和当成墙钟时间。
- `wall_ms` 是该命令的计时区间，含末张截图与短暂收尾。`look` 和 `camera` 包括摆位及等待区块稳定。`profile` 在单独的观察与强制回收后重新清零，目标 305 秒。五分钟标记还检查实际墙钟、累计帧间隔和服刻数据。`walk` 的整段采样包括抵达起点和摆位，另记 `walk_ms` 为实际走动耗时。`horse` 与 `boat` 从骑乘成功时重新计时。`serve` 包括受控跨区、尝试交互、等候及成交，`trade` 只在原地交易。两者都记录尝试次数与成交核对，不把总时长解释成首帧可用等待。进城与开单另查 `access.csv`，逐分片耗时需另做生成诊断。
- `comparison.csv` 只比较完整五分钟的 `profile`。按命令行顺序逐对给出结果，再分别对各侧的逐次 P95 取中位数。每对和中位数分别标记帧耗时 P95 恶化达到 30% 及新包服刻 P95 严格超过 50 毫秒的情形。单次尖峰仍留在 `steps.csv`。预警需要核对场景、硬件、后台负载与原始分布。没有传入 `--baseline` 时只输出逐次数据，不作跨版判断。
- `observations.csv` 单独记录 `OBS`。区块实体 `tiles` 统计附近已加载区块，`entities`、`residents` 等是当前主世界已加载的实体。城市设计户数、登记数与当前可见数分别为 `designed`、`leased`、`present`。`construction` 为进度落后于当前阶段的边镇数，`yards` 为已拨款未开放的王都项目数，`notices` 为尚待账本接收的区块初生记录数，`cached` 为城市分片缓存，`reports` 为当时的图志字节数。`heap` 与 `used` 均为已使用字节数，前者在请求 GC 前取得，后者在请求后取得，停顿可参考 `gcCount` 和 `gcMillis` 的变化。对照两轮进入同城时的读数，短测不能证明长期没有泄漏。
- `samples.zip` 留下每次的原始 `sequence.txt`、`frame.tsv`、`server.tsv` 和有记录时的 `access.tsv`。完整运行日志、指令参数、测试存档、游戏文件均不打包。图形记录之外仍须分别核验远方推演的五次批均测量、六个存档与报文规模采样点以及远方区块请求数。
