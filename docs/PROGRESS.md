# 模块进度 · 2026-12-26

[接手规则](../AGENTS.md) · [交接摘要](HANDOFF.md) · [决策依据](DECISIONS.md)

## 2026-12-30 虚空画符参考资产修订

符形参考图已重画为透明背景的纯笔墨纹路，动作参考图改为四段关键剪影。独立 Blockbench 草稿保留 13 个骨骼、3 个定位器、12 个方块，动画 0.9 秒且 9 个动作骨骼各有 4 个旋转帧。Blockbench 状态回读和 validate 均通过，未构建、未启动客户端或服务端，正式特效序列仍未制作。

## 2026-12-29 灵鹤上下阶

正式模型、独立羽饰稿均从 9 段增加到 11 段，原动画、几何和贴图回读不变。两段新循环各 0.6 秒，16 轨各 25 帧。Blockbench 羽饰工作区新增动作校验通过，工具不支持重开文件，磁盘文件另行回读。构建断言检查腿部轨道和首尾闭合，打包后动画 JSON 与生成文件一致。构建、专服启动稳定 15 秒通过。隔离客户端骑乘正式外观，连续上五级、下五级，Y 从 101 升至 106 再回到 101，OnGround 为 1。另测空格起飞与下蹲降落。见[侧面实录](concepts/linghe_stairs.mp4)和[上阶截图](concepts/linghe_stairs.jpg)。未测多人或羽饰版实机。

## 2026-12-29 灵鹤外观预览

[独立模型](../models/blockbench/linyuan_crane_plumage.bbmodel)收紧下腹，新增 69 个羽片网格，调整眼形、眉羽与丹顶。[侧面](concepts/linyuan_plumage_side.png)和[斜前方](concepts/linyuan_plumage_view.png)均为 Blockbench 静态视图。预览场景校验零错误、零警告，279 个网格与成品对照，分组和 UV 一致，顶点分量误差小于 0.000005。成品与原文件的 46 个分组、9 段动画、内嵌贴图一致。未改游戏版，未测动画穿插和骑乘。

工程为 Minecraft 1.21.1、NeoForge 21.1.268、Java 21，模组版本 0.1.0。

## 2026-12-28 · 清竹界面

已将[清竹稿](concepts/ui-qingzhu/index.html)接入模组。[实机图册](concepts/qingzhu-ingame/index.md)收录 33 张 1600 × 900 截图。J 的属性、功法、招式、突破与 K 的山门、门人、仓库、宗务、经营、营建采用同一套山水、书封、印记和文字布局。主界面使用玩家实体、紧凑装备位和三条命格。疏竹血条与快捷栏、抽取与传承、开场接印与取名、人物对话与交易、工坊、任务、地图和加载页也已接入。

隔离测试 `bd2c0340-6f78-4a95-b00d-b74b0d4afbfa` 走过重生传承、再次确认三项词条和炼丹炼器界面。复测 `3ea56d1a-4586-4af6-abb1-f21759618ec5` 锁定第一项「剑灵精通」，重抽其余两项，确认后在个人页核对三项。用测试灵钱借物修行并晋升至铜皮境，装备《听泉经》，装配八招，C 选择飞剑，F 释放。检查了门人模型头顶、交易页、借物面板、突破反馈和 K 六页。

飞升境之后无需仪式，突破页仅在跨境需要仪式时读取时长。构建的 checkProgression 校验全部练气与武道阶段、106 个词条、5,000 次抽取和三种重生继承。JAR 内 18 个清竹界面资源与源码目录逐项核对了文件长度。

构建与专服检查 `2336a8e9-a778-441a-906c-ca3dd8720179` 通过，专服就绪后稳定运行 15 秒。隔离客户端 `048e66ce-86bc-4ead-b3f2-99f1bff517b4` 从凡人升至洞府境圆满，检查锁定切换、命格详情、凝道基晋升和三魂结丹中断。之后仅调整客户端材料图标间距及仪式提示，构建与 checkProgression 再次通过。成品客户端 `c087ab34-536a-465e-b36e-149b3940ea54` 复测静立 30 秒晋升、七项材料同屏、雷劫倒计时和主动中断。修为 450 → 405，七项材料数恢复，冷却 300 秒。模组 JAR 与客户端分发包内的 JAR 做 SHA-256 比对一致。实机图册面板 b9dd95cd-0310-4c30-8c5a-b3d8f0c69c14。

