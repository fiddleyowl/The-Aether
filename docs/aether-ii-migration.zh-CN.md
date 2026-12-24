# 把天境 II 物品带到天境 I

**不要直接换模组后打开原存档。** 即使两代都有圣石，`aether_ii:holystone` 和 `aether:holystone` 也是两个物品 ID。先备份整个世界并保留原模组包。下面的离线工具在新目录生成副本，原世界留给天境 II。

适用版本为 Minecraft 26.1.2（DataVersion 4790）、NeoForge、天境 II 26.1.2-alpha.4.2 和本分支的天境 I。其他版本或私增物品需要另行核对。

## 哪些能带走

[英文物品清单](aether-ii-items.tsv) 可按第三列 `Match` 筛选。原有 217 个中文物品名可查[中英文名称对照表](aether-ii-names.zh-CN.tsv)。按天境 II 源码中实际注册的 821 个物品 ID 统计，含背包中的方块物品。另有 7 个唱片动画模型、7 个损坏状态模型和 4 个 `irradiated_*_result` 模型，没有独立物品 ID，未重复计入。

| 迁移方式 | II 物品种数 | 副本中的结果 |
| --- | ---: | --- |
| `Exact` 同名 | 113 | 默认改为天境 I 对应 ID，例如圣石、紫晶石、重力晶矿石 |
| `Equivalent` 对应 | 17 | 默认转换，例如蓝莓、短剑、园艺铲、同曲唱片。兽皮收纳袋转为原版收纳袋 |
| `Substitute` 近似 | 108 | 仅加 `--substitute` 时替代。例如彩色卷云羊毛转对应原版羊毛，冷云和金云滑翔翼转对应降落伞 |
| `Unmapped` 无对应 | 583 | 无法保留原功能，包括多数新木材、阿肯钢、护符、背囊、坐骑和同伴道具。可封存 |

默认可转 130 种。启用近似替代后可转 238 种，其中 149 种转为天境 I 物品，89 种转为原版物品。每堆按原数量转换，多个 II 类型可能归为同一目标。物品行为、属性、配方、耐久和外观以新版本为准。近似替代中的恐鸟蛋，白色转白蛋，黑色和经典黑色转黑蛋，其余转蓝蛋。

**无需预先烧物品。** 先扫描，查报告中实际拥有的物品。无对应或未启用的近似物品可选转为纪念纸，也可先放在原世界的天境 II 维度中，仅从副本舍弃。仍想清理时，按扫描报告的具体位置和 ID 操作。

## AE2 物品存储单元

**可以把单元留在主世界的 ME 驱动器里。** 关服后使用下方相同的 `scan` 和 `copy` 命令，工具会自动处理单元库存和分区过滤器。放在即将移除的天境 II 维度中的驱动器仍须先搬回主世界。迁移后保留 AE2 及其依赖。

- `.../inv/item7/components/ae2:storage_cell_inv[2]` 表示驱动器中 `item7` 单元的第 3 条库存记录。`Count` 是该条目的实际数量，可以超过 64。无需拆堆。迁移后物品 ID 和组件相同的条目会合并数量，同一物品的不同自定义名称单独保留。
- `Filter` 行表示分区过滤器，报告数量为 0，保留原槽位。过滤条件与库存使用相同的迁移选项。`--souvenirs` 生成的纸保留单元里的总数量，原物品数据存入纸的自定义数据。
- 先检查 `Blocked` 行。遇到无对应物品时，可用 `--souvenirs` 封存。无法识别的单元格式、仍引用旧物品的非物品类型、无效数量或溢出仍会阻止生成副本。此功能仅处理可识别的 AE2 物品条目，不迁移样板配方或流体。

