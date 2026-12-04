# ZhFix

**臻核 26.2 补丁包** / Patch pack for the 臻核 (ZhenHe) 26.2 modpack

> 中文说明在前，英文说明紧随其后。Chinese first, English follows each section.

ZhFix 是给「臻核 26.2」整合包打的补丁包，不增加玩法内容，只修复整合包里的兼容性与稳定性问题。
客户端与服务端共用同一个 jar（mod id：`zhfix`）。

ZhFix is a patch pack for the 臻核 (ZhenHe) 26.2 modpack. It adds no gameplay content and only
fixes compatibility and stability issues. The same jar runs on both the client and the server
(mod id: `zhfix`).

---

## 概览 / Overview

| 项目 / Item | 值 / Value |
| --- | --- |
| 类型 / Type | 整合包补丁包 / Modpack patch |
| 当前版本 / Version | 1.6.2 |
| 游戏版本 / Minecraft | 26.2 |
| 加载器 / Fabric Loader | >= 0.16.0（实测 / tested 0.20.1） |
| Mixin | sponge-mixin 0.17.5 + mixin 0.8.7 |
| JDK | 25（`%USERPROFILE%\Desktop\eh\eh\.toolchain\jdk25\jdk-25.0.5+8`） |
| 映射 / Mappings | Mojang 官方命名 official names，无 refmap |

---

## 目录结构 / Project layout

| 路径 / Path | 说明 / Description |
| --- | --- |
| `zhfix/src/` | Java 源码 / Java sources |
| `zhfix/resources/` | `fabric.mod.json` 与 3 个 mixin 配置 / mod metadata and 3 mixin configs |
| `zhfix/out/` | 编译输出，打包输入 / Compiled output, packaging input |
| `zhfix/_cp.example.txt` | 编译 classpath 模板 / Classpath template |
| `zhfix/_cp.txt` | 本机 classpath，已被 gitignore / Local classpath, gitignored |
| `dist/` | 各版本发布 jar / Release jars |
| `legacy/` | 合并前的前身工程 / Pre-merge sources |
| `history/` | 1.0.0–1.2.0 重建源码与 jar / Reconstructed early sources and jars |
| `references/` | 崩溃取证，已被 gitignore / Crash evidence, gitignored |
| `CHANGELOG.md` | 更新日志，持续追加 / Changelog, continuously updated |
| `HANDOFF.md` | 开发交接说明 / Developer handoff notes |

---

## 构建 / Build

不使用 Gradle，直接用 JDK 25 的 `javac` 编译，再用 `jar` 打包。
No Gradle. Compile with `javac` from JDK 25, then package with `jar`.

### 1. 编译 / Compile

```powershell
$JDK = "$env:USERPROFILE\Desktop\eh\eh\.toolchain\jdk25\jdk-25.0.5+8\bin"
$BASE = "$env:USERPROFILE\Desktop\eh\ZhFix\zhfix"
$MC = "D:\Minecraft\Plain Craft Launcher\.minecraft\versions\臻核-26.2\臻核-26.2.jar"
$CP = (Get-Content "$BASE\_cp.txt" -Raw).Trim() + ";" + $MC

& "$JDK\javac.exe" -encoding UTF-8 --release 25 -cp $CP -d "$BASE\out" `
  (Get-ChildItem "$BASE\src" -Recurse -Filter *.java | ForEach-Object FullName)
```

`_cp.txt` 是本机文件，已被 `.gitignore` 排除。新克隆仓库后先复制模板并替换占位符：

`_cp.txt` is a local file excluded by `.gitignore`. After cloning, copy the template and replace
the placeholder:

```powershell
Copy-Item "$BASE\_cp.example.txt" "$BASE\_cp.txt"
# 把 _cp.txt 中的 <ZHFIX_ROOT> 替换为实际工程根
# replace <ZHFIX_ROOT> in _cp.txt with the real project root
```

`_cp.txt` 包含 REI 26.2.820、fastutil 8.5.18、sponge-mixin 0.17.5、slf4j 2.0.9 与 `out`；
**游戏 jar 不在其中，必须像上面那样手动拼进 classpath。**

`_cp.txt` contains REI 26.2.820, fastutil 8.5.18, sponge-mixin 0.17.5, slf4j 2.0.9 and `out`.
**The game jar is not included and must be appended to the classpath manually, as shown above.**

### 2. 改版本号 / Version bump

版本号需要同时改两处，缺一不可。Update both files, missing one breaks the build:

- `zhfix/resources/fabric.mod.json`
- `zhfix/out/fabric.mod.json`

### 3. 打包 / Package

以 1.6.2 → 1.6.3 为例（增量更新，保留 jar 内已有文件）。
Example: 1.6.2 → 1.6.3 (incremental update, keeps existing entries).

```powershell
$JDK = "$env:USERPROFILE\Desktop\eh\eh\.toolchain\jdk25\jdk-25.0.5+8\bin"
$BASE = "$env:USERPROFILE\Desktop\eh\ZhFix"
Copy-Item "$BASE\dist\ZhFix-1.6.2.jar" "$BASE\dist\ZhFix-1.6.3.jar"
& "$JDK\jar.exe" --update --file "$BASE\dist\ZhFix-1.6.3.jar" -C "$BASE\zhfix\out" .
```

> `jar --update` 只增改不删除：删除的类仍会留在新 jar 中，需要从空包重新打。
> `jar --update` never deletes entries: removed classes stay in the archive. Repackage from
> scratch if you delete a class.

### 4. 部署 / Deploy

```powershell
$MODS = "D:\Minecraft\Plain Craft Launcher\.minecraft\versions\臻核-26.2\mods"
Copy-Item "$env:USERPROFILE\Desktop\eh\ZhFix\dist\ZhFix-1.6.3.jar" "$MODS\"
Remove-Item "$MODS\ZhFix-1.6.2.jar"
```

`mods` 目录只能保留一个 ZhFix jar，同 mod id 重复会导致启动失败。
Keep exactly one ZhFix jar in `mods`; duplicate mod ids prevent the game from starting.

---

## 版本规则 / Versioning

- 新增独立修复 → 升 minor（如 1.5.x → 1.6.0）
  New standalone fix → bump minor (e.g. 1.5.x → 1.6.0)
- 同一问题的迭代 / 热修 → 升 patch（如 1.6.0 → 1.6.1）
  Iteration or hotfix for the same issue → bump patch (e.g. 1.6.0 → 1.6.1)
- 发版流程：改两处版本号 → 编译 → `jar --update` → 覆盖 mods → 删除旧 jar
  Release flow: bump both versions → compile → `jar --update` → replace in `mods` → delete the old jar

---

## 相关文档 / Docs

- 每个版本改了什么：`CHANGELOG.md`（持续追加）/ What changed in each version: `CHANGELOG.md`
- 继续开发前必读：`HANDOFF.md` / Read before continuing development: `HANDOFF.md`
