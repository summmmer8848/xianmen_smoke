# 项目资料库入口

工程路径：`D:\ModMind Projects\xianmen_smoke`

这个文件是跨账号、跨 Agent 的最小上下文入口。新 Agent 先读 `AGENTS.md`，再读本文件和 `HANDOFF.md`，不需要回读旧聊天。

## 当前状态

- 游戏：Minecraft 1.21.1
- 加载器：NeoForge 21.1.268
- Java：21
- Mod：xianmen 0.1.0
- 当前招式任务：演武台单人回合术法对轰，已加入蛟龙和山君 Boss 入口、国风法相和三视图设计。YSM 只覆盖玩家与 NPC，Boss 使用普通 Blockbench 原型。

## 文件职责

- `AGENTS.md` 维护所有 Agent 必须遵守的交接、额度和只读规则
- `docs/HANDOFF.md` 保存最近一次工作的短交接摘要，包含改动、验证、未完成项和续接位置
- `docs/PROGRESS.md` 保存模块进度和已确认能力
- `docs/DECISIONS.md` 保存重要实现取舍
- `docs/CASE_EFFECT_ADAPTATION.md` 保存案例压缩包到 Minecraft 特效的素材映射
- `docs/design/重生之让仙门再次伟大-修仙模组功能框架与开发任务书.md` 是项目总纲，默认只读
- `docs/design/重生之让仙门再次伟大-开发任务清单.csv` 是开发清单，默认只读
- `docs/play.md` 是游戏规则，默认只读
- `docs/design/演武台/Boss三视图设计.md` 保存蛟龙和山君各三版正面、侧面、背面方案

## 交接规则

任何 Agent 完成实质修改、构建、测试或发现限制后，都要更新 `docs/HANDOFF.md`。修改模块状态时同步更新 `docs/PROGRESS.md`，改变实现取舍时同步更新 `docs/DECISIONS.md`。只有 Codex 在额度将尽时需要额外提前保存进度，这条规则不要求其他 Agent 处理额度。

## 当前案例素材

案例文件来自 `D:\BaiduNetdiskDownload\课程配套文件\案例配套文件.7z` 和 `案例源文件.7z`。案例核心是 Unreal 的 `抢男_四连击.FBX`、`Trail73.PNG`、`T_Sword_Slash_03.PNG`、`Ink_016_tex.PNG` 与 Niagara 系统。迁移限制和映射见 `docs/CASE_EFFECT_ADAPTATION.md`。

## 续接命令

对话只说“继续”时，先读 `HANDOFF.md` 的最新 `待验证`，然后继续其中仍获授权的项目工作。完成后更新交接摘要，不要只在聊天里报告进度。


## 2026-12-29 · 当前演武台 Boss C 版更新

- 蛟龙 C 版「雾隐玉龙」已完成独立三视图、可编辑普通 Blockbench 精细源文件、河畔演出、雾潮水系招式、Boss 镜头和低占屏预告条首版。
- Boss 仍使用普通 Blockbench 原型和程序化安全投影。YSM 只覆盖玩家与 NPC，当前实例未安装 YSM 运行时。
- 规则保持原样，构建通过。下一次接手先读 `docs/HANDOFF.md` 末尾的验证边界，再进行可进入演武台客户端的画面复核。
