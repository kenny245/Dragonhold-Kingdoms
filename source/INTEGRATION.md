# 世界兼容与王冠 · 整合修复

[Issue #5](https://github.com/kenny245/Dragonhold-Kingdoms/issues/5) · [构建与复验](README.md) · [开局、地形与已有世界](P25.md) · [治理、王令与继承](P3.md)

本分支同时提供两条开发线的功能。Minecraft Java 1.18.2、Forge 40.3.12、Java 17。只安装本分支构建的一份开发 JAR。默认主世界开启生成结构，支持推荐种子、自填种子和随机种子。已有普通生存档须由主人按 **J → Tab** 主动确认，橙旗拓境令另行签发。按 **J → Tab → 4** 管理王廷。

旧档仅在完整副本中试用。回退请同时还原原世界和匹配的程序。P2.5-D、P3-CP8 的开发记录描述各自发布时的行为，本分支的差异与复验结果列在此处。

## 整合基线 · int0

合入 [P3-CP8](https://github.com/kenny245/Dragonhold-Kingdoms/commit/31881b6bf0f3a5056b19036af23d4bc785b56e8e) 和 [P2.5-D](https://github.com/kenny245/Dragonhold-Kingdoms/commit/668e7ce046fc75f33483b7ad5c406f5e91eae321)。保留了服务器的王令处理、地块提示，以及临时测试服的主人身份、无模组旧档写入和两组场景入口。该检查点用于复现问题。

按[构建说明](README.md)准备依赖，在 source 目录依次执行。测试所用临时世界与玩家存档隔离。

```powershell
python -B build.py inputs
python -B build.py
python -B tests/links.py
python -B tests/rules.py
python -B tests/defence.py
python -B tests/quiet.py compile
python -B tests/quiet.py reuse crownWrits
python -B tests/quiet.py reuse northwind
```

在此版本做独立规则对照，使用推荐种子 `-5377699103830758403`。给中心正方形内的地块设置旧地占用位，两个轴均为左闭右开。签发拓境令后推进 1,000 轮。无额外占用或边界为 ±1,280 格时，橙旗派出 4 队，全图 32 镇。边界为 ±1,408 或 ±2,048 格时，橙旗始终 0 队，全图 28 镇。

另以两镇封地为起点，经过王令入口与经营数据存读复现以下现象。

- 强征 50 粮并到账，余粮 50、生计 80、欠额 0。发布务农令后，镇民申诉从 APPEAL 消失。
- 两任领主各退运一次，第 3 轮信任为 42 和 26。前任独自经历退运时为 16。连续 10 轮退运，直到第 11 轮才得到首条失信消息。
- 第 0 轮免征后立即延期，第 21 轮的征期推到第 41 轮，同时生成 10 粮欠款与申诉。
