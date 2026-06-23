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

**状态：已完成**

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

> **归档说明**：本节保留为早期草案，不再作为执行依据。创新功能开发请以 [V1_FINAL_DEVELOPMENT_PLAN.md](V1_FINAL_DEVELOPMENT_PLAN.md) 为准；两者存在差异时，后者优先。

# 小V主动学习规划 v1（早期草案）

MVP 已完成，当前项目是一个"能录入、能提醒、能问答"的被动任务工具。
v1 的目标是完成一条可信的**主动闭环**：

```text
录入任务 → 判断风险/冲突 → 推荐下一步与可执行时间
→ 用户确认计划 → 开始专注/更新进度 → 小V低频介入 → 周报回顾
```

## v1 范围与边界

首版包含：

```text
1. DDL 风险雷达与"下一步行动"推荐
2. 可确认的时间规划与冲突检测
3. 25 分钟专注记录
4. 基于真实任务状态的小V主动关心
5. 基于真实完成/专注记录的周报
```

首版不做：

```text
班级墙、排行榜、学习搭子
微信/QQ 通知监听、无障碍服务
定位、勿扰模式联动
自动替用户改计划
"情绪识别"这类难解释、易误判能力
依赖大模型的排程决策
```

这些能力需要后端、账号、隐私授权或平台合规，放到 v2 以后更稳妥。

## v1 交付标准

```text
每条推荐都必须显示原因，例如"距离截止 18 小时，尚未开始，预计需 90 分钟"
用户必须确认后才写入计划或设置提醒
任务数据库写入成功后，即使提醒设置失败，也必须返回 SUCCESS 并提示
已完成、取消、删除的任务绝不能再收到主动提醒
主动通知有频率上限：默认同一任务每天最多一次，全天最多两次
周报只使用实际保存的完成记录与专注时长，不虚构学习数据
```

## v1 迭代计划

| 阶段 | 可交付能力 | 预计投入 |
|------|-----------|---------:|
| 0 | 规则、文案、验收用例冻结 | 0.5 人天 |
| 1 | 风险雷达与首页下一步行动 | 1.5 人天 |
| 2 | 时间规划、冲突检测、计划确认 | 2 人天 |
| 3 | 专注计时与真实进度数据 | 1.5 人天 |
| 4 | 小V低频主动关心 | 1.5 人天 |
| 5 | 周报与任务复盘 | 1 人天 |
| 6 | 回归测试、异常与提醒链路验证 | 1.5 人天 |

本地规则版约 9–10 人天；若同时接入后端 AI 规划接口，再增加约 2–3 人天。

## 每个迭代的工程顺序

每个能力都严格按项目规范执行：

```text
1. constant、model、纯计算工具类
2. 可替换 Service 接口
3. 本地规则/Mock 实现
4. SQLite 表与 DAO
5. Repository 异步编排
6. ServiceLocator 注册
7. ViewModel 的 LiveData<AppResult<T>> 转发
8. Fragment、Adapter、XML 和 strings.xml
9. 单元测试、手工回归、Debug 构建
```

线程与一致性重点：

```text
所有 Repository public 方法都使用 AppCallback，不暴露同步方法
SQLite 仅走 diskIO 单线程
提醒/日历等系统服务调用从后台 executor 发起
AppResult.EMPTY 与 ERROR 保持区分
所有"数据库 + 提醒"操作遵循"数据库成功即整体成功"的复合结果语义
```

---

# 阶段 0：冻结产品规则

**状态：未开始**

## 目标

先确定默认规则，避免开发中反复摇摆。

## 冻结规则清单

### 预计时长

```text
默认选项：30 / 60 / 90 / 120 分钟
支持自定义输入
存储字段：learning_card.estimated_duration_minutes（整数，分钟）
```

### 可规划时段

```text
默认：08:00–22:30
后续由用户设置（v1 暂不提供设置入口，硬编码默认值）
不在可规划时段内的时间不推荐为计划执行时间
```

### 风险等级

```text
NORMAL    — DDL > 72小时，或任务已完成/取消/删除
ATTENTION — 24小时 < DDL ≤ 72小时，或已超过最晚开始时间
HIGH      — DDL ≤ 24小时，且未完成
CRITICAL  — 已过 DDL，且状态仍为 TODO/DOING
```

### 首版行为边界

```text
不自动拆解任务
不自动移动任务
不自动修改用户输入的截止时间
只给出建议，用户必须确认后才执行
用户可选择"开始 25 分钟""调整计划""暂不处理"
用户可关闭主动提醒，并设置免打扰时间（v1 硬编码 22:30–08:00）
```

### 文案规范

```text
所有用户可见文案放 strings.xml
风险原因以结构化原因码（如 RISK_PAST_DDL、RISK_OVER_START_TIME）保存或计算
禁止在 Repository 中散落中文提示
推荐文案模板使用字符串占位符，如 "距离截止 %1$s，%2$s，预计需 %3$d 分钟"
```

### 验收用例（冻结后不可随意修改）

```text
用例1：DDL 已过 1 小时，状态 TODO → 风险 CRITICAL，推荐"立即开始"
用例2：DDL 在 20 小时后，无子任务，状态 TODO → 风险 HIGH，推荐"安排时间"
用例3：DDL 在 50 小时后，已超过最晚开始时间 → 风险 ATTENTION，推荐"安排时间"
用例4：DDL 在 100 小时后，状态 TODO → 风险 NORMAL，不推荐
用例5：任务已完成 → 风险 NORMAL，不推荐
用例6：任务已取消 → 风险 NORMAL，不推荐
用例7：任务已删除 → 不出现在推荐中
```

## 本阶段交付

```text
docs/V1_RULES.md —— 冻结的产品规则文档（可从本节内容提取）
res/values/strings.xml —— 预留推荐文案占位
constant/RiskLevel.java —— 风险等级枚举
constant/RecommendationType.java —— 建议动作枚举
constant/ReasonCode.java —— 结构化原因码常量
```

## 验收步骤

```text
1. RiskLevel、RecommendationType、ReasonCode 编译通过
2. strings.xml 中包含所有推荐文案模板
3. 7 条验收用例全部有对应的预期文案
4. 无硬编码中文散落在 Java 文件中
```

---

# 阶段 1：DDL 风险雷达与首页下一步行动

**状态：未开始**

## 目标

让首页从"任务列表"变成"今天最该做什么"。

现有的 `LearningActionCard` 已有 `latestStartTime`、`deadline`、`urgency` 和子任务，可先不改数据库。

## 前置条件

阶段 0 已完成，规则和文案已冻结。

## 本阶段交付文件

