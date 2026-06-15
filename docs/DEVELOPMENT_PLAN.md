# DEVELOPMENT_PLAN.md

本文件是「小V学习任务官」Android Java Demo 的开发实施计划。

`CLAUDE.md` 负责规定 AI 写代码时必须遵守的架构规则、线程规则、分层规则和禁止事项。
本文件负责规定实际开发顺序：**现在做什么、交付哪些文件、明确不做什么、怎么验收、下一步做什么**。

开发时必须同时遵守：

```text
1. CLAUDE.md
2. DEVELOPMENT_PLAN.md
```

当两者有冲突时，以 `CLAUDE.md` 为准，并优先修改本计划中的实现步骤。

---

## 一、开发策略

本项目采用 **垂直切片开发**，不采用“先写完所有 model，再写完所有 DAO，再写完所有 UI”的横向铺层方式。

目标是尽早得到一个能运行、能点击、能验证的 Demo，然后逐步扩展能力。

整体里程碑如下：

```text
里程碑 0：项目骨架能跑起来
里程碑 1：任务列表页显示 Mock 数据
里程碑 2：任务列表接通 SQLite，实现最小 CRUD
里程碑 3：输入 → 识别 → 确认 → 生成学习行动卡
里程碑 4：提醒调度打通，保存/删除/取消联动 Alarm
里程碑 5：小V问答 + Mine页 + Demo收尾
```

每个里程碑完成后，都必须能运行 App 并进行人工验收。

禁止一次性生成完整项目。
禁止跳过当前里程碑直接实现后续功能。
禁止为了“省事”绕过 `ViewModel → Repository → DAO/Service` 分层。

### 为什么里程碑 0-2 暂不涉及 AI/OCR/ASR

里程碑 0-2 刻意不涉及 AI、OCR、ASR、大模型相关代码。
原因是：先用最简单的业务，也就是“任务列表 CRUD”，把：

```text
UI → ViewModel → Repository → DAO → SQLite
```

这条基础架构链路完整跑通并验证。

这条链路是后续所有功能的地基，包括 AI 识别、提醒调度、小V问答。
AI 能力相关的 `NoticeAnalyzer`、`AskVService` 从里程碑 3 开始接入。这样做可以先排除架构风险，再接入业务复杂度。

---

# 里程碑 0：项目骨架能跑起来

**状态：已完成**

## 目标

创建 Android Java 项目基础骨架，App 可以启动，能看到主页面和底部导航。

这是整个项目的空壳版本，不接数据库、不接 Repository、不接 AI、不接提醒。

## 前置条件

无。

## 本里程碑交付文件

```text
settings.gradle
build.gradle
app/build.gradle
app/src/main/AndroidManifest.xml

app/src/main/java/com/example/xiaovtask/app/XiaoVApplication.java
app/src/main/java/com/example/xiaovtask/ui/main/MainActivity.java

app/src/main/java/com/example/xiaovtask/ui/home/HomeFragment.java
app/src/main/java/com/example/xiaovtask/ui/task/TaskFragment.java
app/src/main/java/com/example/xiaovtask/ui/ask/AskVFragment.java
app/src/main/java/com/example/xiaovtask/ui/mine/MineFragment.java

app/src/main/res/layout/activity_main.xml
app/src/main/res/layout/fragment_home.xml
app/src/main/res/layout/fragment_task.xml
app/src/main/res/layout/fragment_ask_v.xml
app/src/main/res/layout/fragment_mine.xml

app/src/main/res/menu/menu_bottom_nav.xml
app/src/main/res/values/strings.xml
```

## 本里程碑暂不做

```text
不创建数据库
不创建 DAO
不创建 Repository
不创建 ViewModel
不创建 AI / OCR / ASR / Reminder 接口
不实现真实业务逻辑
```

## 给 AI 的分步指令

### 指令 0.1：创建项目基础配置

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑0 - 指令0.1：项目基础配置】。

要求：
1. 使用 Java；
2. Minimum SDK 为 API 24；
3. 使用 Groovy DSL；
4. 创建 XiaoVApplication；
5. AndroidManifest 注册 Application；
6. 不创建数据库、Repository、ViewModel、Service。
```

### 指令 0.2：创建 MainActivity 和底部导航

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑0 - 指令0.2：MainActivity 和底部导航】。

要求：
1. 实现 MainActivity；
2. 实现底部导航；
3. 创建 HomeFragment、TaskFragment、AskVFragment、MineFragment 四个占位页面；
4. 每个 Fragment 只显示一个简单标题；
5. MainActivity 只负责导航；
6. MainActivity 不写任何业务逻辑；
7. 用户可见文案放 strings.xml。
```

## 验收步骤

1. 执行：

```bash
./gradlew assembleDebug
```

预期：编译成功，无 Java 编译错误。

2. 在模拟器或真机运行 App。

