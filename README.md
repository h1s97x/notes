# ZenKit 便签（ZenKit Notes）

面向国内使用习惯的 Android 原生便签应用，全简体中文界面，本地优先、无网络依赖，无 GMS、无广告、无统计，是 ZenKit 中文化工具套件的一员。

> 当前状态：**v2.0.0 已可构建运行**（debug APK 可产出，65 个 JVM 单元测试全部通过，并已在 Android 模拟器上跑通编辑、斜杠菜单、块选中、目录、导出、备份导入导出与笔记库闭环等关键流程）。

## v2 功能

### 块化富文本编辑器

- **块模型**：段落、标题 H1 / H2 / H3、待办事项（可勾选，勾选状态持久化）、无序列表、有序列表、引用、分割线、高亮块、代码块（等宽字体 + 底色，不做语法高亮）、图片块（单图 / 双图并排 / 多图网格排版）、基础表格（插入 / 删除行与列、单元格编辑）。
- **行内格式**：加粗、斜体、下划线、删除线、高亮标记（背景色）、文字颜色；5 种颜色圆点调色板；选中文字后浮出格式菜单。
- **顶部编辑栏**：返回、菜单（置顶 / 移动到笔记库 / 导出 / 目录 / 移入回收站）、撤销 / 重做、完成；标题上方显示更新时间与字数统计。
- **标签 chips**：笔记顶部可增删标签，用于首页分类筛选。
- **「/」快捷插入菜单**：正文输入 `/` 弹出「最近使用 + 全部类型」，含标题 1 / 标题 2 / 标题 3、待办事项、插入图片、无序 / 有序列表、高亮块、引用、代码块、分割线、表格；使用过的命令会更新「最近使用」排序。
- **块编辑模式**：块向右滑动进入选中态，可继续点选多块，底部操作栏提供待办、格式、复制、剪切、删除以及全选；长按块左侧手柄拖动调整顺序。
- **目录大纲**：底部弹出面板按标题层级列出文档结构，点击跳转（纯文字大纲，无语音 tab）。
- **底部悬浮工具条**：提供「编辑」「插入（+）」两个入口。
- **自动保存**：停止输入 350ms 后写入本机，撤销 / 重做栈同步维护；关闭或切到后台立即落盘。

### 列表页

- 顶部大标题、搜索框、筛选按钮、更多菜单（回收站 / 管理笔记库 / 导出全部备份 / 导入备份 / 设置）。
- 列表视图 / 双列卡片视图一键切换（卡片含标题、摘要、缩略图、日期；底部时间、标签与笔记库徽章自动换行不裁切）。
- 标签筛选 chips、置顶优先排序（按更新时间 / 创建时间 / 标题）。
- 搜索与筛选叠加时显示当前生效的筛选条件，可一键清除。

### 笔记库（本地集合 / 分组，不联网）

对齐系统「笔记」的分类模型：笔记库是「放在哪个本子里」，标签是「跨库的横向标记」，回收站单独存放已删除便签，三者互不混淆。笔记库闭环全部打通：

- **入口**：首页标题下方的笔记库横条（全部 / 各库），点击进入库内浏览；更多菜单与筛选面板均可进入「管理笔记库」。
- **管理**：底部弹层内新建（重名就地红字提示并保留输入，不区分大小写）、重命名（重名禁用确认并就地提示）、删除（确认弹窗说明便签保留为未归类）。每行显示库内便签数。
- **在库内新建**：进入某个笔记库后，右下角按钮变为「在此新建便签」，新建的便签直接归属该库；库内为空时也有空态引导按钮。
- **新建时选库**：编辑器顶部的笔记库胶囊（显示当前所属库）点击打开选择弹窗，可选「不放入笔记库」、已有库（带便签数）或直接输入名称新建。
- **归属调整**：首页卡片菜单提供「移动到笔记库 / 移出笔记库」；选择弹窗内可新建库并立即移入，重名库直接复用已有库。
- **可见性**：列表卡片底部显示笔记库徽章；编辑器顶部胶囊随时可见并可切换；库内浏览、库内搜索与排序只在当前库范围内生效。

### 视觉与动效