```text
新增：
model/TaskRisk.java                           -- 任务风险评估结果
model/PlanningAdvice.java                     -- 首页规划建议（主推荐 + 风险列表）
util/TaskRiskCalculator.java                  -- 风险评分计算（纯计算，同步）
service/planning/PlanningAdvisor.java         -- 规划建议接口（异步）
service/planning/RuleBasedPlanningAdvisor.java -- 本地规则实现

修改：
ui/home/HomeDashboardState.java               —— 增加 PlanningAdvice 字段
ui/home/HomeViewModel.java                    —— 增加规划建议 LiveData
ui/home/HomeFragment.java                     —— 顶部增加"小V建议"卡片
ui/home/HomeBindingHelper.java                —— 建议卡片绑定（如有）
repository/TaskRepository.java                —— 增加 getPlanningAdvice 方法
di/ServiceLocator.java                        —— 注册 PlanningAdvisor
res/layout/fragment_home.xml                  —— 增加建议卡片区域
res/layout/item_task_risk.xml                 —— 风险任务列表项
res/values/strings.xml                        —— 建议相关文案
```

## 核心设计

### TaskRiskCalculator（纯计算，同步签名）

```java
/**
 * 任务风险评分计算器。
 * 纯计算类，不访问数据库/网络/系统服务，保持同步签名。
 * Repository 在 diskIO 回调中调用。
 */
public class TaskRiskCalculator {

    /**
     * 计算单个任务的风险评分和等级。
     * @param task 任务
     * @param now 当前时间戳
     * @return 风险评估结果
     */
    public TaskRisk calculate(LearningActionCard task, long now);
}
```

### 评分规则

```text
基础分：0

已过 DDL 且状态 TODO/DOING：+100 → CRITICAL
24 小时内截止：+40
72 小时内截止：+25
已超过最晚开始时间：+25
子任务未完成比例 > 50%：+15（按比例线性，最高 15）
AI 已识别为 urgent：+10
已进入 DOING 状态：-5（正在做，风险略降）

等级映射：
  score >= 80  → CRITICAL
  score >= 50  → HIGH
  score >= 25  → ATTENTION
  score < 25   → NORMAL
```

### TaskRisk 模型

```java
public class TaskRisk {
    private final LearningActionCard task;
    private final int score;
    private final RiskLevel level;
    private final List<ReasonCode> reasons;   // 结构化原因码
    private final RecommendationType recommendation;
    private final String reasonSummary;       // 拼接后的用户可读原因
}
```

### PlanningAdvice 模型

```java
public class PlanningAdvice {
    private final TaskRisk primaryRecommendation;  // 首页主推荐（风险最高的）
    private final List<TaskRisk> riskTasks;         // 所有非 NORMAL 的任务
    private final long generatedAt;
}
```

### PlanningAdvisor 接口

```java
/**
 * 规划建议服务。
 * 异步签名，未来可替换为远程 AI 实现。
 */
public interface PlanningAdvisor {
    void generateAdvice(
            List<LearningActionCard> tasks,
            AppCallback<PlanningAdvice> callback
    );
}
```

> 设计说明：`TaskRiskCalculator` 是纯计算类（比较时间戳、计算比例），保持同步签名（符合 CLAUDE.md 1.6.3）。`PlanningAdvisor` 是可替换接口，异步签名，内部调用 `TaskRiskCalculator`，未来可替换为远程 AI 实现。

### 首页改造

```text
HomeDashboardState 新增字段：
  - PlanningAdvice advice
  - boolean hasAdvice

HomeViewModel 新增：
  - LiveData<AppResult<PlanningAdvice>> adviceData

HomeFragment 改造：
  - 顶部增加"小V建议"卡片区域
  - 有建议时显示：主推荐任务标题 + 风险等级 + 原因 + 按钮
  - 按钮："开始 25 分钟" / "安排时间" / "暂不处理"（阶段3才实现"开始"，阶段1只展示）
  - 无建议时显示："当前没有紧急任务 👍"
  - EMPTY 状态不显示推荐区域
```

### Repository 方法

```java
// TaskRepository
void getPlanningAdvice(AppCallback<PlanningAdvice> callback);
```

内部实现：

```text
diskIO: 查询所有活跃任务（TODO/DOING）
diskIO 结果回调（仍在后台线程）:
  → 调用 TaskRiskCalculator.calculate() 逐个评分
  → 过滤掉 NORMAL 等级
  → 按分数降序排序
  → 取最高分作为 primaryRecommendation
  → 构建 PlanningAdvice
mainThread → SUCCESS(advice) 或 EMPTY("无紧急任务")
```

## 给 AI 的分步指令

### 指令 1.1：实现风险评分计算

**完成状态：未开始**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【阶段1 - 指令1.1：TaskRiskCalculator】。

涉及文件：
1. model/TaskRisk.java
2. model/PlanningAdvice.java
3. util/TaskRiskCalculator.java

要求：
1. TaskRiskCalculator 是纯计算类，同步签名；
2. calculate() 按评分规则计算单个任务的风险；
3. 返回 TaskRisk 包含 score、level、reasons、recommendation；
4. reasons 使用 ReasonCode 常量，不硬编码中文；
5. reasonSummary 使用 strings.xml 模板拼接（需传入 Context 或 Resources）；
6. 不访问数据库；
7. 不访问网络；
8. 不持有 Context。
```

### 指令 1.2：实现 PlanningAdvisor 和 Repository 集成

**完成状态：未开始**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【阶段1 - 指令1.2：PlanningAdvisor 和 Repository 集成】。

涉及文件：
1. service/planning/PlanningAdvisor.java（接口）
2. service/planning/RuleBasedPlanningAdvisor.java（实现）
3. repository/TaskRepository.java —— 增加 getPlanningAdvice
4. di/ServiceLocator.java —— 注册 PlanningAdvisor

要求：
1. PlanningAdvisor 异步签名（AppCallback）；
2. RuleBasedPlanningAdvisor 内部调用 TaskRiskCalculator；
3. getPlanningAdvice 在 diskIO 查询任务，回调中调用 Advisor；
4. 结果通过 mainThread 回传给 ViewModel；
5. 空结果返回 EMPTY；
6. 不在主线程执行计算。
```

### 指令 1.3：首页展示建议卡片

**完成状态：未开始**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【阶段1 - 指令1.3：首页建议卡片 UI】。

涉及文件：
1. ui/home/HomeDashboardState.java —— 增加 PlanningAdvice 字段
2. ui/home/HomeViewModel.java —— 增加 adviceData
3. ui/home/HomeFragment.java —— 展示建议卡片
4. res/layout/fragment_home.xml —— 建议卡片区域
5. res/layout/item_task_risk.xml —— 风险任务列表项
6. res/values/strings.xml —— 建议文案

