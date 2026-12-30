# 演武台阶段三、四记录 · 2026-12-29

## 已完成

- `DuelBout` 引入 `BossKind`，为玄渊蛟龙和赤霄山君保存独立气血、节拍和命中窗口。
- `DuelServer` 增加 `/xianmen duel boss jiaolong` 与 `/xianmen duel boss shanjun`。入口沿用单人、安全地面、已加载区块和原视角恢复规则。
- `DuelHud` 显示 Boss 名称、气血上限、专属招式名和回合提示。`DuelGuardian` 在投影位置绘制蛟龙盘身、龙首、鳍和山君肩胯、前爪、尾部，入场和结算仍使用同一套淡入淡出。
- `DuelMagic` 增加水墨笔锋、八卦环、太极双鱼、北斗星链。蛟龙使用青潮太极与墨浪，山君使用朱砂八卦、北斗与裂岳墨线。
- `models/blockbench/ysm_player_xianmen.bbmodel` 提供玩家身体、头、双臂、双腿和衣摆骨骼，包含 idle、walk、parry、dodge。`ysm_npc_resident.bbmodel` 复用同一身体比例并改为 idle、walk、talk、gather。Boss 原型移至 `models/blockbench/bosses/jiaolong_proto.bbmodel` 与 `shanjun_proto.bbmodel`，不属于 YSM。三版三视图方案见 [Boss三视图设计](design/演武台/Boss三视图设计.md)。
- 用户已确认蛟龙 C 版「雾隐玉龙」和山君 C 版「雪岭墨痕」。两份普通 Blockbench 原型已开始制作，增加白玉/雪白材质、靛蓝墨纹、雾鳍、白鬃、云爪和独立材质贴图。

## 手感参数

服务端仍以命中刻为唯一判定。招架窗口为 `H-3..H`，闪避窗口为 `H-6..H`，收圈提示从 `H-14` 开始，最多允许两刻确认延迟。蛟龙第一回合 `34/64`，偶数回合 `27/58`。山君第一回合 `29/61`，偶数回合 `35/67`。两次招架进入镜返，混合防御只保留无伤结果。

## 场地与剧情演出

Boss 投影在玩家前方约 7 至 9 格的安全空地出现，不传送玩家，不生成建筑，不改写方块。登场顺序为淡入法相、HUD 点名、第一圈前摇、两段攻击。击倒时保留胜负镜头和墨迹收束，方便后续替换成正式过场或专用演武台。当前阶段只做可回归的场地投影，剧情台词和专用地图仍标记为待确认。

## YSM 交接边界

当前项目依赖列表没有 YSM 运行时，不能把它作为已安装功能宣称。YSM 源文件只覆盖玩家和 NPC。Boss 只保留普通 Blockbench 原型和三视图设计，不接入 YSM。接入时需要在目标实例确认 YSM 版本、许可和骨骼映射，再将玩家主动画映射至 YSM 的 `main.animation.json`，并把 NPC 骨骼名接入对应动画资源。正式包继续使用 DuelPose 与 DuelGuardian 作为无 YSM 的安全回退。

## 验证

- `classes` 编译通过。
- `checkProgression` 通过，新增 Boss 身份、气血上限、两套节拍和招架窗口断言通过。
- 玩家/NPC 两个 YSM `.bbmodel` 与两个 Boss 原型 `.bbmodel` 均能解析为 JSON，Boss 原型包含 `xianmen_ysm=false`、白色方案调色板、15/16 个元素和内嵌材质。
- 隔离客户端 `boss_jiaolong` 与 `boss_shanjun` 通过。日志确认命令入口、HUD Boss 枚举、相机接管与退出恢复，旁观铁傀儡 100 血、玩家气血 77、灵力和手持物均保持测试前状态。
- 白色版本回归已通过。蛟龙和山君的白色法相分别在隔离客户端 `boss_jiaolong`、`boss_shanjun` 中完成入口和退出检查，新的正式 JAR SHA-256 为 `6ECF44F740199CD9A59FDA3B61672626AEBA68993DE7D763C8930031080A3A8C`。
- 尚未在带 YSM 的客户端验证动画导入，也未完成 Boss 多人同步。两项均列入下一阶段风险。

## 2026-12-29 · 蛟龙 C 版「雾隐玉龙」河畔演出

