# 小V学习任务官 Android 开发计划

> 依据 PPT《小V学习任务官-应用赛道初赛作品策划-天凉好个秋 2.pptx》整理。当前阶段优先完成 Android 端可演示最小闭环，同时在代码结构和数据结构中预留后续后端、蓝心大模型、OCR/ASR、Function Calling 接口。

## 1. 产品目标

小V学习任务官面向高校学生，把班群通知、学习平台截图、老师语音等输入，自动整理成可确认、可修改、可追问、可提醒的学习行动卡。

初赛阶段目标不是一次性做完整线上系统，而是先用 Android App 跑通最小闭环：

1. 输入班群截图或老师语音的模拟文本。
2. OCR/ASR mock 结果进入字段抽取流程。
3. 生成识别确认页，展示来源证据、抽取字段和置信度。
4. 用户确认后生成学习行动卡。
5. 行动卡写入本地任务库，支持最近 DDL、材料清单、提醒策略和小V追问。
6. 后续接入真实后端时，不重写页面和业务流程，只替换数据源与 AI 服务实现。

## 2. 当前 Android 工程定位

当前仓库已有 `Android/` 原生 Java 工程：

- `compileSdk`: 35
- `minSdk`: 23
- `targetSdk`: 35
- 语言：Java 17
- 当前入口：`MainActivity`
- 当前能力：基础欢迎页

建议初赛继续使用原生 Java + Android SDK，避免一开始引入过多框架。先把作品闭环做稳，再决定是否接入 Retrofit、Room、ML Kit 或 vivo 开放能力。

## 3. Android 优先开发范围

### 3.1 首页

首页负责展示学习任务概览，对应 PPT 中的“待确认 / 最近 DDL / 问小V入口”。

需要实现：

- 待确认任务数量。
- 最近 DDL 列表。
- 最早截止任务高亮。
- 新建识别入口：截图输入、语音输入、样例输入。
- 底部导航：任务 / 小V / 我的。

初赛可先使用静态样例和本地任务库，不依赖后端。

### 3.2 识别确认页

识别确认页是可信任的核心页面，需要同屏展示：

- 来源证据：原始通知文本、截图文件名或语音转写文本。
- 抽取字段：课程/事项、任务、DDL、材料、提交入口。
- 每个字段的置信度。
- 用户动作：修改、确认、丢弃。

初赛实现方式：

- 先内置样例通知文本。
- 用 mock 抽取器返回固定 JSON。
- 支持用户编辑字段。
- 确认后生成学习行动卡。

### 3.3 学习行动卡

行动卡不是普通待办，而是结构化学习任务对象。

字段建议：

```json
{
  "id": "card_001",
  "sourceEvidenceId": "evidence_001",
  "course": "AIGC创新赛",
  "title": "提交初赛策划书",
  "deadline": "2026-05-11T08:00:00+08:00",
  "subtasks": ["完成策划书大纲", "补齐痛点数据", "检查模板格式"],
  "materials": ["PPT", "Demo", "附件"],
  "entryUrl": "竞赛平台链接",
  "confidence": {
    "course": 0.93,
    "task": 0.91,
    "deadline": 0.94,
    "materials": 0.88,
    "entry": 0.82
  },
  "reminderPolicy": {
    "beforeHours": [24, 2],
    "sameDayVoice": true
  },
  "status": "TODO",
  "createdAt": "2026-06-14T12:00:00+08:00",
  "updatedAt": "2026-06-14T12:00:00+08:00"
}
```

Android 首版可先用 Java model 类承载这些字段，持久化优先使用 `SQLiteOpenHelper` 或本地 JSON 文件。若后续引入 AndroidX，再迁移到 Room。

### 3.4 小V追问

小V追问基于本地任务库回答问题，不需要初赛阶段真正调用大模型。

首版支持 4 类固定问题：

- 这周最早要交什么？
- 还有哪些材料没准备？
- 这个和昨天那条通知是不是同一个？
- 帮我拆成今晚能做的步骤。

实现策略：

- 本地规则优先：按 DDL 排序、按材料完成状态查询、按标题和课程做简单相似度匹配。
- UI 上表现为聊天列表。
- 数据接口设计成 `AssistantService`，后续可替换为后端 `/ask` 或蓝心大模型调用。

### 3.5 提醒与日历

初赛先做“提醒策略模拟”，不要一开始卡在系统权限和后台保活。

首版能力：

- 行动卡展示“提前 24 小时 + 2 小时提醒”。
- 本地生成提醒记录。
- 首页展示即将提醒的任务。

增强能力：

- 接入 `AlarmManager` 做本地通知。
- 接入系统日历写入 DDL 事件。
- 接入 TTS 播报当天任务。

