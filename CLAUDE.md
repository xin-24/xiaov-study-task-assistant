# CLAUDE.md

本文件是「小V学习任务官」项目的 AI 开发规范，Claude Code 在本项目中生成、修改任何代码前必须先阅读并遵守本文件。规范分为四部分：通用铁律、项目架构、真实系统接入预留、AI 行为准则。**冲突时，后面章节优先于前面章节**。

---
在每完成一个功能，需要增加记录
在dev-log.md中增加记录，记录内容如下
```text
功能名称
修改了哪些文件
核心实现流程
为什么这样设计
如何测试
遇到问题如何优化
后续优化点
```
在interview-notes.md记录：
```text
这个功能我做了什么
核心技术点
面试官可能问什么
参考回答
我必须理解的知识点

## 第〇部分：项目概况

```text
项目名: 小V学习任务官
平台: Android (Java)
Minimum SDK: API 24 (Android 7.0)
Build: Groovy DSL
UI: XML Layout
数据库: SQLiteOpenHelper
依赖管理: 轻量 ServiceLocator（不引入 Dagger/Hilt 等复杂DI框架）
线程模型: ExecutorService(diskIO单线程 + networkIO多线程) + Handler(MainLooper)
```

**核心闭环**：
```text
班群通知/学习平台通知/老师语音
→ OCR/ASR/文本输入 → AI字段抽取 → 识别确认 → 学习行动卡
→ 任务数据库 → 提醒/日历/小V追问
```

**当前阶段**：初版 Demo，允许 mock 数据/mock AI能力，但**不允许 mock 架构**。后续会接入真实 OCR、ASR、大模型、系统通知权限、系统日历——本规范的所有接口设计已为此预留。

---

## 第一部分：通用 Android 开发铁律

任何 Android 项目都该遵守的工程常识，违反即视为代码缺陷，必须重写。

### 1.1 线程铁律

1. 主线程**禁止**：数据库读写、文件IO、网络请求、SharedPreferences `commit()`（用 `apply()`）、任何阻塞>16ms的操作、**`AlarmManager`/`CalendarProvider` 等可能阻塞或涉及跨进程写入的系统服务调用**。
2. 子线程**禁止**直接调用 `setText()`、`notifyDataSetChanged()`、`LiveData.setValue()`；必须 `postValue()` 或切回主线程。
3. 耗时任务调度集中管理（统一 `AppExecutors`），禁止各处 `new Thread()`。
4. SQLite 写操作必须单线程串行化，避免 `SQLiteDatabaseLockedException`。
5. `NotificationManager.notify()` 是**例外**——通常是轻量的进程内调用，本项目**允许在主线程或后台线程调用**。但 `NotificationUtil` 内部实现**不得**包含数据库/文件/网络等阻塞操作，否则该方法本身就违反第1条，需重新设计。

> ⚠️ **总规则（消除所有线程归属歧义）**：任何 Service 接口只保证"异步回调"，不保证"调用方所在线程的安全性"。Repository 调用 `AlarmManager`/`CalendarProvider` 等可能阻塞或跨进程的系统服务时，**必须确保不在主线程发起调用**；Service 实现内部如需触碰此类系统服务，也必须自行避免阻塞主线程。本规范中所有"事务成功 → mainThread → 调用XxxScheduler/XxxService"的写法均为**错误写法**，正确写法是"事务成功 → 后台executor → 调用XxxScheduler/XxxService → 完成后mainThread通知UI"，详见 2.4、2.5、3.4。
>
> `NotificationManager.notify()`（即 `NotificationUtil.showTaskReminder()`）不受此总规则约束——它属于第5条例外，调用线程不限，由调用上下文自然决定即可，**不需要为它专门切线程**。

### 1.2 生命周期与内存铁律

1. **禁止**把 `Activity`/`Fragment`/`View` 引用存入 `static` 字段或单例。
2. 单例中需要 `Context` 时立即转 `getApplicationContext()`，只缓存这个。
3. `Application.onCreate()` 禁止重耗时初始化（开数据库等），必须懒加载。
4. 危险权限的运行时请求**只能在 UI 层**（Activity/Fragment）通过 `ActivityResultLauncher` 完成；Service/Repository 层只能"报告"权限状态。

### 1.3 异常与健壮性铁律

1. **禁止**裸 `catch (Exception e) { e.printStackTrace(); }`——必须记录日志 + 通知上层。
2. 所有失败路径必须有 UI 反馈，**禁止静默失败**。
3. 多步数据库写操作必须用事务，且事务模板必须防止 `endTransaction()` 在 `db==null` 时抛二次异常覆盖原始异常（见 2.7）。
4. "写数据库 + 写系统服务"的操作，删除/取消时必须同步撤销系统服务部分，**禁止产生孤儿系统注册**（如：任务已删但 Alarm 仍触发）。
5. 真实系统的"取消/删除"操作，如果目标已不存在，**视为幂等成功，不报错**。

### 1.4 数据一致性铁律（核心，AI 最容易出错的点）

1. "数据库+系统服务"两段式操作：**数据库部分必须先执行**，失败则整体 `ERROR`，不触发系统服务部分。
2. **数据库部分成功后，无论系统服务部分是否成功，整体状态都是 `SUCCESS(data)`**，`data` 是携带"系统服务部分是否成功"标志的复合对象（如 `SaveCardResult{cardId, reminderScheduled, message}`）。
   > ⚠️ **绝对不允许**因为系统服务部分失败就返回整体 `ERROR`——这会导致 UI 走错误分支而不刷新/不跳转，与"数据已落地"的事实脱节，是 Demo 演示阶段最容易暴露的 bug。
3. "查询为空"（列表为空/对象不存在）和"操作失败"（数据库异常）必须是不同状态（`EMPTY` vs `ERROR`），不能共用错误通道。
4. 空集合判断在 Repository 层完成，**禁止 UI 层做 `isEmpty()` 二次判断**。

### 1.5 依赖管理铁律

1. **禁止** Activity/Fragment/ViewModel 内部 `new` 具体的 DAO/Repository/Service/Scheduler。
2. 依赖容器（`ServiceLocator`）只负责创建并缓存对象，不含业务逻辑，不持有 UI 引用。
3. 全局单例**唯一获取入口**——禁止 `AppExecutors.getInstance()` 和 `ServiceLocator.provideAppExecutors()` 两种方式并存，业务代码统一用后者。
4. `ServiceLocator.init(Context)` 必须防止重复调用覆盖已有状态。

### 1.6 接口与可替换性铁律

1. "当前用Mock/未来替换为真实实现"的能力必须先抽象成接口。
2. **未来真实实现天然异步（网络/系统调用/大模型）的接口，现在就必须设计为异步签名（`AppCallback`）**，即使 Mock 实现同步立即返回——避免未来改接口。
3. 纯计算工具类（无IO/无网络/执行可忽略）保持同步，**不强行异步化**。判断标准：是否涉及磁盘/网络/系统服务/长循环。

### 1.7 命名与代码结构铁律

1. 类名大驼峰、方法/变量小驼峰，变量名语义化（禁止 `a`/`temp`/`data`/`obj`，循环变量除外）。
2. 单方法 ≤60行，单类只负责一类事，禁止"大杂烩类"。
3. 重复逻辑（≥2次）必须抽取公共方法/工具类。
4. 禁止 `DataManager`/`Utils`/`MyClass`/`TestXxx` 等无明确职责的泛化命名。
5. 状态值/Intent key/SharedPreferences key 集中定义在常量类，禁止裸字符串散落。
6. 用户可见文案放 `strings.xml`，禁止 Java 中硬编码大段中文展示文案（Mock示例数据除外）。
7. **Repository 所有 public 方法必须是异步的**（带 `AppCallback<T>` 参数），内部自行用 `AppExecutors` 切线程。**不存在、也不允许**任何形式的 `XxxSync()` / `XxxInternalSync()` 同步查询方法对外暴露——无论调用方是 ViewModel、BroadcastReceiver 还是 Worker，统一走同一套异步接口（见 3.4）。Repository 内部私有方法（被自己的 `diskIO` lambda 调用）不受此限制，但**不得是 public 或被其他类调用**。

---

## 第二部分：项目架构

### 2.1 分层与职责边界

```text
UI层 (Activity/Fragment/Adapter)
  ↓
