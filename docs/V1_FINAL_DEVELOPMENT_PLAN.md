# 小V主动学习规划 v1：最终实施计划

> 本文是创新功能的唯一执行依据。它以现有 MVP（录入、列表、提醒、小V问答）为基础，将产品升级为能够识别风险、协助规划、记录行动并进行回顾的学习伙伴。
>
> 代码实现仍须先遵守 `CLAUDE.md`；如本文与其冲突，以 `CLAUDE.md` 为准，并更新本文。

## 1. 版本目标与边界

v1 要完成的主动闭环：

```text
录入任务 → 识别风险/DDL 密度 → 推荐下一步
→ 用户确认执行计划 → 专注并记录进度
→ 小V低频介入 → 周报与逾期复盘
```

### 1.1 v1 必须交付

- DDL 风险雷达与首页“现在最该做什么”。
- 用户确认后生效的时间规划与真实时段冲突检测。
- 25 分钟专注与持久化专注记录。
- 基于任务事实的应用内小V关怀提示。
- 真实完成记录、专注时长驱动的周报与逾期复盘。

### 1.2 v1 明确不做

- 班级墙、排行榜、学习搭子、账号体系。
- 微信/QQ 监听、无障碍服务、学习平台抓取。
- 定位、勿扰模式联动、跨设备同步。
- 自动替用户移动任务、自动拆解任务。
- 对用户进行“焦虑/情绪”等心理状态判断。
- 依赖大模型才能工作的排程或周报能力。

上述能力涉及后端、隐私授权、平台合规或更复杂的产品决策，放入 v2 候选路线。

### 1.3 体验与数据原则

- 推荐必须可解释：展示风险原因和关联任务，不能只给结论。
- 计划、提醒和子任务变更必须由用户确认；系统不擅自改变任务。
- 数据库成功后，即使提醒设置失败，整体也必须返回 `SUCCESS`，并在复合结果中说明提醒失败。
- 已完成、取消、删除的任务不得继续产生主动提醒。
- 所有“学习时长”均来自 `FocusSession`，不得由任务数或估算时长伪造。
- 应用只能评估“任务压力等级”，不能声称识别了用户真实情绪。

## 2. 最终里程碑与发布顺序

| 里程碑 | 可独立验收的能力 | 依赖 | 估算 |
| --- | --- | --- | ---: |
| M6A | 风险雷达与首页下一步行动 | 现有任务、子任务、首页 | 1.5 人天 |
| M6B | 时间规划、真实冲突检测、计划提醒 | M6A | 2 人天 |
| M7 | 应用内情境化小V关怀 | M6A | 1.5 人天 |
| M8 | 专注计时与真实进度数据 | 现有任务状态 | 2 人天 |
| M9 | 周报与逾期复盘 | M8 | 1.5 人天 |
| M10 | 通知型关怀、频控与轻量成就 | M6B、M8、M9 | 1.5 人天 |
| 验收 | 迁移、线程、提醒和异常回归 | 全部 | 1.5 人天 |

本地规则版约 10–12 人天。远程 AI 规划、账号和社交能力不包含在此估算内。

## 3. 架构总则

### 3.1 计算与编排分离

- `TaskRiskCalculator`、`TaskPlanner`、`TimeSlotFinder`、`ConflictDetector`、`ReviewGenerator` 是纯计算能力：同步、无 Context、无 IO、无网络、无切线程。
- Repository 是数据编排入口：所有 public 方法使用 `AppCallback<T>`，内部在 `diskIO` 查询 SQLite，在后台发起任何系统服务调用，最终通过 `mainThread` 通知 UI。
- 对未来可能替换为远程 AI 的能力，定义异步 Service 接口；本地规则实现可在内部同步计算后回调。
- UI 仅渲染 `AppResult<T>`，不得查询数据库、执行规划计算或以 `isEmpty()` 判断空状态。

### 3.2 文案与模型

`PlannerSuggestion`、`TimeConflict`、`ProactivePrompt` 等模型保存类型、任务 ID、时间、数量、原因码等事实数据，不保存本地硬编码中文。

Fragment/ViewModel 根据 `strings.xml` 的格式化模板展示文案。用户输入的任务标题、课程名等动态数据可以作为模板参数。

### 3.3 Repository 边界

不在 `TaskRepository` 增加仅为规划服务的 `getTasksForPlanning()`。新增：

