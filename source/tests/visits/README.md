# 隔离图形验收

下列绝对坐标、地形字母和跨城行程记录于 P4。P4.5 新大陆的布局已经变化，复跑前根据 J 页或生成器取样表核对相应世界的实际变体。受控的 P4.5 验收入口见[本轮复核](../../P45.md)。

适用本地 Windows、Forge 1.18.2 和 Java 17 游戏运行时。先按 [复建说明](../../README.md) 配好安装与库路径，在 `source` 执行。需要已有合法客户端的资源、原生库、显卡驱动及可用的独立 Windows 桌面。程序为每次试验创建空的游戏目录，使用离线测试身份、静音和单独的隐藏桌面。不会进入安装目录里的存档。创建隐藏桌面失败时直接报错，不会在当前桌面改开前台客户端。测试进程使用低于正常的优先级，仍会占用运行内存和显卡资源。

`visit.py compile` 仅编译测试驱动。启动时复制候选 JAR，在**副本**中加入额外观察者与输入驱动。实际方块、村民、账目、交易、碰撞和渲染由游戏及候选模组运行，测试类不在分发包内。每次的副本、退出后的世界、原始图、`client.log` 和性能序列都在 `.build/visits/screen-*`。名称文件如 `.build/visits/dualnight` 指向该次目录，只有最后一次同名运行会更新指针。不要分发测试副本。

## 检查夜路

```powershell
python -B build.py
python -B tests/visits/visit.py compile
if ($LASTEXITCODE) { throw 'client driver' }
$jar = (Get-ChildItem .build/DragonholdKingdoms-*-forge-1.18.2.jar | Sort-Object LastWriteTime -Descending | Select-Object -First 1).FullName
python -B tests/visits/routes.py 3 capital B --packed $jar --no-jumps
python -B tests/visits/routes.py 7 capital A --packed $jar --no-jumps
$env:P4_SEED='42'
$env:P4_WIDTH='1600'
$env:P4_HEIGHT='900'
$env:P4_VIEW='10'
$env:P4_SCALE='2'
$env:P4_PEACEFUL='true'
python -B tests/visits/visit.py game dualnight
```

`routes.py` 从包内 DKC1 及分片还原脚部路线，起终点和轨迹摘要写在 TSV。受控路线只在出发前调机位和时间，随后进入生存，用正常前进、转向、开门及跳跃输入完成步行。达到目标必须以 `walk end … done=true` 及完整 TSV 为准。可选 `--no-jumps` 限制离线规划，不会关闭游戏碰撞。`look` 和 `camera` 是摆位观察，不能算成实走。

`sunfolios` 和 `ridgefolios` 是同种子的独立取景脚本。按候选包中所有入口挑选有遮顶的近处视角，可运行 `python -B tests/visits/rooms.py $jar 3 B`、`python -B tests/visits/visit.py game rooms3B`。以入口清单和实景复核取景角度。自动选取的位置可能朝墙，图像仍须逐张检查。

要重走指定国家的全部路线，用 `python -B tests/visits/walks.py $jar 5 A` 导出碧潮港海湾版、织网村和望帆塔的 TSV 和脚本，再用 `python -B tests/visits/visit.py game walk5A`。用本世界入选的王都版本，村哨各取 A。每条路线独立摆位、独立计时，观察步骤另算。不能将两条路线间的移动计入实走。

## 空钱包路线

保持上面的环境参数，首次运行前清除当前终端的 `P4_REOPEN`。所有名称以 `road` 开头的控制文件只允许生存动作，禁用相机摆位、设时、坐骑布置和资产夹具。打开旧步骤时只复制本套件先前保存的测试副本。

```powershell
Remove-Item Env:P4_REOPEN -ErrorAction SilentlyContinue
foreach ($leg in 'roadsea','roadgrain','roadiron','roadback') {
    python -B tests/visits/visit.py game $leg
    if ($LASTEXITCODE) { throw "Inspect the last saved position for $leg" }
    $env:P4_REOPEN=$leg
}
Remove-Item Env:P4_REOPEN -ErrorAction SilentlyContinue
```