ViewModel层 (LiveData<AppResult<T>>，转发+轻量逻辑)
  ↓
Repository层 (业务编排，AppExecutors切线程，事务管理)
  ↓
DAO/Service层 (DAO=同步数据库；Service=可替换能力接口)
  ↓
SQLite / AlarmManager / Mock实现 / 未来真实API
```

| 层 | 允许 | 禁止 |
|---|---|---|
| **UI** | 展示数据、获取输入、响应点击、调用ViewModel、页面跳转 | 直接访问数据库/AlarmManager；解析AI结果；判断`data.isEmpty()`；`new` 任何DAO/Repository/Scheduler |
| **ViewModel** | `LiveData<AppResult<T>>`暴露状态；**转发Repository回调（必要薄层，禁止为简化代码移除）**；表单校验/loading/多Repository编排/文案转换 | 操作数据库/AlarmManager；内部`new Repository`；持有Activity引用 |
| **Repository** | **唯一允许编排"事务+系统服务"两段式流程**；用AppExecutors切线程（数据库用diskIO，系统服务调用用networkIO或专用后台executor）；判断空结果返回`EMPTY`；捕获所有异常转`ERROR`；**所有public方法均为`AppCallback`异步签名，调用方无需关心调用线程** | 直接持有/创建LiveData；暴露任何同步/`Sync`命名的public方法；吞掉异常；**在mainThread中直接调用Service接口（AlarmManager/CalendarProvider类）** |
| **DAO** | 直接操作SQLiteDatabase；方法可同步，但只能被Repository在`diskIO()`内调用 | 切线程；持有Context；返回`AppResult` |
| **Service**(OCR/ASR/通知分析/问答/提醒调度) | 先定义接口再写Mock实现；按1.6节决定同步/异步 | — |

### 2.2 统一基础设施类

```java
// util/AppExecutors.java —— diskIO必须单线程，networkIO多线程池
public class AppExecutors {
    public void diskIO(Runnable r);      // 单线程，所有SQLite操作
    public void networkIO(Runnable r);   // 多线程，OCR/ASR/大模型/远程问答/系统服务调用
    public void mainThread(Runnable r);  // Handler(MainLooper)
}