```text
PlanningRepository  —— 风险建议、规划预览、应用计划
FocusRepository     —— 专注会话的开始、结束、恢复查询
ReviewRepository    —— 周报聚合
```

它们均从 `ServiceLocator` 获取，DAO 仍只由 Repository 在 `diskIO` 调用。

## 4. M6A：风险雷达与首页下一步行动

### 4.1 目标

在不修改数据库的前提下，让首页从静态任务分组升级为“今天最值得行动的任务”。

当前 `latestStartTime` 是由 DDL 与提醒提前量计算得出，不能视为真实执行时段。因此 M6A 只做 DDL 风险和任务密度提示，不宣称检测到了时间重叠。

### 4.2 文件范围

新增：

```text
constant/RiskLevel.java
constant/RecommendationType.java
constant/ReasonCode.java
model/TaskRisk.java
model/PlanningAdvice.java
util/TaskRiskCalculator.java
service/planning/PlanningAdvisor.java
service/planning/RuleBasedPlanningAdvisor.java
repository/PlanningRepository.java
repository/SqlitePlanningRepository.java
```

修改：

```text
di/ServiceLocator.java
ui/home/HomeDashboardState.java
ui/home/HomeViewModel.java
ui/home/HomeFragment.java
res/layout/fragment_home.xml
res/values/strings.xml
```

### 4.3 规则

```text
已过 DDL 且仍 TODO/DOING                 +100
DDL 在 24 小时内                          +40
DDL 在 72 小时内                          +25
已超过最晚开始时间                        +25
未完成子任务比例较高                      最多 +15
识别结果 urgency=urgent                  +10
任务已处于 DOING                          -5

score >= 80 → CRITICAL
score >= 50 → HIGH
score >= 25 → ATTENTION
score < 25  → NORMAL
```

规则结果必须携带原因码，例如 `PAST_DEADLINE`、`DUE_WITHIN_24_HOURS`、`SUBTASKS_INCOMPLETE`。

### 4.4 UI 与验收

- 首页顶部显示一张主建议卡：任务标题、风险标签、原因、下一步动作。
- M6A 动作只包括“查看任务”“暂不处理”；“开始 25 分钟”和“安排时间”分别在 M8、M6B 落地。
- 无风险任务时展示正常空状态，不制造焦虑提示。
- 新建、完成、取消、删除任务后，建议必须重新计算。

验收：构造逾期、24 小时内、长期未动、全部完成四类任务，验证排序、原因和空状态。

## 5. M6B：时间规划、真实冲突检测与计划提醒

### 5.1 目标

在用户填写预计时长、确认计划时段后，才进行真实的时间重叠检测和空档推荐。

### 5.2 数据库 v9

在 `learning_card` 追加字段：

```sql
estimated_duration_minutes INTEGER
planned_start_time INTEGER
planned_end_time INTEGER
last_progress_at INTEGER
```

迁移规则：

- 历史任务保持 `NULL`，不编造预计时长或计划时段。
- `DBHelper.onUpgrade()` 仅增加 v8 → v9 的增量迁移。
- `LearningActionCard` 与 `TaskDao` 的读写同步更新。
- 新任务只有经用户确认后才写入计划字段。

### 5.3 文件范围

新增：

```text
model/PlanRequest.java
model/PlanPreview.java
model/TimeSlot.java
model/TimeConflict.java
model/ApplyPlanResult.java
util/TimeSlotFinder.java
util/ConflictDetector.java
service/planning/PlanManager.java
service/planning/LocalPlanManager.java
```

修改：

```text
data/local/DBHelper.java
data/local/TaskDao.java
model/LearningActionCard.java
repository/PlanningRepository.java
repository/SqlitePlanningRepository.java
ui/confirm/ConfirmViewModel.java
ui/confirm/ConfirmFragment.java
di/ServiceLocator.java
res/layout/fragment_confirm.xml
res/values/strings.xml
```

### 5.4 交互与规则

```text
确认页选择预计用时（30/60/90/120 分钟或自定义）
→ 用户选择首选时段，或请求推荐
→ Planner 仅比较已保存的 planned_start_time/planned_end_time
→ 返回建议时段、最多 3 个备选和真实重叠项
→ 用户接受/调整/跳过
→ applyPlan() 保存计划；可选设置计划开始提醒
```

