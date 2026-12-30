# 宗门庭院与派工验收

新版见[山河开局验收](valley.md)。下方历史实测保留旧版庭院图供对照。

## 安装范围

使用 Minecraft Java 1.21.1、NeoForge 21.1.268 和 Java 21。完整整合包中保留原有汉艺 64×、MiSans 与 MakeUp Ultra Fast。安装后请勿再把这四个 1.20.1 的原包放进 mods。旧实例若沿用了 Iris 默认 K 键，需将切换光影改到 F8。整包自带的 options.txt 已预设 F8。

四个附件的 META-INF/mods.toml 均指定 Minecraft [1.20.1]、JavaFML [47,)。原始 JAR 无法作为当前 NeoForge 实例的运行依赖。工作台按哈希匹配时未确认平台文件。实际使用项目自身的方块、NeoForge OBJ 加载器和附件内选定的几何与漫反射贴图，保留原档。原模组的 Java 类、事件、其余物件以及法线与高光贴图没有移植。

|附件|来源命名空间|选用数|主要用途|
|---|---|---:|---|
|Hanart_mod2.3.0.jar|hanart_mod|16|青花瓷、石灯、瓦檐、屏风、狮子、神龛、鼎、古筝、笔架、库房和工坊陈设|
|shidatianwang-1.jar|dj|4|保留旧存档所需注册项，新大殿不再放置|
|rain_mod.jar|zhiwu_inf|3|梅树、山石、松树|
|zhiwu.jar|dda|2|垂柳和庭竹|

附件文件名、SHA-256、作者、原声明和变更说明见 [资源来源清单](../src/main/resources/META-INF/hanart-credits.json)。本地测试用，另行分发前请核对原作者的素材授权。新增摆件按底座定位，碰撞范围只覆盖底座，模型的树冠、衣摆和檐口可伸出底座。新宗门使用新布局。既有存档不自动覆盖建筑，旧灵田仍保留原工作区。编辑器方块预览可能缺少 OBJ、挂画和桌面实体，以下均为客户端实拍。

## 操作与验证

- [门人名册](screenshots/roster-tree.png) 中，将林青禾和沈怀川的卡片分别拖到灵植堂和丹鼎堂，服务端返回任职结果。点选门人后可派去空闲灵田或矿区，也可另行安排宗务。
- 实测给林青禾发布“巡看大殿”，设置 15 秒、消耗 3 个圆石、奖励 1 个面包。任务完成后查询大殿仓箱，圆石由 18 减至 15，面包由 12 减至 11。奖励按物品及数量记在门人的奖励记录中。[任务编辑](screenshots/duty-editor.png) 另展示了给沈怀川指定山门值守。五艺已移至 [J 个人页](screenshots/personal-arts.png)。
- [新版灵田](screenshots/farm-harvest.png) 分四片，南北宽路连接宗门。隔离测试用了指令放入 440 株星露兰并将测试世界加速至 45 TPS。门人从大殿出发，完成满田种植、收割、分批入库，再次种满。[管理页](screenshots/farm-cycle.png) 可见累计入库 1,320 份和复种 440/440。没有在用户存档执行命令。
- 分别启用与关闭光影，近距离多次观察 [NPC 名牌](screenshots/nameplate-court.png)，未复现闪烁。强逆光下亮度仍受光影影响。未做其他显卡及其他光影组合的长时间测试。
- 旧版客户端使用 4096 MB 堆上限，进入新世界，启用汉艺、MiSans 和 MakeUp Ultra Fast 9.6b，创建听澜宗。核对 [大殿](screenshots/court-front.png)、[石栏与护法](screenshots/court-terrace.png)、[瓷瓶与笔架](screenshots/porcelain.png)、[书册和卷轴](screenshots/court-scrolls.png)。25 种摆件在 10 份蓝图中合计放置 285 处。未发现相应模型加载报错。测试世界日志有 DragonFight 字段缺失提示，仍可进入世界。未测试独立服务器与旧存档升级。
- 生成器按顺序为 tools/hanart_import.py、tools/hanart_atlas.ps1、tools/hanart_plans.py。纹理以四大天王最长边 1024、其他最长边 512 的预算导入。项目内已包含转换结果，运行不需要提供附件。

完整整合包 SHA-256 为 `db0b72a1dfae3b44671cf07206b2056c1b504a0488e1603897403df2d98f1371`。包内 17 个顶层 JAR，工程 JAR 与独立构建产物逐字节相同。