要求：
1. 建议卡片显示在首页顶部，优先级高于现有分组；
2. 有建议时：显示主推荐任务标题 + 风险等级标签 + 原因 + 按钮；
3. 按钮阶段1只展示"暂不处理"（点击后隐藏卡片），其他按钮禁用；
4. 无建议时显示"当前没有紧急任务 👍"；
5. EMPTY 状态不显示推荐区域；
6. UI 禁止自行判断 isEmpty；
7. 用户可见文案放 strings.xml。
```

## 验收步骤

1. 创建一个 DDL 已过 1 小时、状态 TODO 的任务，打开首页。

预期：

```text
首页顶部出现建议卡片
显示"数学作业"（任务标题）+ "临期"标签
显示"已超过截止时间 1 小时，尚未开始"
按钮"暂不处理"可点击
```

2. 创建一个 DDL 在 100 小时后、状态 TODO 的任务。

预期：

```text
首页不显示建议卡片
显示"当前没有紧急任务 👍"
```

3. 将临期任务标记为完成。

预期：

```text
建议卡片消失或更新为下一个风险任务
```

4. 创建 3 个不同风险等级的任务。

预期：

```text
建议卡片显示风险最高的那个
风险最高的排在第一位
```

## 完成后得到什么

首页从"任务列表"升级为"今天最该做什么"，用户打开 App 第一眼就能看到最紧急的任务和原因。

---

# 阶段 2：时间规划与冲突检测

**状态：未开始**

## 目标

用户保存任务后，得到一个可执行但不强制的时间安排。

## 前置条件

阶段 1 已完成，风险雷达可正常运行。

## 数据库升级

升级为 v9，在 `learning_card` 中增加：

```sql
ALTER TABLE learning_card ADD COLUMN estimated_duration_minutes INTEGER;
ALTER TABLE learning_card ADD COLUMN planned_start_time INTEGER;
ALTER TABLE learning_card ADD COLUMN planned_end_time INTEGER;
ALTER TABLE learning_card ADD COLUMN last_progress_at INTEGER;
```

迁移要求：

```text
旧任务的计划时间保持 null，不伪造数据
onUpgrade() 按版本增量执行（v8 → v9）
同步更新 TaskDao、LearningActionCard 的读写逻辑
新字段的写入仍只能由 Repository 在 diskIO 中完成
```

## 本阶段交付文件

```text
新增：
model/PlanRequest.java                        -- 规划请求（任务ID + 期望时段 + 预计时长）
model/PlanPreview.java                        -- 规划预览（建议时段 + 冲突列表）
model/TimeSlot.java                           -- 时间段（start + end）
model/TimeConflict.java                       -- 冲突描述
model/ApplyPlanResult.java                    -- 应用结果（复合对象）
service/planning/TimeSlotFinder.java          -- 空闲时段查找（纯计算，同步）
service/planning/ConflictDetector.java        -- 冲突检测（纯计算，同步）
service/planning/PlanManager.java             -- 规划管理接口（异步）
service/planning/LocalPlanManager.java        -- 本地实现

修改：
data/local/DBHelper.java                      —— v8→v9 迁移
data/local/TaskDao.java                       —— 增加计划字段读写
model/LearningActionCard.java                 —— 增加计划字段
ui/confirm/ConfirmFragment.java               —— 增加"预计用时"选择和规划预览
ui/confirm/ConfirmViewModel.java              —— 增加 previewPlan / applyPlan
repository/TaskRepository.java                —— 增加 previewPlan / applyPlan
di/ServiceLocator.java                        —— 注册 PlanManager
res/layout/fragment_confirm.xml               —— 增加规划预览区域
res/values/strings.xml                        —— 规划相关文案
```

## 核心设计

### 交互流程

```text
1. 识别确认页增加"预计用时"选择（30/60/90/120分钟 + 自定义）
2. 用户点保存前，调用 previewPlan() 获取建议时段和冲突
3. 有冲突时明确指出冲突任务与重叠时段
4. 用户可接受建议 / 换一个时段 / 跳过计划
5. 用户确认后才执行 applyPlan()
```

### PlanRequest 模型

```java
public class PlanRequest {
    private final long cardId;                    // 待规划任务ID（已保存后）
    private final int estimatedDurationMinutes;   // 预计用时
    private final Long preferredStartTime;        // 用户首选开始时间，可为null
    private final Long preferredEndTime;          // 用户首选结束时间，可为null
}
```

### PlanPreview 模型

```java
public class PlanPreview {
    private final TimeSlot suggestedSlot;          // 建议时段
    private final List<TimeSlot> alternatives;     // 备选时段（最多3个）
    private final List<TimeConflict> conflicts;    // 与建议时段的冲突
    private final boolean hasConflict;             // 是否有冲突
    private final String summary;                  // 可读摘要，如"建议今晚 20:00-21:30"
}
```

### TimeSlot 模型

```java
public class TimeSlot {
    private final long startMillis;
    private final long endMillis;
    private final String displayLabel;  // "今晚 20:00-21:30"
}
```

### TimeConflict 模型

```java
public class TimeConflict {
    private final LearningActionCard conflictingTask;
    private final TimeSlot conflictingSlot;
    private final String message;  // "与「数学作业」的时间重叠（20:00-21:00）"
}
```

### ApplyPlanResult 模型

```java
public class ApplyPlanResult {
    private final boolean planSaved;          // 计划是否写入成功
    private final boolean reminderScheduled;  // 提醒是否设置成功
    private final String message;             // 提示文案
    // 符合 CLAUDE.md 复合结果语义：
    // planSaved=true, reminderScheduled=false → SUCCESS，提示"计划已保存，提醒设置失败"
}
```

### TimeSlotFinder（纯计算，同步签名）

```java
/**
 * 空闲时段查找器。
 * 在可规划时段内，寻找与已有计划不冲突的时间段。
 * 纯计算类，不访问数据库/网络/系统服务。
 */
public class TimeSlotFinder {

    /**
     * 寻找空闲时段。
     * @param durationMinutes 需要的时长
     * @param deadlineMillis DDL 时间戳
     * @param occupiedSlots 已有的计划时段（按开始时间排序）
     * @param planningWindowStart 可规划时段开始（如今天 08:00）
     * @param planningWindowEnd 可规划时段结束（如今天 22:30）
     * @param maxResults 最多返回几个备选
     * @return 按优先级排序的空闲时段列表
     */
    public List<TimeSlot> findAvailableSlots(
            int durationMinutes,
            long deadlineMillis,
            List<TimeSlot> occupiedSlots,
            long planningWindowStart,
            long planningWindowEnd,
            int maxResults
    );
}
```

### ConflictDetector（纯计算，同步签名）

```java
/**
 * 冲突检测器。
 * 检查新计划时段与已有计划是否重叠。
 * 纯计算类。
 */
public class ConflictDetector {

