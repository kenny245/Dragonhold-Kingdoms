# 1.3 · 旧世界的迁移和回退

## 使用迁移包

适用 Windows、macOS 和 Linux。准备 Python 3.10 或更新版本和 nbtlib 2.0.4。解压下载的迁移包，在解压目录运行下方命令。如果使用带 Tk 的桌面版 Python，也可以在安装 nbtlib 后双击 tools/choose_world.pyw，选择包含 level.dat 的世界副本。输出目录名会加上 -Dragonhold-1.3，已经完整生成的目录会保留。世界的游戏内显示名沿用原名，请认准新目录。

The upgrade ZIP contains the Python source and the royal roster. Extract it first. Run the commands from its root, or use tools/choose_world.pyw with a Tk-enabled Python after installing nbtlib. The new folder ends in -Dragonhold-1.3. Its display name stays the same.

## 迁移只在关闭的副本上运行

关闭游戏或服务器，保留原世界、模组、加载器和配置的完整备份。选择正在使用的 Minecraft 分支，解压源码，在 `source` 目录运行。转换器支持 1.18.2 与 1.20.1 各自的世界格式，不能把一个 Minecraft 版本的地图升级成另一个版本。

```powershell
python -m pip install nbtlib==2.0.4
python -B tools/citizens.py "D:/Sandbox/Before"
python -B tools/prepare_citizens.py "D:/Sandbox/Before" "D:/Sandbox/After"
python -B tools/citizens.py "D:/Sandbox/After"
```

输入应是包含 `level.dat` 的关闭副本。输出用不存在的新目录。请核对转换前后的 UUID、职业、户籍数量和商业档版本，并在使用对应 1.3 模组及相同依赖的隔离实例里先试读新目录。离线工具只改核实过的旧居民实体类型，原有商业账和已有居民资料留给游戏按版本读取。携带第三方能力、睡眠、骑乘、跨维度等暂缓项保留原样。

| 报告 | 含义 |
| --- | --- |
| `ready` | 有有效户位或王城名册证据的旧居民，符合这次转换条件 |
| `human` | 已是本模组居民，保留本人。新家庭的孩子和入驻街区的工人依照已保存的人物档案核对 |
| `defer` / `other-dimension` | 本轮保留原实体 |
| `unseen` | 名册有记录，当前扫描范围内未见本人，不能据此宣布死亡或补员 |
| `unknown-owner` / `conflicts` | 归属或同号身份冲突。检查返回 2，转换拒绝公开目标。核对输入与完整备份后再处理 |

中断后，可以用同一对目录重试。工具会比较原文件清单、临时文件和人物映射，最后才发布 `level.dat`。源文件变化、临时文件损坏、已有完整世界时，保留失败副本，换未使用的目录重新开始。迁移前绝不能删除原档。

要退回 1.2.54，请关服，另存当前进度，再用升级前的**整份世界备份**和原模组、加载器、依赖恢复。不要从新世界单独复制玩家数据、市场账或实体文件回旧世界。回退后看不到升级期间新增的进度。

## English

Close the game or server. Keep a complete backup of the old world, mods and configuration. Use Python 3.10 or newer, install `nbtlib==2.0.4` and run the three commands above against a closed copy and a separate, unused output path. Inspect the report before entering the copy. These tools preserve the Minecraft data version. Use the matching 1.3 build in a separate instance. If interrupted, repeat with unchanged input and the same partial destination. A complete destination will never be overwritten. Resolve conflicting registrations against the original backup first.

For rollback, restore the entire pre-upgrade backup and its original mod set. Do not downgrade a converted world in place. Later progress will be absent from the restored copy.

## 开发复验

两套脚本均从对应分支自己的 `source` 目录运行。使用匹配的本地 Java 17 及 Forge 构建依赖。命令从指定 Git 对象提取源码并核对官方成品清单，测试用类只注入临时的 `check.jar`。所有历史输入和输出都在 `.build/history` 内。

```powershell
$env:JAVA_HOME = "D:/java"
$env:DK_JAVA17_HOME = "D:/MCLDownload/ext/jre-v64-220420/jdk17"
$env:MC_HOME = "D:/HMCL-3.9.1/.minecraft"
$env:DK_INSTANCE = "1.20.1-Forge-Dragonhold"
$env:PYTHONUTF8 = "1"
python -B build.py setup
python -B tests/p5/addresses.py
python -B tests/p5/history_transition.py
python -B tests/p5/history.py build a7fe0ba
python -B tests/p5/history.py candidate --ref HEAD
python -B tests/p5/history.py run a7fe0ba --ref HEAD
python -B tests/p5/history_report.py a7fe0ba
python -B tests/p5/history_faults.py a7fe0ba
```

使用固定候选提交时，请把两处 `HEAD` 同时换成该提交。历史构建和候选构建分别保存生产 JAR 与开发 JAR 的散列，校验不符就停止。报告再次核对候选身份，防止把旧输出当成当前结果。世界样本只使用测试服创建的人物、工作点与库存。