未逐一实测后续高境界、所有交易与配方、不同分辨率及多人同服。

## 2026-12-28 · 灵鹤「临渊」

2026-12-28 坐姿返修，双腿分开向前伸，膝盖微屈，手臂在空闲时自然垂放。飞行与操控逻辑保持原样。构建通过，隔离客户端 `1e56f714-20ac-4c5c-b434-66c5b6ba1bfa` 用 /ride 调整视角核对[地面姿势](concepts/linghe_rider_relaxed.png)和[飞行姿势](concepts/linghe_flight_relaxed.png)，复测空格起飞、A 转向、蹲键落地。侧视角抬翼时会短暂遮挡腿部。未复查护甲与持物组合。

### 初版骑乘与操控

新增右键骑乘、[骑手坐姿](../src/main/java/cn/xianmen/cultivation/CranePose.java)及[控制输入](../src/main/java/cn/xianmen/core/CraneInput.java)，在灵鹤实体服务端计算移动。W/S 前进与后退，A/D 左右转向，空格起飞与升高，蹲键下降至落地，落地后再次按蹲键下乘。

隔离客户端 `6d794de8-c291-468e-b0d8-08f076000ebf` 右键上乘。实测从 Y=160 升至 171.50，悬停、前进、后退均保持高度，左转至 −85.5°，右转回 −9°。蹲键先降至 166.06，再落到 160 仍在背上。释放再按后落脚在旁边 Y=160。由侧视图发现收翼时靴子嵌入覆羽，随后调大地面膝部外展角度。

最终构建通过，隔离客户端 `a527bbbf-ae81-4a89-b766-abd175497f61` 复测右键上乘、[起飞和转向至落地](concepts/linghe_controls.mp4)、再次蹲键下乘。另用 /ride 固定侧视角检查[收翼坐姿](concepts/linghe_rider.png)和[飞行前倾](concepts/linghe_flight.png)。独立服务端任务 `2feb8dc7-13a4-4187-b555-701aaf5487ee` 就绪后稳定运行 15 秒。未实测多玩家、全套护甲与战斗动作组合。

### 骑乘开发前的实体测试

独立服务端启动验证通过，任务 `4771cf19-4b5d-4d58-a9a3-a1999cb730f1` 就绪后稳定运行 15 秒。

2026-12-28 隔离客户端 `9de707ac-caaf-458c-a767-307c9b279a53` 实测[同框比例](concepts/linghe_ingame.png)、[命令试坐](concepts/linghe_seat.png)、召唤、刷怪蛋生成、夜间休眠与空中拍翼。关闭 AI 的灵鹤站在实心地面时不再误判飞行。原版 /ride 测试从 19:16:23 至 19:16:40，有乘客时只循环前 6 秒直颈待机。未逐项验证转向动作或多人联机。

[灵鹤实体](../src/main/java/cn/xianmen/core/Linghe.java) 和[客户端渲染](../src/main/java/cn/xianmen/core/LingheRenderer.java) 已接入。用 `/summon xianmen:linghe ~ ~ ~` 或创造模式灵鹤刷怪蛋生成。白天待机、理羽、单脚站立和散步，夜间静止入眠，天亮醒转。离地时按朝向变化切换直飞与转弯，下降时减速。尚未开放骑乘。构建通过，JAR 包含实体、渲染器、刷怪蛋模型和中英文名称。构建资源与源模型比对 11156 面、6264 个关键帧和内嵌贴图一致。