    /**
     * 检测冲突。
     * @param proposedSlot 提议的时段
     * @param existingSlots 已有的计划时段
     * @return 冲突列表，空列表表示无冲突
     */
    public List<TimeConflict> detect(
            TimeSlot proposedSlot,
            List<TimeSlot> existingSlots
    );
}
```

### PlanManager 接口

```java
/**
 * 规划管理服务。
 * 异步签名，未来可替换为远程 AI 实现。
 */
public interface PlanManager {

    /**
     * 预览规划方案（不写入数据库）。
     */
    void previewPlan(PlanRequest request, AppCallback<PlanPreview> callback);

    /**
     * 应用规划方案（写入数据库 + 设置提醒）。
     */
    void applyPlan(PlanRequest request, AppCallback<ApplyPlanResult> callback);
}
```

### 排程规则

```text
1. 优先使用用户选择的时间（preferredStartTime/preferredEndTime）
2. 若未选择，向 DDL 前倒推预计时长，寻找最近空闲时段
3. 仅比较已有 planned_start_time/planned_end_time 的活跃任务
4. 可规划时段：默认 08:00–22:30
5. 找不到完整时段时，给出"拆分为两段"建议，不自动拆分
6. 不假设上课、睡眠等日程，后续再由用户偏好或日历同步补足
```

### Repository 方法

```java
// TaskRepository
void previewPlan(PlanRequest request, AppCallback<PlanPreview> callback);
void applyPlan(PlanRequest request, AppCallback<ApplyPlanResult> callback);
```

applyPlan 内部实现：

```text
diskIO: 开启事务
  → UPDATE learning_card SET planned_start_time=?, planned_end_time=?, estimated_duration_minutes=? WHERE id=?
  → 如需提醒：INSERT INTO reminder (card_id, title, remind_time, remind_type) VALUES (?, ?, ?, 'PLAN_START')
  → 提交事务
事务失败 → mainThread → ERROR
事务成功 → 后台线程:
  → checkAvailability()
    AVAILABLE → scheduleReminder(reminder)
      → 成功: diskIO 回写 externalEventId
      → 失败: 记录日志
    PERMISSION_DENIED/FEATURE_UNAVAILABLE: 记录日志
  → mainThread → SUCCESS(ApplyPlanResult{planSaved=true, reminderScheduled=?})
```

### 删除/取消任务时的计划清理

```text
删除任务时：planned_start_time/planned_end_time 随 learning_card 一起删除，关联 reminder 一并取消
取消任务时：planned_start_time/planned_end_time 保留但任务不再出现在活跃列表中
```

## 给 AI 的分步指令

### 指令 2.1：数据库升级和模型更新

**完成状态：未开始**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【阶段2 - 指令2.1：数据库v9升级和模型更新】。

涉及文件：
1. data/local/DBHelper.java —— v8→v9 迁移
2. model/LearningActionCard.java —— 增加4个新字段
3. data/local/TaskDao.java —— 增加新字段的读写

要求：
1. onUpgrade 从 v8 到 v9，ALTER TABLE 增加4列
2. 旧数据的新列保持 null
3. LearningActionCard 增加 estimatedDurationMinutes、plannedStartTime、plannedEndTime、lastProgressAt
4. TaskDao 的 insert 和 query 方法同步更新
5. 不修改现有字段的读写逻辑
6. 不修改 Repository 方法签名
```

### 指令 2.2：实现时间规划引擎

**完成状态：未开始**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【阶段2 - 指令2.2：时间规划引擎】。

涉及文件：
1. model/PlanRequest.java
2. model/PlanPreview.java
3. model/TimeSlot.java
4. model/TimeConflict.java
5. model/ApplyPlanResult.java
6. service/planning/TimeSlotFinder.java
7. service/planning/ConflictDetector.java

要求：
1. TimeSlotFinder 和 ConflictDetector 纯计算类，同步签名
2. TimeSlotFinder 按排程规则寻找空闲时段
3. ConflictDetector 检查时段重叠
4. 不访问数据库
5. 不访问网络
6. 不持有 Context
```

### 指令 2.3：实现 PlanManager 和 Repository 集成

**完成状态：未开始**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【阶段2 - 指令2.3：PlanManager 和 Repository 集成】。

涉及文件：
1. service/planning/PlanManager.java（接口）
2. service/planning/LocalPlanManager.java（实现）
3. repository/TaskRepository.java —— 增加 previewPlan / applyPlan
4. di/ServiceLocator.java —— 注册 PlanManager

要求：
1. PlanManager 异步签名
2. LocalPlanManager 内部调用 TimeSlotFinder 和 ConflictDetector
3. previewPlan 不写入数据库
4. applyPlan 走事务 + 提醒的标准流程
5. applyPlan 遵循 CLAUDE.md 复合结果语义
6. 不在主线程访问数据库
7. 不在主线程调用 Scheduler
```

### 指令 2.4：确认页增加规划预览

**完成状态：未开始**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【阶段2 - 指令2.4：确认页规划预览 UI】。

涉及文件：
1. ui/confirm/ConfirmFragment.java —— 增加预计用时选择和规划预览
2. ui/confirm/ConfirmViewModel.java —— 增加 previewPlan / applyPlan
3. res/layout/fragment_confirm.xml —— 规划预览区域
4. res/values/strings.xml —— 规划相关文案

要求：
1. 确认页增加"预计用时"选择器（30/60/90/120分钟）
2. 用户点击"保存"前先调用 previewPlan
3. 有冲突时显示冲突详情，用户可选择"接受建议""换时段""跳过计划"
4. 用户确认后才调用 applyPlan
5. applyPlan 成功后跳转到任务列表
6. 提醒设置失败时 Toast 提示但不阻断跳转
7. 用户可见文案放 strings.xml
```

## 验收步骤

1. 创建一个任务，预计用时 60 分钟，DDL 在明天。

预期：

```text
确认页显示"预计用时 60 分钟"选择器
点击"保存"后显示规划预览
建议时段在今天可规划时段内
无冲突时显示"建议今晚 20:00-21:00"
```

2. 在已有计划任务的时间段内创建新任务。

预期：

```text
规划预览显示冲突
"与「数学作业」的时间重叠（20:00-21:00）"
提供备选时段
```

3. 选择"跳过计划"后保存。

预期：

```text
任务保存成功，planned_start_time 为 null
不在首页推荐中出现时间冲突提示
```

4. 选择"接受建议"后保存。

预期：

```text
任务保存成功，planned_start_time 和 planned_end_time 已写入
到计划开始时间前收到提醒
删除任务后提醒不再触发
```

## 完成后得到什么

用户保存任务时得到可执行的时间安排，冲突一目了然，计划可确认、可跳过。

---

# 阶段 3：专注计时与进度数据

**状态：未开始**

## 目标

让"预测是否能完成"和周报有真实依据。

## 前置条件

阶段 2 已完成，任务有计划时间和预计时长。

## 本阶段交付文件

```text
新增：
model/FocusSession.java                       -- 专注会话模型
constant/FocusSessionStatus.java              -- 专注状态枚举
data/local/FocusSessionDao.java               -- 专注记录 DAO
repository/FocusRepository.java               -- 专注数据 Repository
repository/SqliteFocusRepository.java         -- SQLite 实现
ui/focus/FocusDialogFragment.java             -- 专注计时对话框
ui/focus/FocusViewModel.java                  -- 专注计时 ViewModel

