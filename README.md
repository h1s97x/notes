# ZenKit 便签（ZenKit Notes）

面向国内使用习惯的 Android 原生便签应用，全简体中文界面，本地优先、无网络依赖，无 GMS、无广告、无统计，是 ZenKit 中文化工具套件的一员。

> 当前状态：**MVP 已可构建运行**（debug APK 可产出，28 个 JVM 单元测试全部通过，并已在 Android 模拟器上完成主要流程与暗色模式的实机验证）。

## 功能

- **便签列表首页**：顶部橙色圆点 +「便签」标题、中文日期（`12月28日 周一`）、条数胶囊（`共 N 条 · 置顶 M`）；`周一`为一周首日的 7 天周历条，当天高亮；便签按「置顶优先 → 最近更新 → 新建在前」排序。
- **新建 / 编辑**：单页编辑，标题单行（最多 120 字）+ 正文多行（最多 100000 码点）；新便签自动聚焦标题；顶部实时显示保存状态（`输入后自动保存到本机` / `正在保存…` / `已保存 HH:mm`）。
- **文本自动保存**：停止输入 350ms 后自动写入本机 Room 数据库；保存期间继续输入不会丢字（串行保存 + 修订号判断）；返回或切到后台（`onStop`）会立即落盘；新建后完全空白的草稿不会产生空便签。
- **删除**：编辑页右上角删除、首页卡片「⋮」菜单删除，均弹出中文确认框（`删除后无法恢复，确定要删除吗？`），删除后首页提示「已删除便签」。
- **置顶**：编辑页顶栏图钉、首页卡片菜单均可切换置顶 / 取消置顶；置顶卡片带橙色侧条、描边与「置顶」徽章。
- **标签**：编辑页底部标签输入框，支持空格、全角空格、逗号（中英文）、顿号、分号、`#` 分隔；最多 8 个，每个最多 12 码点；忽略大小写去重（保留首次拼写）；已有标签以胶囊形式可单个移除，并提供「已有标签」建议点击追加。
- **搜索与筛选**：首页搜索框支持多关键词（空格 / 全角空格分隔，AND 匹配）、忽略大小写、`#` 前缀、匹配标题 / 正文 / 标签；标签胶囊横向筛选，可与搜索组合使用；清除搜索一键恢复。
- **Room 持久化**：便签（标题、正文、置顶、标签、创建 / 更新时间）存本机 SQLite（`notes.db`），卸载前重启保持；标签以单元分隔符 `\u001F` 编码存为单列文本，读写往返由 `TagCodec` 保证。
- **界面与主题**：Jetpack Compose + Material 3；浅色 / 深色跟随系统；橙色主色（`#FE8B28`），自定义 Canvas 手绘图标（返回、新建、搜索、清除、更多、删除、标签、置顶、便签），不落回默认紫色；自适应启动图标（橙色圆底 + 便签纸）；edge-to-edge，键盘弹出时底部标签栏不被遮挡。

## 国内使用习惯与中文化

- 默认资源即简体中文，全部文案集中在 `res/values/strings.xml`，无英文兜底文案。
- 时间一律 24 小时制（`HH:mm`，如 `17:05`）；相对日期按本地日历日判断：`今天` / `昨天` / `M月D日 HH:mm`（同年）/ `YYYY年M月D日 HH:mm`（更早）。
- 一周从周一开始；日期显示为 `M月D日 周X`。
- 全角空格 `U+3000` 纳入空白折叠、搜索分词与标签分隔，适配中文输入法。
- 标题与正文按 Unicode 码点截断，emoji 不会被截半。

## 技术栈

- Kotlin 2.4.21 + Jetpack Compose + Material 3
- AGP 9.4.1（内置 Kotlin，app 模块不单独 apply `kotlin-android`）+ Gradle 9.8.2，JVM 17
- minSdk 26 / targetSdk 36 / compileSdk 36
- 持久化：Room 2.8.5（`room-runtime` / `room-ktx`，`room-compiler` 走 KSP），DAO 返回 `Flow`
- ViewModel：`lifecycle-viewmodel-compose` 2.10.0 + `lifecycle-runtime-compose`（`collectAsStateWithLifecycle`）
- 共享设计系统：`com.zenkit:common` 0.1.0（本仓库不修改，通过 `-PzenkitCommonPath=F:/code/h1s97x/zenkit-common` 以 composite build 引用；复用 `ZenKitTheme`、`ZenKitColors`、`ZenKitShapes`）
- 依赖原则：除 Compose / AndroidX / Room / `zenkit-common` 外不引入额外三方库；测试只用 `kotlin("test-junit")`；无 GMS、Firebase、广告或统计 SDK

## 权限与隐私

- `AndroidManifest.xml` 中**未声明任何权限**，包括没有 `INTERNET`：应用完全离线，数据只存在本机 `notes.db`。
- 无账号、无云同步、无崩溃上报、无埋点。