[九段完整动画](concepts/linyuan/all.gif) 按保存模型原速各播一遍，共 34.2 秒。依次为[待机与理羽](concepts/linyuan/idle.gif)、[行走](concepts/linyuan/walk.gif)、[单脚站立](concepts/linyuan/one_leg.gif)、[直飞](concepts/linyuan/fly.gif)、[左转](concepts/linyuan/turn_left.gif)、[右转](concepts/linyuan/turn_right.gif)、[入睡](concepts/linyuan/sleep_in.gif)、[休眠](concepts/linyuan/sleep.gif)、[醒转](concepts/linyuan/sleep_out.gif)。离线渲染 640×496，20 帧/秒。回读校验 684 帧的编码长度、显示时长和分段顺序，逐段抽看。未修改模型或启动游戏。

[当前模型](../models/blockbench/linyuan_crane.bbmodel) · [本次理羽与直飞原速对照](concepts/linyuan_preen.gif)。左侧截取 idle 的 6 至 14.4 秒，右侧循环播放 1.2 秒的 fly。动图按保存文件的网格、贴图和轨道离线渲染，20 帧/秒，共 168 帧。左右转弯保留两翼差动。继续编辑请重新打开保存文件，预览标签中的第二次理羽尚未微调落点。

Blockbench 调整落点前校验 0 错误、0 警告。最终文件回读 210 网格、46 组、9 段动画、226 条轨道、6264 个关键帧。7 个循环首尾数值吻合。逐段取 25 个姿势做三角面连接检查，225 次均连通。三次梳羽抽查 11 个时刻，喙尖与覆羽表面竖向差值绝对值小于 0.07 模型单位。未穷尽局部穿插，未接入游戏。

### 上一版记录

[七段动作对照](concepts/linyuan_motion.gif) 按模型网格和轨道离线渲染，96 帧、4.8 秒。为并排循环，待机和单脚站立在预览中分别从 6 秒、5 秒缩至 4.8 秒。模型时间轴保持原速。

按[方案一](concepts/crane_ink_linyuan.png)更新[灵鹤模型与动画](../models/blockbench/linyuan_crane.bbmodel)。[回颈、振翅和尾羽特写](concepts/linyuan_feathers.gif) 为 6 秒离线预览，压缩了中间休眠时长。五段颈、肩肘腕和独立羽尖驱动，共 210 网格、46 骨骼组。保留 idle、walk、one_leg、sleep、fly、turn_left、turn_right 七个循环。入睡顺序为 sleep_in → sleep，醒转播放 sleep_out，两段过渡各 2.4 秒。

Blockbench 结构校验 0 错误、0 警告，静态视觉评分 86。内置飞行重叠检查达到 location-limit。独立解析保存文件核对 225 条轨道、4335 个关键帧、纹理 UV 和循环首尾。九段各取 25 个时刻，三角面连接检查均未发现脱落。未排除局部穿插，未接入游戏或测试实体控制。

## 青龙偃月刀四段普攻

- 关节更新采用 GLV2，逐帧驱动肘部和膝盖，校正落脚高度及持刀点。第一人称重新定位主副手与上臂，减轻近景刀光遮挡。已对照左右手第一人称、第三人称和铁甲截图。
- 已替换旧版三段。持刀按攻击键依次触发挥斩、反挑、旋身突刺、蓄力腾身下劈。当前段内可缓存接下来的三次输入。每段结束后另有 10 刻续接时间。挖掘持续事件不推进段数。
- 原片 211 帧、三个网格、九个效果通知和源纹理的映射见 [案例文件记录](CASE_EFFECT_ADAPTATION.md)。修复转身时躯干翻转，第三、四段加入副手握杆约束。保留原版玩家、当前皮肤和真实主手物品。
- ModMind 托管构建、checkProgression、ParticleFXLib 78 项测试、LumenFX 6 项严格检查通过。游戏实例 JAR 已核对哈希。
- 隔离客户端使用主手按键输入完成四次命中。铁傀儡生命值 100 → 90.55 → 85.64 → 75.84 → 66.39，为时点观察值，包含其他模组属性影响。最终按服务端逐刻记录复核，铁傀儡计时第 43、54、73、93 刻发生四次主要伤害，中间另有两次各 0.35 的生命值变化。完成第一人称、第三人称前后视角、左右手和换武器取消测试。四条消息延迟至同一刻后，四段第 1 刻分别在测试计时 506、520、532、549 被观测到。