空档搜索范围默认为 08:00–22:30，且不得超过 DDL。找不到连续时段时返回“时段紧张”原因码，可建议用户拆分任务，但不得自动拆分。

### 5.5 提醒一致性

`applyPlan()` 先在 `diskIO` 写入计划和提醒记录；数据库成功后，仍在后台发起：

```text
ReminderScheduler.checkAvailability()
→ ReminderScheduler.scheduleReminder()
→ 如成功，diskIO 回写 externalEventId
→ mainThread 回传 ApplyPlanResult
```

提醒失败时返回 `SUCCESS(ApplyPlanResult{planSaved=true, reminderScheduled=false})`。删除或取消卡片时，事务中删除计划提醒记录，随后在后台取消其 Alarm。

验收：验证无冲突、重叠冲突、无空档、跳过计划、拒绝通知权限、删除任务后提醒取消六条路径。

## 6. M7：应用内情境化小V关怀

### 6.1 目标

让小V在用户打开首页或小V页时，基于真实任务事实给出一条低频提示；首版不发系统通知。

### 6.2 模型与规则

新增：

```text
constant/TaskPressureLevel.java
model/ProactivePrompt.java
util/TaskPressureCalculator.java
service/ask/ProactiveMessageGenerator.java
service/ask/DefaultProactiveMessageGenerator.java
```

`TaskPressureLevel` 仅描述 `RELAXED/NORMAL/PRESSURED/OVERLOADED` 的任务负荷，不用于判断用户情绪。

触发优先级：

1. DDL 在 12 小时内且仍为 TODO。
2. 连续 48 小时无进展且 DDL 在 72 小时内。
3. 活跃任务至少 6 个，且至少 3 个在 48 小时内截止。
4. 当天完成至少 2 个任务后的鼓励。

### 6.3 展示与去重

- 首页只展示最高优先级的一条关怀卡。
- 点击后跳转小V页，携带任务 ID 和行动建议。
- 首版不把提示直接写入 `chat_message`，避免每次进入页面都产生重复聊天记录。
- 首版以“当前会话最多一条”为限；持久化去重和通知投递放到 M10。
- 语气适配只有在后端问答接口支持结构化 `TaskPressureLevel` 上下文后再接入，不能以本地拼接隐式提示词代替。

验收：临期未开始、长期无进展、高负荷、当天完成多个任务四种场景各只展示一条对应提示。

## 7. M8：专注计时与真实进度数据

### 7.1 数据库 v10

新增 `focus_session`：

```sql
id INTEGER PRIMARY KEY AUTOINCREMENT
card_id INTEGER NOT NULL
start_time INTEGER NOT NULL
end_time INTEGER
planned_minutes INTEGER NOT NULL
actual_minutes INTEGER NOT NULL DEFAULT 0
status TEXT NOT NULL
```

同时在 `learning_card` 增加：

```sql
completed_at INTEGER
```

`completed_at` 仅在任务进入 `DONE` 时写入，用于后续准确统计完成日期和按时率。

### 7.2 文件范围

新增：

```text
constant/FocusSessionStatus.java
model/FocusSession.java
data/local/FocusSessionDao.java
repository/FocusRepository.java
repository/SqliteFocusRepository.java
service/focus/FocusTimerManager.java
```

修改：

```text
data/local/DBHelper.java
data/local/TaskDao.java
repository/TaskRepository.java
repository/SqliteTaskRepository.java
ui/task/TaskViewModel.java
ui/task/TaskFragment.java
ui/task/TaskAdapter.java
di/ServiceLocator.java
res/layout/fragment_task.xml
res/values/strings.xml
```

### 7.3 实现约束

- 点击“开始 25 分钟”时，先通过 `FocusRepository` 创建 `FocusSession`；不能等倒计时结束才写库。
- `Handler` 只刷新前台 UI；真实耗时从 `start_time/end_time` 计算。
- App 重启时，Repository 查询未结束会话并根据时间戳恢复或标记为中断，不能假定后台计时服务一直存活。
- 专注完成或手动结束后更新 `actual_minutes`、`status` 和任务 `last_progress_at`。
- 删除任务的数据库事务必须显式删除其 FocusSession；不能依赖 SQLite 外键级联。

验收：开始、暂停/恢复、完成、取消、切后台、进程重启、删除关联任务均可正确恢复或落库。

