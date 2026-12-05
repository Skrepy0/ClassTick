# ClassTick 课程表原生数据与设置计划

## 1. 文档定位

VuePress 课程表仅作为交互和视觉参考，不作为 Android 实现依赖。本计划面向 ClassTick 的 Android 原生实现，先确定设置项和数据契约，再进入数据库、ViewModel 和界面实现。

当前工程保持单 Activity、Java、XML View；首个首页切片已经落地，后续仍不做 Kotlin 迁移，管理页和课程编辑页按阶段推进。

## 2. 目标与边界

### 目标

- 支持用户创建、命名、编辑、删除和切换多个独立课表。
- 支持界面语言跟随系统，也支持用户手动切换语言。
- 支持自定义每周节次、起止时间和节次标签。
- 支持一门课程只录入一次课程名，再添加多个上课安排，分别配置星期、节次、周次、教师和地点。
- 支持单双周、指定周、跨节次和自定义时间课程。
- 保留稳定 ID，避免依赖“课程名 + 时间 + 教师”进行去重。
- 为未来的导入、导出、提醒和多课表扩展预留版本与关联关系。

### 本阶段不做

- 不实现账号登录、云端同步或服务端数据库。
- 不把 Vue 组件、Vue 响应式状态或 JSON 文件直接移植进 Android。
- 不在数据层保存像素位置、颜色主题等纯渲染状态。
- 不把同名课程自动合并；是否属于同一门逻辑课程由用户或导入映射决定。

## 3. 原生架构建议

```text
Activity / Fragment
        ↓
ViewModel（页面状态、编辑草稿、校验结果）
        ↓
Repository（课表、节次、课程、上课安排查询）
        ↓
Room 数据库                    DataStore
（课表事实数据）                 （设备级偏好）
        ↓
Android string resources（界面翻译）
```

### 存储职责

- **Room/SQLite**：课表、节次、课程、上课安排、上课周次。这些是可查询、可关联、需要稳定 ID 的事实数据。
- **DataStore Preferences**：当前选中课表 ID、当前查看周、显示本周/全部、是否显示周末、界面语言、主题或紧凑模式等设备级偏好。
- **Android string resources**：系统界面文字使用 `values/strings.xml`、`values-zh-rCN/strings.xml`、`values-en/strings.xml` 等资源，不把可翻译 UI 文案写入数据库。用户输入的课表名、课程名、地点和备注是用户内容，不做自动翻译。
- **导入导出文件**：使用带 `schemaVersion` 的 JSON DTO；导入时校验后转换为 Room 事务，不让文件格式直接成为 UI 模型。

本项目当前已有 Java/XML 基线，首期优先保持 Java + XML；Room、ViewModel、LiveData/Flow 的具体实现方式在实施阶段再按现有依赖决定，不在本计划中引入语言迁移。

## 4. 课表设置项

### 4.1 语言设置

语言设置属于设备级偏好，不属于某一张课表：

| 设置项 | 存储值 | 行为 |
|---|---|---|
| 跟随系统 | `SYSTEM` | 使用 Android 当前应用/系统语言 |
| 简体中文 | `ZH_CN` | 强制使用简体中文 |
| English | `EN` | 强制使用英文 |

首期语言选择器同时提供“跟随系统”“简体中文”和“English”，三套界面资源一起交付，不能把缺失翻译静默显示成空文本。切换语言后重建当前 Activity，当前课表和编辑草稿不丢失。

Android 实现建议使用 AppCompat 的应用语言 API，DataStore 只保存语言偏好枚举；不要在 Room 中保存语言状态。

### 4.2 课表管理

“课表”是用户可以在主页切换的顶层容器，不把“当前课表”硬编码为某个学期：

| 字段 | 类型 | 必填 | 规则 |
|---|---|---:|---|
| 课表名称 | string | 是 | 1–80 字符，用户可自定义，如“本学期课表”“考研复习表” |
| 课表副标题/备注 | string | 否 | 用于区分用途，不参与课程匹配 |
| 开始日期 | date | 是 | 第 1 周周一 |
| 总周数 | integer | 是 | 1–30，默认 16 |
| 周起始日 | enum | 是 | 首期固定周一，保留字段 |
| 课表颜色/图标 | string nullable | 否 | 仅用于课表列表和主页切换器 |
| 是否归档 | boolean | 是 | 归档课表不出现在默认主页列表 |
| 删除时间 | instant nullable | 否 | 非空表示已进入回收站 |
| 计划清理时间 | instant nullable | 否 | 删除时间 + 回收站保留天数 |

