# 治国有道 · 1.6.0

适用 Minecraft 1.20.1、Forge 47.4.23 和 Java 17。使用独立实例和旧档副本。服务端和客户端须使用同一构建。按键以下均为默认值，改键后以游戏里的绑定为准。

## 第一次按 J

先看左上角最要紧的一件事。遇到公仓交割异常或戒严时，优先核账或看军情。村社车队已到就能直接标出收货仓。缺料时可以查看生产设施。请区分两行数字。

- **储备缺口**表示恢复安全储备还差多少粮、木、石。库存包含已到仓的资源，可用量已经扣除预留。
- **下队还缺**同时计算储备、已承诺的开支、新队扎营和前两次建设。零缺口表示物资过关，派队仍取决于拓境令、人口、地点和安全条件。

左下角显示最近一次实际卸货量和已验收的工程。点击可在世界里找过去。分批卸货只报本次实收。店面验收后，还要有真实店主、可营业且有货，才会标出营业。

随身硬币用于当面买卖。王室钱箱的铜币需在王都公仓办理存取。军政预算用于国家开销，不能当铜币花。按 1–8 切换原有页签，点「全部事务」可找其他入口。访客只能看到公开内容。

## 离城前交代什么

| 预设 | 何时生效 | 范围和费用 |
| --- | --- | --- |
| 我自己来 | 关闭新托管 | 原有手签工单、划区和拓境令保留 |
| 离城后照料民生 | 签发人在线、有权且离境满 200 刻，返回即停 | 王都，木石合计每天 48，默认五种生产与储存设施 |
| 常驻总管 | 签发人在线且有权，在王都也可运行 | 王都和符合条件的直属镇，共用每日 48 木石 |

进入「交代国事」只会查看现行政策。点击预设先改草案，签发后生效。详细设置可以调整目标、地点、设施清单和每日限额。工区与总管都获授权的同类工程只由一方发起，同时核对两边额度。其他获准的划区工程仍能独立执行。

- 选「优先留料拓境」还需单独签拓境令。具备合适候选或正在勘验时，总管最多为下一队让出一个经营日。迷失目标、缺粮、失守或战时可提前结束。留料期间仍可亲自签单。
- 暂停总管会结束远程作业并停止新委托。暂停新拓境只阻止新队伍，已经出发的继续赶路。撤单要进入具体工单，已用材料不退，在途余料由工人带回。已撤的托管项目可在工单簿单独授权重建。两份授权同时覆盖一项工程时，日限额不足须先调整总管预算。低民心期间仍可撤回授权。
- 旧档保留原授权和清单顺序。打开新版页面不会替你开拓、改政体或重新授予托管。

## 亲自开工

从「建一座设施」进实景预览。城内农庄、城内林场就在当前辖区建设。开拓农镇和开拓林业镇会派人远行，使用独立草图。先看准星落地的位置，或按 G 在附近找三处以内的候选。优先原位，其次看入口净空、垫地、距离和已有路面。未找到合适位置可换片空地再试。

选点或旋转后会重新查验。物料不冲突时可按当前位置签发。若这份订单会让本来物资齐备的下一队无法出发，可先建、保留物资或换方案。保留物资只退出此次签发。费用、地形、工单、权限变动或超过 600 刻时须重新查验。签发超时会查工单，先确认收据再决定是否重试。

## 出门补给

- **村社来车**。现场有合格接货员时会走去签收。没有人时，君主可以在指定公仓按住 Shift 右击右栏的材料页签签收。在卸货前，车上的粮木石不能动用。离开后由同一张运单继续结算。
- **领干粮**。在本国实控王都公仓，按住 Shift 右击右上角面包，把随身的无标记面包补至最多六个。副手的普通面包计入总数，新领的只进背包。先领回个人暂存的面包。居民周转粮至少保留 24 或实际用餐人数中较大的数，同时保留工单、既有承诺和安全储备。仓内可能只发一部分或不发。其他地点只能查询。
- **找有货的店**。在「出门补给」选食物、建材或工具。店主实际可售一批且额度足够才亮起。尚未核实库存的柜台仍可在街道图按 C 查看。看到货箱在途不等于已到货，实际价格以当面交易为准。走近右击店主，按 T 切到交谈。
- **找护卫**。附近 48 格内、在视线内的实名在册护卫最多列三人，优先显示可接令者。点击指路，走近长按 V 下令。战略兵员、在册人数和眼前可接令人数分别统计。
- **陆路离城**。按 Shift + J 打开图志，进入街道图后按 B。已加载的地形会显示出口水况和建议方向，也能手动点水门。陆地采样不能保证沿途每一格畅通。遇到封路可另选一门，未加载区域标为待核。现有种子选址、商路入口和玩家建筑保持原样。

## 存档和边界

拓境账本从 31 写至 32。只有早于 31 的未交割旧档才进入历史公仓交割。公仓收据写第 3 版，旧收据沿用原规则。争议收据会保留证据并限制相关操作，请保留整档和日志。升级前应备份完整世界，回滚时恢复完整备份。不要只替换一个账本。

本轮开发未调整远期货币循环和完整军籍模型，也未重新安排任何国家的坐标。验证记录和未覆盖项见[测试说明](VERIFY-1.6.0.md)。

## Field guide

This release is for Forge 1.20.1. Use Java 17 and Forge 47.4.23. Keep a full world backup and match both client and server builds.

- Press **J** for one pressing matter, verified receipts and the three main activities. All eight tabs remain available. Your purse pays merchants. The royal coffer is accessible at a capital depot. Budget points fund government expenses.
- The first shortfall covers safety reserves. The second includes existing obligations, a new camp and its first two upgrades. A zero material shortfall does not grant an expansion charter.
- Choose **Delegate duties** to draft terms. Away mode starts after 200 ticks outside your home area. A standing steward can act at home too. Both need the authorised ruler online. These presets allow a combined 48 wood and stone per day. Sign to apply. Expansion requires its own charter. Pause either mandate separately or cancel a specific order in the register. You can revoke authority even during unrest. District and steward spending limits both apply to shared projects.
- **Build a facility** starts with a local plan. Press **G** to compare up to three locations. A croft or woodlot is local. A farm or timber town requires an expedition. A change of location, stock or authority requires another check. Giving priority to settlers leaves the competing order unsigned.
- At the seat of government, **Shift + right-click** the material tab to receive a waiting cart. Use the bread tab to top up to six plain loaves from surplus. The off hand counts toward six and only main inventory slots receive bread. Collect private returns first. Residents and signed obligations take priority.
- **Prepare to travel** points to a keeper with sellable food, materials or tools. The counter list remains accessible with **C** on the street map. Confirm price and quantity with the seller. The escort list uses actual enrolled guards within sight and 48 blocks. Hold **V** to give orders in person.
- Use **B** on a street map to look for land near a loaded gate. Manual selection remains available for boat travel. Observed land is not a promise of a clear path. No new terrain is loaded to check an exit.

Edition 31 keeps its previous permissions and does not repeat the old depot transfer. This version writes frontier edition 32 and depot journal edition 3. Restore the whole backup if reverting.