使用 NeoForge 26.1.2.128 和 [AE2 26.1.16-beta](https://modrinth.com/mod/ae2/version/7Si4j5q4) 测试了 ME 驱动器里的两块 4K 单元。换装天境 I 后读档，核对了 19,736 件库存（含 796 张纪念纸）、同类合并、不同名称、批量取放和分区过滤。格式依据 AE2 的 [GenericStack](https://github.com/AppliedEnergistics/Applied-Energistics-2/blob/4ea851c222e180dbd2ab30f47bf9c329a8813bd8/src/main/java/appeng/api/stacks/GenericStack.java) 及 [BasicCellInventory](https://github.com/AppliedEnergistics/Applied-Energistics-2/blob/4ea851c222e180dbd2ab30f47bf9c329a8813bd8/src/main/java/appeng/me/cells/BasicCellInventory.java)。

## 带蜜蜂的蜂巢和蜂箱

天境 II 会给原版蜜蜂附加饰品栏、伤害和状态效果数据。蜜蜂入巢后，这些记录会随蜂巢或蜂箱物品的 `minecraft:bees` 组件一起保存，空饰品栏也可能留下引用。

工具会在副本中清理蜜蜂失效的天境 II 记录，保留蜜蜂及其原版数据。报告中出现 `Components` 和 `cleared obsolete Aether II data` 表示已识别这类记录。AE2 单元内的蜂巢也按此处理，无需提前取出或放蜂。如果发现旧饰品栏中仍有物品，或仍存在未知的天境 II 引用，工具会继续报告 `Blocked`。

## 操作步骤

1. 在仍装有 II 的环境中，把所有玩家和重生点移回主世界，卸下 II 饰品，取出 II 箱子、木桶、置物架、设备、坐骑、同伴及特殊收纳物内的东西，放进原版箱子。拆掉传送门和想保留的 II 建筑方块。下线玩家也要处理。完全退出游戏或关服。
2. 确保有完整备份和足够空间再存一份世界。使用 Java 25，在本项目根目录执行下面的命令。路径替换为含 `level.dat` 的原存档目录。报告写在项目根目录，勿重定向到存档内。**迁移工具是独立程序，不要放进 mods 文件夹。** 工具内置清单，复制到别处后将命令中的 jar 路径相应改掉即可。

```sh
java -jar build/tools/aether-migration-26.1.2.jar --help
java -jar build/tools/aether-migration-26.1.2.jar scan "C:/Minecraft/saves/My World" > scan.tsv
```

3. 在 Git Bash 中，终端提示和 TSV 报告都使用英文。路径按实际名称输入，带空格时加双引号。路径或存档字段中的非 ASCII 字符仅在输出中显示为 `\uXXXX`，原文件名和物品自定义名称保持原样。报告写入标准输出，汇总和错误写入标准错误。

   报告中的 **`Blocked`** 表示当前选项不能完成转换，程序返回 1，拒绝生成副本。**`Warning`** 表示发现放置的 II 方块、实体或其他引用，换模组时可能消失。坐标可用来定位箱子，`Slot` 为从 0 开始的槽位。下列两个参数可独立使用，先用相同参数再扫一次。

```sh
java -jar build/tools/aether-migration-26.1.2.jar scan "C:/Minecraft/saves/My World" --substitute --souvenirs > preview.tsv
java -jar build/tools/aether-migration-26.1.2.jar copy "C:/Minecraft/saves/My World" "C:/Minecraft/saves/My World Aether I" --substitute --souvenirs > result.tsv
```

- `--substitute` 允许清单列出的近似替代。去掉它即可拒绝这些替代。
- `--souvenirs` 将其余无法转换的物品变成等数量的原版纸，新生成的纸使用英文名，如 `Aether II - Arkenium Plate`。每堆原始物品数据放在 `minecraft:custom_data.aether_ii_archive` 下。纸可被合成消耗，**不能使用原功能，也没有自动还原功能**。特殊容器和同伴物品的内容一并封存，请先取出。
- 不带任何参数时只做同名和对应转换。遇到未匹配的物品、无法安全处理的组件、过大的堆叠或未清空的 II 容器时，回到 II 环境处理报告所列问题。工具不会自动拆堆。普通物品堆最多 64 个，若目标物品的默认上限或保留组件的上限更低，按较低值拆分。AE2 单元中的库存总数不受这个限制。旧维度内的物品不会扫描或迁移。
- 若提示 LZ4，使用 Minecraft 本地的 `lz4-java-1.10.1.jar`。Windows Git Bash 下将 `java -jar build/tools/aether-migration-26.1.2.jar` 替换成 `java -cp "build/tools/aether-migration-26.1.2.jar;C:/path/to/lz4-java-1.10.1.jar" AetherMigration`，macOS 和 Linux 使用 `:` 分隔两个 jar 的路径。默认压缩的存档不需要它。

4. 输出路径须为原存档之外尚不存在的目录，父目录要存在。成功时副本已跳过 `dimensions/aether_ii/aether_holy_isles`。若 `data/minecraft/world_gen_settings.dat` 的维度表中存在 `aether_ii:aether_holy_isles`，仅移除这一项。无需手删维度。可以对副本再执行 `scan`，确认没有待转换的物品堆。
5. 在独立实例中移除 II 和专用附属模组，将 `build/libs/aether-26.1.2-1.5.10-port.12-neoforge.jar` 加入 `mods`，保留其他模组及其依赖。已有兼容版本的 Jade、JEI 可以继续用，见[安装说明](neoforge-26.1.2.zh-CN.md)。**只打开新副本**，检查日志、玩家背包、末影箱、原版箱子、潜影盒及装备。重新搭建传送门，验证能进入新天境并返回。正常保存退出后再打开一次复查。出现缺失数据、崩溃或世界生成错误时，保留原件并放弃有问题的副本。

## 首次开档

- 如果出现实验性世界提示，选「备份并进入」。NeoForge 可能提示缺少 `aether_ii`、`nitrogen_internals`、`cumulus_menus`，并忽略旧版进度。这三项在此次由 II 独立安装切换到 I 的测试中出现过。若还提示其他模组缺失，请先核对整合包。
- 工具会在新副本中移除玩家和实体上失效的 II 专属 NeoForge 附件、属性、属性修饰符、状态效果，以及玩家配方书中的 II 条目。否则旧属性 ID 可能使整组属性读取失败。清理前会检查 II 专用栏位和容器，发现可识别的物品会阻止输出。II 专用数据应在原世界查看。
- 26.1.2 实测使用 II alpha.4.2 创建独立测试世界，在主世界放置原版箱子并存入圣石和阿肯钢材，另将蓝莓放在背包、紫晶石放在末影箱。用 `--substitute --souvenirs` 转换并换装 I 后，两次加载都读到 37 个圣石、3 张带存档数据的纸、4 个蓝莓和 5 个紫晶石。新世界可生成天境 I 区块，旧维度没有加载。

## 边界与回归

- 扫描 `players/data/*.dat`、旧式 `playerdata/*.dat`、旧的 `level.dat/Data/Player`，以及保留维度的 `region`、`entities` 中的标准物品堆，包括盔甲、末影箱、掉落物、箱子、潜影盒、收纳袋、已装填物品及使用后的返还物。II 的木桶和置物架沿用原版方块实体 ID，工具会按坐标核对所在方块，仍有物品时阻止输出。
- 支持 Anvil 的 gzip、zlib、无压缩、外置 `.mcc` 及提供库后的 LZ4。发现不支持的压缩、扇区越界、符号链接、活动存档锁等问题时会停止。单个 NBT 文件或区块的解压大小限 64 MiB，嵌套深度限 512 层，封存后的数据也要符合限制。物品扫描不检查整个存档的完整性。
- 仅迁移能识别的物品堆。已放置方块、方块实体、宠物、玩家能力、货币余额、任务、进度、配方、地图标记、其他模组私有数据库及备份文件不转换。方块调色板警告可能包含区块内已无实物的旧条目。不会改写原版或其他模组的世界生成设置。物品扫描通过不能保证完整模组包兼容。
- 保留可用的原版组件。部分装备按新旧耐久比例折算，近似转换的吹箭筒去除损耗。II 专属组件（例如强化、外观、治疗石充能和镶嵌护符）移至 `minecraft:custom_data.aether_ii_archive`，不再生效。原有自定义数据不被当成活跃物品递归改写。若其他组件仍依赖旧注册项，先在 II 环境处理。
- 使用 JDK 25 在项目根目录运行 `python3 tools/aether-migration/test_migration.py -v` 可复查合成存档、跨维度和嵌套容器、组件与耐久、外置区块、失败保护、目标物品定义和原件内容不变性。测试使用临时目录，无需真实存档。

如需在移植版集成服中复查物品解码，下面的命令先把每种 II 物品各一堆的模拟数据转换为 NBT，再启动独立测试客户端。输出文件名需为新路径，测试不会覆盖现有文件。日志应出现 `Decoded 821 migrated stacks`。这项测试验证模拟物品能被读入，不覆盖玩家所有的自定义组件组合。

```sh
python3 tools/aether-migration/test_migration.py -v --fixture build/aether-migrated.nbt
sh gradlew -PaetherSmoke -PmigrationFixture=build/aether-migrated.nbt runClient
```
