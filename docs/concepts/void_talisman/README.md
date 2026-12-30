# 虚空画符 · 重置后美术评审稿

本目录已按最新要求重置为新的评审资产。当前只做符形、贴图、Blockbench 动作和 Unity 方向参考，不包含正式特效序列、MC 接入或运行时命中逻辑。

## 1. 透明笔墨符形

![透明笔墨符形](void_talisman_symbol_reference.png)

- 竖长云篆轮廓，粗细悬殊的中锋墨线。
- 断笔飞白和少量散墨保留在笔势转折处。
- 背景完全透明，只保留黑墨与末端一点朱砂。
- 暖金只在后续“符成”阶段作为微弱提示方向，当前符形图不加入光晕。

## 2. Blockbench 玩家动作和骨骼

[可编辑 Blockbench 动作稿](../../models/blockbench/void_talisman_cast_draft.bbmodel)

![三段施法姿势参考](void_talisman_casting_poses.png)

![动作接触表](void_talisman_cast_demo_contact.png)

- 三段关键动作是 `PREP / HOLD`、`DRAW / SNAP`、`PUSH / SNAP`，末尾回到收势。
- 动画 `void_talisman_cast_reset_review` 时长 0.9 秒，一次播放。关键帧全部使用 step 插值，动作段之间有明确的硬切变速。
- 右手新增毛笔，包含笔杆、笔斗和笔锋几何。
- 骨骼链补齐 `shoulder_cast -> elbow_cast -> wrist_cast -> brush_hand`，辅助臂为 `shoulder_support -> elbow_support -> wrist_support`。
- 挂点为 `brush_tip`、`ink_mount`、`emit_origin` 和 `support_anchor`。前三个跟随 `brush_hand`，最后一个跟随 `wrist_support`。

### 贴图

![重设计 Blockbench 贴图](void_talisman_rework_atlas_preview.png)

[64×64 贴图原文件](void_talisman_rework_atlas.png)

## 3. Unity 特效方向参考

![Unity 特效方向参考板](void_talisman_unity_vfx_direction.png)

[Unity 方向说明](void_talisman_unity_vfx_direction.md)

方向板只用于选择层次和节奏，依次展示落墨成符、微弱暖金提示、前向迸发、命中墨爆和散墨回收。Unity 场景与导入 MC 要等符形、墨色、动作和挂点确认后再做。

## 当前评审边界

请先确认新的符形、黑墨层次、三段动作的剪影、毛笔比例以及四个挂点位置。确认前不制作正式 Unity 序列，不导入 Minecraft，不接入玩家骨骼播放器，也不加入命中伤害。