路线按 42 号种子设计，直接去海岸采集，省略了最初试验中的找树折返。角色穿过真实地形，路径、天气、待客状态、交割时机可能不同。自动行走只使用客户端可见的地形。若遇悬崖、拥堵或闭店，失败段会保存现场。复查 `stopped-*.png`、最后的 CSV 行和余额，在 `.build/visits` 放入新名称的 `road*.txt`，只保留未完成动作，可用 `P4_REOPEN` 指向刚退出的测试名继续。不可把已交割批次再跑一遍。`roadbank` 只适用于本次已记录的洞中断点，走到出口后空手挖一块野外草方块。其他种子或路线不能套用。城内的三条公用步行回路不允许挖掘。灯具掉落实测有水平偏移，回收时跟随附近掉落物的实际位置。每个进程最长三小时。

候选版又一次复走时，同种子的实际出生点变了。出发后走了约 5 格，脚下是 (−21, 77, −5) 的橡树叶。此时仍然空手，目标是附近的草地。只在相同位置和地形下，给新的 `roadcanopy.txt` 写入 `start tree_edge 0 0`、`hop leaf_drop 0 0 -18 73 -5` 两行，再接 `roadsea.txt` 从 `foot shore` 起的余下步骤。用 `P4_REOPEN` 指向受阻的第一份行程。此次跃下在 Y=73 着地。树叶以外的断点按现场判断，不要套用这些坐标。

在 CP10 复走中，从风盐集市去日穗城时曾在野外河岸 (196, 67, −1070) 反复折返，东侧河湾也没有找到普通台阶。`roadledge.txt` 只适用于种子 42、仍在河湾草台附近、钱包有 80 铜且尚未购粮的隔离副本。将 `P4_REOPEN` 指向这次受阻试跑，运行 `python -B tests/visits/visit.py game roadledge`。动作先走到 (208, 71, −1075) 的草台，再向东北侧助跑跳一次，落地后沿东岸继续。`hop` 只用客户端朝向、前进、疾跑与跳跃键，记录每刻位置和是否着地，不挖方块或改位置。自动寻路保留原先对斜向上升的限制，城市步行验收也保持原条件。若已在别处，按实际现场另选路线。

另一份返程复走在 (−1371, 44, 840) 掉进洞穴。`roadcavern.txt` 仅复核该处到地表的脱困过程，须用铁脊堡买灯后的对应断点副本启动。先沿岩厅南侧绕开深井，再从石台下方走回洞口。`rock` 只在隔离的生存行程内对准明确指定的石头或闪长岩，核实位于所有据点和边镇外后，用空手持续按攻击键。脚本不会直接设置方块、玩家位置或掉落物。结束时还没放灯。后续只需重走 `roadiron.txt` 末尾的 `travel return` 和 `lamp home_light` 两步。不同断点不要盲用坐标，也不要再交货或重复买灯。

## 其他受控试验

