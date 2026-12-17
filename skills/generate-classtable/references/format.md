# ClassTick schema v2 格式参考

本参考随技能分发，完整定义本技能支持的 ClassTick schema v2 格式，核对日期为 2026-12-17。生成课表只需本参考和用户提供的信息，无需 ClassTick 源码、示例工程或开发环境。

生成自包含 v2；不输出历史 v1 或 VuePress 兼容格式，不需要用户手动选择已有预设。数据库主键/外键由应用导入时创建。

## 根对象与课表

| 路径 | 类型与要求 |
| --- | --- |
| `schemaVersion` | 整数 `2` |
| `timetable` | 一个对象，不是数组 |
| `timetable.name` | 必填非空字符串，去除首尾空白后不超过 80 个 Java UTF-16 单元 |
| `timetable.startDate` | 必填真实日期 `YYYY-MM-DD`，第一教学周的周一 |
| `timetable.totalWeeks` | 必填整数 `1..52` |
| `timetable.preset` | 必填对象，见下一节 |
| `timetable.courses` | 必填数组；只有用户明确要空课表时才使用 `[]` |
| `timetable.description` | 可选字符串/null |
| `timetable.weekStartDay` | 可选整数 `1..7`，仅影响周视图；应用省略时缺省为 `1`，不改变 startDate 必须是周一的要求 |
| `timetable.accentColor`、`timetable.iconKey` | 可选字符串/null；不知道合法图标键时省略，不猜键名 |

## 内嵌作息

| `timetable.preset` 内字段 | 类型与要求 |
| --- | --- |
| `name` | 必填非空字符串，不超过 120 个 UTF-16 单元 |
| `totalWeeks` | 必填整数，必须等于课表的 `totalWeeks` |
| `periods` | 必填非空数组，按 `number` 从 1 连续排列 |
| `periods[].number` | 整数，等于数组索引加 1，不能跳号 |
| `periods[].startTime`、`endTime` | 必填 `HH:mm`，00:00..23:59，结束严格晚于开始，同一天 |
| `periods[].label` | 导入器支持的可选字符串/null，导出器不输出此字段；无来源时省略 |

所有作息起止时间均须由用户提供或确认复用的真实作息提供；至少要覆盖所有被引用节次，并询问这是否是完整作息。不要为缺失的第 1 节填假时间，也不能把原“第 3 节”重新编号成第 1 节。

ClassTick 逐节校验时间范围，但不拒绝不同节次之间的时间倒序或重叠。生成前人工检查此类异常并向用户确认，不静默改写。

## 课程与上课安排

| `courses[]` 内字段 | 类型与要求 |
| --- | --- |
| `name` | 必填非空字符串，不超过 120 个 UTF-16 单元 |
| `color` | 必填 `#RRGGBB` 六位十六进制，不带透明度 |
| `credit` | 可选有限非负数/null；未知不等于 `0` |
| `category`、`defaultTeacher`、`defaultLocation`、`remarks` | 可选字符串/null |
| `meetings` | 必填非空数组；同一课程的每个不同安排各占一项 |

| `meetings[]` 内字段 | 类型与要求 |
| --- | --- |
| `dayOfWeek` | 必填整数 `1..7`，周一为 1，周日为 7 |
| `mode` | 必填 `"PERIODS"` 或 `"CLOCK_RANGE"` |
| `weeks` | 必填非空整数数组，范围 `1..totalWeeks`，无重复；生成时升序 |
| `startPeriod`、`endPeriod` | PERIODS 时必填，`1 <= startPeriod <= endPeriod <= periods.length` |
| `startTime`、`endTime` | CLOCK_RANGE 时必填，`HH:mm`，同一天结束晚于开始 |
| `teacher`、`location`、`remarks` | 可选字符串/null；安排层的教师和地点可覆盖课程默认值 |

按节次排课时，时钟字段省略/null；按时钟排课时，节次字段省略/null。只写 `weeks` 数组，不能用 `weekStart`、`weekEnd`、`oddWeeks` 等自定义字段。

单周 `1-8` 展开 `[1,3,5,7]`；双周 `3-8` 展开 `[4,6,8]`。这是确定性的格式转换，前提是范围已经确认。同一课程不同安排可以各自有不同 `weeks`。

按日历日期给出的补课：先确认应落入哪一教学周/星期，以及原安排是否取消。不要直接按自然周推算或重排。

## 完整形状示例

**以下全部为虚构的格式示例，不是用户数据，不得复制其中的日期、时间、周数或课程来填缺项。**

```json
{
  "schemaVersion": 2,
  "timetable": {
    "name": "格式示例",
    "startDate": "2026-09-07",
    "totalWeeks": 4,
    "preset": {
      "name": "示例作息",
      "totalWeeks": 4,
      "periods": [
        {"number": 1, "startTime": "08:00", "endTime": "08:45"},
        {"number": 2, "startTime": "08:55", "endTime": "09:40"}
      ]
    },
    "courses": [
      {
        "name": "示例课程",
        "color": "#345678",
        "meetings": [
          {
            "dayOfWeek": 1,
            "mode": "PERIODS",
            "startPeriod": 1,
            "endPeriod": 2,
            "weeks": [1, 3]
          },
          {
            "dayOfWeek": 5,
            "mode": "CLOCK_RANGE",
            "startTime": "14:00",
            "endTime": "15:30",
            "weeks": [2, 4]
          }
        ]
      }
    ]
  }
}
```

## 校验边界

附带 Python 校验器只读文件、不补值，采用保守的生成规范：比 Android 导入器更严格地拒绝未知键、重复 JSON 键、布尔值冒充整数、数字字符串、混用两种时段字段、非有限数及非标准大小写 mode。它不是所有历史导出文件的兼容性检测器。

它不判断来源是否真实、OCR 是否准确、用户是否确认、课程是否遗漏或撞课。上述问题由执行技能的助手对照原始资料检查，不能把脚本通过当成事实已证实。