修改：
data/local/DBHelper.java                      —— 新增 focus_session 表
ui/home/HomeFragment.java                     —— 首页建议卡增加"开始专注"按钮
ui/home/HomeViewModel.java                    —— 增加专注逻辑
ui/task/TaskAdapter.java                      —— DOING 任务显示"继续专注"
ui/task/TaskFragment.java                     —— 专注入口
ui/task/TaskViewModel.java                    —— 专注逻辑
di/ServiceLocator.java                        —— 注册 FocusRepository
res/layout/dialog_focus_timer.xml             —— 专注计时对话框布局
res/values/strings.xml                        —— 专注相关文案
```

## 数据库新增

```sql
CREATE TABLE focus_session (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    card_id INTEGER NOT NULL,
    planned_minutes INTEGER NOT NULL,
    started_at INTEGER NOT NULL,
    ended_at INTEGER,
    actual_minutes INTEGER DEFAULT 0,
    status TEXT NOT NULL,  -- 'running' / 'completed' / 'paused' / 'cancelled'
    created_at INTEGER NOT NULL,
    FOREIGN KEY (card_id) REFERENCES learning_card(id) ON DELETE CASCADE
);
```

升级为 v10，`onUpgrade` 增量执行。

## 核心设计

### FocusSession 模型

```java
public class FocusSession {
    private final long id;
    private final long cardId;
    private final int plannedMinutes;
    private final long startedAt;
    private final long endedAt;
    private final int actualMinutes;
    private final String status;  // FocusSessionStatus
    private final long createdAt;
}
```

### FocusSessionStatus 常量

```java
public class FocusSessionStatus {
    public static final String RUNNING = "running";
    public static final String COMPLETED = "completed";
    public static final String PAUSED = "paused";
    public static final String CANCELLED = "cancelled";
}
```

### FocusRepository 接口

```java
public interface FocusRepository {
    void startSession(long cardId, int plannedMinutes, AppCallback<FocusSession> callback);
    void completeSession(long sessionId, int actualMinutes, AppCallback<Boolean> callback);
    void cancelSession(long sessionId, AppCallback<Boolean> callback);
    void getSessionsByCardId(long cardId, AppCallback<List<FocusSession>> callback);
    void getTotalFocusMinutes(long cardId, AppCallback<Integer> callback);
}
```

### 专注计时对话框

```text
进入方式：
  - 首页建议卡的"开始 25 分钟"按钮
  - 任务列表 DOING 状态任务的"专注"按钮

对话框内容：
  - 倒计时显示（MM:SS 格式）
  - 任务标题
  - "暂停" / "继续" 按钮
  - "完成" 按钮（提前结束）
  - "放弃" 按钮

计时实现：
  - 使用 Handler + Runnable 每秒更新 UI
  - 真实时间以 startedAt/endedAt 计算，防止切后台后计时丢失
  - 页面恢复时用 (now - startedAt) 重新计算剩余时间
```

### 数据更新规则

```text
开始专注：
  → INSERT focus_session (status='running')
  → UPDATE learning_card SET status='DOING' WHERE id=? AND status='TODO'

完成专注：
  → UPDATE focus_session SET ended_at=?, actual_minutes=?, status='completed'
  → UPDATE learning_card SET last_progress_at=? WHERE id=?

取消专注：
  → UPDATE focus_session SET ended_at=?, actual_minutes=?, status='cancelled'

删除任务：
  → focus_session 随外键级联删除
```

### 剩余工作量估算

```text
剩余工作量 = estimated_duration_minutes - SUM(actual_minutes FROM focus_session WHERE card_id=? AND status='completed')
低于零时归零
不根据"打开页面时长"推断学习时长
```

## 给 AI 的分步指令

### 指令 3.1：数据库升级和 FocusSession 模型

**完成状态：未开始**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【阶段3 - 指令3.1：focus_session 表和模型】。

涉及文件：
1. model/FocusSession.java
2. constant/FocusSessionStatus.java
3. data/local/FocusSessionDao.java
4. data/local/DBHelper.java —— v9→v10 迁移

要求：
1. focus_session 表包含 card_id、planned_minutes、started_at、ended_at、actual_minutes、status
2. card_id 外键关联 learning_card，级联删除
3. FocusSessionDao 提供 CRUD 方法
4. DAO 同步执行，不切线程，不返回 AppResult
5. 不实现 FocusRepository
6. 不实现 UI
```

### 指令 3.2：实现 FocusRepository

**完成状态：未开始**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【阶段3 - 指令3.2：FocusRepository】。

涉及文件：
1. repository/FocusRepository.java（接口）
2. repository/SqliteFocusRepository.java（实现）
3. di/ServiceLocator.java —— 注册 FocusRepository

要求：
1. 所有 public 方法使用 AppCallback 异步签名
2. 内部使用 AppExecutors.diskIO 执行数据库操作
3. startSession 同时更新任务状态为 DOING（如当前为 TODO）
4. completeSession 更新 last_progress_at
5. getTotalFocusMinutes 聚合已完成会话的实际时长
6. 捕获异常返回 ERROR
7. 不暴露同步方法
```

### 指令 3.3：实现专注计时对话框

**完成状态：未开始**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【阶段3 - 指令3.3：专注计时 UI】。

涉及文件：
1. ui/focus/FocusDialogFragment.java
2. ui/focus/FocusViewModel.java
3. ui/home/HomeFragment.java —— "开始专注"按钮
4. ui/home/HomeViewModel.java —— 专注逻辑
5. ui/task/TaskAdapter.java —— DOING 任务"专注"按钮
6. res/layout/dialog_focus_timer.xml
7. res/values/strings.xml

要求：
1. 专注以 DialogFragment 形式展示
2. 使用 Handler + Runnable 实现倒计时
3. 真实时间以 startedAt/endedAt 计算
4. 页面恢复时重新计算剩余时间
5. 完成后引导用户勾选子任务
6. 首页建议卡和任务列表都能进入专注
7. 用户可见文案放 strings.xml
```

## 验收步骤

1. 在首页建议卡点击"开始 25 分钟"。

预期：

```text
弹出专注计时对话框
显示 25:00 倒计时
任务状态变为 DOING
```

2. 退出 App 后重新打开，继续专注。

