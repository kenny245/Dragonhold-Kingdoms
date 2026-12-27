# 1.5.1 · 初入王国 / First Days in the Kingdom

[1.5.1 发行说明](../releases/RELEASE-1.5.1.md) · Minecraft 1.20.1 · Forge 47.4.23 · Java 17。

## 第一次进城

选择王国、政体和龙蛋并签署。等待期间可以退出。已签署的条款随世界保留，重进后继续交割。看见准备首都或核验物资的提示时无需重复确认。

- 按 Shift + 王国键（默认 J）打开图志，按 C 优先选择沿街最近的可交易柜台，再按轮选。金框是入口，绿框是柜台。右击柜台查找店主，走近本人右击买卖。T 转交谈，K 当面交谈。
- 商铺住户优先使用现有入住名额。店主早市和午后轮流回铺，仍可外出、生产和避难。图志列出在店、外出、休息、尚未入住及设施受阻等状态。查看图志不会开店、拨款或发出报价。
- 王室钱箱以铜币计，公仓下单会暂扣货款，交接确认后商行收款。经营金在界面上称为军政预算，用于军饷、赈济等。民生储备和自动开拓按粮木石计算。
- 战略兵员沿用王国模拟。可调、驻守、归队、其他奉令、暂不可调按实名军籍统计。附近可接令还受距离和视线约束，远征另查出发地和补给。
- 冰火龙蛋在物品提示和首次放置时说明孵化条件。火蛋入火、冰蛋入水待冻结、电蛋露天淋雨。时长取决于服务器配置。

## 维护要点

服务端先落签回执。临时区块票据只覆盖所选落点附近，逐刻检查区块和安全位置。退出、切换候选或完成时释放票据。客户端遇到延迟只查询原票。非强制区块刷新的原版保存完成后核对签章、拓境选择、位置、领取标记和背包。单人房主读取 level.dat，访客和独立服角色读取对应玩家文件。

公仓选址索引从街道、功能标记、可通行地面和扩建净空生成。修改蓝图后先用 `python -B art/streetmaps.py` 重建 .dkr，再运行 `python -B art/streetmaps.py --crop-index`。旧公仓保留原地址，柜台只对本城正式登记的可用仓允许改用旁边的安全站位。营业信息仅在附近按时刷新，过期停止跟踪。

原有账本格式保持不变。拓境志、商铺、营建、民政、军务协议分别为 23、11、7、5、6。联机双方须用同一版本。本次未调整长期经济平衡或重建军籍。

## 验证

在 source 目录[构建](../../source/README.md)后，使用 1.5.0 公开整合包作为其余模组的校验源。选一个可在碧潮港开局的种子和已关闭的同城生存测试世界，后者需有在营店主和足够货币。测试只读复制输入，使用独立目录和非交互式 Windows 桌面。不要上传测试目录、存档或身份信息。

```powershell
$pack = Read-Host 'Official 1.5.0 HMCL zip'
$seed = Read-Host 'Test seed'
$copy = Read-Host 'Closed test-world directory'
python -B tests/p5/markets_client.py --first-pack $pack --seed $seed --radius 32
python -B tests/p5/markets_client.py --first-pack $pack --seed $seed --radius 16 --interrupt --lang en_us
python -B tests/p5/markets_client.py --first-pack $pack --snapshot $copy --radius 32
```

新档可选 `--place-egg`。在交易后重进并确认背包里只有一枚冰龙蛋，再将蛋放到测试世界验证主人提示。中断用例在签署和领取之间退出。步行测试用真实碰撞、移动、视线、命中和货款检查。测试夹具只放在私有测试 JAR 中。

## English

Signed choices survive disconnects. A delayed response checks the same charter. Use Shift + J and C to locate a nearby counter. Gold marks doors and green marks counters. Approach the keeper to trade. The coffer holds coins and the separate budget funds strategic operations. Expansion depends on physical supplies. The military screen distinguishes national strength from the named guards available for orders.

The Windows tests above run on a separate desktop. Use a verified public pack, a Jadeport seed and a closed test world. The harness copies the input before use. Use matching client and server versions. No save reset is needed.