## 验证边界

未开展真实多人服、额外光影组合或长时间压力测试。渲染迁移不保证与 Unreal Niagara 逐像素一致。


## 2026-12-27 · 继续验证

- ModMind 已启动，External MCP 已选择 `D:\ModMind Projects\xianmen_smoke`。
- 最新托管构建任务 `d09fbc2e-6722-4c4b-a83a-e2c015c63886` 返回 `success=true`，并同步当前项目 JAR。clientPack 也已由构建更新。


## 2026-12-27 · UE 网格接入、玩家绑定与 MCP 同步

- 四个 LumenFX 阶段使用实际解出的 `.lfmesh`，严格校验均 ERROR=0、WARN=0。隔离客户端实测显示环形网格，伤害第 10 刻生效，命中约 100 -> 90.1。
- MCP 托管构建成功并同步项目 JAR。构建产物和 ModMind 当前项目 JAR 的 SHA-256 均为 `44154952008A051F7C929A5D44A2139FF5634EBC1B8A7A8D325F0ED6C253D139`。多人和外部光影尚未实测。

## 2026-12-27 · 参考视频对齐与最终同步

- 读取 `output_multi_video_1798376290853_1798376300251_S.mp4`，确认蓝色聚能、地面涟漪、白色多道斩线和末段蓝色雾场四个节奏节点。
- 增加低面积半球网格、雪粒和多道斩线层，移除会形成矩形边界的大面积雾面精灵。四个原生阶段严格检查均 ERROR=0、WARN=0。
- 隔离客户端 `dome4` 运行完成，玩家模型、刀弧、地面环和斩线均可见，LumenFX 预热 `meshes=6/6`、`failed=0`。
- ModMind 托管构建和同步完成。最终 JAR 哈希为 `C742B6753A79FDE58D071C0F1721AA63C1529C71900EBFEE346DEC7471C37F71`。


- 最终资源哈希更新为 C742B6753A79FDE58D071C0F1721AA63C1529C71900EBFEE346DEC7471C37F71。最后隔离运行日志完成四次施放，自动截图写入异常，已保留此前可读的 domefixed 截图。


## 2026-12-27 · 术法与 LumenFX 最小接入

- Historical notes once listed a ten-spell extension. It was rolled back on 2026-12-28. Current spells.json keeps only original entries 1-16.
- 保留 fenxin、ningshuang、jinglei 以及 glaive_trail、glaive_ground、glaive_slam。10 个新效果使用已验证的 LumenFX 内置 color shader 结构，未新增纹理、GLSL 或 lfmesh 依赖。
- ModMind 内容校验返回 success=true、errors=[]、warnings=[]。托管构建任务 d2f3f235-689f-4a87-afea-cae93c418f0f 返回 success=true，产物为 build/libs/xianmen-0.1.0.jar。

## 验证边界

新十招尚未逐招在隔离客户端施放或截图验收。target all 与 combat 预算未由本次资源校验单独提供可核对字段，保持未验证状态。未修改三份只读设计文档。


## 2026-12-28 ? ????

- Current source state removes the ten added spell registrations and restores the original 1-16 book and castFx numbering. SpellPort uses FIRST=16 and castFx=id-FIRST.
- SpellInk no longer contains the ten-path table or LumenFX spawn call. The six retained effects remain in the project and their glaive texture references resolve.
- Static checks passed for JSON count, removed path search, retained effect presence, and retained texture closure. Build and game launch were skipped by the work order.

## 2026-12-28 · Unity 五招和 Photon 2