预期：

```text
App 能启动
底部导航可见
点击首页/任务/小V/我的，页面能切换
每个页面显示对应占位标题
```

## 完成后得到什么

一个可启动的 Android App 空壳，后续所有功能都在这个骨架上逐步扩展。

---

# 里程碑 1：任务列表页显示 Mock 数据

**状态：已完成**

## 目标

让任务页先显示一组写死的学习行动卡 Mock 数据，验证：

```text
TaskFragment → TaskViewModel → TaskRepository(Mock内存数据) → LiveData/AppResult → RecyclerView
```

这一步仍然不接 SQLite。

## 前置条件

里程碑 0 已完成，App 能启动并切换到任务页。

## 本里程碑交付文件

```text
common/AppResult.java
common/AppCallback.java

constant/TaskStatus.java
constant/AppConstants.java

model/LearningActionCard.java

repository/TaskRepository.java

di/ServiceLocator.java

ui/task/TaskViewModel.java
ui/task/TaskFragment.java
ui/task/TaskAdapter.java

res/layout/item_learning_card.xml
res/layout/fragment_task.xml
res/values/strings.xml
```

## 本里程碑暂不做

```text
不创建 SQLiteOpenHelper
不创建 DAO
不持久化数据
不创建 SubTask / Reminder
不实现输入识别流程
不实现删除真实数据
不实现 Alarm 提醒
```

## 本里程碑功能范围

`TaskRepository` 暂时只维护内存中的 Mock 列表。

必须提供最终形态的方法签名：

```java
void getAllTasks(AppCallback<List<LearningActionCard>> callback);
```

这个签名是最终签名。
里程碑 2 切换到 SQLite 时，**不得修改此方法签名**，只能修改方法内部实现：从“立即回调内存 Mock 列表”变为“通过 `diskIO` 查询 SQLite 后回调”。

返回语义：

```text
有 Mock 数据 → AppResult.success(list)
无 Mock 数据 → AppResult.empty(message)
异常 → AppResult.error(message, throwable)
```

## 给 AI 的分步指令

### 指令 1.1：实现基础结果类和任务模型

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑1 - 指令1.1：基础结果类和任务模型】。

涉及文件：
1. common/AppResult.java
2. common/AppCallback.java
3. constant/TaskStatus.java
4. constant/AppConstants.java
5. model/LearningActionCard.java

要求：
1. AppResult 必须包含 SUCCESS / ERROR / LOADING / EMPTY；
2. LearningActionCard 只需要满足任务列表展示所需字段；
3. 不实现数据库；
4. 不实现 DAO；
5. 不实现 UI。
```

### 指令 1.2：实现 Mock 版 TaskRepository 和 ServiceLocator

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑1 - 指令1.2：Mock版TaskRepository和ServiceLocator】。

要求：
1. TaskRepository 暂时使用内存 Mock 数据；
2. getAllTasks 必须使用最终签名：void getAllTasks(AppCallback<List<LearningActionCard>> callback);
3. public 方法必须是 AppCallback 异步签名；
4. ServiceLocator 只缓存 Application Context；
5. 不创建 DBHelper；
6. 不创建 DAO；
7. 不使用 Activity Context。
```

### 指令 1.3：实现任务列表 UI

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑1 - 指令1.3：任务列表UI】。

要求：
1. 实现 TaskViewModel、TaskFragment、TaskAdapter 和对应布局；
2. TaskFragment 观察 TaskViewModel 的 LiveData<AppResult<List<LearningActionCard>>>;
3. SUCCESS 显示 RecyclerView；
4. EMPTY 显示空状态文案；
5. ERROR 显示错误文案；
6. UI 层禁止判断 list.isEmpty()；
7. 用户可见文案放 strings.xml。
```

## 验收步骤

1. 执行：

```bash
./gradlew assembleDebug
```

预期：编译成功。

2. 打开 App，进入任务页。

预期：

```text
任务页显示 Mock 学习行动卡列表
列表项至少显示标题、截止时间、状态
```

3. 临时把 Mock 数据改为空列表，重新运行。

预期：

```text
任务页显示 EMPTY 空状态文案
不是崩溃
不是空白页
```

## 完成后得到什么

一个能展示任务列表的可运行 App。
虽然数据还没有持久化，但：

```text
UI → ViewModel → Repository → AppResult
```

这条链路已经跑通，并且 `TaskRepository.getAllTasks` 的最终接口形态已经锁定。

---

# 里程碑 2：任务列表接通 SQLite，实现最小 CRUD

**状态：已完成**

## 目标

把任务列表从 Mock 内存数据改为 SQLite 数据。

本里程碑只实现最小 CRUD：

```text
查询任务列表
插入一条测试任务
删除一条任务
```

用于验证：

```text
TaskFragment → TaskViewModel → TaskRepository → TaskDao → SQLite
```

## 前置条件

里程碑 1 已完成，任务列表能显示 Mock 数据。

## 本里程碑交付文件

```text
data/local/DBHelper.java
data/local/TaskDao.java

