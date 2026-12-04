# ZhFix 交接说明（给下一个对话）

> 先读本文件，再读 `README.md` 的构建步骤，最后按需查 `CHANGELOG.md`。
> 本文件记录的是**代码之外**的信息：环境、约定、已踩过的坑、未解决的问题。

## 0. 快速接手清单

1. 当前版本 **1.6.2**，源码在 `zhfix/src`，编译产物在 `zhfix/out`，历史 jar 在 `dist/`。
2. 构建**不用 Gradle**：JDK 25 `javac` + `jar --update`，命令见 `README.md`。
3. 版本号要同时改 `zhfix/resources/fabric.mod.json` 和 `zhfix/out/fabric.mod.json`。
4. 部署后 `mods` 目录里只能留一个 ZhFix jar。
5. 当前有一个**未解决的外部问题**（e4mc 登录断线），见第 6 节，不要误判成 ZhFix 的 bug。

## 1. 这个模组是什么

Minecraft 26.2 / Fabric 的「通用修复模组」，把多个互不相关的小修复合并进一个 jar：

- 双端（客户端 + 服务端）：长矛伤害类型 Holder 失配。
- 仅客户端：退出看门狗兜底、MaLiLib 动作栏占位符、多人界面按钮重排、
  WE_GUI 多人选区、Caxton 聊天线程安全、REI 一系列 UI 修复。

**客户端与服务端共用同一个 jar**，不存在分端构建。

## 2. 环境与路径