- 用户要求从 100 Special Skills Effects Pack.unitypackage 选 5 组做招式。主包共 100 组、312 个预制体、1183 个粒子系统。复刻难度估计为较易 11、中等 23、较难 66。主包有 16 组引用待核，所选五组均无此问题。
- 保留 spells.json 旧 16 条及原书籍编号。新增 shufa_017 至 021，对应书 32 至 36。A08 裂地斩有范围伤害和点燃，A17 幽渊禁强减速，A36 绯影乱刃定点两击，A38 金阙护阵提供阵内抗性，A44 净水诀灭火、清一项负面和分次治疗。角色达到首境后可从创造栏搜索招式书并右键学习，按 J 进入招式页选位装配，按住 C 选招，松开后 F 施放。
- FiveArts、SpellPort 和 Scripture 处理判定和持续效果。ArtEffects、SpellInk 负责 Photon 播放、图标和回收。assets/xianmen/fx/arts 内有 5 个 fx 共 34 层，textures/arts 内有 10 张原图，SHA-256 均匹配。[图层和贴图来源](five-arts-mapping.json)含原包路径、GUID 和源参数。build.gradle、模组元数据、ModMind 两项依赖清单、libs/modmind 和测试实例已接上 Photon 2.2.11 与 LDLib2 2.2.45。
- Gradle build checkProgression 通过，构建时项目 JAR、ModMind 实例和客户端 ZIP 内项目 JAR 的 SHA-256 均为 56A21E5E39EBA45ABA51EA62C728155FFAE34C43A73A55202815902E3C9688AB。隔离试验前两轮无光影和 MakeUp 均通过，换图标后又通过两轮 MakeUp 测试。最后一轮与实例全部 25 个 JAR 哈希一致，另带隔离测试探针。远景 3.5.0 查更新超时，退出正常。分发 ZIP 原配置用远景 3.4.1，未按该组合另测。
- 在单人平坦测试世界通过右键事件及游戏网络请求自动验证学习、装配、冷却、熟练度、命中、着火、减速、二段伤害、抗性、净化回血和活动列表清空。未覆盖实际多人、持续性能或手工按键。MakeUp 9.6b 下 Photon 的 ENCODED_TARGET 在后期后叠加，不参与光影泛光、景深和雾。未逐帧对照 Unity。工作区 outputs/仙门五招/百技录.html 有截图和清单，.work/unity-photon-probe/skills100/five/live/trial4/output.log 有验证记录。

### 2026-12-28 · 分发包远景组合补测

- 并行界面更新仅改变 Hud、Dao、Dao$Stats 和 DaoPage 四个 class，五招实现与素材未变。构建、ModMind 实例及 ZIP 内项目 JAR 的 SHA-256 为 49B32058014D89D1D867D3594B4DFB6ACF6857AC6DBD4C778FF88F424064AF4C。ZIP 全部条目通过 CRC 校验。
- trial5 被 Distant Horizons 3.4.1 更新窗口阻挡。trial6 仅在隔离测试目录停用该版本更新检查，使用与分发 ZIP 完全一致的 25 个模组和额外测试探针通过同一组单人施放检查，日志以 PROBE COMPLETE 确认。没有更改实例或发行包的更新配置。ModMind 实例远景 3.5.0 已在上述前一版项目包验证。

## 2026-12-29 · 两式远程大招

- shufa_017 和 019 对应书 32 和 34，原位替换为焚天神柱和九霄雷狱。保留旧 16 条和幽渊禁、金阙护阵、净水诀，其余 19 条 JSON 逐项一致，三招 Photon 文件一致。变更 FiveArts、ArtEffects、GrandSky、SpellInk、spells.json、fx/arts、textures/arts、[图层与来源](five-arts-mapping.json)。旧两招 fx 和四张专用图已备份并移出，未改用户存档。保存的自定义名书物品可能显示旧名，数字书籍 ID 不变。
- 基于 A03 和 B24 的天火、落雷，19 和 23 层 Photon 配合天空法阵、螺旋光柱和分叉雷霆。原包材质和屏幕折射未原样移植。来源与四条噪声采样曲线见映射。两式均配置基础距离 24 格、半径 6 格、每次最多 12 个目标，首境、1 灵气、1 秒基础冷却沿用现有体系。天火引燃 4 秒，雷狱每隔 16 tick 一次，共三击。命名和数值待确认。
- Gradle build checkProgression、客户端 ZIP CRC、测试包与分发包 25 个模组比对通过。JAR、分发包内项目 JAR、实例项目 JAR 与两次隔离实机包 SHA-256 均为 B4D855AB7DBCD1E9563330593B252D7B7BC40080851156B53F22862EFB8CB9ED。修正几何朝向后，MakeUp 9.6b 配远景 3.4.1 以及无光影无远景复测均通过。前者只在测试目录关闭版本检查。18 格施放，中心与距中心 5.5 格目标受伤，约 7 格目标无伤，雷霆三击和效果回收通过。工作区 .work/unity-photon-probe/skills100/grand 下 live/pass2、plain/base2 有日志，prior 有旧包备份。outputs/仙门五招/百技录.html 可看五个阶段截图。
- 未验证多人、持续高频施法和新包在 ModMind 远景 3.5.0 下的表现。公开分发原包素材的权限尚未核对。


