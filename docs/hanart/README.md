# 汉艺 1.0.5 64× · 1.21.1 客户端

项目使用 Minecraft Java 1.21.1、NeoForge 21.1.268 和 Java 21。汉艺原包署名 INFITE_HanArt，木船模型保留 6MHz 原署名。本地适配未改动原始 ZIP。

## 使用

当前 ModMind 项目和整合客户端默认启用 MakeUp 优化预设，Helian 的性能设置也已保存。[查看帧率与备用预设](../client-pack.md#光影设置)。Sodium 的「树叶质量」单独设为「精美」，全局画质保留「快速」。若恢复为「默认」，汉艺树叶的透明区域在快速画质下会出现色块。[查看调整光影性能前的树叶对照](helian/index.html)。

ModMind 的 xianmen_smoke 项目已配置好。完全退出已打开的游戏客户端，重新启动项目，确认资源包界面已启用 HanArt-Xianmen-64.zip。项目里的 MiSans 可以继续使用。请勿再同时叠放旧版汉艺。

其他实例请在游戏关闭时将本安装包解压到该实例的游戏目录。合并 mods 和 resourcepacks，保留内层 HanArt-Xianmen-64.zip。若已有同一模组的其他版本，请先备份并确保最终每种模组只有一个版本。进游戏后在资源包菜单启用汉艺。单独复制内层资源 ZIP 无法提供连续纹理。

- Continuity NeoForged 3.0.15 负责拼接、贴图变体和边缘覆盖。检查 config/continuity.json 的 connected_textures 和 custom_block_layers 已开启。默认均开启。
- HanArtCompat 1.0.0 负责匹配原来的随机位置、树叶方向和阴影、睡莲及水滴颜色、方块图集层级和光照贴图采样。适配只在加载本包时生效。启用期间方块图集和光照贴图会影响同一场景中的其他材质。停用后重载资源即可恢复。
- EMF 3.3.16 与 ETF 7.2.10 负责读取原始木船、带箱木船和竹筏模型。
- 独立包不覆盖游戏按键、画质、光影、其他模组配置或存档。要与旧版 MakeUp 光影截图对照，请沿用项目的 Sodium 0.8.15、Iris 1.8.14-beta.1、MakeUp-UltraFast 9.6b 和相同设置。无需在新版中安装 OptiFine。

## 原版行为与核验

移植保留 2,239 个原始 PNG 的二进制内容，包括法线和高光贴图。74 份规则里，原版有两条使用了无效的方块名。默认加载 52 条重复拼接、17 条位置变体和 3 条边缘覆盖规则。原版将带空格的裂纹深板岩砖选择器分词后优先用在普通深板岩砖上，裂纹砖和光滑石台阶侧面使用自身纹理。按这个实测结果处理。资源包内 hanart_optional 目录保留修正选择器后的可选版本和配套普通砖规则，游戏默认忽略该目录。高草上下两段沿用 I6 的同位置选图，第五种变体回退到基础贴图，编号 9 和 10 的备用版本也一并保留。

原版有一张 64×65 的藤蔓纹理。为保持像素与远处的清晰度，加载时让该方块图集与旧版一样使用 0 级多级纹理。远处细纹可能出现闪烁。适配没有修改 options.txt 的全局设置。

在独立超平坦世界分别使用 1.20.1 Forge 47.2.18 加 OptiFine I6、1.21.1 NeoForge 21.1.268 加上述模组，按相同坐标、视角和时间，分别关闭与开启 MakeUp 光影，实测墙面、地面、混合边缘、树叶、藤蔓、睡莲、木船和竹筏。跨版本渲染存在取样、风动、水面和光影差异，截图不保证逐像素相等。验证范围为本地客户端，其他光影与模组组合未逐一测试。

## 来源

- [Continuity NeoForged 3.0.15](https://modrinth.com/mod/continuity-neoforged/version/ZVvS4G6l) · [源码](https://github.com/aspctt/continuity-neoforge) · LGPL 3.0
- [Entity Model Features](https://github.com/Traben-0/Entity_Model_Features) 与 [Entity Texture Features](https://github.com/Traben-0/Entity_Texture_Features) · LGPL 3.0
- [OptiFine](https://optifine.net/downloads) 仅用于旧版对照，未装入新版。
- 兼容层源码及构建脚本位于 ModMind 项目 tools/hanart-compat，资源打包脚本为 tools/hanart_pack.py。Sodium 的树冠光照适配针对这里的 0.8.15 版本。请尊重原作者授权，本安装包供本机使用。
