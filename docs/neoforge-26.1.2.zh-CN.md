# 天境 I · Minecraft 26.1.2 NeoForge

本分支为非官方移植，模组 ID 为 `aether`。需要 Minecraft Java 版 26.1.2、Java 25 和 NeoForge 26.1.2.128 或更高的 26.1.2 版本。单机使用客户端，联机请在服务端和所有客户端安装相同的模组。

## 安装

把 `build/libs/aether-26.1.2-1.5.10-port.12-neoforge.jar` 放入 `mods`，移出旧版天境 I。本版自带饰品栏，无需另装 Accessories、owo-lib、Nitrogen、Cumulus 或 Fabric API。其他模组用到的依赖请保留。用萤石搭门框，在框内放水。

port.12 修复打开天境饰品栏后，Trinkets Updated 的悬浮槽变透明、无法点击的问题。更新时请同时替换客户端和服务端的天境 jar。无需重建存档或更换饰品模组。

port.11 补回云朵按钮的提示、八个饰品槽的名称和空槽图标。生存和创造物品栏里，如果其他按钮占用了云朵的位置，云朵会优先让到右下角。饰品右上角的小开关只控制外观，隐藏后仍然装备。展开配方书时开关会随槽位移动。

port.10 修复了披风和鞘翅的材质路径、恐鸟鞍的显示、地牢标记和护手纹饰的图集引用。穿戴盔甲使用新版装备资源，物品栏也会按纹饰、凤凰弓蓄力阶段和两件改名彩蛋切换模型。使用自制资源包时，盔甲贴图请放在 `assets/aether/textures/entity/equipment/humanoid/`，护腿放在 `humanoid_leggings/`，例如 `zanite.png`。

port.9 修复天境进度页的紫黑棋盘格，恢复雕纹石背景。联机时请同时更新服务端和客户端，进度背景由服务端下发。已有进度无需重置。

port.8 修复史维特抓住玩家后被击杀会分裂的问题。天蓝和金黄史维特均为 12 点生命值，死亡后不应生成子体。普通史莱姆和岩浆怪的分裂规则不变。旧存档中已生成的个体会保留。联机时服务端和客户端都要更新。

port.7 改用原版乘客同步来处理天跃兔。联机时请同步更新服务端和所有客户端。蹲下右键成年天跃兔后，由服务端确认它是否骑在玩家头上。佩戴护手或反击之盾时，物品栏人物预览也会遵循原版的描边设置，避免移动鼠标时在预览框外画出白块。

从 port.1 至 port.3 升级时，先核对 NeoForge 版本，再替换旧的天境 I jar。移植版只提供内置饰品栏，已移除会导致全部饰品槽消失的旧 Accessories 菜单开关。仍可在客户端配置中隐藏饰品按钮。旧的天境 II 存档需另走迁移流程。

**有天境 II 存档时，先看[迁移操作说明](aether-ii-migration.zh-CN.md)和[物品清单](aether-ii-items.tsv)。** 不要在更换模组后直接打开原世界。`build/tools/aether-migration-26.1.2.jar` 是离线工具，不能放进 `mods`。

有指令权限时，可在天境内用下列命令找地牢。坐标随世界种子和地形变化。

```mcfunction
/locate structure aether:bronze_dungeon
/locate structure aether:silver_dungeon
/locate structure aether:gold_dungeon
```

## 简体中文