## 4. 建议代码结构

在 `Android/app/src/main/java/com/example/vivoapp/` 下逐步拆分：

```text
com.example.vivoapp
├── MainActivity.java
├── data
│   ├── api
│   │   ├── BackendApi.java
│   │   ├── MockBackendApi.java
│   │   └── RemoteBackendApi.java
│   ├── model
│   │   ├── LearningActionCard.java
│   │   ├── SourceEvidence.java
│   │   ├── ExtractedTask.java
│   │   ├── ConfidenceScore.java
│   │   ├── ReminderPolicy.java
│   │   └── AssistantMessage.java
│   └── repository
│       ├── LearningCardRepository.java
│       └── LocalLearningCardRepository.java
├── service
│   ├── OcrService.java
│   ├── AsrService.java
│   ├── TaskExtractionService.java
│   ├── AssistantService.java
│   └── ReminderService.java
└── ui
    ├── home
    ├── confirm
    ├── card
    ├── assistant
    └── common
```

关键原则：

- UI 只依赖 repository/service 接口，不直接写 mock 数据。
- mock、端侧能力、后端能力分别做成不同实现。
- 学习行动卡的数据结构从第一版开始就贴近后端接口，避免后期推倒重做。

## 5. 后端接口预留

Android 端先定义 `BackendApi` 接口，初赛使用 `MockBackendApi`，后续替换为真实 HTTP 实现。

### 5.1 接口总览

| 场景 | 方法 | 预留路径 | Android 当前实现 | 后续后端实现 |
| --- | --- | --- | --- | --- |
| 上传或登记来源证据 | `POST` | `/api/v1/evidence` | 本地生成 evidenceId | 存储截图、语音转写、来源文本 |
| 抽取学习任务字段 | `POST` | `/api/v1/extract` | mock JSON | OCR/ASR + 蓝心大模型抽取 |
| 创建行动卡 | `POST` | `/api/v1/cards` | 写本地库 | 写服务端任务库 |
| 获取行动卡列表 | `GET` | `/api/v1/cards` | 读本地库 | 按用户查询任务 |
| 更新行动卡 | `PATCH` | `/api/v1/cards/{id}` | 更新本地库 | 同步用户纠错结果 |
| 删除或丢弃行动卡 | `DELETE` | `/api/v1/cards/{id}` | 删除本地库 | 服务端删除/归档 |
| 小V追问 | `POST` | `/api/v1/assistant/ask` | 本地规则问答 | RAG/任务库查询/大模型回答 |
| 创建提醒 | `POST` | `/api/v1/reminders` | 本地提醒记录 | 服务端同步提醒策略 |
| 重复任务检测 | `POST` | `/api/v1/cards/deduplicate` | 简单文本相似度 | 向量相似度合并 |

### 5.2 抽取接口

请求：

```json
{
  "sourceType": "SCREENSHOT_TEXT",
  "sourceText": "各组请在5月11日8:00前提交AIGC初赛策划书，材料包括PPT、Demo及附件，提交入口见竞赛平台。",
  "sourceFileId": "local_screenshot_001",
  "timezone": "Asia/Shanghai",
  "clientTime": "2026-06-14T12:00:00+08:00"
}
```

响应：

```json
{
  "evidenceId": "evidence_001",
  "course": "AIGC创新赛",
  "task": "提交初赛策划书",
  "deadline": "2026-05-11T08:00:00+08:00",
  "materials": ["PPT", "Demo", "附件"],
  "entry": "竞赛平台链接",
  "confidence": {
    "course": 0.93,
    "task": 0.91,
    "deadline": 0.94,
    "materials": 0.88,
    "entry": 0.82
  },
  "suggestedSubtasks": ["完成策划书大纲", "补齐痛点数据", "检查模板格式"],
  "suggestedReminderPolicy": {
    "beforeHours": [24, 2],
    "sameDayVoice": true
  }
}
```

### 5.3 小V追问接口

请求：

```json
{
  "question": "这周最早要交什么？",
  "userId": "demo_user",
  "cardIds": ["card_001"],
  "timezone": "Asia/Shanghai"
}
```

响应：

```json
{
  "answer": "最早是AIGC初赛策划书，5月11日8:00。你还缺竞品对比和原型说明。",
  "relatedCardIds": ["card_001"],
  "suggestedActions": [
    {
      "type": "OPEN_CARD",
      "cardId": "card_001"
    }
  ]
}
```

### 5.4 Function Calling 预留

Android 端和后端都可以按以下函数名预留能力：