// common/AppResult.java —— 表达"请求本身是否完成"
public class AppResult<T> {
    enum Status { SUCCESS, ERROR, LOADING, EMPTY }
    // success(data) / error(message, throwable) / loading() / empty(message)
}

// common/AppCallback.java
public interface AppCallback<T> {
    void onResult(AppResult<T> result);
}

// di/ServiceLocator.java —— 唯一依赖入口
public class ServiceLocator {
    static void init(Context context);  // 重复调用应被忽略
    static AppExecutors provideAppExecutors();
    static TaskRepository provideTaskRepository();
    static ReminderRepository provideReminderRepository();
    static NoticeAnalyzer provideNoticeAnalyzer();
    static ReminderScheduler provideReminderScheduler();
    static OcrService provideOcrService();
    static AsrService provideAsrService();
    static AskVService provideAskVService();
    // ... 所有Repository/DAO/Service均从此处获取
}
```

### 2.3 `AppResult.Status` 精确语义

| 状态 | 含义 | UI行为 |
|---|---|---|
| `LOADING` | 操作进行中 | 显示加载中 |
| `SUCCESS(data)` | 请求完成，data有效 | 渲染/跳转/刷新列表 |
| `EMPTY(message)` | 请求完成，业务数据为空 | 显示空状态引导文案 |
| `ERROR(message, throwable)` | 请求**未完成**（数据库/网络异常） | 显示错误，**不刷新不跳转** |

**复合操作规则**（保存/删除/取消等"数据库+系统服务"操作）：
- 数据库失败 → `ERROR`，不执行系统服务部分。
- 数据库成功（无论系统服务成功与否）→ **`SUCCESS(复合对象)`**，UI始终执行主行为（跳转/刷新），再根据复合对象标志位决定是否额外提示。

### 2.4 删除学习行动卡标准流程

```text
diskIO: 先查询关联reminders
diskIO: 开启事务 → 删sub_task → 删reminder → 删learning_card → 提交
事务失败 → mainThread → ERROR，终止
事务成功 → 【不切回主线程】继续在后台executor → ReminderScheduler.cancelReminders(reminders)
取消完成（成功或失败均算"完成"）→ mainThread → SUCCESS(DeleteCardResult{...})
  取消成功 → DeleteCardResult{reminderCancelled=true}
  取消失败 → DeleteCardResult{reminderCancelled=false, message="任务已删除，但提醒取消失败"}