在游戏的语言设置中选择简体中文即可。port.5 沿用原有译名，从 [CFPA 社区译稿 #3832](https://github.com/CFPAOrg/Minecraft-Mod-Language-Package/pull/3832) 补入 107 条译文，其中 75 条是《天境传说》的物品和方块说明。加载界面现在能读取已有的 57 条提示。

主语言文件与英文版的 1,361 个键顺序一致。补译时有 9 条缺少社区译文，沿用英文，包括 5 个恐鸟外观名称、2 首唱片曲名、加载提示前缀和哨石待机字幕。port.6 修复了关闭可选资源包时仍会出现英文提示的问题。137 条英文物品提示只随提示资源包启用，经典版独有的 3 条说明由经典资源包提供。

补充译文来自 ChuijkYahus 等贡献者的[未合并译稿](https://github.com/ChuijkYahus/Minecraft-Mod-Language-Package/blob/5f711f3d476834331beb484da311a6500cf280a9/projects/assets/aether/1.21/aether/lang/zh_cn.json)，仅选取键名和英文原文均匹配的缺项，统一术语并校对措辞。这些条目沿用 [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/deed.zh-hans)，详见 [jar 内的署名和条目清单](../src/main/resources/META-INF/NOTICE-zh_CN.txt)。

## Trinkets Updated、Curios 和 Artifacts

安装 Trinkets Updated 4.0.1+26.1 和 Artifacts 15.1.3 并使用默认布局时，将鼠标从胸甲格移到右侧，可看到项链槽。检查兼容性时，先点云朵打开天境饰品栏，再点云朵返回，验证能在右侧放入和取回十字项链。关掉饰品界面后再按 E 也应正常。

按 E 后，云朵打开天境饰品栏，Curios 的按钮打开它自己的饰品栏。Artifacts 的生命水晶（`artifacts:crystal_heart`）默认戴在 Curios 腰带槽，天境的八个槽都不接收它。卸下时请将水晶移回背包。

在 NeoForge 26.1.2.128、Curios 15.0.1+26.1.2 和 Artifacts 15.1.3 的独立测试服中，正常卸下会扣除 10 点生命上限（5 颗心）。如果服务端在处理卸下操作的同一游戏刻断开玩家连接，重登后可能仍保留这 10 点。仅装 Curios 和 Artifacts 也能复现。

遇到残留时，先确认腰带槽已空。有权限的玩家可以用下面的只读指令检查自己的实际生命上限和加成。管理员替别人查询时，把 `@s` 换成对应的在线玩家名。

```mcfunction
/attribute @s minecraft:max_health get
/attribute @s minecraft:max_health modifier value get artifacts:crystal_heart/max_health
/attribute @s minecraft:max_health modifier value get aether:life_shard_max_health
```

若第二条仍返回 10，可以重新戴上生命水晶，等一秒，再正常取下并保持在线几秒。复查第二条应提示找不到该修饰符。第三条是天境生命补片的加成，每片 2 点。不要把玩家的生命上限强制设为 20，否则可能影响原有设定。

## Jade 和 JEI

天境 I 自带两套集成，安装对应的 NeoForge 模组后自动生效。Jade 和 JEI 均为可选模组，可以单独装。用 `./gradlew prepareModSet` 可将本版天境 I、Jade、JEI 三个独立 jar 放到 `build/mod-set/`。只复制缺少的 jar 到 `mods`，并将旧的天境 I 移出。每个模组只留一个版本。

本次统一在 NeoForge 26.1.2.128 上构建和测试，安装目录附带 Jade 26.1.12+neoforge 和 JEI 29.53.0.115。

- Jade 在生存和冒险模式下把陷阱显示成普通地牢方块，把门显示成上锁的石块，把拟态箱显示成宝箱。创造和旁观模式保留真实信息。
- JEI 支持 `@aether` 搜索。神能炉附神与修复、冷冻器冷冻、孵化器、燃料、方块转换和放置限制共 12 类。点击对应设备的进度区域可查配方。联机查询由服务端天境 I 同步配方，使用 JEI 的物品转移功能还需服务端安装 JEI。
- 开发环境 `runClient` 默认加载两者。可分别加 `-PwithJade=false`、`-PwithJei=false` 排除。拓展模组未打包进天境 I 的 jar。

## 构建与回归

从项目根目录运行。第一行生成模组、离线工具和安装目录，并检查 NeoForge 测试服能否加载。第二行运行迁移测试并生成物品样本，样本路径需要尚不存在。第三行会实际启动游戏，在 `build/smoke` 的独立目录创建测试世界，完成地牢测试后退出并重新读档，再验证持久化数据并自动关闭客户端。

```sh
./gradlew build prepareModSet runGameTestServer
python3 tools/aether-migration/test_migration.py -v --fixture build/aether-migrated.nbt
./gradlew -PaetherSmoke -PmigrationFixture=build/aether-migrated.nbt runClient
```

简中客户端测试使用独立目录，检查方块名称、《天境传说》、格式参数、Boss 提示、加载提示和保留的英文，再执行同一套客户端回归。第二条命令会在另一目录启用物品提示和经典版资源包，检查专属条目是否只在启用时出现。

```sh
./gradlew -PaetherSmoke -PsmokeLanguage=zh_cn -PsmokeSeed=26012 runClient
./gradlew -PaetherSmoke -PsmokeLanguage=zh_cn -PsmokeSeed=26012 -PsmokePacks runClient
```

测试客户端需要图形环境。默认种子为 12345。可在最后一行添加 `-PsmokeSeed=26012`，复测铜、金宝箱各 28 堆奖励的情况。只验证游戏时可以省略 `-PmigrationFixture`。普通的 `./gradlew runClient` 不会运行测试或自动建档。

| 检查 | 覆盖范围 |
| --- | --- |
| 测试服 | 模组发现、公共注册、混入、数据包、配方及掉落表加载。原版 GameTest 世界不加载天境，地牢另用客户端检查 |
| 传送门 | 萤石框加水，验证异轴配对、出口位置、朝向与速度、拆框失效，实际使用出口逻辑进行传送与回程 |
| 三座地牢 | 在新维度定位天然结构，核对首领房边界。触发战斗、检查门碰撞和出房重置，保存并恢复首领。另用模拟的旧版 Nitrogen 字段测试读取 |
| 地牢奖励 | 直接触发首领死亡并检查钥匙掉落。尝试用错误钥匙及同类型宝箱开锁，再用正确钥匙以生存模式开锁。按同一战利品种子逐项核对发放总数 |
| 环境与装备 | 检查史维特遇水溶解和显示比例、凤凰套在熔岩中的垂直移动、树木生成时的天壤保护 |
| 设备 | 神能炉检查燃料、堵塞输出、附神、命名物品修复和桶转换。冷冻器检查空桶回收、存取与传输回滚。孵化器通过自动化和菜单各孵一只恐鸟，中途保存并恢复 |
| 材质与模型 | 检查默认物品和方块状态的渲染面、界面图标、宝箱和地牢标记、披风与鞘翅、盔甲和纹饰、拉弓和改名模型、恐鸟皮肤及鞍 |
| 饰品与存档 | 验证八个空槽的图标和翻译、外观开关、2×2 合成和关闭时返还材料、双戒指快捷装备、跨维度同步和存档重载，读回两端传送门、三个已开宝箱及击败太阳神后的昼夜状态 |
| Jade | 四种模式下检查 20 种目标及两种图标来源，再检查仅客户端安装时的拟态箱提示，共 164 组 |
| JEI | 284 种物品、12 个分类、174 条配方与 7 条燃料记录。验证中英文搜索、布局、数据包重载、工作站、转移预检与配方网络编解码。转移预检不实际发送移动物品的网络包 |
| 物品迁移 | 17 组离线测试和 821 堆迁移样本解码。另用天境 II alpha.4.2 建档、转换、换装 I、读档、保存并重载，核对 4 堆物品 |

### 乘客同步、史维特与物品栏专项检查

运行 `python3 tools/run_multiplayer.py --client-checks` 可启动独立测试服和两个生存客户端。检查蹲下右键、佩戴者断线重连、服务端解除骑乘和冷却期间再次右键。测试会装备护手、吊坠和盾牌，用物品栏快捷键打开界面，并在 `build/multiplayer/<端口>/screenshots/` 保存四个鼠标位置的截图。检查画面左上角是否有随人物转动的白块，人物预览中的饰品应仍然可见。

测试还会分别击杀空身和抓住玩家的两种史维特，用原版史莱姆作对照，并由两端确认被抓和脱离。为排除随机移动，测试关闭了目标的自主 AI，用生存玩家的蓄力钻石剑进行攻击。测试最后检查飞天猪空中骑乘、强制脱离、换伞和开伞失败时的耐久。

### 双人专服实战

在有图形环境的 macOS 或 Linux 上，先完成上面的构建，再运行以下命令。需要 Python 3 和 JDK 25。

```sh
python3 tools/run_multiplayer.py
```

脚本在 `build/multiplayer/<随机端口>/` 创建独立目录和新世界，启动一台 NeoForge 专服及两个独立 Minecraft 客户端。离线测试账号只通过 `127.0.0.1` 连接。请勿将此开发服配置用于公网。三端都加载构建出的天境 I jar，测试驱动单独编译，不随模组发布。

- 世界种子为 26012，普通难度，两名玩家一直处于生存模式。脚本为玩家准备可在生存中获得的装备、药水效果和食物，用定位与传送自动走位。攻击由玩家对象执行，检查距离、瞄准及冷却，首领从满血正常受伤至死亡。
- 两个客户端分别确认饰品同步、穿门、相同首领的血量变化与死亡、开箱奖励。银地牢通过陷阱和普通女武神决斗取得勋章，使用客户端对话框发起挑战。金地牢等待太阳神实际发射冰晶，反弹后利用冻结期攻击。
- 默认以每秒 20 个游戏刻运行。可加 `--rate 40` 加速，或用 `--from-boss silver`、`--from-boss gold` 单独排查后段。分段运行只覆盖指定地牢及其后续地牢。
- 通过后在测试目录生成 `result.json`，包含 jar 校验值和首领 UUID。各进程的日志是 `Server.log`、`Alice.log` 和 `Bob.log`。单人快速检查中的直接触发死亡只用于验证掉落，不计入双人实战。

### port.4 联机实测

默认 20 TPS、普通难度、生存模式。以下数字来自种子 26012 的一次完整回归，不是固定的战斗数值。

| 战斗 | 两名玩家共同完成的检查 |
| --- | --- |
| 滑行魔石 | 空手被拒绝，用镐唤醒。两人分别命中 46 和 45 次，一人离房后另一人可继续战斗，重新入房时血量不重置，低于四分之一血量后加速 |
| 女武神女王 | 触发陷阱、完成 10 次决斗并逐枚拾取勋章，在客户端交付 10 枚勋章后挑战女王。两人的有效伤害合计 500 |
| 太阳神 | 出生血量为 500。完成十轮对话，确认冻结前近战无效。反弹三枚冰晶，触发两次冻结，击败两只火焰仆从，第三枚反弹冰晶完成击杀 |

双方确认了相同的三位首领、战斗中的生命值变化以及死亡事件。每场只掉一把钥匙，生存玩家拾取并消耗钥匙后，两边都看到了奖励。返回主世界后 Bob 断线重连，保留了 UUID 和装备的戒指。

针对恐鸟在碰撞计算期间出现的专服卡死，修复了旋风把目标垂直速度反复翻倍及错误使用世界高度的问题。专项测试在高空连续施加 80 次外圈吸力，恐鸟的垂直速度保持不变。原卡死现场未保留速度数值，无法排除其他诱因。

宝箱超过 27 格时会先合并同种、同组件的奖励。仍然放不下的奖励会掉在箱顶，开箱后请及时拾取。

成功标记为 `build/smoke/<版本组合>/logs/latest.log` 中的 `Aether integration test passed`。测试没有覆盖从零获取全部装备、公网延迟、正版登录服务、大型第三方整合包或用户的实际世界。当前构建没有单独启用 REI、Lootr 的旧集成。资源与数据文件直接随项目构建，旧版数据生成和发布任务未移植。

## 代码来源

基于 [The Aether Team 的 1.21.1 分支](https://github.com/The-Aether-Team/The-Aether/tree/e07d30e16fbd0f09cc067b39594035e395dcf996)，采用了 [CasseShimada 的 26.1.2 Fabric 移植](https://github.com/CasseShimada/The-Aether/tree/faa7cc946173818711fcebeccc49a1860eaffe39) 中的游戏 API 适配、饰品实现、模型和数据更新。本分支改用 NeoForge 原生注册、附件、网络、事件、配置、掉落修改器、燃料数据表和渲染入口，补回地牢房间追踪和跨维度逻辑。上游代码沿用 [LGPL v3](../LICENSE.txt)，上游原有资源[保留所有权利](../LICENSE-ASSETS.txt)。[107 条社区译文及其修改](../src/main/resources/META-INF/NOTICE-zh_CN.txt)单独沿用 [CC BY-NC-SA 4.0](../src/main/resources/META-INF/LICENSE-CFPA.txt)，仅供非商业使用，分享时须保留署名、注明修改，改编译文以相同许可共享。该许可不授予整个模组的发布权。本次仅在本地构建，未发布。
