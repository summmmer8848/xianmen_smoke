# 仙门客户端整合包

## 安装

1. 在启动器中创建独立的 Minecraft Java 1.21.1、NeoForge 21.1.268、Java 21 实例。本轮山林与清溪城开局测试使用 6 GiB 最大堆。关闭游戏后，将[客户端 ZIP](../build/distributions/xianmen-client-0.1.0-mc1.21.1.zip)解压到这个实例的游戏目录。解压后应直接看到 `mods/xianmen-0.1.0.jar`。不要把整个 ZIP 放入 mods，也不需要另装旧版六个分包。
2. 首次启动选单人游戏，新建普通世界，选择 ReTerraForged 默认预设。使用独立实例，避免旧版 Tectonic 留在 mods 目录。参见[山河开局](valley.md)。测试时新建世界出现了实验性世界设置提示。旧存档先复制一份再试，已经生成的地形不会自动重做。更新已有 ModMind 实例时只替换仙门本体，原存档保持不变。
3. 游戏全局使用仙门 JAR 内置的三款字体。第一款方正清刻本悦宋用于主标题，第二款用于正文，第三款用于次标题。保留的 [MiSans 资源包](../pack/resourcepacks/MiSans-Xianmen.zip)默认停用。旧实例请停用 MiSans 并关闭「强制 Unicode 字体」，避免覆盖内置字体。原包署名 NUBIStudio，保留原始 TTF，把资源包格式设为 34，字体过采样从 20 调为 2。

4. 新版默认加载[汉艺 1.0.5 64×](../pack/resourcepacks/HanArt-Xianmen-64.zip)。资源包界面从上到下依次为汉艺、模组资源、默认。汉艺会影响全世界对应的原版方块。新建宗门生成承霄大殿、山门、灵田等十处建筑和院间石路，老宗门在 **V → B** 中选新蓝图增建，不会自动拆除旧建筑。

如需保留现有按键和画质，勿用整份 options.txt 覆盖旧实例。可参考[预设](../pack/options.txt)逐项设置。重新构建时，Gradle 的 clientPack 任务在 assemble 阶段收集 pack、libs/modmind 下的前置和单独构建的仙门 JAR。不要用 sources JAR 启动游戏。

在本工程的 ModMind 测试实例中，仙门本体使用 `.modmind/minecraft/mods/modmind-current-project.jar` 这个文件名。它对应客户端 ZIP 中的 `mods/xianmen-0.1.0.jar`。同一实例只保留一份，避免重复加载。按 **M** 可打开[山河舆图](live-atlas.md)，滚轮只缩放当前视角。点击「山川形胜」与「楼阁近览」切换视角，镜头先快后慢回到人物中心。每次进入远景都恢复横向 3,300 格，返回近景沿用上次近景比例。主世界远景按采样地势绘制连续山脊、河谷与平原，不显示探索雾。将鼠标移到峰顶附近可查看估算高度。地图协议已更新，联机需同步更新服务端仙门本体。在近景点「换景」切换底画，支持游戏目录下 `xianmen/atlas/backgrounds` 中的 PNG。支持自动疾跑、过桥、穿门和携船渡河。右上角小地图随朝向旋转，采用垂直俯视。

## 组合与实测

本次整合包的 mods 目录含 19 个 JAR，包括仙门本体和 18 个配套模组。整包 SHA-256 为 `e5837f8679ff95ca434d3e443410af5c569fdae4a7a824fa1f558819ee4da8ba`。

整合包中的 `reference/xunxian-0.3.0.zip` 是已获授权的源码与资源资料包，保留在 reference 目录即可。适配后的术法与模型在仙门本体中。请勿额外加载旧版寻仙 JAR。

| 附件 | 用途与一同加载的前置 |
| --- | --- |
| Sodium 0.8.15 | 渲染优化。F3 已显示 Sodium Renderer |
| Better Animations Collection 21.1.1 | 生物动画，补齐 Puzzles Lib 21.1.66 |
| GeckoLib 4.9.6 | 动画库 |
| Jade 15.11.0 | 方块与实体信息 |
| JEI 19.76.1.484 | 物品与配方搜索，补齐 MezzConfig 0.7.4 |
| More Delight 26.05.20a | 食物扩展，补齐 Farmer's Delight 1.3.4 和 Delight Lib 26.05.18 |
| ReTerraForged 0.0.38 | 取代 Tectonic。新存档中使用默认预设，原有 Lithostitched 依赖保留 |
| Distant Horizons 3.4.1 | 远景半径 192 区块，2 个工作线程，线程运行时间比 0.55。详见[预设](../pack/config/DistantHorizons.toml) |
| Waystones 21.1.48 | 传送石碑，补齐 Balm 21.0.68 |