```text
createLearningCard(card)
updateLearningCard(cardId, patch)
createReminder(cardId, reminderPolicy)
calendarCreateEvent(cardId, deadline)
ttsSpeak(text)
mergeDuplicateCards(primaryCardId, duplicateCardId)
```

初赛阶段这些函数可以只写日志或更新本地数据；后续接入 vivo 能力时再替换为真实调用。

## 6. 开发阶段安排

### 阶段 1：Android 最小闭环

目标：不依赖网络，完整演示 PPT 中的核心闭环。

任务：

1. 建立 model、repository、service 分层。
2. 实现样例输入页。
3. 实现 mock OCR/ASR 文本输出。
4. 实现 mock 字段抽取 JSON。
5. 实现识别确认页。
6. 实现行动卡详情页。
7. 实现本地任务库。
8. 实现首页最近 DDL 和待确认数量。
9. 实现小V追问的本地规则问答。

完成标准：

- 可以从样例通知生成一张行动卡。
- 可以修改字段并确认。
- 首页可以看到最新 DDL。
- 小V可以回答“这周最早要交什么”。

### 阶段 2：演示体验增强

目标：让初赛 demo 看起来像真实手机应用。

任务：

1. 完善 UI 样式，贴近 PPT 原型。
2. 增加多条样例通知库。
3. 增加状态：待确认、进行中、已完成、已丢弃。
4. 增加材料勾选状态。
5. 增加提醒策略展示。
6. 增加本地通知模拟或 `AlarmManager`。
7. 整理演示脚本和截图。

完成标准：

- 评委能在 1 分钟内看懂“通知变行动”的价值。
- App 不依赖后端也能稳定演示。

### 阶段 3：真实输入接入

目标：让输入更接近真实使用场景。

任务：

1. 支持从系统分享进入 App，接收截图或文本。
2. 支持手动粘贴班群通知。
3. 支持系统语音识别入口或语音文本导入。
4. 预留 OCR 服务接口。
5. 预留 ASR 服务接口。

完成标准：

- 用户可以从外部把通知交给 App。
- mock 服务和真实服务可以通过接口切换。

### 阶段 4：后端与大模型接入

目标：替换 mock 数据源，接入真实抽取、问答和同步。

任务：

1. 后端实现 `/extract`、`/cards`、`/assistant/ask` 等接口。
2. Android 新增 `RemoteBackendApi`。
3. 增加网络错误、加载态、重试机制。
4. 将用户纠错结果回传后端。
5. 后端保存高校通知样本，为后续微调准备数据。

完成标准：

- Android 不改页面流程，只替换 service/repository 实现。
- 后端可以沉淀抽取样本和用户纠错数据。

### 阶段 5：vivo 能力路线

目标：对齐 PPT 中复赛、决赛规划。

任务：

1. 接入端侧 OCR/ASR 或 vivo 可用识别能力。
2. 敏感截图和语音先端侧识别与脱敏。
3. 接入蓝心大模型做字段抽取和追问。
4. 接入系统级提醒、日历、TTS 能力。
5. 使用高校通知样本优化抽取准确率、优先级和提醒策略。

完成标准：

- 作品从 mock demo 升级为可落地的手机 AI 助手能力。

## 7. 近期执行清单

建议下一步按这个顺序开发：

1. 把 `MainActivity` 从欢迎页改成首页容器。
2. 新建 `LearningActionCard`、`SourceEvidence`、`ExtractedTask` 等 model。
3. 新建 `MockBackendApi`，返回 PPT 中的样例抽取结果。
4. 新建识别确认页面，先用 Java 代码布局，后续再拆 XML。
5. 确认后写入 `LocalLearningCardRepository`。
6. 新建行动卡详情页，展示子任务、材料、DDL、提醒策略。
7. 新建小V追问页，用本地规则回答固定问题。
8. 最后再补 UI 精修、样例库、演示截图和 README。

## 8. 风险与取舍

- 不建议初赛第一步就做完整后端，否则容易牺牲可演示闭环。
- 不建议先追求真实 OCR/ASR，应该先把识别确认和行动卡体验做完整。
- 不建议把大模型结果直接写入任务库，必须保留用户确认页，体现可信任和可纠错。
- 后端接口要先定义，但 Android 首版应允许完全离线演示。
- 日期解析要统一使用绝对时间和时区，避免“5月11日8:00”在不同年份或地区产生歧义。

## 9. 当前版本交付物

当前计划阶段应交付：

- Android 可运行 demo。
- 学习行动卡核心数据结构。
- mock 字段抽取接口。
- 识别确认页。
- 行动卡详情页。
- 首页 DDL 摘要。
- 小V追问页。
- 后端 API 契约文档。

这一版做完后，再进入真实 OCR/ASR、后端、大模型、vivo 系统能力接入。