课表管理界面必须支持：新建、重命名、编辑基本信息、复制、归档/恢复、移入回收站、从回收站恢复、永久删除、设为主页当前课表。移入回收站和永久删除必须二次确认；至少保留一张未删除课表。主页通过 DataStore 的 `activeTimetableId` 读取当前课表，切换后重新加载该课表的周次和课程。

### 4.3 课表周期设置

开始日期、总周数和周起始日属于 `timetable`，不再单独维护一个不可切换的全局学期：

| 字段 | 类型 | 必填 | 规则 |
|---|---|---:|---|
| 开始日期 | date | 是 | 课表第 1 周周一；保存时按本地日期处理，不使用 UTC 偏移 |
| 总周数 | integer | 是 | 1–30，默认 16 |
| 每周起始日 | enum | 是 | 首期固定为周一，模型保留字段以便未来扩展 |

删除课表先进入回收站，不立即级联删除节次、课程和上课安排；在保留期限内可以恢复。只有到期清理或用户选择永久删除时，才在同一事务中级联删除该课表的全部数据。恢复默认只影响当前课表，不删除其他课表。

### 4.4 节次设置

每个节次是一条独立记录，而不是用 `"08:00-08:45"` 拼接字符串保存。

| 字段 | 类型 | 必填 | 规则 |
|---|---|---:|---|
| 节次序号 | integer | 是 | 从 1 开始，当前课表内唯一且连续展示 |
| 节次标签 | string | 否 | 例如“第 1 节”或“早课” |
| 开始时间 | `HH:mm` | 是 | 00:00–23:59 |
| 结束时间 | `HH:mm` | 是 | 必须晚于开始时间 |
| 时段 | enum | 否 | morning / afternoon / evening，仅用于分组显示 |
| 启用状态 | boolean | 是 | 首期编辑时直接增删，保留字段便于后续软删除 |

校验规则：不允许结束时间早于开始时间；相邻或重叠节次给出提示；删除被课程安排引用的节次时，必须提示受影响课程并阻止静默删除。

### 4.5 显示与交互设置

这些不进入课程事实表，存入 DataStore：

- 默认打开当前周还是上次查看周。
- 仅显示本周课程 / 显示全部课程。
- 是否显示周六、周日。
- 是否显示课程类型、教师、地点、备注。
- 课程卡片密度：标准 / 紧凑。
- 深色模式跟随系统 / 浅色 / 深色（若项目主题层支持）。
- 是否启用课程提醒（提醒功能实现后再生效）。

### 4.6 数据管理设置

- 导出当前课表。
- 导入课表文件。
- 恢复当前课表默认数据。
- 查看数据版本和最近更新时间。
- 设置回收站保留天数：`1–365` 天，默认 `30` 天。
- 查看回收站、恢复课表或立即永久删除课表；永久删除必须二次确认。
- 清除本机全部课表数据；必须二次确认。

导入失败必须保留现有数据，并显示可定位的字段错误；不能先清空数据库再导入。回收站到期清理由一个每天运行一次的 WorkManager 周期任务批量执行，不为每个课表创建独立任务。

## 5. 课程信息存储结构

采用“逻辑课程 + 多个上课安排”的关系模型。课程名称相同但教师、地点、周次或时段不同的记录，不再依靠内容比较去重，而是由不同的 `meeting` 明确表达。

### 5.1 `timetable`

用户可命名、切换和管理的课表容器。学期信息是课表的周期元数据，不再作为唯一顶层对象。

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | long | 主键 |
| `name` | string | 用户自定义课表名称 |
| `description` | string nullable | 课表备注/副标题 |
| `startDate` | date string | 第 1 周周一，`yyyy-MM-dd` |
| `totalWeeks` | int | 总周数 |
| `weekStartDay` | int | 首期固定 1=周一 |
| `accentColor` | string nullable | 列表/主页识别色 |
| `iconKey` | string nullable | 本地资源图标标识，不保存图片本体 |
| `archived` | boolean | 是否归档 |
| `deletedAt` | instant nullable | 进入回收站的时间；非空时不在主页显示 |
| `purgeAt` | instant nullable | 计划永久删除时间 |
| `createdAt` | instant | 创建时间 |
| `updatedAt` | instant | 最近修改时间 |