- `across` 给独立的空背包测试角色一枚金币，依次进七国真实柜台买面包，再倒序复访，记录附近区块、方块实体、居民、缓存和堆。回到标题，验证图志已清理，再开另一世界。仅七座王都全部启用时运行。
- `gscore` 在控制起点放置已驯服的马，随后靠实际骑行输入。两个市场各测五分钟。强制回收堆只在独立的 `observe … gc` 步骤执行，不把该步骤混入计时。
- `dockrun` 只在碧潮港 A 版使用，受控摆船点位于城市包络外，随后用游戏内前进键测试水门净空。`variant1`、`variant2`、`variant3` 对应铁脊堡 A、B、C，种子依次为 42、0、8339241314562614225。
- `banks` 是新街区收口回归镜头。用种子 42 重新开局，先跑 `dockrun`，再从该副本重开。记录两处蜂巢旧坐标、交易廊立柱、麦田和石路、原废弃传送门。无头服务器另用 `python -B tests/quiet.py reuse worldSurface` 在原麦田旁实际更新水流十次。`inland` 用种子 −5186373324478313344 复查内陆港的车道、封头和柜台。`tidefolios` 与 `firfolios` 分别针对 42 的碧潮港 A 和寒枝堡 B。
- `P4_LANG` 设为 `zh_cn` 或 `en_us`。分辨率用 `P4_WIDTH`、`P4_HEIGHT`，界面比例用 `P4_SCALE`。`baseline` 取 1.2.3 市区热样本，`terrain` 分别以两版在相同的绝对坐标取样。`P4_LEGACY=true` 只用于在 `.build` 已有 1.2.3 原包时测试原版接口子集，不能让旧包打开新版写过的世界。
- 新旧程序或资源切换后重新 `compile`，并按实际变体重导路线。渲染时长见 `frame.tsv`，整合服刻时长见 `server.tsv`，每行是步骤名与逐个微秒样本。不同试验的并发负载必须另记。

## 核对旧路网和完工现场

`python -B tests/visits/inventory.py --complete` 从成品中解出 29 套布局、全部地址和路线，分别叠加两处扩建及两处同时完工的实物。入口、营业点和原路线折点须继续可达。另按包内 DKR1 的每个公开脚位检查头顶和脚部空间，按导出的无跳步迹逐步复核每次转向和上下阶。生成路网时同时避开两处工地未来会出现的实体方块，立足面只取初建地面。`.build/inventory` 包含工程清单和去色轮廓，其中有隐藏奖励坐标，不随模组发送给玩家。

`python -B tests/visits/continuity.py $cp5 $jar` 比较已有 DKC1 地址、职业户位、原始路网、柜台、已发放扩建任务和八套旧边镇图纸。输入是两个已经构建的 JAR，只读比对，不进入存档。

用工程试验保存的实际完工结果复查画面。先按本页说明编译客户端驱动，再从 `source` 运行以下命令。第一条准备工地的指令只生成无头游戏副本，成功后会输出针对该样本的环境和图形命令。重访只打开样本的另一个副本。一个国家的两处预留地各取两个视角。六期边镇从接入完整六期施工的 CP7 使用相应的 `border` 批次。进度和物资以各阶段无头日志为准。图像单独检验地形、门面和现场完成效果。

```powershell
$env:DK_TEST_SEED='42'
python -B tests/quiet.py compile
python -B tests/visits/growth.py yard 3
if ($LASTEXITCODE) { throw 'Yard reconstruction failed' }
$env:P4_SEED='42'
$env:P4_REOPEN='yard3_base'
python -B tests/visits/visit.py game yard3
Remove-Item Env:P4_REOPEN -ErrorAction SilentlyContinue
```

### 在完工现场复走货道

初版的赤土货道通过陶架柱脚，碧潮港的货运步迹会被扩建墙面挡头。寒枝堡和赫日城还各有一段公开指引穿过未来的柱或墙。复查时选种子 42，让两处工程完成，保留所有建筑和居民，再按同一串目的地走。可将以下命令接在上面的编译步骤之后。

```powershell
$env:DK_TEST_SEED='42'
$env:P4_SEED='42'
foreach ($r in @('6 B ochre_cart kilnreturn','5 A freight tidereturn')) {
    $h,$form,$route,$test=$r.Split(' ')
    python -B tests/visits/growth.py yard $h
    if ($LASTEXITCODE) { throw 'Yard reconstruction failed' }
    python -B tests/visits/routes.py $h capital $form $route --packed $jar --no-jumps
    if ($LASTEXITCODE) { throw 'Trace failed' }
    $env:P4_REOPEN="yard$($h)_base"
    python -B tests/visits/visit.py game $test
    if ($LASTEXITCODE) { throw 'Revisit failed' }
}
Remove-Item Env:P4_REOPEN -ErrorAction SilentlyContinue
```