## 8. M9：周报与逾期复盘

### 8.1 统计口径

- 本周完成数：`completed_at` 在本周范围内的任务数。
- 本周截止任务：DDL 在本周范围内且未取消的任务数。
- 按时完成率：本周截止任务中，`completed_at <= deadline` 的任务占比；未完成的本周截止任务计为未按时完成。
- 专注时长：本周结束的 `FocusSession.actual_minutes` 之和。
- 连续完成天数：按 `completed_at` 的自然日连续性计算。

### 8.2 文件范围

新增：

```text
model/ReviewStats.java
model/WeeklyReview.java
service/review/ReviewGenerator.java
service/review/DefaultReviewGenerator.java
repository/ReviewRepository.java
repository/SqliteReviewRepository.java
ui/review/WeeklyReviewDialog.java
```

修改：

```text
data/local/TaskDao.java
data/local/FocusSessionDao.java
ui/home/HomeDashboardState.java
ui/home/HomeViewModel.java
ui/home/HomeFragment.java
ui/task/TaskAdapter.java
ui/task/TaskFragment.java
ui/task/TaskViewModel.java
repository/TaskRepository.java
repository/SqliteTaskRepository.java
di/ServiceLocator.java
res/layout/fragment_home.xml
res/layout/dialog_weekly_review.xml
res/values/strings.xml
```

### 8.3 复盘

逾期 `ENDED` 任务显示“复盘”，已有记录则显示“查看复盘”。预设原因：时间不够、任务太难、忘记了、主动放弃、其他。结果写入已有 `clarification_notes`。

无 FocusSession 数据时，周报只显示任务统计，不能展示“0 小时学习”或估算学习时长。

验收：本周完成、逾期、无数据、连续完成和复盘保存/查看均有对应 UI 与数据结果。

## 9. M10：通知型关怀、频控与轻量成就

### 9.1 主动通知

在应用内关怀稳定后，才将部分提示扩展为系统通知。数据库 v11 新增 `proactive_nudge_log`：

```text
id, card_id, rule_key, scheduled_at, delivered_at, action_taken
```

去重与频控：

- 同一任务、同一规则、24 小时内最多一次。
- 全局每天最多两次。
- 默认 22:30–08:00 静默。
- 完成、取消、删除任务后，删除日志并后台取消关联提醒。

复用 `ReminderScheduler`，通过 `remind_type=RISK_NUDGE` 区分 DDL、计划开始和主动关怀提醒。`ReminderReceiver` 继续异步查询 Repository；所有 Scheduler 调用均从后台发起。

### 9.2 轻量成就

仅在 M8/M9 数据稳定后实现：首次完成任务、连续 3 天完成、累计专注 10 小时。

- 解锁记录使用 SQLite 的 `achievement_unlock` 表，或由历史数据派生；不使用可能与数据库脱节的 SharedPreferences。
- 成就检测是纯计算；Repository 负责异步聚合数据。
- 不做排行榜、等级竞争或社交分享。

## 10. 提交与验证策略

每个里程碑拆成独立 PR/提交，顺序固定：

```text
model/constant/纯计算工具
→ 可替换 Service 接口与本地实现
→ DBHelper 迁移与 DAO
→ Repository 异步编排
→ ServiceLocator
→ ViewModel
→ Fragment/Adapter/XML/strings
→ 单元测试、手工回归、assembleDebug
```

最低验证要求：

- `git diff --check` 通过。
- `./gradlew :app:assembleDebug` 通过。
- 纯计算规则覆盖阈值、空集合、跨天和逾期边界。
- SQLite 迁移测试覆盖 v8→v9、v9→v10、v10→v11。
- 删除/取消任务后无 `sub_task`、`reminder`、`focus_session`、`proactive_nudge_log` 孤儿记录。
- 权限拒绝、提醒失败、数据库错误分别有明确 UI 反馈，且不破坏已写入的数据。

## 11. v2 候选路线

```text
对话式任务拆解与子任务依赖图
用户可配置学习偏好与日程空档
系统日历双向关联
拍照识别题目数量与预计时长
匿名班级任务墙
学习平台与通知聚合
```

社交、通知监听与跨平台聚合开始前，必须先完成账号、授权撤回、隐私说明、后端数据隔离和平台合规设计。
