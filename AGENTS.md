# 项目技能

用户点名 `ponytail` 或 `$ponytail` 时，读取并使用 [.agents/skills/ponytail/SKILL.md](.agents/skills/ponytail/SKILL.md)。支持 `lite`、`full`、`ultra`，默认 `full`。用户指定 `off` 时停用。

# 项目交接与资料库

- 新会话首次处理本项目、换账号、接手或继续项目时，先读本文件、[项目资料库入口](docs/PROJECT_INDEX.md) 和[交接摘要](docs/HANDOFF.md)，不要回读旧聊天来重建状态。
- 以当前请求为准。用户只说“继续”时，读取 `HANDOFF.md` 的最近任务、验证和待验证项，继续已授权事项。多项有歧义才简短确认。
- 所有参与本项目的 Agent 每次实质工作后、每个长任务阶段结束时，都必须更新 `docs/HANDOFF.md`。涉及模块状态时同步更新 `docs/PROGRESS.md`，涉及取舍时同步更新 `docs/DECISIONS.md`。交接摘要保持在 1500 字以内，写清日期、改动、验证依据、未完成授权和下一步。
- 仅 Codex 在看到额度将尽提示时，额外提前把已完成、未保存、未验证和续接位置写入 `docs/HANDOFF.md`。这条额度规则只适用于 Codex。
- 项目总纲、开发清单和游戏规则是规划与规则资料，默认只读。未经用户明确授权，不直接修改 `docs/design/重生之让仙门再次伟大-修仙模组功能框架与开发任务书.md`、`docs/design/重生之让仙门再次伟大-开发任务清单.csv` 或 `docs/play.md`。
- 区分历史记录、当前实现和本次实测。不要把计划或旧摘要写成已验证事实。

# 继续工作时的最小读取顺序

1. `AGENTS.md`
2. `docs/PROJECT_INDEX.md`
3. `docs/HANDOFF.md`
4. 按任务需要读取 `docs/PROGRESS.md`、`docs/DECISIONS.md`、`docs/play.md` 或设计资料