### 本次核验

* 在干净目录导出的历史版本是 `a7fe0ba5e92b718bcd8bd52e2fb20f406a22814d`。使用 JDK 21.0.9 编译到 Java 17。重建所得 `DragonholdKingdoms-1.2.54-forge-1.20.1.jar` 的 SHA-256 为 `3ad1d9c58846d637504566677ca312ed36329c99e35697e16a48dbd5eba2b05b`，与该提交的 `SHA256SUMS` 相同。
* 两版均在独立副本核对 `DataVersion` 2975、3465 与第 4、6、7 版商业账的六种组合。每组有旧固定住户、现有街区工人、孩子、原版村民、已故旧岗位及不该当作住户的远方名册。确认只转换一个旧户，不把姓名或职业当作户籍。旧户只有地点标记时，必须同时有本人的户籍 UUID 和匹配的在册床位。
* 首次故障对照发现，NBT 标签可读并不代表压缩尾部已写完。分别截去 `level.dat` 与户籍文件末尾 1、4、8 字节，旧预检全部接受。现在预检读完 GZip 校验区，六类破损均在公布新世界前被拒绝。额外覆盖多人占用同一实名岗位、同号人物、历史死亡人物留有旧身体、未经核实的新人类、错位和未来商业档。
* 实际命令行另测带空格的目录、源目标重叠、已完成的输出和身份不明的输入。同一副本重复运行不再转换第二次。离线预检验证商业档外层版本和校验，实际收据、税款和库存的读取与恢复由游戏完成。

1.20.1 另核对两份不含个人进度的龙冠堡起始世界。重新生成的 36 个文件中，仅四个实体区域文件变化。原有 84 位住户 UUID 对齐，另 11 位普通村民逐人核对实体 NBT，均保持原样。与既有试玩地图相比只有显示名不同。对已转换的地图再次生成新副本，转换数为 0。见 [逐文件摘要](../../source/tests/p5/history/city-1201.json)。

## 1.2.54 旧档实测与死亡断点

[实测记录和候选包散列](../../source/tests/p5/history/observed-1.3.0.json) 使用人工布置的村落、原版 GameTest 服务端及受控时钟。以下均为无头 Forge 的结果。每次运行新建临时目录，只替换该目录中测试 JAR 的入口。

| 阶段 | 结果 |
| --- | --- |
| 旧版写入、升级、重进、整份回退 | 四个独立 JVM 依次运行 28、25、26、26 秒，均正常退出。历史版本 `a7fe0ba` 以 16 铜买 6 个面包，1.3.0 候选 `e2784b1` 两次打开后仍有 84 铜、6 个面包、1 张收据。商铺余 30 个面包。旧身份保留，执行代次 1 → 2，原报价已用 2 次，床位和堆肥桶认领不变，私人村民与私箱保持原样。商业账 4 → 7。另起旧版读取整档备份恢复到 4。旧样本 25 个文件前后散列相同 |
| 离线转换中断 | 准备、换写实体和发布前核验三处均以约定的 86 停止，未提前发布世界头。复跑与连续转换逐文件一致 |
| 取货和正常死亡 | 从二次读回的副本另开分支。给平地测试服挂接真实拓境账，在公仓放 17 份小麦，远处快捷取出 0，走近取出 17。旧店主遭致命伤后空出第 120 户，重开后现场无旧人，户籍保留死亡日期。试验时钟从 0 开始，因此 `died=0` 表示此时已死亡。玩家有 17 份小麦，仓位为零，交割号为 1 |
| 旧实体区落后于死亡户籍 | 保留已经死亡的户籍和仓单，只将店主所在实体区换回生前版本。离线工具提示身份冲突。直接读这个测试分支时，`e2784b1` 会留下仍活着的旧身体，即使过 30 刻也未消失，仍带有 11 个马铃薯。该轮由“旧身体仍在”断言中止，退出 4 |
| 同一输入复验 | 重新导出 `78bda3a`，生产改动限于 `Human.java`。同一死亡户籍与生前实体区重新加载，关闭 AI 的旧实体在第一刻移除。再用同一份生前数据去掉 NoAI 标志，分别模拟旧人迟到、第一刻前受伤，旧身体均被移除，伤害不生效。没有第二次掉落，关服后独立读取实体区也没有旧人。户籍、商铺和仓单与正常死亡分支相同 |

新候选只复验了死亡断点，常规迁移结果在上表单列。跨区块、玩家和各种第三方模组的全部掉电顺序仍未穷举。

要复现这项对照，请在“开发复验”中用 `e2784b1` 替换两处 `HEAD`。然后按顺序执行以下命令，保留第二行的断言失败，再继续检查修正版。

~~~powershell
python -B tests/p5/history_outcomes.py run a7fe0ba --ref e2784b1
python -B tests/p5/history_outcomes.py late a7fe0ba --ref e2784b1
python -B tests/p5/history.py candidate --ref 78bda3a
python -B tests/p5/history_outcomes.py late a7fe0ba --ref 78bda3a
~~~