```

> ⚠️ 注意：`事务成功`之后**不要先回主线程再调用Scheduler**——`ReminderScheduler.cancelReminders()`本身是异步的（带`AppCallback`），但"发起调用"这个动作必须发生在后台线程。正确做法是：diskIO事务完成的回调本身就在后台线程，直接在这个线程里调用`cancelReminders()`（其内部如何切线程是Service自己的事），`cancelReminders`的回调里再`mainThread`通知UI。

UI在`SUCCESS`分支**始终从列表移除该项**，根据`reminderCancelled`决定是否额外Toast。

### 2.5 保存学习行动卡标准流程

```text
diskIO: 事务写learning_card/sub_task/reminder（externalEventId暂为null）
事务失败 → mainThread → ERROR
事务成功 →【不切回主线程】继续在后台executor
  → checkAvailability() 
    AVAILABLE → scheduleReminder(reminder) 
      → 成功: ScheduleResult{success=true, externalEventId="xxx"}
        → diskIO: 二次写入 UPDATE reminder SET external_event_id=? WHERE id=?
        → mainThread → SUCCESS(SaveCardResult{cardId, reminderScheduled=true})
      → 失败: mainThread → SUCCESS(SaveCardResult{cardId, reminderScheduled=false, message="提醒设置失败"})
    PERMISSION_DENIED/FEATURE_UNAVAILABLE → mainThread → SUCCESS(SaveCardResult{
        cardId, reminderScheduled=false, needPermission=true,
        permissionToRequest="...", message="需要在设置中开启提醒权限"})
```

> ⚠️ 同2.4，`checkAvailability()`和`scheduleReminder()`的"发起调用"必须在后台线程，只有最终通知UI的那一步`mainThread`。

### 2.6 EMPTY与SUCCESS判定

- 列表查询：Repository拿到结果立即判断，空集合→`empty(引导文案)`，非空→`success(list)`。
- 单对象查询：查到→`SUCCESS`；不存在→`EMPTY`；异常→`ERROR`。
- UI禁止对`data`做`isEmpty()`/`null`判断来决定空状态。

### 2.7 SQLite事务安全模板（强制）

```java
SQLiteDatabase db = null;
boolean transactionStarted = false;
try {
    db = dbHelper.getWritableDatabase();
    db.beginTransaction();
    transactionStarted = true;
    // ... 数据库操作
    db.setTransactionSuccessful();
} catch (Exception e) {
    // 转为AppResult.error，记录原始异常
} finally {
    if (db != null && transactionStarted) {
        try { db.endTransaction(); }
        catch (Exception endEx) { /* 仅记录日志，不覆盖原始异常 */ }
    }
}
```

### 2.8 包结构

```text
com.example.xiaovtask
├── app/XiaoVApplication.java
├── ui/{main,home,input,confirm,card,task,ask,mine}/...
├── model/{LearningActionCard, RecognitionResult, SubTask, Reminder, 
│         NoticeSource, SaveCardResult, DeleteCardResult, AvailabilityResult, ScheduleResult}.java
├── repository/{TaskRepository, NoticeRepository, ReminderRepository}.java
├── data/local/{DBHelper, TaskDao, SubTaskDao, ReminderDao}.java
├── data/mock/{MockNoticeData, MockAIAnalyzer, MockAskVService}.java
├── service/ai/{NoticeAnalyzer, MockNoticeAnalyzer, RemoteNoticeAnalyzer}.java
├── service/ocr/{OcrService, MockOcrService}.java
├── service/asr/{AsrService, MockAsrService}.java
├── service/reminder/{ReminderScheduler, AlarmReminderScheduler}.java
├── service/ask/{AskVService, LocalAskVService}.java
├── common/{AppResult, AppCallback}.java
├── util/{AppExecutors, DateTimeUtil, NotificationUtil, PermissionUtil, 
│         JsonUtil, LogUtil, ConfidenceUtil}.java
├── di/ServiceLocator.java
├── receiver/ReminderReceiver.java
└── constant/{AppConstants, TaskStatus, ConfidenceLevel}.java
```

### 2.9 状态管理

```java
public class TaskStatus {
    public static final String TODO = "todo";
    public static final String DOING = "doing";
    public static final String DONE = "done";
    public static final String CANCELED = "canceled";
}
```
`CANCELED`走"更新status字段"流程，**必须同步联动取消该任务关联的Alarm提醒**，遵循2.3节复合操作语义。

---

## 第三部分：真实系统接入预留（现在就要做对，否则未来改接口）

### 3.1 权限前置检查：`checkAvailability()`

任何操作真实系统能力的Service接口（`ReminderScheduler`等），**必须**包含：

```java
public interface ReminderScheduler {
    /**
     * 检查执行前提条件。Mock实现永远返回AVAILABLE。
     * 真实实现检查：SCHEDULE_EXACT_ALARM(Android12+)、POST_NOTIFICATIONS(Android13+)、
     * 日历账户是否存在等。
     * 注意：此方法内部无论Mock还是真实实现，均不得阻塞调用线程——
     * 调用方（Repository）也不得在mainThread发起此调用，见1.1总规则。
     */
    void checkAvailability(AppCallback<AvailabilityResult> callback);
    void scheduleReminder(Reminder reminder, AppCallback<ScheduleResult> callback);
    void cancelReminder(long reminderId, AppCallback<Boolean> callback);
    void cancelReminders(List<Reminder> reminders, AppCallback<Boolean> callback);
}