- **色板与圆角**：统一的浅 / 深两套语义色板（背景、卡片、次级面、正文、弱化文字、强调色、强调色柔和底、危险色、分隔线、高亮、表头、Snackbar）；胶囊、面板（24dp）、控件（16dp）、菜单、块、底部弹层（28dp）分级圆角；统一字阶与字号缩放。
- **按压反馈与触感**：卡片、按钮、胶囊、库行、图标按钮统一按压缩放 + 水波纹，关键操作配合系统触感反馈。
- **转场**：页面切换、编辑器底部各面板（斜杠菜单 / 块多选 / 行内格式 / 工具条）使用淡入淡出 + 轻微位移的过渡；列表增删使用条目动画。
- **弹层与状态**：底部弹层统一走 `ModalBottomSheet`；提供统一空态（双层圆环 + 引导按钮）与加载态；Snackbar 统一圆角深色浮层；系统栏图标对比度随浅 / 深色同步。

### 数据与导出

- **回收站**：删除的便签进入回收站，可恢复、彻底删除、清空回收站。
- **单篇导出**（系统文件选择器 SAF 落盘）：TXT、Markdown、HTML、本地原生生成的 PDF（Android `PdfDocument` 分页排版）、长图（PNG，超长自动截断并提示）。
- **全量备份导出 / 导入**：生成 / 读取本地 JSON 备份文件，含便签与笔记库；导入时按格式校验并跳过损坏条目（导入为新增副本，不覆盖现有数据）。
- **旧版数据迁移**：Room 数据库 version 1 → 2 自动迁移，旧便签的正文按行回填到新的块模型，不丢数据。

### 设置页

- 主题（跟随系统 / 浅色 / 深色）、字号（小 / 标准 / 大 / 特大）、手势防误触（关闭后右滑选中块不触发）、自动保存开关、关于。

### 首批明确未做（放第二批）

- 小布 AI、灵光一刻、笔记助手、语音转写、离线语音包、账号登录、云同步、云空间、链接分享。
- OPPO 便签数据导入（只做本应用旧数据迁移）。
- 文件 / 视频 / 音频附件、公式块。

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
- 持久化：Room 2.8.5（`room-runtime` / `room-ktx`，`room-compiler` 走 KSP），DAO 返回 `Flow`；数据库 version 2（`MIGRATION_1_2` 自动迁移旧数据）
- ViewModel：`lifecycle-viewmodel-compose` 2.10.0 + `lifecycle-runtime-compose`（`collectAsStateWithLifecycle`）
- 共享设计系统：`com.zenkit:common` 0.1.0（本仓库不修改，通过 `-PzenkitCommonPath=F:/code/h1s97x/zenkit-common` 以 composite build 引用；复用 `ZenKitTheme`、`ZenKitColors`、`ZenKitShapes`）
- 依赖原则：除 Compose / AndroidX / Room / `zenkit-common` 外不引入额外三方库；测试只用 `kotlin("test-junit")`；无 GMS、Firebase、广告或统计 SDK
- 图标：接入 ZenKit v1 统一图标（`res/mipmap-xxxhdpi/ic_launcher_foreground.png` + `ic_launcher_background.png` 自适应层，`ic_launcher_round.xml` 同套引用，另有 mdpi–xxxhdpi 传统兜底 PNG）

## 权限与隐私

- `AndroidManifest.xml` 中**未声明任何权限**，包括没有 `INTERNET`：应用完全离线，数据只存在本机 `notes.db` 与 App 私有图片目录。
- 选图使用系统 Photo Picker（无需存储权限）；导出 / 导入走系统文件选择器（SAF）。
- 无账号、无云同步、无崩溃上报、无埋点。

## 模块与目录