| 项 | 路径 / 值 |
| --- | --- |
| 工程根 | `%USERPROFILE%\Desktop\eh\ZhFix` |
| JDK 25 | `%USERPROFILE%\Desktop\eh\eh\.toolchain\jdk25\jdk-25.0.5+8\bin` |
| 游戏 jar | `D:\Minecraft\Plain Craft Launcher\.minecraft\versions\臻核-26.2\臻核-26.2.jar` |
| 客户端 mods | `D:\Minecraft\Plain Craft Launcher\.minecraft\versions\臻核-26.2\mods` |
| 客户端日志 | `...\臻核-26.2\logs\latest.log`、`rei.log` |
| 反编译源码缓存 | `%USERPROFILE%\AppData\Local\Temp\mc_mc\`（若仍存在） |

- 映射是 **Mojang 官方命名**，没有 refmap，Mixin 直接写 `net.minecraft.*` 方法名。
- 编译用 `zhfix/_cp.txt`，但该文件含本机绝对路径，**已被 `.gitignore` 排除**；
  仓库里只保留模板 `zhfix/_cp.example.txt`，需要时复制并替换 `<ZHFIX_ROOT>`。
- `zhfix/_cp.txt` **不含游戏 jar**，编译时要手动拼进去（README 有完整命令）。

## 3. 用户约定（必须遵守）

- **不要执行完整验收流程**。用户原话：「验收方案不执行」。改完代码、编译、打包、部署即可交付。
- **World Preview 的修复不要整合进 ZhFix**。WP 是 `WP\WorldPreview-26.2` 下的独立模组，
  直接改那边。
- 不要主动新增文档、README 之类，除非用户要求。
- 回复用中文。

## 4. Mixin 层面的硬性经验（都真实崩过）

1. **不要对 lambda 合成方法用 `@Redirect`**（1.5.4 / 1.5.5 两次启动崩溃）。
   `@Redirect` 只在目标类自身的方法表里找目标，匹配不到继承来的方法或合成方法。
2. **不要在 `create()` / 初始化阶段做注册表相关操作**（1.5.6 NPE）。
   `CraftableFilterButtonWidget.create()` 在 Minecraft 初始化阶段就会被调用，此时物品数据组件
   未绑定，`getDefaultInstance()` 直接 NPE。需要物品实例时，把构造延迟到渲染 lambda 里做，
   并做缓存。
3. **REI / WE_GUI 相关的 mixin 配置必须是 `required: false`**，对应模组缺失或方法变更时只跳过该功能。
4. **改第三方模组的行为优先用 Mixin 挂钩**，不要直接改别人的 jar（WE_GUI 已恢复原版）。
5. **凡是会碰 `Minecraft.setScreenAndShow` / 渲染流程的修复，必须限定在 `level != null`（已在世界内）**。
   1.6.1 的 `ReiScreenShowMixin` 就因此补了早退保护（1.6.2），避免介入标题界面、存档列表、
   创建/进入世界、断线回菜单。
6. Mixin 注册文件有三个：`zhfix.mixins.json`、`zhfix.rei.mixins.json`、`zhfix.wegui.mixins.json`，
   新增类必须同时改 **`resources/` 和 `out/`** 两份同名 json。

## 5. 26.2 相关关键事实（调试时常用）

- `Minecraft.level` 是 `public @Nullable ClientLevel level;`。
- `Minecraft.setScreenAndShow(screen)` = `gui.setScreen(screen)` + `renderFrame(false)`；
  这个强制帧里 `shouldRenderLevel = false`，会清空主渲染目标并跳过世界渲染，Blur 类模组会闪。
- 存档列表读取走 `LevelStorageSource.loadLevelSummaries`；同一 JVM 重复锁同一个
  `session.lock` 会抛 `OverlappingFileLockException`，该世界会从列表里消失。
  这是**下游症状**，不是存档损坏。
- 正常进入世界的日志顺序：
  `Starting integrated minecraft server` → `Generating keypair` →
  `create world dimension ... (seed: X)` → `Loading 0 persistent chunks...` →
  `Saving chunks ... All dimensions are saved` → `VoxyServer disabled in singleplayer.` →
  `Voice chat server started at port N` → `Loading 0 chunks for player spawn...` →
  `BFoxB[local:E:xxx] logged in with entity id ...` → `BFoxB加入了游戏`。

## 6. 当前未解决问题：进世界「服务器连接丢失」+ 存档列表为空

### 现象

- 2026-12-03 23:06 那次会话：3 次开世界（23:06:50 / 23:07:13 / 23:07:19）服务端都正常启动、
  维度正常生成、存档正常保存，但**一次 `logged in with entity id` 都没有**，客户端在登录握手阶段
  被静默断开，无异常栈、无 crash report。
- 断线回到菜单后，列表读取 `saves\新的世界` 的 `session.lock` 失败
  （`OverlappingFileLockException`），世界被丢弃 → 看起来「存档列表为空」。
  存档本身没坏。

### 已排除

- **ZhFix 1.6.1 不是原因**：对比 jar 哈希，1.6.1 相对 1.6.0 只新增 `ReiScreenShowMixin`，
  而它只在切换前后是 `me.shedaniel.rei.*` 的 Screen 时介入，进世界/创建世界根本没有 REI 界面参与。
- ZhFix 所有 mixin 的注入点都不涉及世界/天空/连接逻辑（1.5.2 时已逐条核查过）。
- 会话 7（22:46–23:06）用 ZhFix 1.6.0、无 e4mc，登录正常。

### 首要怀疑：e4mc 6.2.3

- `e4mc-fabric-6.2.3-modern.jar` 于 22:50 装入 mods，是两次会话之间唯一新加的模组。
- 每次失败连接都固定出现：

  ```
  @Redirect conflict. Skipping krypton...onKey$initializeVelocityCipher ...
  already redirected by e4mc...getCipher ... with priority 1000
  ```

  e4mc 顶替了 krypton 的服务端加密 redirect。反编译确认它对非 Dialtone 地址会回落到原版
  `Crypt.getCipher` / `Crypt.digestData`，理论上等效原版，但这是连接管线里唯一实际发生的变化。

### 建议的排查顺序（尚未执行）

1. 把 `e4mc-fabric-6.2.3-modern.jar` 移出 `mods`，启动一次进老世界验证。
2. 若仍失败，再把 `ZhFix-1.6.2.jar` 移出做对照。
3. 失败后**不要立刻看存档列表**（集成服务器还占着 `session.lock`），重启游戏再看。

## 7. 当前部署状态

- 客户端 `mods`：`ZhFix-1.6.2.jar`（1.6.1 已删除）。
- 服务端：此前各版本都同步装过；本次 1.6.2 只确认了客户端。如果还有服务端，记得同步更新，
  并保证服务端 `mods` 里只有一个 ZhFix jar。

## 8. 历史版本与取证

- `dist/`：`ZhFix-1.3.0` ~ `1.6.2` 全部 jar。1.0.0–1.2.0 无留存 jar，改动见 `CHANGELOG.md`。
- `legacy/exitfix`、`legacy/spearfix`：1.0.0 合并前的两个前身工程源码。
- `references/crash-1201*`：1.5.4 / 1.5.5 / 1.5.6 三次启动崩溃的 crash report 与 latest.log，
  想复现「哪些写法会崩」可以直接看。

## 9. 下一个对话开工建议

- 如果用户继续报「进世界连接丢失」：先按第 6 节的 e4mc 二分验证，**不要先改 ZhFix**。
- 如果用户提新的 REI 问题：沿用现有的 `zhfix.rei.mixin` 包结构，新增类后同时更新两份
  `zhfix.rei.mixins.json`，版本号 +0.0.1。
- 如果用户提 World Preview 的问题：去 `%USERPROFILE%\Desktop\eh\WP\WorldPreview-26.2`，
  不要动 ZhFix。