repository/TaskRepository.java
di/ServiceLocator.java

ui/task/TaskViewModel.java
ui/task/TaskFragment.java
ui/task/TaskAdapter.java

res/layout/fragment_task.xml
res/values/strings.xml
```

## 本里程碑暂不做

```text
不创建 sub_task 表
不创建 reminder 表
不实现提醒调度
不实现输入识别流程
不实现任务详情页
不实现小V问答
```

## 数据库范围

本里程碑只创建 `learning_card` 表。

建议字段：

```text
id INTEGER PRIMARY KEY AUTOINCREMENT
title TEXT NOT NULL
subject TEXT
deadline_time INTEGER
status TEXT NOT NULL
created_at INTEGER NOT NULL
updated_at INTEGER NOT NULL
```

## DAO 方法范围

`TaskDao` 只提供：

```java
long insertCard(SQLiteDatabase db, LearningActionCard card);
List<LearningActionCard> queryAllCards(SQLiteDatabase db);
int deleteCardById(SQLiteDatabase db, long cardId);
```

DAO 方法同步执行，不切线程，不返回 `AppResult`。

## Repository 方法范围

`TaskRepository` 在里程碑 1 的基础上继续保持：

```java
void getAllTasks(AppCallback<List<LearningActionCard>> callback);
```

并新增：

```java
void saveLearningCard(
        LearningActionCard card,
        AppCallback<LearningActionCard> callback
);

void deleteLearningCard(
        long cardId,
        AppCallback<Boolean> callback
);
```

本里程碑的 `saveLearningCard` 和 `deleteLearningCard` 暂不涉及提醒，因此不调用 `ReminderScheduler`。

## 给 AI 的分步指令

### 指令 2.1：实现 DBHelper 和 TaskDao

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑2 - 指令2.1：DBHelper 和 TaskDao】。

要求：
1. 只创建 learning_card 表；
2. TaskDao 只实现 insertCard、queryAllCards、deleteCardById；
3. DAO 不切线程；
4. DAO 不返回 AppResult；
5. DAO 不持有 Context；
6. 不实现 sub_task/reminder 表。
```

### 指令 2.2：改造 TaskRepository 接 SQLite

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑2 - 指令2.2：TaskRepository接SQLite】。

要求：
1. getAllTasks 方法签名保持里程碑1不变；
2. 所有 SQLite 操作必须在 AppExecutors.diskIO；
3. getAllTasks 空列表返回 AppResult.empty；
4. saveLearningCard 成功返回 AppResult.success；
5. deleteLearningCard 成功返回 AppResult.success；
6. 捕获异常并返回 AppResult.error；
7. 本阶段不调用 ReminderScheduler。
```

### 指令 2.3：任务页添加临时新增/删除验证入口

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑2 - 指令2.3：任务页SQLite验证入口】。

要求：
1. 任务页进入时自动加载数据库列表；
2. 添加一个临时按钮或 FloatingActionButton；
3. 点击后插入一条写死测试任务；
4. 列表自动刷新；
5. 支持点击或长按删除一条任务；
6. 删除后列表自动刷新；
7. UI 层禁止判断 list.isEmpty()。
```

## 验收步骤

1. 执行：

```bash
./gradlew assembleDebug
```

预期：编译成功。

2. 首次打开 App，进入任务页。

预期：

```text
数据库为空，显示 EMPTY 空状态文案
```

3. 点击临时新增按钮。

预期：

```text
列表出现一条测试任务
```

4. 关闭 App 后重新打开。

预期：

```text
刚才新增的任务仍然存在
说明数据来自 SQLite，而不是内存 Mock
```

5. 删除该任务。

预期：

```text
任务从列表消失
如果没有其他任务，页面回到 EMPTY 空状态
```

## 完成后得到什么

一个已经接通真实 SQLite 的任务列表。
此时项目的基础架构链路已经被实际验证：

```text
UI → ViewModel → Repository → DAO → SQLite
```

---

# 里程碑 3：输入 → 识别 → 确认 → 生成学习行动卡

**状态：已完成**

## 目标

打通 Demo 的核心业务闭环前半段：

```text
输入通知文本
→ Mock AI 识别字段
→ 确认页展示并允许修改
→ 保存为学习行动卡
→ 写入 learning_card / sub_task / reminder
→ 返回任务页可见
```

本里程碑使用 `MockReminderScheduler`，不接真实 `AlarmManager`。

## 前置条件

里程碑 2 已完成，任务列表已接通 SQLite。

## 本里程碑交付文件