主页当前课表不放在此表中，用 DataStore 的 `activeTimetableId` 保存设备当前选择。这样不同设备可以有不同当前选择，而不会改写课表事实数据。移入回收站时只写入 `deletedAt` 和 `purgeAt`；恢复时清空这两个字段；到期清理或永久删除才级联删除 `period`、`course`、`course_meeting` 和 `meeting_week`。

### 5.2 `period`

某个课表的节次定义。

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | long | 主键 |
| `timetableId` | long | 外键，级联到 timetable |
| `number` | int | 节次序号 |
| `label` | string nullable | 显示标签 |
| `startTime` | `HH:mm` | 开始时间 |
| `endTime` | `HH:mm` | 结束时间 |
| `session` | enum nullable | morning / afternoon / evening |
| `enabled` | boolean | 是否启用 |

唯一约束：`(timetableId, number)`。同一课表内节次序号不可重复。

### 5.3 `course`

逻辑课程本身，不包含某一天的具体上课时间。`name` 不设为课表内唯一键；用户创建课程时只填写一次课程名，再在同一编辑事务中添加一个或多个 `course_meeting`。

| 字段 | 类型 | 必填 | 说明 |
|---|---|---:|---|
| `id` | long | 是 | 主键，所有编辑和渲染引用此 ID |
| `timetableId` | long | 是 | 所属课表 |
| `name` | string | 是 | 课程名称 |
| `color` | string | 是 | 六位十六进制颜色；仅作为课程默认色 |
| `credit` | decimal nullable | 否 | 学分，允许 0.25 等小数 |
| `category` | string nullable | 否 | 专业基础、实验等分类 |
| `defaultTeacher` | string nullable | 否 | 多教师以文本或关联表扩展 |
| `defaultLocation` | string nullable | 否 | 默认地点 |
| `remarks` | string nullable | 否 | 课程级备注 |
| `createdAt` | instant | 是 | 创建时间 |
| `updatedAt` | instant | 是 | 修改时间 |
| `archived` | boolean | 是 | 课程级归档状态；课表回收站由 `timetable.deletedAt/purgeAt` 控制 |

### 5.4 `course_meeting`

一门课程的一条上课安排。相同课程可有多条记录，例如周一 3–4 节和周四 1–2 节。

| 字段 | 类型 | 必填 | 说明 |
|---|---|---:|---|
| `id` | long | 是 | 主键 |
| `courseId` | long | 是 | 外键，级联到 course |
| `dayOfWeek` | int | 是 | 1–7，周一到周日 |
| `mode` | enum | 是 | `PERIODS` 或 `CLOCK_RANGE` |
| `startPeriod` | int nullable | 条件 | PERIODS 模式的起始节次 |
| `endPeriod` | int nullable | 条件 | PERIODS 模式的结束节次 |
| `startTime` | `HH:mm` nullable | 条件 | CLOCK_RANGE 模式开始时间 |
| `endTime` | `HH:mm` nullable | 条件 | CLOCK_RANGE 模式结束时间 |
| `teacher` | string nullable | 否 | 本安排的教师，覆盖课程默认教师 |
| `location` | string nullable | 否 | 本安排的地点，覆盖课程默认地点 |
| `remarks` | string nullable | 否 | 本安排备注 |

约束：`PERIODS` 必须有合法的起止节次；`CLOCK_RANGE` 必须有合法起止时间；两种模式不允许混用。跨节次课程使用 `startPeriod/endPeriod`，不保存冗余的节次数组。

### 5.5 `meeting_week`

上课安排与周次的关联表，每个周次一行。

| 字段 | 类型 | 说明 |
|---|---|---|
| `meetingId` | long | 外键 |
| `weekNumber` | int | 1–timetable.totalWeeks |

主键为 `(meetingId, weekNumber)`。使用关联表而不是只保存“单双周”字符串，可以表达任意周集合，例如 `[1, 3, 7, 12]`，也方便按周查询和校验。编辑界面可以让用户输入“1–16 周”或选择单双周，保存时展开成关联行；因此输入体验保持简单，查询结构仍然清晰。

#### 示例：概率论只录入一次课程名

用户在“新增课程”页面填写一次 `概率论`，然后在同一个编辑表单中添加两个上课安排：

| 课程记录 | 星期 | 节次 | 周次 | 地点 |
|---|---|---|---|---|
| `course(id=42, name=概率论)` | — | — | — | — |
| `meeting(id=101)` | 周二 | 第 1–2 节 | 1–16 周 | 教学楼 A201 |
| `meeting(id=102)` | 周五 | 第 3–4 节 | 1–18 周 | 教学楼 B305 |

