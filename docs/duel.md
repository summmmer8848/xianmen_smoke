# 演武台 · 法术切磋

Minecraft 1.21.1 · NeoForge 21.1.268 · 2026-12-29

在未开放局域网的单人世界完成命格选择，收功后面向前方约 8 格的平坦空地。站稳按 **G**，或在聊天栏输入 `/xianmen duel`。G 可在控制设置的「演武台 · 法术切磋」里改绑。原来的野外战斗仍然可用。

找不到场地时，换个方向并给左右机位留足空间。骑乘、飞行、游泳、受伤、使用物品、修炼或上一招尚未收势时无法开始。按 Esc 退出，卡在切磋状态时可用 `/xianmen duel stop`。选术等待上限 5 分钟，结算停留上限 30 秒，按正常 20 TPS 计。

**切磋期间世界仍在运行。** 训练双方有独立气血和灵力，玩家不会因对轰实际受伤、耗蓝、损坏装备或触发转生。法术不会选取周围的生物。外界伤害照常生效并结束切磋。移位、转维度、关闭界面或离开世界也会清理本局。建议在安全地带试招。

## 从第一回合开始

1. 按 **1** 施放青岚印，等金色提示亮起时按一下 **F** 或左键。催诀失败仍有基础伤害。
2. 甲士会接连发出两道火球。每击有独立的收圈提示。青色亮起按**空格**或左键闪避，金色亮起按 **K** 或右键招架。按过早也算一次。松开后再按，长按不会挡下第二击。
3. 招架一次回灵 1，两击都招架则自动镜返一次，造成 30 点伤害。混合闪避和招架可无伤，但不触发镜返。偶数回合的第二发会延迟。
4. 想先观察节奏可按 **4** 布阵。按 **Tab** 可切换固定远景。战斗结束后按**回车**重开，或按 **Esc** 回到原视角。

也可点击法术牌，或用 A / D、左右方向键选中，再按回车。玩家开局 100 气血、2 灵力，上限 3 灵力。守山甲士开局 172 气血。以下均为本版演武参数，实际平衡待确认。

| 按键 | 法术 | 灵力 | 结果 |
| --- | --- | --- | --- |
| 1 | 青岚印 | 回复 1 | 19 点，催诀再加 9 点 |
| 2 | 焚天神柱 | 消耗 1 | 33 点，催诀再加 14 点 |
| 3 | 九霄雷狱 | 消耗 2 | 三击各 16 点，末雷催诀再加 17 点 |
| 4 | 金阙护阵 | 回复 2 | 本轮两击各降至 5 点，仍可闪避或招架 |

## 实现与复测

- [DuelBout](../src/main/java/cn/xianmen/cultivation/DuelBout.java) 负责回合、灵力、命中和胜负。[DuelServer](../src/main/java/cn/xianmen/cultivation/DuelServer.java) 只允许未发布的单人世界主人进入。甲士是会话里的临时法相，无常驻实体。沿视线在已加载区块内检查 9、8、7 格的可用站位。切磋不会生成石台建筑。
- [DuelCamera](../src/main/java/cn/xianmen/cultivation/DuelCamera.java) 负责镜头占用、避障、越肩、侧拍、拉远和复位。DuelScreen、DuelHud 接管本局输入和显示。DuelPose 驱动玩家身体，DuelGuardian 和 DuelMagic 绘制甲士及法印。DuelEffects 复用原有 LumenFX、Photon 和 GrandSky，独立回收切磋特效。
- [DuelWire](../src/main/java/cn/xianmen/cultivation/DuelWire.java) 传输局号、行动序号、节拍和按键时刻。客户端不指定伤害。动作阶段逐刻同步，选术和结算每 20 刻校时。动作显示至多预测一刻。设命中为 H，催诀、闪避、招架分别接受 [H−5, H)、[H−6, H)、[H−3, H)。H−14 开始收圈，H−7 播放提示，服务端至 H+2 确认。画面与声音的端到端延迟没有做硬件测量。
- [DuelChecks](../src/test/java/cn/xianmen/cultivation/DuelChecks.java) 已接入 `build checkProgression`。可复测输入边界、补帧、重复与过期输入、混合防御、护阵、提前击倒、反击次数和胜负。
- [verify.ps1](../tools/duel-trial/verify.ps1) 仅用于开发，需 Windows 上的 PowerShell 7、ModMind 已安装的 Java 21 与游戏运行时，并先生成项目 JAR。每次提供一个不存在的新目录。它使用单独的测试模组创建离线临时世界，不读取个人存档。测试模组不会打入正式包。

```powershell
$trialDir = Join-Path $env:TEMP ("xianmen-duel-" + [Guid]::NewGuid())
& .\tools\duel-trial\verify.ps1 -Output $trialDir -Mode play -Run
```