## 模块与目录

```text
app/src/main/kotlin/com/zenkit/notes/
  MainActivity.kt          单 Activity，edge-to-edge，onStop 时触发 saveNow
  NotesApplication.kt      持有 AppContainer
  domain/                  纯 Kotlin 业务逻辑（不依赖 Android，全部可 JVM 单测）
    Note.kt                便签模型
    NoteText.kt            列表标题（显式标题优先，否则取首个非空行）与预览摘要派生
    NoteSearch.kt          多关键词 AND 搜索（标题 / 正文 / 标签，# 前缀，忽略大小写）+ 标签筛选
    NoteSorter.kt          置顶 → updatedAt 降序 → id 降序
    TagParser.kt           标签解析 / 追加 / 移除、TagCodec 存储编解码
    NoteDraftPolicy.kt     自动保存防抖 350ms、长度上限、空草稿判定、保存前标题 trim
    NoteTime.kt            24 小时制与 今天 / 昨天 / 同年 / 更早 相对日期
    WeekCalendar.kt        周一起始的一周 7 天
    TextUtil.kt            空白折叠（含 U+3000）、按码点截取 / 截断
  data/                    Room 持久化
    NoteEntity.kt          表 notes（id 自增、title、content、pinned、tags、createdAt、updatedAt）
    NoteDao.kt             observeAll(): Flow、findById、upsert、deleteById
    NotesDatabase.kt       RoomDatabase（notes.db，version 1）
    NotesStore.kt          存储抽象接口（便于替换与测试）
    NoteRepository.kt      NotesStore 实现：Flow 映射 + 排序、save 返回带自增 id 的便签
    AppContainer.kt        懒加载数据库与仓库
  ui/
    NotesViewModel.kt      首页状态（搜索 + 标签筛选）、编辑状态、350ms 防抖 + Mutex 串行自动保存、删除 / 置顶
    NotesApp.kt            按编辑状态切换首页 / 编辑页，返回键处理，事件收集（Snackbar）
    HomeScreen.kt          首页：头部、搜索框、标签筛选、周历条、便签卡片、更多菜单、空状态、删除确认
    EditorScreen.kt        编辑页：顶栏（返回 / 标题 / 保存状态 / 置顶 / 删除）、标题、正文、标签面板
    components/            NotesIcons（Canvas 图标）、NotesUi（时间文案、胶囊、空状态、确认框、弹出菜单）
    theme/NotesTheme.kt    浅 / 深色 NotesPalette、字体层级，嵌套 ZenKitTheme 并覆写 MaterialTheme
app/src/main/res/
  values/strings.xml       全部中文文案
  values/themes.xml        无 ActionBar 的启动主题
  drawable/ + mipmap-anydpi-v26/  自适应启动图标
app/src/test/java/com/zenkit/notes/domain/
  NoteTextTest.kt          6 个用例：显式标题、首行回退、派生标题截断、预览跳过首行、单行无预览、emoji 截断
  NoteSearchTest.kt        6 个用例：空查询、忽略大小写、多关键词 AND、全角空格与 # 前缀、标签组合、分词去重
  NoteSorterTest.kt        1 个用例：置顶 → 时间 → id
  TagParserTest.kt         7 个用例：中英文分隔符、忽略大小写去重、数量与长度上限、控制字符、追加、移除、编解码往返
  NoteDraftPolicyTest.kt   3 个用例：空草稿判定、标题 trim 与上限、正文码点上限
  NoteTimeTest.kt          3 个用例：24 小时制、按日历日判断昨天（含跨年 12/31）、同年 / 更早与跨年零点
  WeekCalendarTest.kt      2 个用例：周四所在周、周日所在周（周一起始）
```

设计要点：

- `domain/` 零 Android 依赖；`NotesViewModel` 只依赖 `NotesStore` 接口与可注入时钟，可在 JVM 上单测（当前测试聚焦纯逻辑层，ViewModel 未单独写测试）。
- 自动保存采用「防抖 + 单协程保存循环 + 修订号」：`revision` 记录每次编辑，保存完成后若期间又有新输入（`latest.revision > current.revision`）则继续保存，直到干净；保存失败保留脏标记，下次编辑或关闭时重试。
- 新建便签首次保存后回填 Room 自增 `id`，后续保存走 upsert 更新同一条记录。
- 关闭或删除编辑中便签时先置 `isClosing` 阻止继续编辑，等待保存队列清空再退出 / 删除，避免竞态。
- 共享主题 `ZenKitTheme` 目前未覆盖 `surfaceContainer` 及语义色槽位，因此 App 本地定义了 `NotesPalette`（`surfaceAlt`、`accentSoft`、`onAccentSoft`、`danger`、`hairline` 等）与 `NotesTypography`，通过 `LocalNotesPalette` 下发，避免落回默认紫色。