```text
model/RecognitionResult.java
model/SubTask.java
model/Reminder.java
model/NoticeSource.java
model/SaveCardResult.java
model/AvailabilityResult.java
model/ScheduleResult.java

data/local/SubTaskDao.java
data/local/ReminderDao.java
data/local/DBHelper.java

service/ai/NoticeAnalyzer.java
service/ai/MockNoticeAnalyzer.java

service/reminder/ReminderScheduler.java
service/reminder/MockReminderScheduler.java

repository/TaskRepository.java
repository/NoticeRepository.java

ui/input/InputFragment.java
ui/input/InputViewModel.java

ui/confirm/ConfirmFragment.java
ui/confirm/ConfirmViewModel.java

res/layout/fragment_input.xml
res/layout/fragment_confirm.xml
res/values/strings.xml
```

## 本里程碑暂不做

```text
不接真实 OCR
不接真实 ASR
不接真实大模型
不接真实 AlarmManager
不实现真实系统通知
不实现系统日历
不实现任务详情复杂编辑
不实现删除任务的完整提醒联动
不实现取消任务的完整提醒联动
```

## 重要边界说明

本里程碑只升级 `saveLearningCard` 的完整保存编排。

也就是说：

```text
saveLearningCard：升级为 learning_card/sub_task/reminder 事务写入 + MockReminderScheduler 调度
deleteLearningCard：保持里程碑2的简单版本，不做提醒联动
cancelLearningCard：本里程碑不实现
```

完整的删除/取消任务提醒联动将在里程碑 4 **首次实现**。

## 数据库新增范围

在 `DBHelper` 中新增：

```text
sub_task 表
reminder 表
```

`reminder` 表必须包含：

```text
external_event_id TEXT
external_source TEXT
```

## Service 范围

新增 `NoticeAnalyzer`：

```java
void analyzeNotice(
        String rawText,
        AppCallback<RecognitionResult> callback
);
```

新增 `ReminderScheduler`：

```java
void checkAvailability(AppCallback<AvailabilityResult> callback);

void scheduleReminder(
        Reminder reminder,
        AppCallback<ScheduleResult> callback
);

void cancelReminder(
        long reminderId,
        AppCallback<Boolean> callback
);

void cancelReminders(
        List<Reminder> reminders,
        AppCallback<Boolean> callback
);
```

本里程碑使用 `MockReminderScheduler`：

```text
checkAvailability 永远 AVAILABLE
scheduleReminder 返回 success=true，externalEventId 可为 null
cancelReminder / cancelReminders 返回 true
```

## Repository 范围

`TaskRepository.saveLearningCard` 从里程碑 2 的简单插入升级为：

```text
diskIO 事务写 learning_card / sub_task / reminder
事务失败 → ERROR
事务成功 → 后台线程调用 MockReminderScheduler.checkAvailability
AVAILABLE → scheduleReminder
最终 → SUCCESS(SaveCardResult)
```

即使 Mock 调度失败，也必须返回：

```text
SUCCESS(SaveCardResult{cardId, reminderScheduled=false, message=...})
```

不能返回整体 ERROR。

## 给 AI 的分步指令

### 指令 3.1：补齐核心业务模型

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑3 - 指令3.1：核心业务模型】。

涉及文件：
RecognitionResult
SubTask
Reminder
NoticeSource
SaveCardResult
AvailabilityResult
ScheduleResult

要求：
1. Reminder 必须包含 externalEventId 和 externalSource；
2. SaveCardResult 必须能表达 reminderScheduled、needPermission、permissionToRequest、message；
3. 模型不持有 Context；
4. 模型不访问数据库。
```

### 指令 3.2：新增 sub_task/reminder 表和 DAO

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑3 - 指令3.2：SubTaskDao 和 ReminderDao】。

要求：
1. 修改 DBHelper，新增 sub_task 表；
2. 修改 DBHelper，新增 reminder 表；
3. reminder 表包含 external_event_id 和 external_source；
4. 新增 SubTaskDao；
5. 新增 ReminderDao；
6. DAO 方法同步执行；
7. DAO 不切线程；
8. DAO 不返回 AppResult；
9. 不实现真实 Alarm。
```

### 指令 3.3：实现 NoticeAnalyzer 和 MockReminderScheduler

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑3 - 指令3.3：NoticeAnalyzer 和 MockReminderScheduler】。

要求：
1. 所有接口使用 AppCallback 异步签名；
2. MockNoticeAnalyzer 根据输入文本返回固定 RecognitionResult；
3. MockReminderScheduler 不调用 AlarmManager；
4. checkAvailability 永远返回 AVAILABLE；
5. scheduleReminder 返回成功结果；
6. 不实现 AlarmReminderScheduler。
```

### 指令 3.4：改造 TaskRepository 保存流程

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑3 - 指令3.4：TaskRepository保存学习行动卡】。

要求：
1. 只升级 saveLearningCard；
2. 使用事务写入 learning_card、sub_task、reminder；
3. 事务失败返回 ERROR；
4. 事务成功后在后台线程调用 ReminderScheduler.checkAvailability 和 scheduleReminder；
5. 调度失败时整体仍返回 SUCCESS(SaveCardResult)；
6. 不允许因为调度失败返回整体 ERROR；
7. 不在主线程访问数据库；
8. 不在主线程调用 Scheduler；
9. deleteLearningCard 保持里程碑2简单版本；
10. 不实现 cancelLearningCard。
```