2026-12-16 在 1440 × 900 的静默真实客户端测试。完整加载后进入超平坦世界，获得传送石碑、番茄和面包片，并在 [JEI 中检索 More Delight](screenshots/pack-jei.png)。新建普通世界，完成宗门落款并打开[宗门簿](screenshots/pack-normal-misans.png)。视距 8 时，原有 168 格俯瞰距离会只看到天空，已按有效视距调整可用上限，实测[俯瞰可见宗门](screenshots/pack-sky.png)。远距离传送后回到宗门，保存退出再进入，宗门名及数据仍可读。普通世界日志没有 ERROR 或 FATAL。联网检查更新曾出现 TLS 握手失败，未阻止本地加载。Sodium 在这台 NVIDIA 机器启用了线程优化兼容处理。

这些检查覆盖本地单人客户端，未逐项验证每个动画、配方和跨维度传送，也未验证正式联机服务器。没有把新包写入用户原来的日常游戏目录。

## 整机卡顿排查（旧版采样）

本机为 i9-13900H、32 GB 内存。原游玩日志和这次客户端均报告 RTX 4060 Laptop GPU。12 月 15 日的旧日志中，暂停保存后出现一次内置服务器落后 26.19 秒、523 刻的警告。该警告记录游戏线程的延迟，不能据此推算整机冻结时长。旧实例尚未加载这批附件。

| 场景 | 现场读数 |
| --- | --- |
| 基线，仅仙门本体，超平坦宗门和俯瞰 | 采样时系统仍有约 16 GiB 可用内存 |
| 完整组合，启动到主菜单 | 约 60 秒共 32 次采样，Java 工作集最高 1322 MiB，可用内存最低 12321 MiB，未见持续占满 |
| 首次创建普通世界 | 游戏进程 CPU 采样峰值约 50.5%，系统总 CPU 另一次采到 81%。出生区准备耗时 5759 毫秒，再次载入为 215 毫秒 |
| 远距离进入未生成区域 | 约 10 秒内游戏进程 CPU 约 14% 至 25%，可用内存不低于 10857 MiB |
| 远距离探索后回宗门暂停保存 | 内置服务器曾落后 2226 毫秒、44 刻。等加载稳定再暂停，未出现第二次警告 |

参考[启动采样](pack-startup.csv)和[世界采样](pack-world-samples.csv)。进程 CPU 用两次进程累计时间差除以采样间隔和逻辑处理器数。系统 CPU 和 GPU 计数器的刷新窗口不同，各列峰值不可相加。GPU 数值为该进程最忙的 3D 引擎。隐藏窗口下的短时读数无法推断前台全屏、长时间游玩、其他应用与电源温度对桌面响应的影响。

现有证据指向新地形生成和集中保存时的短时负载。未复现持续整机卡顿，暂不能认定单一原因。旧版采样时开启垂直同步并限制 60 帧，视距 8、模拟距离 5，Sodium 区块构建线程由本机自动选出的 10 个降到 2 个，NeoForge 早期初始化并行上限为 4。区块构建和服务端地形生成使用不同的线程，限制前者后，新地形仍可能加载较慢。

若仅在日常前台游玩时复现，可从项目根目录用 Windows PowerShell 运行 `.\tools\Measure-Client.ps1 -Seconds 120`，随后按平常方式开游戏。脚本只读取 Java 进程和系统性能计数器，在 build/diagnostics 生成带时间的本地 CSV，不录屏、不采集命令行、不联网。多个 Java 进程按 PID 分列，也可用 `-GameId 数字` 只记录指定进程。对照卡顿时间和当天的 latest.log，重点看 Java 与系统 CPU、3D 引擎、可用内存、分页读入和磁盘队列是否同时持续升高。缺少 GPU 计数器时该列留空。

## 汉艺适配与实测