- 新增 `DuelArena.java` 客户端局部河畔演出。近景包含水岸、礁石、芦苇和淡墨落点界线，中景包含四段渐深河面、水纹和雾带，远景包含三座低饱和远山。演出层不生成区块、不改方块、不进入真实碰撞。
- `DuelCamera` 增加 Boss 低角度、建立镜头和大范围攻击主动后拉。蛟龙的 H-14 至 H+12 会从低角度中景平滑拉到水平距离约 10.6、FOV 60 的广角，保证玩家、Boss、水息路径和河面环纹同时可读。`Tab` 稳镜仍保留。
- `DuelMagic` 为蛟龙加入水纹蓄势、口部水息、命中水花环、招架太极反照和收势回卷。水系表现只替换视觉颜色和水面互动，不改 `DuelBout` 的命中刻、伤害、招架或闪避规则。
- `DuelGuardian` 的实时白色法相缩放到 1.52，并将雾脊绘制为七段，增加玉角和须线挂点。`DuelHud` 增加一行低透明度河畔预告条，显示水势、下一击与 H-3 / H-6 窗口，不遮挡角色和特效。
- Blockbench 源文件新增七段 `spine_0..spine_6`、普通 Blockbench socket 组、碰撞参考和 `idle`、`drift`、`charge`、`release`、`hit`、`phase_transition`、`death` 动画契约。YSM 边界不变，Boss 仍不接入 YSM。
- 独立三视图位于 `outputs/演武台法术对战/阶段三四Boss/三视图独立/`，演出分镜和场地方案位于同级输出目录，完整说明见 `docs/design/演武台/蛟龙C雾隐玉龙演出方案.md`。

## 本轮验证

- 实际工程 `build checkProgression --offline` 通过，Boss 身份、节拍、命中窗口、招架窗口和其余既有 progression 断言均通过。
- 新 JAR SHA-256：`FD625D56914F8E05E035679D06154230F1592EA6A5F16A2D68365981A3BF0394`，已同步当前 ModMind 实例并保留旧包备份。
- 蛟龙 Blockbench 源文件 JSON 解析通过，20 个元素、8 个组、7 个动画和挂点元数据完整。
- 隔离客户端本轮在图形初始化后未进入探针世界，超时未形成新的 `DUEL COMPLETE` 证据。该限制与构建结果分开记录，暂不宣称本轮隔离画面回归通过。

## 2026-12-29 · GeckoLib 绑定与江边参考转译

- 新增普通 Boss 实体 `JiaolongBoss`、`JiaolongBossModel` 和 `JiaolongBossRenderer`，实体注册为 `xianmen_cultivation:jiaolong_c`。Boss 不接入 YSM，YSM 仍只针对玩家和 NPC。
- 新增 `geo/jiaolong_c.geo.json`、`animations/jiaolong_c.animation.json` 和 `textures/entity/jiaolong_c.png`。资源拥有 38 个骨骼节点、7 个动画和 7 个空骨骼挂点，Blockbench 源文件保留在 `models/blockbench/bosses/jiaolong_c_gecko.bbmodel`。
- `DuelArena` 增加低透明度水下蛟影，先于完整法相提示潜行。场地仍是客户端局部演出，不生成区块、不改方块、不改变碰撞。
- 新增 `docs/design/演武台/江边战斗场景参考转译.md`，记录两张参考图转译为近景岸线、中景江面、远景山水和水下层的方案。
- 现有确定性回合制继续使用 `DuelGuardian` 投影。正式实体绑定已经就绪，后续可以在副本或剧情过场中切换，而不影响当前演武台判定。

## 本轮验证

- `./gradlew.bat build --offline`：成功。使用 ModMind 自带 Temurin 21，NeoForge 产物、源码编译、资源处理、客户端 ZIP 和 progression 全部通过。
- `checkProgression`：成功，现有 Boss 身份、节拍、命中窗口、招架窗口和其他既有断言均通过。
- GeckoLib 资源 JSON：成功解析，几何 38 个骨骼、7 个动画名和 7 个挂点可见，贴图为 64×64 RGBA。
- 新 JAR SHA-256：`A084087BE6AEAAF38516053EC72EF6412B1962D8BDBB91106CF82720B37F0403`，已同步至当前 ModMind 实例 `mods/modmind-current-project.jar`。
- 未完成或风险：本轮没有新的图形客户端截图证据，Blockbench 视图捕获和演武台运行时画面仍需用户本机复核。GeckoLib 资源已编译进 JAR，但正式副本的实体生成、多人同步和最终碰撞调参仍待确认。