```text
app/src/main/kotlin/com/zenkit/notes/
  MainActivity.kt          单 Activity，edge-to-edge，onStop 时触发 saveNow
  NotesApplication.kt      持有 AppContainer
  domain/                  纯 Kotlin 业务逻辑（不依赖 Android，全部可 JVM 单测）
    Note.kt / Block.kt     便签与块模型（类型、行内格式区间、待办勾选、图片、表格）
    BlockCodec.kt          块与 JSON 的双向编解码（含旧版纯文本正文迁移）
    BlockOps.kt            块插入 / 删除 / 拆分 / 合并 / 移动 / 转换 / 表格行列编辑 / 大纲提取
    InlineFormat.kt        行内格式区间切换、随编辑内容调整区间
    SlashCommand.kt        「/」菜单命令、最近使用排序与持久化
    BackupCodec.kt         全量备份 JSON 编解码与校验
    NoteExport.kt          TXT / Markdown / HTML 序列化、导出文件名生成
    Settings.kt            主题 / 字号 / 手势防误触 / 自动保存设置
    MiniJson.kt            轻量 JSON 解析 / 生成（无三方库）
    NoteText.kt / NoteSearch.kt / NoteSorter.kt / TagParser.kt / NoteDraftPolicy.kt / NoteTime.kt / WeekCalendar.kt / TextUtil.kt
    LibraryRules.kt        笔记库命名清理、长度上限、按名称查找与重名校验（忽略大小写）
  data/                    Room 持久化
    NoteEntity.kt          表 notes（含 blocks、libraryId、deletedAt）
    LibraryEntity.kt       表 libraries（笔记库）
    NotesDatabase.kt       RoomDatabase（notes.db，version 2，含 1→2 迁移）
    NotesStore.kt / NoteRepository.kt / LibraryDao.kt / SettingsStore.kt / ImageStore.kt
  export/
    ExportRenderer.kt      PDF 分页渲染、PNG 长图渲染、备份文件读写
  ui/
    NotesViewModel.kt      首页 / 编辑 / 回收站 / 设置状态，防抖自动保存、导出与备份导入导出
    NotesApp.kt            页面切换、返回键、Snackbar、系统文件选择器启动
    HomeScreen.kt          首页：标题、搜索、列表 / 双列卡片、标签与笔记库筛选、更多菜单
    EditorScreen.kt        编辑页：顶栏、块列表、行内格式面板、斜杠菜单、目录、导出面板、块多选
    TrashScreen.kt         回收站
    SettingsScreen.kt      设置页
    components/            NotesIcons（Canvas 图标）、NotesUi（按压反馈 / 弹层 / 空态 / 加载态 / Snackbar）、LibraryDialogs（选库与重命名弹窗）
    theme/NotesTheme.kt    浅 / 深色 NotesPalette、字体层级与字号缩放
app/src/main/res/
  values/strings.xml       全部中文文案
  values/themes.xml        无 ActionBar 的启动主题
  mipmap-anydpi-v26/       自适应图标（ic_launcher / ic_launcher_round）
  mipmap-*/                传统兜底图标 + 自适应前景 / 背景层
app/src/test/java/com/zenkit/notes/domain/
  BlockCodecTest.kt        3 个用例：块编解码往返、旧正文迁移、代码块保留
  BlockOpsTest.kt          10 个用例：插入 / 删除 / 拆分 / 合并 / 移动 / 转换 / 表格行列 / 大纲
  InlineFormatTest.kt      7 个用例：格式切换、区间调整、删除重叠
  SlashCommandsTest.kt     3 个用例：最近使用排序、回退默认、去重上限
  NoteExportTest.kt        4 个用例：TXT / Markdown / HTML 与文件名
  BackupCodecTest.kt       2 个用例：备份编解码往返、损坏校验
  LibraryRulesTest.kt      3 个用例：命名清理与长度上限、重名忽略大小写与重命名排除自身、按名称查找
  其余 7 个文件（MVP 起保留）：NoteText 6 / NoteSearch 8 / NoteSorter 3 / TagParser 7 / NoteDraftPolicy 4 / NoteTime 3 / WeekCalendar 2
```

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