赤土货道仍为 2,104 步，碧潮港仍为 1,412 步。原地的柱墙应能在复查视角中看到，移动过程不拆墙或关停施工。原失败点在赫日城局部 (226, 1, 55)，本次世界坐标为 (−4342, 66, 5567)。

### 林环堡工坊的邻区块回归

种子 42 先用 `python -B tests/quiet.py reuse worldWoodland` 对照地基、主体木构与附近熔岩。再用 `python -B tests/quiet.py reuse woodlandOrders` 分别先请求北侧或南侧区块，退出后才补齐另一侧。启用冰火组合时加 `ice`。场景参数保持原名，测试目录分开。

图形长测沿用本页的种子、画质和隔离设置。先生成 4 B 的逐门机位和步迹，再串联 `stagfolios.txt`、`rooms4B.txt`、`walk4B.txt` 和 `forestreturn.txt`。第一次在城外就位，完整走完环市、枝桥、林料道、誓环与村哨。最后返回王室工坊，以单独预算成交一次。比较退出后的测试世界，不能只看取景时的外墙或商人是否在岗。

```powershell
python -B tests/visits/rooms.py $jar 4 B
python -B tests/visits/walks.py $jar 4 B
Get-Content tests/visits/stagfolios.txt,.build/visits/rooms4B.txt,.build/visits/walk4B.txt,tests/visits/forestreturn.txt | Set-Content .build/visits/forestproof.txt -Encoding ascii
Remove-Item Env:P4_REOPEN -ErrorAction SilentlyContinue
$env:P4_SEED='42'
python -B tests/visits/visit.py game forestproof
```

### 多世界的进城与购物

在执行过本页开头的编译命令后，`morning.py` 按包内每种地形生成一段从正门外六格到农贸柜位的无跳路线。随后的图形试验每次新建一个世界，角色只在进每座王都前受控摆位，穿门后按实际地面行走，站定才右击柜台。`trade` 直接使用行走终点。每城买一批面包，预算是出发前提供的 1 金，空钱包另见双城生存。每段需有 `walk end … done=true`、报价、确认、实付回执，整轮以客户端报告 `PASS` 为准。

```powershell
python -B tests/visits/morning.py $jar
if ($LASTEXITCODE) { throw 'Missing gate or market' }
Remove-Item Env:P4_REOPEN -ErrorAction SilentlyContinue
$env:P4_LEGACY='false'
$env:P4_PEACEFUL='true'
$i=0
foreach ($seed in '-5377699103830758403','42','0','8339241314562614225','-5186373324478313344','3831803116758806529') {
    $env:P4_SEED=$seed
    $i++
    Copy-Item -LiteralPath .build/visits/morning.txt -Destination ".build/visits/morning$i.txt"
    python -B -u tests/visits/visit.py game "morning$i" 2>&1 |
        Set-Content -LiteralPath ".build/visits/morning$i.log" -Encoding utf8
    if ($LASTEXITCODE) { throw "Visit failed $seed" }
}
```

