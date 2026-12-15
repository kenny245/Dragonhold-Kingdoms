# 六期边镇的版本与复验

新大陆首次派出队伍时，`Expanse.Town.latest` 按建镇国决定蓝图版别。当前只有金穗 3、玄铁 7 发放版别 1。橙旗、旧地图以及 18 版及更早账本里已派出的所有队伍继续用版别 0。改址、易帜和后来新增的国家蓝图都不改变已发放的版别。19 版账本必须有 `towns[].layout`。版别无法识别时拒读原账，合法版别中越界的施工游标沿用单镇停工和保留原值的处理。

版别 0 读 `border/N.dkf`。版别 1 读 `border/N-1.dkf`，沿用六户五哨和原工序排序，追加 `CityPlan.readPoints` 点表。标记采收目标包括 18 株有耕地的作物、4 垛木料和 4 处采石面。柜台绑定开张时蓝图中最近的合格户位，与原工作台共用镇号和户位组成的库存键。只有首次施工新放的标记单箱会得到探索表。旧版遗留的装饰箱在新蓝图中不给奖。

开放其余国家前先逐一编译并验证 `art/cities` 下的 `border(p)`，再扩充 `art/charters.py` 的 `DEFAULT_HOUSES` 和 `Town.latest`。已发放的资源对应持久化游标，不能用同名资源重排施工顺序。回退时使用完整旧世界副本与对应旧包。

## 在 source 目录复建

按 [构建环境](README.md) 设置 Java 与本机游戏依赖。默认编译金穗和玄铁。只检查已提交二进制时可跳过第一行，另可用 `--output` 指向临时目录。

```powershell
python -B art/charters.py 3 7
python -B art/charters.py --check
python -B art/charters_test.py -v
python -B tests/rules.py
python -B build.py
python -B tests/quiet.py compile
$env:DK_TEST_SEED = '42'
python -B tests/quiet.py reuse border3 border7
```

每个 `borderN` 批次用独立临时世界和八次 Forge 进程，支持后续已开放的 1 到 7 国。测试限制其他队伍出发、预置国库并加速经营轮，让目标镇在远方付清六期费用。首进程完成真实勘测和一期中断。次进程起逐期核对上次游标、户籍和营业条件，第五期用 13 颗绿宝石的私箱阻塞并跨进程恢复。第七次完成城堡，第八次复查柜台、易帜后库存、同址私箱和三种实物交付。每一轮的日志位于 `.build/checks/worldBorderNStepK/Check.log`。损坏账本和 18 版样本由测试对内存副本改写，不能代替旧包写档升级或客户端步行验收。