public class AvailabilityResult {
    enum Status { AVAILABLE, PERMISSION_DENIED, FEATURE_UNAVAILABLE }
    // status, permissionToRequest(如SCHEDULE_EXACT_ALARM), message(用户引导文案)
}
```

Repository在调用`scheduleReminder`前必须先`checkAvailability`，且两者均在后台线程发起，流程见2.5节。

### 3.2 外部ID映射

`Reminder`模型**现在就**必须预留字段（Mock阶段始终为null）：

```java
public class Reminder {
    private long id;                 // 本地自增id
    private long cardId;
    private String title;
    private long remindTime;
    private String remindType;
    private String status;
    private String externalEventId;  // 系统日历eventId，Mock阶段为null
    private String externalSource;   // "SYSTEM_CALENDAR"等，Mock阶段为null
}
```

```sql
ALTER TABLE reminder ADD COLUMN external_event_id TEXT;
ALTER TABLE reminder ADD COLUMN external_source TEXT;
```

`scheduleReminder`成功返回`externalEventId`后，**Repository必须有第二次diskIO写入**把它持久化——这是事务提交后才能完成的独立步骤（见2.5节）。

### 3.3 外部状态漂移处理

1. 取消时若系统目标已不存在（`ContentResolver.delete()`返回0行）→**视为取消成功**，不报错。
2. 不要求Demo阶段实现"双向同步"，但数据模型必须预留3.2节字段为后续同步功能留空间。

### 3.4 AlarmManager真实触发约束

1. `AlarmManager.canScheduleExactAlarms()`检查属于`checkAvailability()`覆盖范围。
2. `PendingIntent.requestCode`**必须使用`Reminder.id`**，禁止用`cardId`（一个card可能有多个reminder）。
3. `ReminderReceiver.onReceive()`运行在主线程，**禁止同步访问数据库**。

`ReminderReceiver`必须采用以下写法——Repository提供与ViewModel调用方式完全一致的标准异步方法，内部自己切`diskIO`：

```java
// Repository层标准异步方法，与所有其他查询方法签名风格一致
public interface ReminderRepository {
    void getReminderById(long reminderId, AppCallback<Reminder> callback);
}
```

```java
public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        long reminderId = intent.getLongExtra(AppConstants.EXTRA_REMINDER_ID, -1);
        if (reminderId == -1) return;

        Context appContext = context.getApplicationContext();

        // 标准异步调用：Repository内部diskIO查询，结果回调到主线程
        // （AppExecutors.mainThread实现为Handler(MainLooper)，
        //  Receiver的onReceive本身在主线程，回调因此落在主线程）
        ServiceLocator.provideReminderRepository()
                .getReminderById(reminderId, result -> {
                    if (result.getStatus() != AppResult.Status.SUCCESS) {
                        return; // 兜底：数据已删除/查询出错，静默退出
                    }
                    Reminder reminder = result.getData();

                    // showTaskReminder = NotificationManager.notify()，
                    // 属于1.1第5条例外：轻量调用，主线程/后台线程均可，
                    // 此处回调天然落在主线程，直接调用，无需额外切线程
                    NotificationUtil.showTaskReminder(appContext, reminder.getTitle(), "...");
                });
    }
}
```

> 说明：本节不引入任何 `Sync`/`InternalSync` 命名的方法。`getReminderById` 与 `TaskRepository.getAllTasks()` 等其他查询方法是**同一套标准异步接口**，BroadcastReceiver 调用方式与 ViewModel 完全相同——这正是 1.7.7 "Repository 不暴露任何同步方法"规则的直接体现，不存在特例。

---

## 第四部分：AI开发行为准则

### 4.1 每次生成代码前必须

1. 说明本次修改涉及哪些文件，每次只完成一个明确功能。
2. 不随意新建包名、不改变已有包结构、不删除已有功能（除非用户明确要求）。
3. 新增类说明职责，修改已有类说明原因；关键代码/可替换mock能力/数据库表结构必须有注释。
4. 给出代码包含必要import，能在Android Studio编译通过。
5. 如某实现方式违反第一/三部分任意一条，**优先重写而非照做**，并说明原因。

### 4.2 开发顺序（不允许跳步）

```text
1. 包结构 + model + constant + util
2. 核心model (LearningActionCard/RecognitionResult/SubTask/Reminder/...)
3. 接口 (NoticeAnalyzer/OcrService/AsrService/ReminderScheduler/AskVService)
4. Mock实现
5. 数据库层 (DBHelper/DAO)
6. Repository
7. UI页面 (MainActivity → HomeFragment → ... → AskVFragment → MineFragment)
8. 接通完整闭环
```

### 4.3 Demo阶段允许简化 / 不允许简化

**允许简化**：暂不接真实网络/真实OCR/ASR/系统日历/登录系统；用Mock替代；SQLiteOpenHelper不必升级Room。

**不允许简化**（违反任意一条=架构缺陷）：

1. 主线程访问数据库或调用`AlarmManager`/`CalendarProvider`等可能阻塞或跨进程的系统服务（`NotificationManager.notify()`不在此列，见1.1第5条）
2. Activity写SQL/写AI解析逻辑/`new` DAO或Repository
3. 接口设计为同步签名而该能力未来会联网或操作系统服务
4. 缓存Activity Context到静态字段
5. 异常被catch后不通知上层（静默失败）
6. 删除任务后产生孤儿Alarm/孤儿子任务记录
7. **数据库已落地但因系统服务部分失败而整体返回ERROR**（导致UI不刷新/不跳转）
8. UI层做空集合二次判断
9. `finally`中无判空调用`endTransaction()`
10. 所有代码堆进MainActivity
11. 为操作真实系统的Service接口省略`checkAvailability()`
12. 数据模型遗漏`externalEventId`/`externalSource`字段
13. `scheduleReminder`成功返回`externalEventId`后遗漏Repository二次回写
14. 真实"取消/删除"操作目标已不存在时报错（应幂等成功）
15. `AlarmManager`的`requestCode`用`cardId`而非`Reminder.id`
16. `BroadcastReceiver.onReceive()`同步访问数据库或更新UI
17. Service/Repository层直接发起危险权限请求（必须在UI层）
18. `AppExecutors.getInstance()`与`ServiceLocator.provideAppExecutors()`混用
19. Repository直接返回LiveData，或ViewModel转发层被"优化"移除
20. 把纯计算工具类强行异步化，或把未来会联网的接口设计成同步
21. **事务成功后先`mainThread`再调用`Scheduler`/`Service`（AlarmManager/CalendarProvider类）**——必须在后台线程直接发起调用，仅最终回调UI那一步切`mainThread`
22. **Repository暴露任何`Sync`/`InternalSync`命名的public方法**——所有public方法统一为`AppCallback`异步签名，BroadcastReceiver/Worker与ViewModel调用方式完全相同，不存在特例（见3.4）