预期：

```text
计时器根据 startedAt 重新计算剩余时间
不丢失已专注的时间
```

3. 专注完成后查看数据库。

预期：

```text
focus_session 表有记录，status='completed'
learning_card.last_progress_at 已更新
```

4. 删除一个有专注记录的任务。

预期：

```text
focus_session 记录随外键级联删除
无孤儿记录
```

## 完成后得到什么

专注计时为周报提供真实数据，"预计还需 X 分钟"有了依据。

---

# 阶段 4：小V低频主动关心

**状态：未开始**

## 目标

让主动性来自任务事实，而不是泛泛的催促。

## 前置条件

阶段 3 已完成，有专注记录和真实的 last_progress_at。

## 本阶段交付文件

```text
新增：
service/proactive/ProactiveTrigger.java        -- 主动触发判断接口
service/proactive/RuleBasedProactiveTrigger.java -- 本地规则实现
model/ProactiveNudge.java                      -- 主动关怀消息
constant/NudgeType.java                        -- 关怀类型常量
data/local/ProactiveNudgeLogDao.java           -- 去重日志 DAO
model/ProactiveNudgeLog.java                   -- 去重日志模型

修改：
data/local/DBHelper.java                       —— 新增 proactive_nudge_log 表
ui/home/HomeFragment.java                      —— 首页展示关怀提示
ui/home/HomeViewModel.java                     —— 关怀数据
ui/ask/AskVFragment.java                       —— 小V页面展示主动消息
ui/ask/AskVViewModel.java                      —— 主动消息逻辑
repository/TaskRepository.java                 —— 增加 getProactiveNudges
di/ServiceLocator.java                         —— 注册 ProactiveTrigger
res/values/strings.xml                         —— 关怀文案
```

## 数据库新增

```sql
CREATE TABLE proactive_nudge_log (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    card_id INTEGER NOT NULL,
    nudge_type TEXT NOT NULL,
    sent_at INTEGER NOT NULL,
    user_responded INTEGER DEFAULT 0,
    FOREIGN KEY (card_id) REFERENCES learning_card(id) ON DELETE CASCADE
);
```

升级为 v11。

## 核心设计

### 触发规则（首版只做三类）

```text
规则1 - 计划开始时间已到，仍未开始：
  planned_start_time <= now
  AND status = TODO
  AND 无进行中的 FocusSession
  → NUDGE_TYPE_PLAN_OVERDUE: "「{标题}」计划 {时间} 开始，现在开始一个 25 分钟专注吗？"

规则2 - DDL 临近且剩余预计时长超过可用时间：
  DDL - now < 剩余预计时长 * 1.5
  AND status IN (TODO, DOING)
  → NUDGE_TYPE_TIME_PRESSURE: "「{标题}」明天截止，预计还需 {N} 分钟；现在开始一个 25 分钟专注吗？"

规则3 - 连续两天无进展，且 DDL 在三天内：
  last_progress_at < now - 48小时  (或 last_progress_at IS NULL 且 created_at < now - 48小时)
  AND DDL - now < 72小时
  AND status IN (TODO, DOING)
  → NUDGE_TYPE_STALE: "「{标题}」已经两天没有进展了，DDL 在 {时间}，需要帮忙拆解吗？"
```

### ProactiveNudge 模型

```java
public class ProactiveNudge {
    private final LearningActionCard task;
    private final NudgeType type;
    private final String message;        // 用户可读消息
    private final String actionLabel;    // 按钮文案，如"开始 25 分钟"
    private final long generatedAt;
}
```

### ProactiveTrigger 接口

```java
/**
 * 主动关怀触发器。
 * 纯计算类，同步签名。
 */
public interface ProactiveTrigger {
    List<ProactiveNudge> evaluate(
            List<LearningActionCard> tasks,
            List<ProactiveNudgeLog> recentLogs,
            long now
    );
}
```

### 频控规则

```text
同一任务 24 小时最多一次：
  SELECT COUNT(*) FROM proactive_nudge_log
  WHERE card_id=? AND sent_at > now - 24小时

全局每日最多两次：
  SELECT COUNT(*) FROM proactive_nudge_log
  WHERE sent_at > today 00:00

免打扰时段：22:30–08:00 默认静默
  不生成新 nudge，但已生成的不删除

任务完成、取消、删除后：
  立即取消关联的 RISK_NUDGE 类型提醒
  不再为该任务生成新 nudge
```

### 提醒实现

```text
复用 ReminderScheduler，通过 remind_type 区分：
  'DDL_REMINDER' — 普通 DDL 提醒（已有）
  'PLAN_START'   — 计划开始提醒（阶段2新增）
  'RISK_NUDGE'   — 主动关怀提醒（本阶段新增）

删除/取消任务时：
  查询所有关联 reminder（包括 RISK_NUDGE 类型）
  统一通过 cancelReminders 取消
```

### 首页展示

```text
HomeDashboardState 新增：
  - List<ProactiveNudge> nudges

HomeFragment 改造：
  - 建议卡下方增加"小V关心"区域
  - 最多显示1条最紧急的 nudge
  - 可点击跳转到小V页面
  - 无 nudge 时不显示该区域
```

### 小V页面展示

```text
AskVFragment 改造：
  - 进入页面时加载 nudge
  - 作为第一条助手消息展示（与普通回复样式一致）
  - 持久化到 chat_message 表，角色为 assistant
  - 每次进入页面最多展示1条新 nudge
```

## 给 AI 的分步指令

### 指令 4.1：实现主动触发引擎

**完成状态：未开始**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【阶段4 - 指令4.1：ProactiveTrigger】。

涉及文件：
1. service/proactive/ProactiveTrigger.java（接口）
2. service/proactive/RuleBasedProactiveTrigger.java（实现）
3. model/ProactiveNudge.java
4. model/ProactiveNudgeLog.java
5. constant/NudgeType.java
6. data/local/ProactiveNudgeLogDao.java
7. data/local/DBHelper.java —— v10→v11 迁移

要求：
1. ProactiveTrigger 纯计算类，同步签名
2. 按3条触发规则生成 nudge
3. 频控通过 recentLogs 参数过滤（Repository 传入）
4. 不访问数据库
5. 不访问网络
6. ProactiveNudgeLogDao 同步执行
```

### 指令 4.2：集成到首页和小V页面

**完成状态：未开始**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【阶段4 - 指令4.2：主动关怀 UI 集成】。

涉及文件：
1. repository/TaskRepository.java —— 增加 getProactiveNudges
2. di/ServiceLocator.java —— 注册 ProactiveTrigger
3. ui/home/HomeDashboardState.java —— 增加 nudges
4. ui/home/HomeViewModel.java —— 增加 nudge 数据
5. ui/home/HomeFragment.java —— 展示关怀提示
6. ui/ask/AskVFragment.java —— 展示主动消息
7. ui/ask/AskVViewModel.java —— 加载 nudge
8. res/values/strings.xml —— 关怀文案

要求：
1. getProactiveNudges 在 diskIO 查询任务和 nudgeLog，回调中调用 ProactiveTrigger
2. 首页最多显示1条最紧急的 nudge
3. 小V页面将 nudge 作为助手消息展示
4. nudge 持久化到 chat_message 表
5. 用户可见文案放 strings.xml
```

