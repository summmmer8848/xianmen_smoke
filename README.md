# 重生之让仙门再次伟大 · 山门新筑

[缓坡宗门与预加载](docs/valley.md) · [境界、藏经、阵图与百工](docs/dao.md)

[汉艺造景与门人派工的实测说明](docs/hanart-court.md)

[寻仙移植范围及操作](docs/xunxian-inspection.md)

[客户端整合包](docs/client-pack.md)默认启用汉艺 64×，全局字体由仙门 JAR 提供。默认种子 `732916235`。清溪城与大殿相距约 1,184 格，沿山门向南走可到北门。新宗门开局自带山门、双池大殿和东西侧院，石路连接各处。按 **K → 山门 → 题匾** 更名。按 **V → B** 选建筑，**K → 营建** 查派工和产出。查看[十张汉艺蓝图的造价、尺寸与操作](docs/play.md#汉艺建筑)。


Minecraft Java 1.21.1 · NeoForge 21.1.268 · Java 21 · 试玩版 0.1.0

**整合包试玩**　将[仙门客户端整合包](build/distributions/xianmen-client-0.1.0-mc1.21.1.zip)解压到全新的 NeoForge 实例游戏目录，确保 `mods`、`config`、`resourcepacks` 和 `options.txt` 在同一层。包内已有仙门本体。详见[安装方法、兼容性和卡顿排查](docs/client-pack.md)。

从接印、落款和开垦灵田开始，修好弟子舍，招募门人，经营山门。详见[试玩指南](docs/play.md)和[项目范围](docs/idea.md)。

按 **J** 打开「人物道途」。首页「属性」只看人物、装备、资质和属性。「功法」从已学功法中选装，装备才有加成，凡人一格，每大境多一格，双修取较高大境。「招式」可参悟并搭配 25 页八格轮盘，战斗只用当前页，翻页或改格后需重新选招，「突破」可借物修行或单独锻体。回到世界，按住 **C** 打开屏幕中央的招式轮盘，移动鼠标选招，松开 **C** 保留选择，按 **F** 释放。详见[修行与双修](docs/dao.md)或打开[网页交互演示](docs/design/dao/index.html)（不写存档）。按 **K → 门人** 拖动卡片任职并派工，**K → 宗务** 可自拟任务、指定材料和奖励。新版灵田有 440 个种植位。

## 在 ModMind 中构建和试玩

1. 在模组工作台打开本项目，执行构建。根目录的 [Gradle 配置](build.gradle)会编译六个模块，运行[逻辑测试](src/test/java/cn/xianmen/tests/Check.java)，生成 [xianmen-0.1.0.jar](build/libs/xianmen-0.1.0.jar) 和源码包。
2. 使用工作台的隔离客户端测试，或把上面的运行 JAR 放入独立实例的 `mods`。**不要与原版六个分包或源码包一起安装。** 旧存档请先备份并用副本测试。
3. 新建世界。新世界会在玩家进入前建好宗门。从山门循石阶上山，右键各建筑告示牌管理。完成落款后按 **K** 打开宗门簿，按 **V** 俯瞰，在俯瞰中按 **B** 选择蓝图。**H** 打开独立任务卷轴，`/xianmen` 查看当前目标。

俯瞰下按 **B → 8** 建灵田，**B → 9** 建矿区。在 **K → 营建** 选中已建的生产建筑，给已招募的弟子派工。向林青禾买灵植，向沈怀川出售灵矿。丹炉和器台的多方块核心支持不放异火直接炼制。

![十种灵植和五种灵矿的实机陈列](docs/screenshots/garden-and-ores.png)

[本次实机验证记录](docs/verification.md) · [俯瞰山门](docs/screenshots/aerial.png) · [灵田管理](docs/screenshots/garden-work.png) · [矿区管理](docs/screenshots/mine-survey.png)

## 开发入口

六个模组共用一个 Gradle 工程和[加载描述文件](src/main/resources/META-INF/neoforge.mods.toml)。修改玩法时从对应 Java 包进入，资源沿用同名模组 ID。

| 模块 | 注册和逻辑入口 | 主要职责 |
| --- | --- | --- |
| `xianmen` | [Xianmen](src/main/java/cn/xianmen/core/Xianmen.java) | 接印、院落、任务、仓库、存档与同步 |
| `xianmen_farming` | [Farming](src/main/java/cn/xianmen/farming/Farming.java) | 灵田、播种、润田、收获与入仓 |
| `xianmen_cultivation` | [Cultivation](src/main/java/cn/xianmen/cultivation/Cultivation.java) | 灵根、五维、修炼、佩饰与渡劫 |
| `xianmen_residents` | [Residents](src/main/java/cn/xianmen/residents/Residents.java) | 商人、门人、招募与派工 |
| `xianmen_workshop` | [Workshop](src/main/java/cn/xianmen/workshop/Workshop.java) | 五艺、炼制核心与火种 |
| `xianmen_sect` | [Sect](src/main/java/cn/xianmen/sect/Sect.java) | 宗门簿、经营、俯瞰与建造 |

- 客户端语言、模型、方块状态和贴图放在 `src/main/resources/assets/<模组 ID>/`。服务端配方和掉落表放在 `src/main/resources/data/<模组 ID>/`。
- 大型蓝图由 [Blueprint](src/main/java/cn/xianmen/sect/Blueprint.java) 从 `src/main/resources/xianmen/plans/` 读取。调整图纸时同步核对缩略图、编号和物料。
- 宗门持久化入口为 [Register](src/main/java/cn/xianmen/core/Register.java)，保留存档键 `xianmen_homes`。道途的两个 Mixin 在 [混入配置](src/main/resources/xianmen_cultivation.mixins.json) 注册。
- 新增 30 件物品的基础定义由「物品与装备」管理。作物与矿石注册见 [Spirit](src/main/java/cn/xianmen/core/Spirit.java)，建筑管理和派工见 [Sites](src/main/java/cn/xianmen/sect/Sites.java)，炼制见 [Kiln](src/main/java/cn/xianmen/workshop/Kiln.java)。已有跨模块注册仍保留在源码中。

查看[整理记录和验证范围](docs/import-summary.md)了解历史资料位置、构建差异与测试边界。
