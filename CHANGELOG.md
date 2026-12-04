# ZhFix 更新日志（1.0.0 → 1.6.2）

> 适用环境：Minecraft 26.2 / Fabric Loader 0.20.1 / JDK 25（Mojang 官方命名，无 refmap）
> ZhFix 是「通用修复模组」：**客户端与服务端共用同一个 jar**，mod id 固定为 `zhfix`。
> 历史构建产物见 `dist/`。

---

## 1.0.0（2026-11-26）首个合并版

由原 `SpearFix` 与 `ExitFix` 两个模组合并而来，统一为 `zhfix`。

- `ItemStackDamageSourceMixin`（双端）：修复 26.2 长矛攻击导致服务端 `ClassCastException` 断线。
  根因是物品组件里保存的 `DamageType Holder` 与世界注册表中的实例引用不一致；改为在创建
  `DamageSource` 时按 `ResourceKey` 从当前世界注册表重新解析 Holder。
- `MinecraftExitMixin`（仅客户端）：在 `Minecraft` 主循环返回点执行 `System.exit(0)`，并加 8 秒
  守护线程 `halt` 兜底，解决 Baritone 等模组的非守护线程导致 JVM 无法退出、被 26.2 关闭看门狗
  判定为崩溃的问题。
- 合并后必须删除 `SpearFix` / `ExitFix` 旧 jar，避免重复功能与 mod id 冲突。

## 1.1.0（2026-11-26）

- 新增 `InfoUtilsActionbarMixin`（客户端）：MaLiLib 的 `InfoUtils.printActionbarMessage` 直接用
  `Component.translatable` 处理动作栏文本，`%d` 等非 `%s` 占位符不会被替换，导致 Litematica /
  MiniHUD 的坐标、角点编号显示成原始占位符。改为 `StringUtils.translate` 按 `String.format`
  规则替换，保留原有动作栏开关与显示时长逻辑，并加异常回退。

## 1.2.0（2026-11-29）

- 新增 `MultiplayerButtonLayoutMixin`（客户端）：`No Chat Reports` 与 `In-Game Account Switcher`
  在多人游戏界面按钮堆叠。在两个模组各自完成布局后统一重排：NCR 在上、IGAS 在下，左对齐、
  间距 4px；窄屏布局不受影响，且不修改任何原模组 jar。

## 1.3.0（2026-11-29）

- 新增 `cui/CuiSelectionSync` + `WorldEditBridgeCuiMixin`（WE_GUI 兼容，`required: false`）：
  - 根因：WE_GUI 的选框只读客户端本地 WorldEdit `SessionManager`，多人服客户端没有对应 session，
    返回 null，所以不显示选区框。
  - 通过 WorldEdit 内置的 `cui_protocol` 以 CUI v4 协议同步选区，反射调用并缓存
    `Bounds` / `Corners`。
  - Mixin 挂 WE_GUI 两个静态方法：原方法返回 `null` 且处于多人服务器场景时回退到 CUI 数据；
    单人世界原有逻辑完全不变。
- 同时把 WE_GUI 本体恢复为原版 jar，不再直接改第三方模组。

## 1.4.0（2026-11-30）

- 新增 `ChatThreadSafetyMixin` + `ChatComponentInvoker`（客户端）：
  - 根因：Caxton 1.1.0-alpha.3 在服务端线程执行聊天换行时会调用 OpenGL，抛
    `Rendersystem called from wrong thread`，打断 `IntegratedServer.stopServer`，跳过最终存档，
    表现为单人世界退出时无法保存。
  - 修复：`ChatComponent.refreshTrimmedMessages` 在非客户端线程时 `cancel`，并通过
    `mc.execute` 把重排任务投递回客户端线程执行。
- 同样需要删除旧版本 jar（同 mod id 重复会启动失败）。

## 1.5.0（2026-11-30）

- 新增 `zhfix.rei.mixins.json`（client、`required: false`）与 `ReiMenuClampMixin`。
- REI 在 26.2 的半移植 `GuiGraphics` 兼容层下，搜索框齿轮菜单底板会被画到屏幕左下角外侧、
  菜单项错位。Mixin 在 `Menu` 初始化后按实际宽高把起点夹取到屏幕内，只对会越界的菜单生效。

## 1.5.1（2026-11-30）

- `ReiMenuClampMixin` 迭代：REI 的 `SubMenuEntry.render` 每帧都会重新计算二级菜单位置，
  会覆盖构造阶段的夹取结果；改为在每帧计算之后再夹取。

## 1.5.2（2026-11-30）

- `ReiMenuClampMixin` 继续修正，并加入诊断日志。
- 同批排查「进入世界后天空蓝白闪屏」：逐条核查 ZhFix 全部注入点，均不涉及世界/天空渲染，
  确认与 ZhFix 无关。可疑项为 BetterClouds 着色器、Voxy 与当前渲染组合不兼容、亮度设置超出范围。

## 1.5.3（2026-11-30）

- 新增 `ReiFreshScissorMixin`：二级菜单图标/文字仍不显示的真正根因是 REI 的
  `withFreshScissorStack` 使用空矩形（0×0）作为裁剪栈根，与父菜单裁剪栈求交后全部被裁掉；
  菜单底板在开启裁剪前绘制所以可见，图标与文字在裁剪后绘制所以消失。
- 修复：把裁剪栈根替换为整屏矩形。
- `ReiMenuClampMixin` 增加菜单布局日志。

## 1.5.4（2026-12-01）— 失败版本，勿复用写法