- `:app:testDebugUnitTest`：**65 个测试全部通过**（14 个测试文件，BUILD SUCCESSFUL）。
- `:app:assembleDebug`：**构建成功**，APK 约 11.8 MB（`app/build/outputs/apk/debug/app-debug.apk`）。
- 模拟器实测（Android 16 / API 36 模拟器，1080×2400）：
  - 空列表首页与有数据首页（单列卡片、摘要、时间、共 N 条）。
  - 新建便签：标题 / 元信息「更新于 今天 HH:mm · N 字」、标签 chip、块输入、自动保存；数据落库后重启仍在。
  - 输入 `/` 弹出斜杠面板（最近使用 + 全部类型）；选择标题 2、待办事项生成对应块，待办显示复选框。
  - 块向右滑动进入选中态：橙色对勾、行高亮、底部「已选 1 项 / 全选 / 完成」与「待办 / 格式 / 复制 / 剪切 / 删除」操作栏。
  - 菜单 →「目录」弹出大纲面板，列出标题并可点击。
  - 菜单 →「导出」面板列出 5 种格式；选择 PDF 与长图（PNG）经系统文件选择器保存成功，导出文件实际落盘并核对渲染内容正确。
  - 首页更多菜单 → 导出全部备份（生成 `zenkit-notes-backup-*.json`）、导入备份（列表由 1 条变 2 条）。
  - Room 1 → 2 迁移：旧版 v1 APK 创建数据库后覆盖安装 v2，数据库 `user_version` 升为 2 且启动正常。
  - 笔记库闭环（深色 / 浅色）：底部弹层新建「Work」→ 库内空态引导 → 库内新建便签直接归属该库 → 编辑器点库胶囊打开「所属笔记库」弹窗（不放入 / 已有库带便签数 / 新建笔记库）→ 返回首页显示「笔记库『Work』」分组、卡片底部库徽章与时间。
  - 视觉与动效（深色 / 浅色）：空首页、单列 / 双列卡片、筛选弹层、首页更多菜单、编辑页更多菜单（与按钮左侧对齐）、设置页（主题切换实时生效、系统栏图标对比度同步）、浅色主题下的首页与编辑器。
  - 未在本轮复测（沿用前一轮实测结论）：回收站、导出面板与文件落盘、备份导入导出、卡片菜单「移动到笔记库 / 移出笔记库」弹窗、笔记库重命名 / 删除弹窗、块多选与行内格式面板。

## 已知限制与降级项

- **拍摄图片降级为相册选图**：因不申请相机 / 存储权限，图片块统一走系统 Photo Picker（支持多选最多 9 张），未做拍照与 FileProvider。
- **PDF 导出**：长文按 A4 分页，但不做页码与页眉页脚；长图（PNG）超过 12000px 高度会截断并提示。
- **备份文件**：仅保存便签与笔记库的结构化内容，图片仅按文件名引用；换机导入后若本机没有原图片文件，图片显示为「[图片]」占位。
- **备份导入**：导入为新增副本，不做去重或覆盖；笔记库按名称合并。
- **块编辑**：光标在块首按退格合并上一块未实现；斜杠菜单仅支持正文类块内触发，代码块内不触发。
- **右滑选中依赖手势防误触设置**：可在设置页关闭该手势。
- **未做 ViewModel / 界面自动化测试**：65 个单测只覆盖 `domain/`；导出渲染（PDF / 长图）与文件选择器交互靠模拟器实测。
- **表格编辑**：删除行 / 列目前固定删除最后一行 / 列（`BlockOps` 未接收目标行列索引），待后续改造为删除光标所在行列。
- **块拖动排序**：拖动中的块未提升绘制层级，经过相邻块时会被遮盖；仅支持向下拖到末尾后继续。
- **右滑选块与文本选择**：块首右滑进入多选与系统文本选择手势存在冲突，依赖设置页的手势防误触开关规避。
- **备份图片与去重**：备份仅按文件名引用图片，导入为新增副本、不按内容去重；`importBackup` 合并笔记库按名称精确匹配（未走 `LibraryRules.clean` / 忽略大小写）。
- **标签为简化实现**：标签存为单列文本，上限 8 个、每个 12 码点，不支持层级或颜色。
- **便签数量**：首页一次性加载全部便签到内存后过滤 / 搜索，未做分页或全文索引。
- **未在真机验证**：仅 headless 模拟器（软件渲染）；未添加 CI（仓库暂无 `.cnb.yml`）。

## 对共享库 zenkit-common 的建议（本次未修改）

本次只复用 `ZenKitTheme`、`ZenKitColors`、`ZenKitShapes`，以下内容先在便签本地实现，建议在出现第二个同类工具复用时再下沉：

- 语义色板：`surfaceAlt`、`accentSoft` / `onAccentSoft`、`danger`、`hairline`、成功色，以及浅 / 深两套完整取值。
- 字体层级：页面大标题、列表卡片标题、卡片预览、辅助说明、胶囊文字的统一 `Typography`。
- 通用组件：Canvas 图标集、`PopupMenuSurface` / `PopupMenuItem`、破坏性确认 `AlertDialog`、`TagPill` / `FilterPill` / `RemovableTagChip`、`EmptyState`、`ExtendedFAB` 强调色方案。
- 纯 Kotlin 工具：`TextUtil`（含 U+3000 的空白折叠、按码点截断 / 截取）、`NoteTime`（24 小时制 + 今天 / 昨天 / 更早）、`WeekCalendar`（周一起始一周）、`MiniJson`（无依赖 JSON 读写）。