### 指令 3.5：实现输入页和确认页

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑3 - 指令3.5：输入页和确认页】。

要求：
1. InputFragment 输入原始通知文本；
2. 点击识别后调用 NoticeRepository/NoticeAnalyzer；
3. ConfirmFragment 展示 RecognitionResult；
4. 用户可以修改标题、科目、截止时间、提醒时间；
5. 点击确认后调用 TaskRepository.saveLearningCard；
6. 保存成功返回任务页并刷新列表；
7. 用户可见文案放 strings.xml。
```

## 验收步骤

1. 执行：

```bash
./gradlew assembleDebug
```

预期：编译成功。

2. 打开 App，进入输入页。

输入：

```text
明天下午5点前完成数学练习册第3页，记得提前提醒。
```

点击识别。

预期：

```text
进入确认页
确认页显示标题、科目、截止时间、提醒时间等字段
```

3. 在确认页修改标题后点击保存。

预期：

```text
返回任务页
任务列表出现刚保存的学习行动卡
```

4. 关闭 App 后重新打开。

预期：

```text
刚保存的学习行动卡仍然存在
```

5. 人为让 MockReminderScheduler 返回失败。

预期：

```text
任务仍然保存成功
UI 仍然刷新/跳转
额外显示“提醒设置失败”类提示
不是整体 ERROR
```

## 完成后得到什么

Demo 的核心创建闭环已经跑通：

```text
输入 → Mock AI识别 → 确认 → 保存 → SQLite → 任务列表显示
```

同时，`ReminderScheduler` 接口已经以 Mock 实现验证了异步编排结构。
里程碑 4 切换为真实 `AlarmReminderScheduler` 时，`saveLearningCard` 理论上不应再改动。

---

# 里程碑 4：提醒调度打通，保存/删除/取消联动 Alarm

**状态：已完成**

## 目标

把里程碑 3 的 `MockReminderScheduler` 替换为真实 `AlarmManager` 版本，并打通：

```text
保存任务 → 注册提醒
删除任务 → 删除数据库记录 → 取消提醒
取消任务 → 更新状态为 CANCELED → 取消提醒
Alarm 触发 → ReminderReceiver 查询 reminder → 发通知
```

这是最容易出现状态不一致 bug 的里程碑，必须单独完成和验收。

## 前置条件

里程碑 3 已完成，创建任务闭环可运行。

## 本里程碑交付文件

```text
service/reminder/AlarmReminderScheduler.java
receiver/ReminderReceiver.java

util/NotificationUtil.java
util/PermissionUtil.java

repository/TaskRepository.java
repository/ReminderRepository.java

data/local/ReminderDao.java

ui/task/TaskViewModel.java
ui/task/TaskFragment.java
ui/task/TaskAdapter.java

AndroidManifest.xml
res/values/strings.xml
```

## 本里程碑暂不做

```text
不接系统日历
不做双向同步
不做复杂重复提醒
不做云同步
不做登录
```

## 重要架构验证点

里程碑 4 将 `ServiceLocator.provideReminderScheduler()` 从 `MockReminderScheduler` 切换为 `AlarmReminderScheduler`。

如果里程碑 3 的接口设计正确，那么：

```text
saveLearningCard 不应该因为切换 Scheduler 实现而修改方法签名
saveLearningCard 不应该因为切换 Scheduler 实现而修改 UI / ViewModel 调用方式
理想情况下，saveLearningCard 的业务编排代码不需要改动，或者只做极少量适配
```

这本身就是对 `ReminderScheduler` 接口可替换性的验收。

## 功能范围

### AlarmReminderScheduler

必须实现：

```java
void checkAvailability(AppCallback<AvailabilityResult> callback);

void scheduleReminder(
        Reminder reminder,
        AppCallback<ScheduleResult> callback
);

void cancelReminder(
        long reminderId,
        AppCallback<Boolean> callback
);

