# CP9 隔离客户端验收

在已合并 CP9 的候选包上运行。沿用 [图形验收环境](README.md)，只使用测试目录、新建的离线身份和独立隐藏桌面。等待允许占用显卡的时段再运行。输入直接交给测试客户端的按键映射和页面，不移动系统鼠标。定位和发放测试预算均属夹具，不能作为生存实走证据。

## 双语与不同显示尺寸

在 `source` 下完成候选包构建后执行。每次都从新世界开始。重复同名运行会覆盖目录指针，保留各次打印出的 `PROBE` 路径。

```powershell
$env:P4_LEGACY='false'
$env:P4_REOPEN=$null
$env:P4_SEED='42'
$env:P4_PEACEFUL='true'
$env:P4_VIEW='6'
python -B tests/visits/visit.py compile
if ($LASTEXITCODE) { throw 'visit compile' }
foreach ($profile in 'en_us 640 480 2','zh_cn 1100 680 2','zh_cn 1920 1080 4','en_us 1920 1080 3','en_us 1280 720 3') {
    $env:P4_LANG, $env:P4_WIDTH, $env:P4_HEIGHT, $env:P4_SCALE = $profile.Split(' ')
    python -B tests/visits/visit.py game cp9ui
    if ($LASTEXITCODE) { throw $profile }
    Get-Content -LiteralPath .build/visits/cp9ui
}
```

## 如何判定

- `cp9ui.txt` 用一枚测试金币进入真实谷市。先将图志从 J 改到 U，再改为鼠标侧键，第二世界恢复 J。核对声望、律法、个人记录、拓境志、议事五页、扩建和商路。王朝、外交、历任、大事和纪要必须收到与本次请求、国家、筛选和页号相符的回复。
- 签令预览先等自然过期，再试切页取消。另查指定继承人和通商预览，均不签发。日穗谷市只预览两批小麦，改三批取消确认，重新预览再按 F5 核对新令牌和一批默认值，最后用侧键退出。成对的 `AUDIT` 在服务端比较签令、继承人、外交提案、任免、交易序号、币值和小麦。
- 在城门进入街区，切页、指向柜台，带着指引回标题。连续检查 20 刻的地图、权限、商铺与声望缓存清理，再开种子 0。要求 `client.log` 中有实际分辨率、语言、`desk audit` 与最终 `PASS cp9ui`。页面或快照等待最多 400 个客户端刻，开柜最多 1,200 刻。失败看最后命令、实际页面和 `failure.png`。
- `SNAP` 在判定目标状态后再等至少两帧。逐张检查 `law-*`、`court-*`、`royal-*`、`quote-*` 和 `district-*`，特别留意英文小窗的提示末尾、确认项、金额和中文高比例的重叠。通过脚本只证明状态与操作，仍需目视判断可读性。

## 已有直辖边镇时

如有此前 `.build/visits` 下的隔离测试副本，设置 `P4_REOPEN` 为该次测试名，`P4_SEED` 与原种子相同，执行 `python -B tests/visits/visit.py game cp9fief`。先核实橙旗队伍全部落营，再取预览前的名册。1.2.3 隔离样本第 90 轮尚有最后一队在途，第 91 轮抵达。首个已落营边镇须为直辖，第一位候选人可任命，王库能支付首次拨款和 50 粮，且没有在途救济。预览中核对粮 30、木 40、石 19 扣减本地暂存后的差额，以及 10 粮和 50 粮的受援镇，全部以翻页取消。未准备此副本时单列为未测。