两条 `course_meeting` 都通过 `courseId=42` 关联到同一条课程记录；它们各自拥有自己的 `dayOfWeek`、节次、地点和 `meeting_week` 行。主页按当前周展开安排，但课程详情页仍显示为一门概率论。

### 5.6 查询模型 `ScheduleEntry`

UI 不直接拼接 Room entity，而是由 Repository 组合成只读展示模型：

```text
ScheduleEntry
├── courseId
├── courseName
├── color
├── category / credit
├── teacher
├── location
├── remarks
├── weekNumber
├── dayOfWeek
├── timeMode
├── periodRange { start, end }? 
└── clockRange { start, end }?
```

展示层只根据 `timeMode` 计算网格位置；不存在“先比较整门课程是否相同再去重”的逻辑。每个 `course_meeting` 都是明确的安排，重复记录是否为误导入由导入校验报告处理。

### 5.7 DataStore 偏好键

DataStore 只保存设备级选择和界面偏好，不保存课程事实：

| Key | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `activeTimetableId` | long | 首张未归档课表 | 主页当前显示的课表 |
| `localeMode` | string | `SYSTEM` | `SYSTEM` / `ZH_CN` / `EN` |
| `weekDisplayMode` | string | `CURRENT_WEEK` | `CURRENT_WEEK` / `ALL_WEEKS` |
| `lastViewedWeek` | int | 按当前日期计算 | 最近查看周；切换课表时重新校验范围 |
| `showWeekend` | boolean | true | 是否显示周六、周日 |
| `courseCardDensity` | string | `STANDARD` | `STANDARD` / `COMPACT` |
| `themeMode` | string | `SYSTEM` | `SYSTEM` / `LIGHT` / `DARK` |
| `recycleBinRetentionDays` | int | `30` | `1–365`，课表移入回收站后的保留天数 |

`activeTimetableId` 指向已删除、已归档或不存在的课表时，Repository 应选择第一张未删除且未归档课表并回写该键；无可用课表时才进入创建课表流程。修改 `recycleBinRetentionDays` 不追溯修改已有 `purgeAt`，只影响之后移入回收站的课表。

## 6. JSON 导入/导出契约

导入文件不是 Room 表的直接序列化，而是版本化 DTO：

```json
{
  "schemaVersion": 1,
  "exportedAt": "2026-12-04T10:00:00Z",
  "timetable": {
    "name": "2026-2027 秋季学期",
    "startDate": "2026-09-14",
    "totalWeeks": 16,
    "periods": [
      { "number": 1, "label": "第1节", "startTime": "08:00", "endTime": "08:45" }
    ],
    "courses": [
      {
        "id": "course-physics",
        "name": "普通物理AII",
        "color": "#FD901C",
        "credit": 3,
        "category": "专业基础",
        "meetings": [
          {
            "dayOfWeek": 1,
            "mode": "PERIODS",
            "startPeriod": 3,
            "endPeriod": 4,
            "weeks": [1, 2, 3, 4],
            "teacher": "孙辰",
            "location": "综414"
          }
        ]
      }
    ]
  }
}
```

导入策略：解析 → schema 版本检查 → 字段和范围校验 → 生成导入预览与错误列表 → 用户确认 → 单事务写入。首期只接受第 6 节定义的新版本化 DTO，不把 VuePress 的旧 JSON 当作兼容输入。

## 7. 参考资料与兼容范围

VuePress 的 `schedule-config.json`、`schedule-data.json` 和相关页面只用于理解课程表的交互需求，不纳入首期兼容导入范围。首期只实现本文第 6 节定义的新版本化 JSON DTO；如果未来需要导入旧格式，另开迁移方案和版本，不把旧字段直接混入 Room entity。

## 8. 实施阶段与验收

### 阶段 A：契约与数据库

- 定义 Room entity、关系、迁移版本和导入 DTO。
- 建立默认课表和默认节次的初始化数据。
- 定义 `activeTimetableId`、语言偏好、显示偏好和 `recycleBinRetentionDays` 的 DataStore key。
- 增加 `deletedAt/purgeAt` 回收站字段和唯一的每日 WorkManager 周期清理任务契约。
- 同时建立中文和英文 Android string resources。
- 为时间、周次、节次范围、回收站状态和外键关系添加单元测试。

验收：空库可创建一个有效课表；非法节次和非法周次无法写入；数据库升级不丢失旧数据；语言偏好缺失时默认跟随系统；课表移入回收站后仍可恢复。