## 2026-12-29 · 演武台 A / B，单人术法切磋

- 用户要求开始前两阶段，双方先用法术。已完成 [玩法与复测](duel.md)。G 或 `/xianmen duel` 在原地进入。越肩、侧拍、稳镜、避障和复位接入真实玩家。临时甲士与玩家用独立数值，四式、两种双火球节奏、催诀、闪避、招架、双架镜返、胜败重开与中止已接通。没有改野外伤害规则、原招式表、书籍或用户存档。
- `Duel*.java` 负责规则、协议、会话、镜头、动作、HUD 和表现。修改 Cultivation、Channel、Folio、ArtEffects、原有施法忙碌检查、姿势与持物、物品栏锁及 G 键本地化。DuelChecks 接入 Check，Gradle 继续按 Java 断言运行。tools/duel-trial 为独立测试工具。镜头曾随旧快照停顿，光影录制中曾发生按键早于服务端和回放提示倒退。已改为动作期逐刻上报并限制预测，增加时钟和边界回归。
- 真实工程 `build checkProgression`、JAR 与 ZIP CRC 通过，ZIP 内 25 个模组与分发组合实测副本逐一一致。工程、实例、分发包内 JAR 和下列 7 个最终实测副本 SHA-256 均为 `A3A5E9418F03DBF152C5BDDBEDB2A3DD23165A74410C5600B3E1FBB238A6CDB2`。原 JAR 备份在协作区 `.work/spell-duel/prior`。
- 实机为脚本操作的独立单人客户端。协作区 `.work/spell-duel/runs` 下 court4 与 actual 分别使用 MakeUp 9.6b 配远景 3.4.1 和实例远景 3.5.0。五回合 54 比 0，催诀 4、闪避 1、招架 3、镜返 1。actual 的范围内旁观铁傀儡 100 血、未着火，角色气血与武器耐久不变。court4 中铁傀儡曾随区块卸载，已按 UUID 重新定位并核验。final20 三种视角分别 7、7、6 次恢复。finalKeys 穿甲与 13 点真实灵力、稳镜、鼠标、长按和 JAR 现有 K、C、空轮盘 F 换手、偃月刀左键、V 俯瞰通过。finalRecovery 靠墙、重载、命令中止、封路、位移、外伤中断通过。finalLose 战败再战通过。finalLife 用协作区额外探针验证模拟失焦暂停、转下界、离开并重进临时存档后复位再开。
- [本地试法指南](D:/MC修仙模组制作/outputs/演武台法术对战/试法指南.html) 可看 38.7 秒无声实机片段。灯廊仅在测试世界取景。现阶段限未发布的单人世界，未接真实养成、掉落、多人或任意生物。按键为脚本注入，未测手动反应和设备音画延迟，平衡待确认。

## 2026-12-29 · 演武台阶段三、四 Boss 与法相