`python -B tests/visits/timings.py morning1 morning2 morning3 morning4 morning5 morning6 --out .build/first-orders` 将首次可见入口、实际通过、到柜、开单与回执分开计时。详见 [进城与开单记录](TIMINGS.md#从入城到开单)。

### 碧潮港水门复航

碧潮港先从本次世界的 `VISIT … world seed=…` 查找 `house=5, type=0`，确认 `variant=1` 后才运行 `python -B tests/visits/visit.py game inlet`。在门外取外港近景、岸侧和朝城内的视角。船从局部 (0,0,308) 的最后一排天然水面开始，沿中线驶向内港。沿中线可以通过与五格全部畅通是两项检查。后者还需在同种子上跑 `python -B tests/quiet.py reuse sevenGates`。内陆版没有通外海的入口，使用 `inland`。

以下命令接在本页的编译和显示设置之后。与早期程序对照时，将本目录的 `inlet.txt` 和 `inlet_watch.txt` 复制到对照检出的 `.build/visits` 后再执行。每版单独编译驱动和脚本，使用独立空世界。新程序打开旧版副本时另保留原件。`inlet_watch` 在水道旁等候 305 秒再航行，用来检查结冰，不用于性能对照。

```powershell
$env:DK_TEST_SEED='0'
$env:P4_SEED=$env:DK_TEST_SEED
$env:P4_LEGACY='false'
$env:P4_PEACEFUL='true'
Remove-Item Env:P4_REOPEN,Env:P4_TERRAIN -ErrorAction SilentlyContinue
python -B tests/quiet.py reuse sevenGates
```

在日志核对碧潮港类型。若为 A 版，用下列步骤复航。失败试验也留存 `client.log`、`stopped-*.png` 及退出后的世界副本。自动对照的另一种子为 `333962454152769247`。

```powershell
python -B tests/visits/visit.py game inlet
if ($LASTEXITCODE) { throw 'Inspect the boat log and the last position' }
$env:P4_REOPEN='inlet'
try {
    python -B tests/visits/visit.py game inlet_watch
    if ($LASTEXITCODE) { throw 'Inspect the second crossing' }
} finally {
    Remove-Item Env:P4_REOPEN -ErrorAction SilentlyContinue
}
```

### 复拍一座城的入口

`python -B tests/visits/rooms.py $jar 2 B` 输出星钟城坡麓版的取景步骤和坐标表。用 `python -B tests/visits/visit.py game rooms2B` 从种子 42 复拍。程序从每栋首建房屋的门口找站位，优先取有遮盖、能看到生活用品和职业材料的角度。相邻两门很近时，自动选点可能拍到对街。已有实机复核的地点在各国的 `interiors_A.txt` 或 `interiors_B.txt` 里指定机位，仍须通过原门口到机位的无跳通路检查。没列出的地点继续自动选角。林环堡的誓环是露天集会场，场地中心没有屋顶。

## 可选地形组合的实机复访

先按[地形复验](../../P4-TERRAIN.md)放好与输入表摘要匹配的依赖。完成本页开头的编译，再执行以下单组对照。脚本只给独立副本加入所选组合。每次都将角色放到日穗城门外，给 1 金测试预算，走到柜台并买一批面包。重开刚才的测试档副本，在原柜台查询面包报价，取消后检查钱包与交易序号，再进街区图找柜台。运行前确保没有其他图形测试。需要保留多组时，在新试验前记下本次 `PROBE` 的路径。

```powershell
$env:P4_TERRAIN = 'regions_unexplored'
$env:P4_SEED = '42'
$env:P4_WIDTH = '1280'
$env:P4_HEIGHT = '720'
$env:P4_VIEW = '6'
$env:P4_SCALE = '2'
$env:P4_LANG = 'zh_cn'
$env:P4_PEACEFUL = 'true'
$env:P4_LEGACY = 'false'
Remove-Item Env:P4_REOPEN -ErrorAction SilentlyContinue
try {
    python -B tests/visits/morning.py $jar
    if ($LASTEXITCODE) { throw 'Gate routes' }
    python -B tests/visits/visit.py game terrain_gate
    if ($LASTEXITCODE) { throw 'First visit' }
    $env:P4_REOPEN = 'terrain_gate'
    python -B tests/visits/visit.py game terrain_again
    if ($LASTEXITCODE) { throw 'Return visit' }
} finally {
    Remove-Item Env:P4_TERRAIN,Env:P4_REOPEN -ErrorAction SilentlyContinue
}
```

`biomesoplenty` 使用种子 42，`terralith` 使用种子 −5377699103830758403。重开后钱包应和成交后的余额相同，背包保留面包，原店的交易序号不增加。用同一地形搭配也可在 `DK_TERRAIN` 和 `DK_TEST_SEED` 下运行 `python -B tests/quiet.py reuse terrainControl`，只启动没有本模组的无头写档夹具，比较启动日志。