## 构建与测试

环境要求：JDK 17、Android SDK（compileSdk 36）。需搭配本地 `zenkit-common` 源码：

```bash
# 单元测试
./gradlew :app:testDebugUnitTest -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --console=plain

# 构建 debug APK（产物：app/build/outputs/apk/debug/app-debug.apk）
./gradlew :app:assembleDebug -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --console=plain
```

联网环境下可加 `--offline`。首次构建需要下载 AGP / Kotlin / Compose / Room / KSP 依赖（缓存在 `C:/Users/1/.gradle`）。

## 验证结果

- `:app:testDebugUnitTest`：**28 个测试全部通过**（BUILD SUCCESSFUL）。
- `:app:assembleDebug`：**构建成功**，APK 约 10.4 MB（`app/build/outputs/apk/debug/app-debug.apk`）。
- 模拟器实测（Android 16 / API 36 模拟器，1080×2400，headless 软件渲染）：
  - 启动图标与空首页（标题、日期 `12月28日 周一`、搜索框、周历条 `一 … 日` 且 28 高亮、空状态、橙色「新建便签」FAB）。
  - 新建便签：自动聚焦与键盘弹出、输入标题后自动保存（顶部变为「编辑便签」、出现「已保存 15:18」与删除按钮）、继续输入正文不丢字、输入标签 `work,life` 生成可移除胶囊。
  - 置顶后返回首页：置顶卡片样式与计数；「⋮」菜单（取消置顶 / 红色删除）定位正确；第二条便签排在置顶之后。
  - 搜索 `bread` 命中正文；清除后点标签 `work` 筛选出 1 条；标签筛选与搜索可组合。
  - 打开已有便签编辑，点击「已有标签」建议追加 `work` 并保存。
  - `force-stop` 后重启，便签的标签、置顶、时间全部从 Room 恢复。
  - 删除流程：编辑页删除与首页菜单删除均弹出中文确认框，确认后回到空状态并弹出「已删除便签」Snackbar。
  - 暗色模式（`cmd uimode night yes`）：首页与编辑页深色配色正常，文字与控件对比度清晰。

## 已知限制与未完成项

- **MVP 边界内未做**：富文本 / 清单勾选 / 涂鸦 / 图片附件、归档与回收站、提醒时间、桌面小组件、导出 / 导入备份、多语言。
- **标签为简化实现**：标签存为单列文本，重命名标签需逐条修改；标签上限 8 个、每个 12 码点；不支持层级或颜色。
- **便签数量**：首页一次性加载全部便签到内存后过滤 / 搜索，未做分页或数据库全文索引，数千条以上会变慢。
- **无撤销删除**：删除即物理删除并提示「已删除便签」，没有回收站或撤销 Snackbar。
- **未做 ViewModel / 界面自动化测试**：当前 28 个单测只覆盖 `domain/`；自动保存竞态、删除 / 关闭时序靠实机手测。
- **未在真机验证**：仅 headless 模拟器（软件渲染）。首次冷启动时该模拟器出现一次系统 ANR 输入超时（debug 包冷启动 4–7 秒、`adb root` 后系统卡顿），排查代码无主线程阻塞（Room 全部走 suspend / Flow），后续会话冷启动无新 ANR，判断为模拟器软件渲染性能问题，仍需真机确认。
- **未添加 CI**：仓库暂无 `.cnb.yml`；本机构建提示 Gradle 9 旧特性弃用警告（不影响构建）与 `libandroidx.graphics.path.so` 无法 strip 的提示（Compose 常见，无害）。

## 对共享库 zenkit-common 的建议（本次未修改）

本次只复用 `ZenKitTheme`、`ZenKitColors`、`ZenKitShapes`，以下内容先在便签本地实现，建议在出现第二个同类工具（如备忘录 / 待办）复用时再下沉：

- 语义色板：`surfaceAlt`、`accentSoft` / `onAccentSoft`、`danger`、`hairline`、成功色（保存状态绿点），以及浅 / 深两套完整取值。
- 字体层级：页面大标题、列表卡片标题、卡片预览、辅助说明、胶囊文字的统一 `Typography`。
- 通用组件：Canvas 图标集（返回、关闭、更多、删除、标签、置顶、搜索、新建）、`PopupMenuSurface` / `PopupMenuItem`、破坏性确认 `AlertDialog`、`TagPill` / `FilterPill` / `RemovableTagChip`、`EmptyState`、`ExtendedFAB` 强调色方案。
- 纯 Kotlin 工具：`TextUtil`（含 U+3000 的空白折叠、按码点截断 / 截取）、`NoteTime`（24 小时制 + 今天 / 昨天 / 更早）、`WeekCalendar`（周一起始一周）。