- `DuelBout`、`DuelServer`、`DuelWire`、`DuelHud`、`DuelMagic`、`DuelGuardian` 增加 `BossKind`、蛟龙/山君独立节拍、命中提示、Boss HUD 和投影模型。新增 `/xianmen duel boss jiaolong`、`/xianmen duel boss shanjun`，仍不生成实体、不改方块、不伤害真实玩家。
- 程序化表现加入水墨笔锋、八卦环、太极双鱼、北斗星链。Boss 场地沿用安全空地、避障镜头和淡入收束，剧情台词和专用地图标记待确认。
- YSM 源文件收敛为两个：`models/blockbench/ysm_player_xianmen.bbmodel` 与 `ysm_npc_resident.bbmodel`，只覆盖玩家和 NPC。蛟龙、山君移至普通 Blockbench 原型 `models/blockbench/bosses/jiaolong_proto.bbmodel`、`shanjun_proto.bbmodel`。新增[Boss三视图设计](design/演武台/Boss三视图设计.md)，每个 Boss 三版，每版含正面、侧面、背面方案。当前实例没有 YSM 运行时，未宣称已完成 YSM 客户端接入。
- 用户确认两名 Boss 都采用白色 C 版。蛟龙「雾隐玉龙」与山君「雪岭墨痕」已开始普通 Blockbench 建模，新增白色材质、靛蓝纹样、雾鳍/白鬃和云爪元素。YSM 范围仍只覆盖玩家与 NPC。
- `DuelGuardian` 实时法相已切换到白玉/雪白加靛蓝纹样。正式工程 build checkProgression 与两个白色 Boss 隔离客户端入口均通过，当前实例 JAR SHA-256 为 `6ECF44F740199CD9A59FDA3B61672626AEBA68993DE7D763C8930031080A3A8C`。
- staging 工程 `classes`、`checkProgression` 通过，Boss 身份、气血、命中窗口、招架窗口和玩家/NPC、Boss 原型 `.bbmodel` JSON 解析通过。隔离客户端 `boss_jiaolong`、`boss_shanjun` 均通过，尚未测带 YSM 的客户端、多人与手动设备延迟。
- 隔离客户端 `boss_jiaolong`、`boss_shanjun` 均通过。日志确认命令入口和 HUD 身份，退出后相机、玩家气血、旁观铁傀儡、灵力和手持物复原。探针改动只在 `tools/duel-trial`，不打入正式包。

## 2026-12-29 · 宗门建筑四阶段第一条垂直切片

- `BuildingStages` 已加入四阶段、施工 NBT、仓箱材料扣除、在线 tick 推进、施工中断标记和营建簿显示。大殿与弟子舍支持从破败逐级升级，站点蓝图记录也支持阶段字段和升级操作。
- 新世界的 `Valley` 与手动 `CompoundPlan` 起始布局只保留大殿和弟子舍，旧存档阶段字段按名门兼容迁移。升级外观采用确定性分块修复，避免随机重建造成存档差异。
- `compileJava`、`checkProgression`、`assemble` 均通过。完整 `build` 的远程 artifact 下载受 TLS 阻塞，未把该网络失败误记为源码失败。
- 未测：阳朔存档低 Y 隔离实机、建筑升级外观截图、灾害真实打断、多人施工同步和最终数值平衡。

## 2026-12-29 · 建筑阶段效率效果补充

阶段倍率已接入生产型灵田和矿区，四阶段倍率为 70%、85%、100%、120%。最终离线 `compileJava`、`checkProgression`、`assemble` 通过，JAR SHA-256 为 `DEC0B2CCF16E22D706CC1C9A1190CF4D772F659600CD961FDF71386089CC15E3`。容量、新功能和灾害真实打断仍待后续实机。

## 2026-12-29 · 完整构建验证补充

完整 `build --offline` 已通过，包含 `createMinecraftArtifacts`、NeoForge 变换、源码编译、打包和 `checkProgression`。构建使用工程内已有本地 Maven 快照，远程 TLS 路径未复核。JAR SHA-256 仍为 `DEC0B2CCF16E22D706CC1C9A1190CF4D772F659600CD961FDF71386089CC15E3`。

## 2026-12-29 · 蛟龙 C 版河畔、镜头与 UI

用户已确认蛟龙 C 版「雾隐玉龙」继续制作。新增河畔演出层、低角度 Boss 镜头、水系雾潮蓄势与命中表现，以及低占屏行动预告条。现有 Boss 规则保持不变，新增内容全部属于客户端演出。

