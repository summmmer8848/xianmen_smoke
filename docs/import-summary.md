# ModMind 工程整理记录

## 从导入副本恢复

首次导入只收录 220 个文件。工作台生成了空入口，沿用原测试模组名 `xianmen_smoke`。正式工程使用 [xianmen 命名空间](../modmind.project.json)，项目显示名和磁盘目录保持原样。重新打开项目后可核对工作台读取的命名空间。

| 内容 | 处理方式 |
| --- | --- |
| 六个正式模块 | 37 个 Java 文件归入 `src/main/java/cn/xianmen/`，保留包名、注册 ID、网络消息和存档格式 |
| 资源 | 133 个 JSON 与原目录补齐的 73 张 PNG、4 个 GZip 蓝图一起放进 `src/main/resources/` |
| 加载声明 | 汇总六份 NeoForge 描述文件，保留依赖顺序、版本范围、道途 Mixin 和原有 All Rights Reserved 声明。版本取自 [gradle.properties](../gradle.properties) |
| 运行环境 | 原开发环境为 NeoForge 21.1.251。工作台使用 21.1.268，符合原有兼容范围。构建无需旧启动器、固定盘符或旧版 PowerShell 脚本 |
| 验证 | 原逻辑测试改由 Gradle 的 `checkProgression` 任务启用 Java 断言执行，随 `test` 和 `build` 运行 |

原目录 `D:\MC修仙模组制作` 仅用于比对和补齐资源、任务清单。项目可独立构建。原目录和用户游戏存档未改动。

## 资料与归档

- 当前版[任务书](design/重生之让仙门再次伟大-修仙模组功能框架与开发任务书.md)与[开发清单](design/重生之让仙门再次伟大-开发任务清单.csv)保存在 `docs/design/`。早期[归脉录方案](archive/guimailu/归脉录-修仙模组功能框架与开发任务书.md)单独存放。
- [原始说明](archive/original-readme.md)、[原宗门开发笔记](archive/sect-notes.md)和[导入时的源码与工具](archive/legacy-source.zip)供追溯。压缩包含 203 个已核对文件，保留旧版目录结构与九组测试入口，未收录私人运行数据。历史脚本路径和六分包安装方式仅适用于旧工程。
- 首次导入的完整 220 个文件保存在项目本地 `.modmind/import-backup/mc/`，包含旧 `play` 配置和玩家记录，不应对外分发。模板入口及其 MIT 许可保存在 `docs/archive/template/`。大型建筑沿用原有作者的分享许可，分发前请单独核实。

## 本次验证

托管构建通过，原测试覆盖任务顺序、26 个阶段、500 次随机分点、属性、装备和雷劫时序。运行 JAR 包含六个正式模组、39 个配方以及上述资源，未包含测试入口。构建产物与隔离客户端加载的 JAR 哈希一致。

在隔离超平坦世界执行 `/xianmen start`，检查传印、中文命名、[宗门簿](screenshots/sect.png)、俯瞰与四张大型蓝图的投影。测试世界加载时出现一次 `DragonFight` 字段缺失日志，随后正常进入世界。未验证实际扣料建造、完整流程、专用服务器或旧存档迁移。