### 指令 4.3：提醒集成和频控

**完成状态：未开始**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【阶段4 - 指令4.3：提醒集成和频控】。

涉及文件：
1. repository/TaskRepository.java —— nudge 生成后写入 nudgeLog
2. service/reminder/AlarmReminderScheduler.java —— remind_type 区分
3. receiver/ReminderReceiver.java —— 展示 nudge 通知
4. ui/task/TaskViewModel.java —— 取消任务时取消 RISK_NUDGE 提醒

要求：
1. nudge 生成后写入 proactive_nudge_log 表
2. RISK_NUDGE 类型提醒与普通 DDL 提醒走相同的 Scheduler
3. 删除/取消任务时取消所有关联提醒（含 RISK_NUDGE）
4. 22:30–08:00 不生成新 nudge
5. 不在主线程访问数据库
6. 不在主线程调用 Scheduler
```

## 验收步骤

1. 创建一个任务，设置计划开始时间为 1 分钟后，等待。

预期：

```text
计划开始时间到达后，首页出现关怀提示
"「数学作业」计划 20:00 开始，现在开始一个 25 分钟专注吗？"
点击可跳转到小V页面
```

2. 创建一个任务，DDL 在明天，预计时长 120 分钟，不操作。

预期：

```text
首页出现时间压力提示
"「数学作业」明天截止，预计还需 120 分钟；现在开始一个 25 分钟专注吗？"
```

3. 同一任务连续收到 2 次 nudge。

预期：

```text
第二次 nudge 被频控过滤
24 小时内不再为同一任务生成新 nudge
```

4. 删除一个有 RISK_NUDGE 提醒的任务。

预期：

```text
关联的 RISK_NUDGE 提醒被取消
不再收到该任务的主动通知
```

## 完成后得到什么

小V从"被动应答"升级为"低频主动关心"，关怀基于任务事实，有频控不刷屏。

---

# 阶段 5：周报与任务复盘

**状态：未开始**

## 目标

形成成长感，而不是只统计"完成了几项"。

## 前置条件

阶段 3 已完成，有 FocusSession 数据。

## 本阶段交付文件

```text
新增：
model/WeeklyReview.java                       -- 周报模型
model/ReviewStats.java                        -- 统计数据
service/review/ReviewGenerator.java           -- 周报生成器（纯计算，同步）
service/review/DefaultReviewGenerator.java    -- 默认实现
repository/ReviewRepository.java              -- 回顾数据 Repository
repository/SqliteReviewRepository.java        -- SQLite 实现
ui/review/WeeklyReviewDialog.java             -- 周报对话框
ui/review/WeeklyReviewViewModel.java          -- 周报 ViewModel

修改：
ui/home/HomeFragment.java                     —— 增加统计卡片和"查看周报"入口
ui/home/HomeDashboardState.java               —— 增加 ReviewStats
ui/home/HomeViewModel.java                    —— 周报数据
ui/task/TaskAdapter.java                      —— 逾期任务增加"复盘"按钮
ui/task/TaskFragment.java                     —— 复盘对话框
ui/task/TaskViewModel.java                    —— 复盘逻辑
repository/TaskRepository.java                —— 增加 updateClarificationNotes
data/local/TaskDao.java                       —— 增加 updateClarificationNotes
di/ServiceLocator.java                        —— 注册 ReviewGenerator、ReviewRepository
res/layout/dialog_weekly_review.xml           —— 周报布局
res/values/strings.xml                        —— 周报文案
```

## 核心设计

### ReviewStats 模型

```java
public class ReviewStats {
    private final int weekCompletedCount;    // 本周完成数
    private final int weekTotalCount;        // 本周任务总数
    private final int onTimeRate;            // 按时完成率（百分比）
    private final int totalFocusMinutes;     // 总专注时长
    private final String topSubject;         // 专注最多的科目
    private final int currentStreak;         // 连续完成天数
}
```

### WeeklyReview 模型

```java
public class WeeklyReview {
    private final ReviewStats stats;
    private final String summary;            // 总结文案
    private final List<String> highlights;   // 亮点
    private final List<String> improvements; // 改进建议
    private final long weekStart;
    private final long weekEnd;
}
```

### 周报生成规则

```text
总结文案（根据完成率分级）：
  >= 90% → "本周表现优秀，几乎所有任务都按时完成了！"
  >= 70% → "本周完成情况不错，继续保持！"
  >= 50% → "本周完成了一半的任务，还有提升空间。"
  < 50%  → "本周任务完成率偏低，下周试试提前规划？"

亮点提取：
  连续完成天数 >= 3 → "连续{n}天完成任务，习惯正在养成"
  某科目完成数最多 → "本周「{科目}」完成最多，投入了{n}个任务"
  无逾期 → "所有任务都按时完成，时间管理很棒！"
  总专注时长 > 5小时 → "本周累计专注{n}小时，效率很高"

改进建议：
  逾期率 > 30% → "有{n}个任务逾期了，下次可以提前设置提醒"
  某科目逾期最多 → "「{科目}」的作业容易拖后腿，建议优先安排"
  无专注记录 → "试试专注计时，帮助掌握真实学习时长"
```

### ReviewRepository 接口

```java
public interface ReviewRepository {
    void getWeeklyReview(AppCallback<WeeklyReview> callback);
    void getReviewStats(AppCallback<ReviewStats> callback);
}
```

### 逾期复盘引导

```text
触发条件：任务因逾期自动变为 ENDED，或手动完成时已过 DDL

交互：
  任务卡片显示"复盘"按钮
  点击后弹出对话框：
    "这个任务没有按时完成，原因是？"
    选项：
    - "时间不够"
    - "任务太难"
    - "忘记了"
    - "优先级低，主动放弃"
    - "其他"（可输入文字）

数据存储：
  复盘结果保存到 learning_card.clarification_notes 字段（已有字段复用）
  已有复盘记录的任务显示"查看复盘"而非"复盘"
```

### 首页统计卡片

```text
位置：建议卡和任务分组之间
内容：
  本周完成：5/8 个任务
  按时完成率：75%
  连续完成：3 天
  [查看完整周报 →]

空状态：
  本周暂无任务记录
  不显示"0小时专注"等伪数据