| 模式 | 观察点 |
| --- | --- |
| `play` | 五回合，旁观铁傀儡在施法范围内。预期 54 比 0、四次催诀、一次闪避、三次招架、一次镜返 |
| `stress` | G 与命令轮换，三种原始视角，在入场、选术、施法和迎击时退出，共 20 次 |
| `loss` | 三轮不防御，战败后回车重置 |
| `controls` | 穿甲、13 点真实灵力、鼠标输入、稳镜、灵力不足、长按、探险按键及俯瞰恢复 |
| `resume` | 侧墙避障、资源重载、命令退出、封路、位移和外部伤害 |
| `scene` | 临时灯廊石台上的同一场战斗，铁傀儡移至场边 |

`-Pack -Shaders` 按分发依赖启动，`-Instance -Shaders` 读取现有实例的其他模组并搭配新构建的项目 JAR。两者都在临时目录使用项目提供的配置和资源。录制原始画面时才加 `-Capture`，1280 × 720 的五回合会产生约 4.3 GB 的无声 RGBA 数据。验证记录与待测范围见 [进度](PROGRESS.md)。

## 阶段三、四 · Boss 与国风法相

`/xianmen duel boss jiaolong` 开启玄渊蛟龙，`/xianmen duel boss shanjun` 开启赤霄山君。两者仍是演武投影，不会生成实体、改写方块或伤害存档。Boss 会在 HUD、法相模型和法术演出中显示独立名字与气血上限。

- 玄渊蛟龙使用“玄潮吐息”节拍。第一回合命中窗口为 34、64 刻，偶数回合为 27、58 刻。水墨青潮、太极水轮和鳞片盘旋共同提示收圈。
- 赤霄山君使用“裂岳扑杀”节拍。第一回合命中窗口为 29、61 刻，偶数回合为 35、67 刻。八卦镇界、北斗七星和朱砂墨痕共同提示前摇。
- 招架仍为命中前 3 刻，闪避仍为命中前 6 刻，提前输入显示为早架但不会改变服务端判定。两击都招架可进入镜返，便于调试“完美防御—反击”手感。
- `DuelMagic` 已加入水墨笔锋、八卦环、太极双鱼和北斗星链的程序化法相。场地保持现有安全空地和镜头避障策略，Boss 登场使用现地投影，方便在真实世界测试空间感。

### Blockbench / YSM 交接

`models/blockbench/ysm_player_xianmen.bbmodel` 与 `ysm_npc_resident.bbmodel` 只作为玩家和 NPC 的 YSM 交接源文件，包含身体、四肢、衣摆以及 idle、walk、parry、dodge、talk、gather 动画草案。蛟龙和山君改用 `models/blockbench/bosses/jiaolong_proto.bbmodel`、`shanjun_proto.bbmodel`，它们是普通 Blockbench 原型，不属于 YSM。当前分发实例未装 YSM，因此本版只交付玩家/NPC 源文件和命名约定，未把第三方 YSM 运行时写入正式依赖。三版 Boss 设计见 [Boss三视图设计](design/演武台/Boss三视图设计.md)。

当前已确认白色方案。蛟龙使用「雾隐玉龙」，山君使用「雪岭墨痕」。两份原型加入白玉或雪白基底、靛蓝墨纹、雾边高光和独立材质贴图，后续继续完善低模、碰撞体和攻击骨骼。

完整阶段记录见 [duel-stage34.md](duel-stage34.md)。

## 2026-12-29 · 蛟龙 C 版「雾隐玉龙」演出补充

Boss HUD 和展示名已更新为蛟龙「雾隐玉龙」、山君「雪岭墨痕」。原有命令、气血与攻击节拍不变。

蛟龙入口现在使用局部河畔演出层。近景有水岸、礁石、芦苇和落点界线，中景有四段水面、水纹和雾带，远景有三座远山。雾潮吐息按蓄势、出手、命中、收势四段表现。H-14 开始主动后拉，广角镜头保持玩家、Boss、水息和落点同时可读。`Tab` 稳镜仍可覆盖自动镜头。

Blockbench 源文件继续是普通 Boss 模型，不属于 YSM。蛟龙源文件新增七段雾脊、`mist_breath_mouth`、`water_release_mouth`、`parry_core`、`phase_halo`、`hit_center`、`death_sink`、`ink_trail_tail` 挂点，以及 `idle`、`drift`、`charge`、`release`、`hit`、`phase_transition`、`death` 动画契约。独立三视图和分镜见 [蛟龙 C 版演出方案](design/演武台/蛟龙C雾隐玉龙演出方案.md)。