### 阶段 B：读取与课表渲染

- Repository 根据 `activeTimetableId` 按周查询 `ScheduleEntry`。
- ViewModel 提供当前课表、当前周、前后周和显示模式状态。
- 首页使用 Vue 参考的星期列/节次行网格；无课表或无课周仍渲染完整网格，只隐藏课程块。
- 周次支持左右按钮、课表区域左右滑动，以及点击周次文本回到按本地日期计算的当前周；切换使用短距离滑入动画。
- 默认节次时间与 Vue `schedule-config.json` 的 1–12 节保持一致，后续由课表节次设置覆盖。
- 右上角三点菜单提供创建课表和设置入口；设置页内容沿用本文第 4 节，具体管理动作在阶段 C 接入。

验收：切换主页课表后只显示目标课表；同名不同安排同时可见；单双周和指定周正确显示；跨节次和自定义时间不互相覆盖；窄屏设备可完整显示 7 个星期列。

### 阶段 B 当前落地状态（2026-12-05）

已完成首页读取与网格渲染的第一版：Room 查询、DataStore 活动课表读取、七天/十二节网格、周次边界、空骨架、错误重试、中文/英文资源、左右滑动和回到当前周。首页不再使用“本周没有课程”的大面积空卡片；没有课程时仍显示课表坐标系。右上角菜单已接入创建课表动作，设置项先保留入口，设置页面按阶段 C 完成。

### 阶段 C：设置与课程编辑

- 课表管理页：新建、命名、重命名、复制、归档、移入回收站、恢复、永久删除和设为主页当前课表。
- 课表设置页：课表描述、开始日期、总周数、节次和回收站保留天数编辑。
- 语言设置页：跟随系统、简体中文和英文选项，切换后刷新界面资源。
- 课程编辑页：课程基本信息只填写一次，支持动态添加多个上课安排和周次选择。
- 所有保存操作通过 ViewModel 校验后写入 Repository。

验收：用户不编辑 JSON 也能完成一门课程的完整配置；同一门概率论可以保存周二 1–16 周和周五 1–18 周两条安排；切换语言或主页当前课表后数据不丢失；删除课表后可从回收站恢复；永久删除前不会静默破坏课程。

### 阶段 D：导入导出与质量收口

- JSON 导入预览、错误提示和事务提交。
- JSON 导出当前选中的课表。
- 每日 WorkManager 批量清理回收站到期课表，以及恢复和永久删除的确认流程。
- 明确不实现旧 Vue JSON 兼容导入。
- 补充测试数据：多课表切换、回收站恢复、到期清理、重复课程、单双周、跨午休、自定义时间、空教师/地点、超长课程名和窄屏布局。

验收：导出的文件可在另一台设备导入并得到等价课表；错误文件不会改变现有数据；已删除课表在 `purgeAt` 前可恢复；构建、单元测试和 UI 测试通过。

## 9. 暂定决策与待确认项

### 已暂定

- Android 原生实现，不复用 Vue 代码。
- `timetable` 是可命名、可切换的顶层课表；主页当前 ID 存在 DataStore。
- Room 保存结构化课表数据，DataStore 保存设备级偏好和语言选择。
- 界面文案使用 Android string resources，首期同时提供中文和英文；用户输入的课表名、课程名、地点和备注不自动翻译。
- 一门逻辑课程可包含多个 `course_meeting`，课程名只需输入一次。
- 每个上课安排独立保存星期、节次/时间、周次、地点、教师和备注。
- 周次使用关联表，不用不可查询的逗号字符串或单双周特判字段。
- 课表删除采用回收站：设置 `deletedAt/purgeAt`，保留天数通过 `recycleBinRetentionDays` 配置，到期后再级联清理。
- 首期保持 Java + XML，不在课程表功能中混入语言迁移。
- 首期不兼容导入旧 Vue JSON，只实现新的版本化 JSON DTO。

### 已确认的实现决策

1. 课表删除使用回收站，支持恢复和永久删除；保留天数可设置，计划默认 30 天、范围 1–365 天。
2. 首期同时提供简体中文和英文资源，并支持跟随系统。
3. 不实现旧 Vue JSON 的兼容导入。

### 仍需在实现前确认

1. 是否接受“Room + DataStore、首期 Java + XML”的原生技术路线。
2. 回收站到期清理采用一个每天运行一次的 WorkManager 周期任务，批量执行 `purgeAt <= now` 的课表清理；不使用 AlarmManager 精确闹钟，也不为每个课表创建独立任务。