```

## 给 AI 的分步指令

### 指令 5.1：实现 ReviewGenerator

**完成状态：未开始**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【阶段5 - 指令5.1：ReviewGenerator】。

涉及文件：
1. model/WeeklyReview.java
2. model/ReviewStats.java
3. service/review/ReviewGenerator.java（接口）
4. service/review/DefaultReviewGenerator.java（实现）

要求：
1. 纯计算类，同步签名
2. 按规则生成总结、亮点、改进建议
3. 不访问数据库
4. 不访问网络
5. 不持有 Context
6. 无 FocusSession 数据时不虚构学习时长
```

### 指令 5.2：实现 ReviewRepository 和首页统计

**完成状态：未开始**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【阶段5 - 指令5.2：ReviewRepository 和首页统计】。

涉及文件：
1. repository/ReviewRepository.java（接口）
2. repository/SqliteReviewRepository.java（实现）
3. ui/home/HomeDashboardState.java —— 增加 ReviewStats
4. ui/home/HomeViewModel.java —— 增加统计数据
5. ui/home/HomeFragment.java —— 展示统计卡片
6. res/layout/fragment_home.xml —— 统计区域
7. res/values/strings.xml —— 统计文案

要求：
1. ReviewRepository 异步签名
2. 在 diskIO 聚合任务和 FocusSession 数据
3. 统计卡片显示本周完成数、按时率、连续天数
4. 无数据时显示"本周暂无任务记录"
5. UI 禁止自行判断 isEmpty
6. 用户可见文案放 strings.xml
```

### 指令 5.3：实现周报对话框和逾期复盘

**完成状态：未开始**

```text
请严格遵守 CLAUDE.md 和 DEVELOPMENT_PLAN.md。
现在只实现【阶段5 - 指令5.3：周报和复盘 UI】。

涉及文件：
1. ui/review/WeeklyReviewDialog.java
2. ui/review/WeeklyReviewViewModel.java
3. ui/task/TaskAdapter.java —— 逾期任务"复盘"按钮
4. ui/task/TaskFragment.java —— 复盘对话框
5. ui/task/TaskViewModel.java —— 复盘逻辑
6. repository/TaskRepository.java —— updateClarificationNotes
7. data/local/TaskDao.java —— updateClarificationNotes
8. res/layout/dialog_weekly_review.xml
9. res/values/strings.xml

要求：
1. 点击"查看完整周报"弹出对话框
2. 周报显示统计数据 + 亮点 + 改进建议
3. 逾期任务显示"复盘"按钮
4. 复盘对话框提供预设选项和自由输入
5. 复盘结果保存到 clarification_notes
6. 已有复盘记录的任务显示"查看复盘"
7. 用户可见文案放 strings.xml
```

## 验收步骤

1. 本周完成 3 个任务，其中 1 个逾期，打开首页。

预期：

```text
统计卡片显示"本周完成：3/3"
显示按时率和连续天数
```

2. 点击"查看完整周报"。

预期：

```text
弹出周报对话框
显示完成数、逾期数、按时率
显示亮点和改进建议
```

3. 有一个逾期任务，点击"复盘"。

预期：

```text
弹出复盘对话框
选择"时间不够"后保存
任务卡片上显示"查看复盘"
```

4. 无任何任务记录时查看周报。

预期：

```text
显示"本周暂无任务记录"
不显示"0小时专注"等伪数据
```

## 完成后得到什么

App 具备了"回顾过去"的能力，学生能直观看到执行力，逾期有引导复盘，形成"做事→回顾→改进"闭环。

---

# 阶段 6：回归测试与链路验证

**状态：未开始**

## 目标

确保 v1 全链路稳定，无状态不一致、无孤儿数据、无静默失败。

## 验证清单

### 风险雷达

```text
新建临期且未完成任务后，首页首屏给出明确行动
无任务时展示空状态，不显示伪推荐
任务完成、取消或删除后，推荐立即重新计算
风险计算覆盖边界：刚过期、24小时边界、无子任务、全部子任务完成
```

### 时间规划

```text
保存任务时能预览建议时段
有冲突时明确指出冲突任务
用户确认后计划写入数据库
用户跳过计划时不写入计划字段
删除任务后计划提醒同步取消
```

### 专注计时

```text
开始专注时任务状态变为 DOING
切后台后计时不丢失
完成专注后 last_progress_at 更新
取消专注后记录正确保存
删除任务后 focus_session 级联删除
```

### 主动关怀

```text
计划开始时间到达后触发 nudge
DDL 临近且时间不足时触发 nudge
连续两天无进展时触发 nudge
频控：同一任务 24 小时最多一次
频控：全局每日最多两次
免打扰时段不触发
任务完成后不再触发
删除/取消任务后关联提醒取消
```

### 周报

```text
统计数据与实际任务一致
无 FocusSession 数据时不显示学习时长
逾期复盘正确保存到 clarification_notes
已有复盘记录的任务显示"查看复盘"
```

### 提醒链路

```text
DDL_REMINDER、PLAN_START、RISK_NUDGE 三种类型互不干扰
删除任务时三种类型提醒全部取消
取消任务时三种类型提醒全部取消
BroadcastReceiver 异步查询数据库
所有 Scheduler 调用在后台线程发起
```

### 数据一致性

```text
空列表返回 EMPTY，不是 ERROR
数据库异常返回 ERROR，不是 EMPTY
数据库成功 + 提醒失败 → SUCCESS + 提示
无孤儿 reminder 记录
无孤儿 sub_task 记录
无孤儿 focus_session 记录
无孤儿 proactive_nudge_log 记录
```

### 异常场景

```text
数据库满/损坏时：ERROR + 用户提示
提醒权限被拒时：任务保存成功 + 权限引导
专注期间 App 被杀：重启后可恢复
网络断开时：本地功能不受影响
```

## 完成后

v1 全链路验收通过，项目从"AI 待办工具"升级为"AI 学习伙伴"。

---

# v2 候选路线

在 v1 数据稳定后，再按以下顺序扩展：

```text
1. 对话式任务拆解与子任务依赖图
2. 用户可配置的学习偏好与日程空档
3. 系统日历双向关联
4. 拍照识别题目数量与预计时长
5. 匿名班级任务墙
6. 学习平台/通知聚合
```

其中社交、通知监听和跨平台聚合必须先做账号、隐私说明、授权撤回和后端数据隔离设计，不能作为本地 Demo 的顺手扩展。

---

# 最终交付物

项目根目录应包含：

```text
CLAUDE.md              —— 代码生成规则和红线
DEVELOPMENT_PLAN.md    —— 可执行开发计划和验收步骤
docs/V1_RULES.md       —— v1 冻结的产品规则（阶段0 产出）
```

开发时先读 `CLAUDE.md`，再按 `DEVELOPMENT_PLAN.md` 的阶段顺序逐步实现。