- `DuelArena.java` 绘制近中远景河畔层次。河面、礁石、芦苇、雾和远山由局部投影生成，不改世界方块和碰撞。
- `DuelCamera.java` 在 Boss 回合增加建立镜头、低角度中景和 H-14 主动后拉广角，过渡使用平滑曲线。
- `DuelMagic.java` 为蛟龙增加水纹蓄势、雾潮水息、水花命中环和收势回卷。招架继续显示金色太极反照，闪避保留空位掠过。
- `DuelHud.java` 增加河畔预告条，短暂显示“水势蓄于河心”、下一击倒计时和招架/闪避窗口。安全区布局不遮挡 Boss、玩家和关键落点。
- `DuelGuardian.java` 的蛟龙法相使用 1.52 倍演出缩放和七段雾脊。实时法相与 Blockbench 白玉/靛蓝设计保持一致。

完整方案见 [蛟龙 C 版演出方案](design/演武台/蛟龙C雾隐玉龙演出方案.md)、[蛟龙 C 版分镜](../outputs/演武台法术对战/阶段三四Boss/蛟龙C演出分镜.html) 和 [河畔场地方案](../outputs/演武台法术对战/阶段三四Boss/河畔场地方案.html)。

### 验证边界

`build checkProgression --offline` 通过，JAR SHA-256 为 `FD625D56914F8E05E035679D06154230F1592EA6A5F16A2D68365981A3BF0394`。本轮隔离图形探针在初始化后超时，未形成新的 `DUEL COMPLETE` 日志，模型 JSON 和 Java 编译结果仍有效。多人、YSM 运行时、手动设备延迟和真实水体互动仍未验证。

## 2026-12-29 · 城市、宗门与 NPC 第一条闭环

- `CityRegistry` 持久化清溪城中心、半径和城市 ID，城市生成后自动登记。
- `WorldActors` 新增清溪城城务书吏、河市掌柜、渡口脚夫，以及宗门山门文书、山门杂役。人物由玩家靠近时按固定 UUID 懒生成，带姓名、职责和交互提示。
- 城市交互已落地宗门登记、钱币换面包、声望增长和渡口锚点记录。宗门交互已读取建筑四阶段和在线施工进度。宗门簿协议增加城市登记、声望和渡口字段。
- 完整离线构建和 `checkProgression` 通过。当前 JAR SHA-256 为 `C8864EE192C5FD291E134F30519A3DA075AEF0B624DC6E4385EAA3CCE1C65257`。
- 仍未验证阳朔存档低 Y、城市全部生成、多人同步、真正河运和首章任务。人物 GUI、复杂交易表和城市声望分级保留到下一阶段。

## 2026-12-29 · 城市发现兼容与最终构建修正

特殊种子旧存档现在会在清溪城中心区块可用时自动补写城市登记。最终完整离线构建和 `checkProgression` 通过。JAR SHA-256 为 `86FCFFC9381F7B39CC7BD60DB711498CD9A1C390B94F39CB01EAFA3B63A4B288`，客户端 ZIP SHA-256 为 `B973B3B5C6BC2FE04273705359B58457F1CBC0DA4571F2A4524D68A4E6348DDC`。阳朔实机、全量城市和交通仍待后续。

## 2026-12-30 ? ???? Blockbench ????

???? Blockbench ??????????? `void_talisman_cast_review`??? 0.9 ????????? GIF ?????????????????????????live validate ? `valid=true`????????????????????????????????

## 2026-12-30 ? ????????

???? LumenFX ???????????????????????????????????????validator ???????????????????????????


## 2026-12-30 ? 本轮复验

- ???????? Blockbench ????? 12 ????13 ????3 ????1 ? 0.9 ????validate ?? valid=true ?? findings?
- ???????? LumenFX ?????7 ? emitter?? max_particles 82?0 errors / 0 warns?modmind_validate_content ???? errors/warnings?
- ?????????????????????????????????????????????????????


## 2026-12-31 ? ?????????

????????????? Blockbench ??????????????64x64 ???????????? Unity ????????????? Minecraft ???????
