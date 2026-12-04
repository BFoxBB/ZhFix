# ZhFix

Minecraft **26.2 / Fabric** 通用修复模组，客户端与服务端共用同一个 jar（mod id：`zhfix`）。

| 项 | 值 |
| --- | --- |
| 当前版本 | **1.6.2** |
| 目标版本 | Minecraft 26.2 |
| Fabric Loader | >= 0.16.0（实测 0.20.1） |
| Mixin | sponge-mixin 0.17.5 + mixin 0.8.7 |
| JDK | 25（`%USERPROFILE%\Desktop\eh\eh\.toolchain\jdk25\jdk-25.0.5+8`） |
| 映射 | Mojang 官方命名，**无 refmap** |

## 目录结构

```
ZhFix/
├── README.md                 本文件：结构、构建、部署
├── CHANGELOG.md              1.0.0 → 1.6.2 完整更新日志
├── HANDOFF.md                给下一个对话的交接注意事项（先读这个）
├── zhfix/                    主工程
│   ├── src/ys/zhfix/...      Java 源码
│   │   ├── ZhFix.java        通用入口（main）
│   │   ├── ZhFixClient.java  客户端入口（client）
│   │   ├── mixin/            通用/客户端 Mixin
│   │   ├── rei/mixin/        REI 相关 Mixin（required: false）
│   │   ├── wegui/mixin/      WE_GUI 兼容 Mixin（required: false）
│   │   └── cui/              WorldEdit CUI v4 选区同步
│   ├── resources/            fabric.mod.json + 3 个 mixin 配置
│   ├── out/                  编译输出（jar 由该目录打包）
│   ├── _cp.example.txt       编译 classpath 模板（不含游戏 jar）
│   └── _cp.txt               本机实际 classpath（已 gitignore，不提交）
├── dist/                     历史构建产物 ZhFix-1.3.0 ~ 1.6.2
├── legacy/                   前身工程 exitfix / spearfix 源码
└── references/               1.5.4 ~ 1.5.6 崩溃取证（crash report + latest.log）
```

## 构建

本项目**不使用 Gradle**，直接用 JDK 25 的 `javac` 编译，再用 `jar` 打包。

### 1. 编译

```powershell
$JDK = "$env:USERPROFILE\Desktop\eh\eh\.toolchain\jdk25\jdk-25.0.5+8\bin"
$BASE = "$env:USERPROFILE\Desktop\eh\ZhFix\zhfix"
$MC = "D:\Minecraft\Plain Craft Launcher\.minecraft\versions\臻核-26.2\臻核-26.2.jar"
$CP = (Get-Content "$BASE\_cp.txt" -Raw).Trim() + ";" + $MC

& "$JDK\javac.exe" -encoding UTF-8 --release 25 -cp $CP -d "$BASE\out" `
  (Get-ChildItem "$BASE\src" -Recurse -Filter *.java | ForEach-Object FullName)
```

`_cp.txt` 是本机文件，已被 `.gitignore` 排除。新克隆仓库后先复制模板并替换占位符：

```powershell
Copy-Item "$BASE\_cp.example.txt" "$BASE\_cp.txt"
# 把 _cp.txt 里的 <ZHFIX_ROOT> 替换成实际工程根，例如：
#   $env:USERPROFILE\Desktop\eh\ZhFix
```

`_cp.txt` 包含：REI 26.2.820、fastutil 8.5.18、sponge-mixin 0.17.5、slf4j 2.0.9、`out`。
**游戏 jar 不在 `_cp.txt` 里，必须像上面这样手动拼进 classpath。**

### 2. 改版本号

版本号在**两个地方**都要改，缺一不可：

- `zhfix/resources/fabric.mod.json`
- `zhfix/out/fabric.mod.json`

### 3. 打包

以从 1.6.2 → 1.6.3 为例（增量更新，保留 jar 内已有文件）：

```powershell
$JDK = "$env:USERPROFILE\Desktop\eh\eh\.toolchain\jdk25\jdk-25.0.5+8\bin"
$BASE = "$env:USERPROFILE\Desktop\eh\ZhFix"
Copy-Item "$BASE\dist\ZhFix-1.6.2.jar" "$BASE\dist\ZhFix-1.6.3.jar"
& "$JDK\jar.exe" --update --file "$BASE\dist\ZhFix-1.6.3.jar" -C "$BASE\zhfix\out" .
```

> `jar --update` 只增改不删除：如果删除了某个类，它仍会留在新 jar 里，必须重新从空包打。

### 4. 部署

```powershell
$MODS = "D:\Minecraft\Plain Craft Launcher\.minecraft\versions\臻核-26.2\mods"
Copy-Item "$env:USERPROFILE\Desktop\eh\ZhFix\dist\ZhFix-1.6.3.jar" "$MODS\"
Remove-Item "$MODS\ZhFix-1.6.2.jar"
```

**mods 目录里只能保留一个 ZhFix jar**，同 mod id 重复会导致启动失败。

## 版本号规则

- 新增独立修复 → 升 minor（1.5.x → 1.6.0）
- 同一问题的迭代 / 热修 → 升 patch（1.6.0 → 1.6.1 → 1.6.2）
- 每次发版都要：改两处 `fabric.mod.json` → 编译 → `jar --update` → 覆盖 mods → 删除旧 jar

## 相关文档

- 每个版本改了什么：[CHANGELOG.md](CHANGELOG.md)
- 继续开发前必读：[HANDOFF.md](HANDOFF.md)