当前项目使用 [汉艺 1.0.5 的 NeoForge 适配版](hanart/README.md)。开启连续纹理需要配套模组。现有实例可以单独合并[汉艺安装包](../build/distributions/HanArt-64-NeoForge-1.21.1.zip)中的 mods 和 resourcepacks。使用[同场景实机对照](hanart/index.html)可核对 1.20.1 和 1.21.1 的表现。运行目录为 .modmind/minecraft，客户端 ZIP 由 clientPack 任务收集 pack 和 libs/modmind 下的文件生成。

[打包脚本](../tools/hanart_pack.py)接收原始 HanArt_tex_1.0.5_64.zip 和可选输出路径。用 [verify.py](../tools/hanart-compat/verify.py) 依次传入原包与输出包可复核贴图和规则。兼容层源码及 [PowerShell 构建脚本](../tools/hanart-compat/build.ps1) 位于 tools/hanart-compat。请在项目根目录使用已准备好的 ModMind Java 21 运行库和构建缓存。旧版移植包备份在 build/hanart-ctm/before。

### 早期玩法测试记录

构建后在独立超平坦测试世界加载汉艺与 MiSans，实测宗门创建、俯瞰旋转和退出、八张蓝图、炼丹与炼器基座、药圃首收、春禾入住和新灵田派工。测试用指令定位、催熟首茬、补齐弟子舍和备种。未在旧存档内执行迁移或替换。详见[建筑和快捷键说明](play.md)。


### 旧版平地院落实测

在独立超平坦世界加载汉艺与 MiSans，经 /xianmen start 创建宗门。营建簿登记十处建筑。检查了双池、大殿题字、更名、人物与门人信息、仓库和比武台覆盖建造。试建比武台时，原地的牛移到台外，生命仍为 10。未修改玩家存档。

[开局全景](screenshots/court-overview.png) · [山门](screenshots/court-gate.png) · [殿前双池](screenshots/court-main.png) · [改名后](screenshots/court-edited.png) · [建筑名册](screenshots/court-register.png) · [红色覆盖预览](screenshots/court-red.png) · [移位检查](screenshots/court-move.png)

### 光影设置

当前默认启用 MakeUp Ultra Fast 9.6b 的清溪城自定义设置。Helian Sundial Lite 已单独保存性能设置。Sodium 的「树叶质量」设为「精美」，全局画质保留「快速」。[查看最初的树叶透明度测试](hanart/helian/index.html)。

两套光影共用 Sodium 的精美树叶。MakeUp 保留动态阴影、树叶摆动和体积云，减少云层采样，简化倒影，关闭泛光与环境光遮蔽。Helian 采用 1024 阴影贴图，关闭动态模糊、屏幕空间反射、体积光和 VBGI，水面颜色会更深。

同一清溪城区块副本，2560 × 1440，RTX 4060 Laptop GPU，渲染距离 8 区块。关闭垂直同步，测试上限 260 帧。每个机位预热后采样约 7.2 秒，实际游戏保留原有 60 帧上限及垂直同步。

| 预设 | 城主府前 | 北镖局 | 曲茶楼河岸 | 平均帧率 |
| --- | ---: | ---: | ---: | ---: |
| MakeUp Low | 81.4 | 101.6 | 105.0 | 96.0 |
| [MakeUp 优化](hanart/shader-presets/MakeUp-performance.txt) | 86.3 | 108.0 | 123.9 | 106.1 |
| Helian 原预设 | 39.3 | 41.6 | 36.9 | 39.3 |
| [Helian 优化](hanart/shader-presets/Helian-performance.txt) | 54.8 | 63.0 | 62.9 | 60.3 |
| [Helian 保留河面倒影](hanart/shader-presets/Helian-river.txt) | 48.9 | 53.4 | 52.1 | 51.5 |

选择对应的光影包后，可在 Iris 光影包设置中导入上表的文件。固定机位数据只用于比较，移动中加载区块的帧率会有变化。

使用 [Iris 1.8.14 beta 1](https://modrinth.com/mod/iris/version/KduFYu4t) 和 [MakeUp Ultra Fast 9.6b](https://modrinth.com/shader/makeup-ultra-fast-shaders/version/lmC9ppNR)。下方为调整前的 Low 预设截图。O 打开光影菜单，F8 开关，F9 重载。已有实例若保留旧键位，可在控制设置中检查 Iris 快捷键。光影属于客户端内容，不放入服务端。

[白天实机截图](screenshots/makeup-hanart-low.png) · [黄昏实机截图](screenshots/makeup-hanart-dusk.png)