void cancelReminders(
        List<Reminder> reminders,
        AppCallback<Boolean> callback
);
```

要求：

```text
PendingIntent requestCode 必须使用 Reminder.id
不能使用 cardId
取消不存在的 PendingIntent 视为成功
checkAvailability 覆盖 SCHEDULE_EXACT_ALARM 等前置条件
```

### ReminderReceiver

要求：

```text
onReceive 不同步访问数据库
onReceive 不直接更新 UI
通过 ReminderRepository.getReminderById 异步查询
查询成功后调用 NotificationUtil.showTaskReminder
```

### 删除流程

本里程碑**首次实现** `TaskRepository.deleteLearningCard` 的完整提醒联动编排：

```text
diskIO 查询关联 reminders
diskIO 事务删除 sub_task / reminder / learning_card
事务失败 → ERROR，终止
事务成功 → 后台线程 cancelReminders
取消成功或失败 → SUCCESS(DeleteCardResult)
```

数据库成功但取消提醒失败时，整体仍然是：

```text
SUCCESS(DeleteCardResult)
```

不是 `ERROR`。

### 取消流程

本里程碑**首次实现** `TaskRepository.cancelLearningCard`：

```text
diskIO 查询关联 reminders
diskIO 事务更新 learning_card.status = CANCELED
事务失败 → ERROR，终止
事务成功 → 后台线程 cancelReminders
取消成功或失败 → SUCCESS(DeleteCardResult 或专用 CancelCardResult)
```

如果暂不新增 `CancelCardResult`，可以复用 `DeleteCardResult` 表达提醒取消结果，但 UI 文案必须区分“删除”和“取消”。

## 给 AI 的分步指令

### 指令 4.1：实现 NotificationUtil 和权限工具

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑4 - 指令4.1：NotificationUtil 和 PermissionUtil】。

要求：
1. NotificationUtil.showTaskReminder 只负责创建通知渠道和发通知；
2. NotificationUtil 内部不得访问数据库、文件、网络；
3. NotificationManager.notify() 属于 CLAUDE.md 允许的轻量例外；
4. PermissionUtil 只做权限状态判断，不发起运行时权限请求；
5. 运行时权限请求只能由 UI 层处理。
```

### 指令 4.2：实现 AlarmReminderScheduler

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑4 - 指令4.2：AlarmReminderScheduler】。

要求：
1. 使用 Reminder.id 作为 PendingIntent requestCode；
2. scheduleReminder 注册 Alarm；
3. cancelReminder/cancelReminders 取消 Alarm；
4. 取消目标不存在视为成功；
5. checkAvailability 检查精确闹钟等前置条件；
6. 所有 public 方法保持 AppCallback 异步签名；
7. 不在主线程发起 AlarmManager 调用；
8. 不修改 TaskRepository.saveLearningCard 的方法签名。
```

### 指令 4.3：实现 ReminderRepository 和 ReminderReceiver

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑4 - 指令4.3：ReminderRepository 和 ReminderReceiver】。

要求：
1. ReminderRepository public 方法使用 AppCallback；
2. 不允许 public Sync/InternalSync 方法；
3. ReminderReceiver.onReceive 不同步访问数据库；
4. ReminderReceiver 通过 ReminderRepository 异步查询 Reminder；
5. 查询成功后调用 NotificationUtil.showTaskReminder；
6. AndroidManifest 注册 receiver。
```

### 指令 4.4：首次实现删除/取消任务的完整提醒联动

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑4 - 指令4.4：删除/取消任务联动取消提醒】。

要求：
1. 首次实现 TaskRepository.deleteLearningCard 的完整异步编排；
2. 首次实现 TaskRepository.cancelLearningCard；
3. 删除前先查询关联 reminders；
4. 删除流程：事务删除 sub_task、reminder、learning_card；
5. 取消流程：事务更新 learning_card.status = CANCELED；
6. 事务成功后后台调用 ReminderScheduler.cancelReminders；
7. cancelReminders 成功或失败都返回 SUCCESS；
8. 数据库失败才返回 ERROR；
9. 不在主线程访问数据库；
10. 不在主线程调用 AlarmManager 类系统服务。
```

### 指令 4.5：增加取消任务的 UI 入口

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑4 - 指令4.5：取消任务UI入口】。

要求：
1. 修改 TaskViewModel，增加 cancelTask 方法；
2. 修改 TaskFragment 或 TaskAdapter，增加“取消任务”的交互入口；
3. 交互入口可以是按钮、长按菜单或滑动菜单；
4. 点击取消后调用 TaskViewModel.cancelTask；
5. 成功后刷新列表或更新该项状态；
6. 如果提醒取消失败但数据库状态已更新，UI 仍按成功处理，并额外 Toast 提示；
7. 用户可见文案放 strings.xml。
```

## 验收步骤

1. 执行：

```bash
./gradlew assembleDebug
```

预期：编译成功。

2. 创建一个提醒时间为 1 分钟后的任务。

预期：

```text
任务保存成功
任务出现在列表中
到时间后收到系统通知
```

3. 创建一个提醒时间为 1 分钟后的任务，然后立刻删除。

预期：

```text
任务从列表消失
到时间后不再收到通知
```

4. 创建一个提醒时间为 1 分钟后的任务，然后点击“取消任务”。