- 新增 `ReiCraftableFilterFixMixin`，尝试同时修「搜索框位置菜单显示枚举名」和
  「搜索框右侧工作台图标显示暗红方块」。
- 使用 `@Redirect` 注入 lambda 合成方法，Mixin 注入校验失败，游戏初始化阶段直接崩溃。

## 1.5.5（2026-12-01）— 失败版本

- 调整 `ReiCraftableFilterFixMixin` 注入点后仍然校验失败崩溃。
- 结论：`@Redirect` 只在目标类**自身**的方法表中查找目标，匹配不到继承自父类的方法或合成方法。

## 1.5.6（2026-12-01）— 首次可启动，但存在初始化 NPE

- 新增 `ReiSearchFieldLocationMixin`：直接给 `SearchFieldLocation` 枚举添加无参 `toString()`
  覆盖方法，界面显示中文而不是枚举名（比 `@Redirect` 注入 lambda 稳定得多）。
- `ReiCraftableFilterFixMixin` 去掉 `@Redirect`，改为 `Inject` 在
  `CraftableFilterButtonWidget.create` 返回后包一层渲染来补画工作台图标。
- 崩溃：`create()` 在 Minecraft 初始化阶段就会被调用，此时物品注册表的数据组件尚未绑定，
  调用 `getDefaultInstance()` 抛 NPE。

## 1.5.7（2026-12-01）— 过渡版本

- 把 `ItemStack` 改为延迟填充的数组，但按钮位置矩形仍在 `create()` 阶段计算，问题未彻底解决，
  随即被 1.5.8 取代。

## 1.5.8（2026-12-01）

- `ItemStack` 构造与坐标计算全部延迟到渲染 lambda 中每帧执行（带缓存），彻底避开初始化时机，
  解决 1.5.6 的 NPE。

## 1.5.9（2026-12-01）

- 修工作台图标偏右下：原 `3,3` 偏移是为 14×14 纹理设计的，16×16 物品应居中为 `2,2`。
- 改用 `@Shadow` 调用 REI 自带的 `getCraftableFilterBounds()` 获取按钮位置，不再硬编码坐标。

## 1.6.0（2026-12-03）

- 修 REI 生存模式点击工作台后「可合成物品」列表完全空白。
- 根因：`CraftableFilterCalculator` 返回的库存 map 被就地修改，导致搜索被反复取消形成
  「取消风暴」，搜索结果始终无法应用到界面。
- 新增两个 Mixin：
  - `ReiCraftableInvStacksMixin`：`getInvStacks` 返回防御性拷贝，避免状态污染。
  - `ReiCraftableDebounceMixin`：搜索进行中忽略 `dirty` 刷新，避免打断搜索。
- 客户端替换掉 1.5.9。

## 1.6.1（2026-12-03）

- 新增 `ReiScreenShowMixin`：安装 Blur 模组时，REI 切换配方界面会出现背景「先清晰、再模糊」
  的闪动。
- 根因：REI 打开/切换配方走 `Minecraft.setScreenAndShow(screen)`，它在 `gui.setScreen(screen)`
  后还会调用一次 `renderFrame(false)`；该帧 `shouldRenderLevel = false`，会先清空主渲染目标并
  跳过世界渲染，Blur 采样到空背景。
- 修复：切换前或切换后任一是 `me.shedaniel.rei.*` 的 Screen 时，只执行 `gui.setScreen(screen)`，
  跳过那次强制渲染。

## 1.6.2（2026-12-03）— 当前版本

- 给 `ReiScreenShowMixin` 增加 `self.level == null` 早退保护：标题界面、存档列表、创建/进入世界、
  断线回菜单等流程完全保留原版 `setScreenAndShow` 行为，修复严格限制在「已经在世界内」的界面切换。
- 其余功能不变。当前客户端 `mods` 中为 `ZhFix-1.6.2.jar`。

---

## 1.6.2 功能总览

| 模块 | Mixin / 类 | 端 | 说明 |
| --- | --- | --- | --- |
| 长矛伤害 | `ItemStackDamageSourceMixin` | 双端 | DamageType Holder 实例对齐 |
| 退出看门狗 | `MinecraftExitMixin` | 客户端 | 非守护线程导致 JVM 无法退出 |
| MaLiLib 动作栏 | `InfoUtilsActionbarMixin` | 客户端 | `%d` 占位符替换 |
| 多人界面按钮 | `MultiplayerButtonLayoutMixin` | 客户端 | NCR / IGAS 按钮重排 |
| WE_GUI 多人选区 | `CuiSelectionSync` + `WorldEditBridgeCuiMixin` | 客户端 | CUI v4 协议兜底 |
| Caxton 线程安全 | `ChatThreadSafetyMixin` + `ChatComponentInvoker` | 客户端 | 世界保存被中断 |
| REI 菜单越界 | `ReiMenuClampMixin` | 客户端 | 菜单夹取到屏幕内 |
| REI 二级菜单裁剪 | `ReiFreshScissorMixin` | 客户端 | 裁剪栈根 0×0 → 整屏 |
| REI 枚举翻译 | `ReiSearchFieldLocationMixin` | 客户端 | 无参 `toString()` 覆盖 |
| REI 工作台图标 | `ReiCraftableFilterFixMixin` | 客户端 | 延迟渲染 + 居中偏移 |
| REI 可合成空列表 | `ReiCraftableInvStacksMixin` / `ReiCraftableDebounceMixin` | 客户端 | 防御性拷贝 + 防抖 |
| REI 背景闪烁 | `ReiScreenShowMixin` | 客户端 | 跳过 `renderFrame(false)` |
