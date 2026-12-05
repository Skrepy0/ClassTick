# ClassTick 设置界面设计

## 目标

为 Android 原生应用提供符合 Material 3 习惯的设置入口：设置首页负责分组导航和当前值摘要，具体配置进入二级页面。页面保持 Java/XML，不引入新的导航框架或视觉装饰体系。

## 信息架构

```text
设置首页
├── 通用
│   └── 语言与外观
├── 课表
│   ├── 课表管理
│   └── 课表周期与节次
├── 数据
│   └── 数据管理
└── 关于
    └── 应用信息
```

首页使用全宽列表行、分组标题和细分隔线。每行包含标题、当前值摘要和右侧进入 affordance；简单二元选项可直接使用开关。首页不使用大面积卡片、渐变、插画或宣传性统计。

## 第一阶段范围

- `SettingsActivity`：设置首页和统一返回入口。
- `AppearanceSettingsActivity`：语言选择、主题模式和课程卡片密度的单选项；语言使用 AppCompat 应用语言 API。
- `TimetableManagementActivity`：课表管理入口骨架，展示当前活动课表和创建/切换入口。
- `ScheduleStructureActivity`：周期与节次入口骨架，展示当前开始日期、总周数和节次数量。
- `DataManagementActivity`：导入、导出、回收站入口骨架；危险操作不放在首页。
- `AboutActivity`：应用名、版本和本地实现说明。

具体编辑、导入导出和回收站操作沿用 `docs/course-schedule-data-plan.md`，未实现的操作必须显示明确的不可用状态，不伪装成已完成。

## 交互约束

- 所有可点击行最小高度 56dp；图标或无文字按钮必须有 content description。
- 返回优先使用系统返回和顶部返回按钮，不增加自定义手势。
- 语言切换后由 AppCompat 重建 Activity；DataStore 保存 `SYSTEM`、`ZH_CN` 或 `EN`。
- 危险操作放在数据管理二级页底部，并使用二次确认。
- 中英文文案均使用 Android string resources，长文案不得依赖固定宽度。

## 暂不实现

本设计不在第一阶段实现完整课表编辑器、节次编辑器、JSON 导入导出或回收站事务；这些功能继续遵循主数据计划，先以可识别的二级页结构承载后续实现。