预期：

```text
任务状态变为 CANCELED，或从 TODO/DOING 列表中移除
到时间后不再收到通知
```

5. 人为让 cancelReminders 返回失败。

预期：

```text
删除任务时：
任务仍然从数据库和 UI 中删除
UI 额外提示“任务已删除，但提醒取消失败”
整体不是 ERROR

取消任务时：
任务状态仍然更新为 CANCELED
UI 额外提示“任务已取消，但提醒取消失败”
整体不是 ERROR
```

6. 切换 `ServiceLocator.provideReminderScheduler()` 的具体实现：

```text
MockReminderScheduler → AlarmReminderScheduler
```

预期：

```text
TaskRepository.saveLearningCard 的 public 方法签名不变
InputFragment / ConfirmFragment / ConfirmViewModel 不需要改调用方式
保存任务流程仍然可运行
```

## 完成后得到什么

任务创建、提醒注册、提醒触发、删除取消提醒、取消任务取消提醒的完整闭环已经打通。

---

# 里程碑 5：小V问答 + Mine页 + Demo收尾

**状态：已完成**

## 目标

完成 Demo 的辅助功能和最终可演示状态。

包括：

```text
小V问答
Mine页
权限状态展示
空状态/错误状态/加载状态统一
UI 文案整理
Demo 缺陷修复
```

## 前置条件

里程碑 4 已完成，提醒闭环可运行。

## 本里程碑交付文件

```text
service/ask/AskVService.java
service/ask/LocalAskVService.java

ui/ask/AskVViewModel.java
ui/ask/AskVFragment.java

ui/mine/MineViewModel.java
ui/mine/MineFragment.java

res/layout/fragment_ask_v.xml
res/layout/fragment_mine.xml
res/values/strings.xml

必要时修改：
di/ServiceLocator.java
util/PermissionUtil.java
ui/home/HomeFragment.java
ui/task/TaskFragment.java
```

## 本里程碑暂不做

```text
不接真实大模型
不接登录系统
不接云同步
不做复杂统计报表
不做系统日历双向同步
```

## 小V问答范围

`AskVService`：

```java
void ask(
        String question,
        AppCallback<String> callback
);
```

`LocalAskVService` 使用本地规则返回 Mock 回答。

示例：

```text
用户问：“我今天要做什么？”
返回：“你今天有 2 个待完成任务，建议先完成截止时间更近的数学练习。”
```

Demo 阶段可以简单实现，不要求真正理解上下文。

## Mine页范围

Mine 页展示：

```text
项目名称
当前版本
Demo说明
通知权限状态
精确闹钟权限状态
当前使用 Mock AI / Mock OCR / Mock ASR 的说明
```

## 给 AI 的分步指令

### 指令 5.1：实现 AskVService 和 LocalAskVService

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑5 - 指令5.1：AskVService 和 LocalAskVService】。

要求：
1. AskVService 使用 AppCallback 异步签名；
2. LocalAskVService 不联网；
3. 根据用户输入返回简单 Mock 回答；
4. 不访问数据库；
5. 不持有 Activity Context。
```

### 指令 5.2：实现 AskV 页面

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑5 - 指令5.2：AskV 页面】。

要求：
1. 用户输入问题；
2. 点击发送后调用 AskVService；
3. 显示回答；
4. 显示 loading/error 状态；
5. 用户可见文案放 strings.xml。
```

### 指令 5.3：实现 Mine 页面

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑5 - 指令5.3：Mine 页面】。

要求：
1. 展示项目名称、版本、Demo说明；
2. 展示通知权限/精确闹钟权限状态；
3. 权限状态只检查，不发起权限请求；
4. 用户可见文案放 strings.xml。
```

### 指令 5.4：Demo 收尾检查和 UI 状态统一

**完成状态：已完成**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【里程碑5 - 指令5.4：Demo 收尾】。

要求：
1. 检查所有页面 LOADING / SUCCESS / EMPTY / ERROR 状态；
2. 检查 UI 层没有 list.isEmpty() 决定空状态；
3. 检查用户可见文案是否放入 strings.xml；
4. 检查 MainActivity 没有业务逻辑；
5. 修复明显崩溃和状态错乱问题；
6. 不新增计划外大功能。
```

## 验收步骤

1. 执行：

```bash
./gradlew assembleDebug
```

预期：编译成功。

2. 打开小V页面，输入：

```text
我今天要做什么？
```

预期：

```text
页面显示一条 Mock 回答
```

3. 打开 Mine 页面。

预期：

```text
显示项目名称、版本、Demo说明、权限状态
```

4. 走完整 Demo 流程：

```text
输入通知文本
→ Mock识别
→ 确认字段
→ 保存任务
→ 任务列表出现
→ 到时间收到提醒
→ 取消任务后提醒不再触发
→ 删除任务后提醒不再触发
→ 小V问答可用
```

## 完成后得到什么

一个可以完整演示的 Demo MVP。

---

# 最终总验收清单

Demo 完成后，必须逐项检查。

## 编译与运行

```text
./gradlew assembleDebug 成功
App 能在模拟器或真机启动
底部导航可正常切换
```

## 架构检查

```text
Activity/Fragment 不直接访问数据库
Activity/Fragment 不直接调用 AlarmManager
Activity/Fragment 不 new DAO / Repository / Scheduler
ViewModel 不持有 Activity / Fragment / View
Repository 不返回 LiveData
Repository public 方法全部为 AppCallback 异步签名
不存在 public XxxSync / XxxInternalSync 方法
DAO 不切线程，不返回 AppResult
ServiceLocator 只缓存 Application Context
```

## 线程检查

```text
主线程不访问 SQLite
主线程不调用 AlarmManager / CalendarProvider
SQLite 写操作走 diskIO 单线程
UI 更新发生在主线程
BroadcastReceiver.onReceive 不同步查数据库
```

## 数据一致性检查

```text
空列表返回 EMPTY，不是 ERROR
数据库异常返回 ERROR，不是 EMPTY
保存任务：数据库成功但提醒失败时，整体仍 SUCCESS
删除任务：数据库成功但取消提醒失败时，整体仍 SUCCESS
取消任务：数据库成功但取消提醒失败时，整体仍 SUCCESS
删除任务后没有孤儿 sub_task
删除任务后没有孤儿 reminder
删除任务后不会继续触发 Alarm
取消任务后不会继续触发 Alarm
```

## 提醒检查

```text
Reminder.id 用作 PendingIntent requestCode
不使用 cardId 作为 PendingIntent requestCode
checkAvailability 方法存在
AlarmReminderScheduler.checkAvailability 会检查精确闹钟等前置条件
NotificationUtil 不访问数据库/文件/网络
ReminderReceiver 通过 Repository 异步查询 Reminder
```

### 可选进阶检查：权限拒绝路径

在支持精确闹钟权限管理的设备上，手动关闭精确闹钟权限后保存任务。

预期：

```text
任务数据库保存成功
SaveCardResult.needPermission = true
UI 显示权限引导文案
页面不崩溃
整体不是 ERROR
任务仍出现在列表中
```

这项不是每次开发都必须执行，但比赛/演示前建议至少用真机验证一次。

## UI 检查

```text
LOADING 有加载状态
SUCCESS 有正常展示或跳转
EMPTY 有空状态文案
ERROR 有错误提示
UI 层不通过 list.isEmpty() 决定空状态
用户可见文案放 strings.xml
MainActivity 不堆业务逻辑
```

---

# 推荐给 AI 的使用方式

每次只让 AI 完成一个小任务。

推荐指令模板：

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。

现在只实现【里程碑X - 指令X.X】。

要求：
1. 先说明本次涉及哪些文件；
2. 不实现未要求的后续功能；
3. 不跳步；
4. 不改变既有包结构；
5. 如果我的要求违反 CLAUDE.md，请先说明原因并给出合规实现方案；
6. 代码必须包含 package、必要 import，并能在 Android Studio 编译。
```

示例：

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。

现在只实现【里程碑2 - 指令2.1：DBHelper 和 TaskDao】。

要求：
1. 只创建 learning_card 表；
2. TaskDao 只提供 insertCard、queryAllCards、deleteCardById；
3. 不创建 sub_task/reminder；
4. 不实现 Repository；
5. 不实现 UI；
6. 代码必须能编译。
```

---

# 开发优先级

优先级从高到低：

```text
1. 架构正确
2. 数据一致
3. 线程安全
4. 能逐步运行验收
5. Demo 主流程完整
6. UI 美观
```

Demo 可以界面简单，但不能牺牲架构正确性。

---

# 当前 Demo MVP 范围

必须完成：

```text
项目骨架
底部导航
任务列表
SQLite 持久化
文本输入
Mock AI 字段抽取
确认页
保存学习行动卡
子任务和提醒入库
Alarm 提醒调度
删除任务联动取消提醒
取消任务联动取消提醒
ReminderReceiver 发通知
小V Mock 问答
Mine页说明和权限状态
```

暂不完成：

```text
真实 OCR
真实 ASR
真实大模型
真实学习平台接入
登录系统
云同步
复杂统计报表
系统日历双向同步
```

---

# 最终交付物

项目根目录应包含：

```text
CLAUDE.md
DEVELOPMENT_PLAN.md
```

其中：

```text
CLAUDE.md = 代码生成规则和红线
DEVELOPMENT_PLAN.md = 可执行开发计划和验收步骤
```

开发时先读 `CLAUDE.md`，再按 `DEVELOPMENT_PLAN.md` 的里程碑顺序逐步实现。
