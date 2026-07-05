# 小V学习任务官

小V学习任务官是一套面向学生的 Android 学习任务管理系统。它把群通知、截图、语音等非结构化信息转换为可确认、可规划、可提醒、可追踪的学习行动卡，并通过“小V”对话提供任务查询、计划调整和学习陪伴。

当前仓库已形成可运行的 Android 客户端、FastAPI 后端和 Docker/Nginx 部署方案。任务、计划、聊天记录和学习数据默认保存在手机本地；后端负责比赛账号鉴权、vivo OCR/ASR/大模型接入和 AI 请求治理。

> 文档基于 2026-07-04 的实际代码整理。早期开发计划中仍保留 Mock 阶段记录，判断当前能力时以本文件和实际实现为准。

## 1. 项目目标

学生收到的学习要求通常散落在班群文字、截图、语音和平台通知中，容易出现漏记、时间理解错误、不会安排和临近截止才发现等问题。本项目希望完成下面的闭环：

```text
文字通知 / 通知截图 / 老师语音
            ↓
      OCR / ASR / 文本输入
            ↓
   AI 字段抽取 + 确定性校验
            ↓
      用户确认和补充信息
            ↓
 学习行动卡 + 子任务 + 计划 + 提醒
            ↓
 首页风险提示 / 专注执行 / 小V追问 / 学习统计
```

设计重点不是让 AI 直接修改用户数据，而是让 AI 生成有证据、可校验、需确认的建议。真正的任务变更仍由 Android 端在用户确认后执行。

## 2. 当前能力

| 模块 | 已实现能力 | 当前实现 |
|---|---|---|
| 账号 | 邀请码注册、登录、JWT 会话、过期处理 | FastAPI + SQLite + PyJWT + Argon2 |
| 通知输入 | 文字、图片、PCM/WAV 文件、按住说话录音 | Android 文件选择器与本地 PCM 录音 |
| 智能识别 | 任务标题、课程、DDL、提交入口、材料、子任务、置信度和证据 | vivo OCR/ASR/LLM + 后端确定性时间与证据校验 |
| 识别确认 | 编辑字段、补全缺失信息、字段来源标记、合法性校验 | Fragment + ViewModel + Repository 双层校验 |
| 任务管理 | 新建、查询、开始、完成、取消、删除、子任务切换 | 本地 SQLite 事务 |
| 时间规划 | 预计用时、时段建议、冲突检测、备选时间、多计划块 | 本地规则规划 + 小V动态规划提案 |
| 系统提醒 | 精确闹钟、通知、取消联动、重启与升级后恢复 | AlarmManager + BroadcastReceiver |
| 专注执行 | 25 分钟专注、暂停、继续、结束、真实时长记录 | 本地持久化会话与前台计时状态 |
| 首页 | 待办/逾期分组、风险建议、主动关心、分钟级刷新 | SQLite 聚合 + 本地规则计算 |
| 小V | 流式问答、语音转写、失败重试、任务操作提案 | FastAPI 流式代理 + Function Calling |
| 学习数据 | 个人资料、学习统计、数据导出、清除学习数据 | 本地 SQLite 与系统文档选择器 |
| 部署 | AMD64 镜像、反向代理、健康检查、HTTPS 和证书续期 | Docker Compose + Nginx + Certbot |

尚未完成的边界见[第 13 节](#13-当前边界与后续方向)。

## 3. 两条核心业务链路

### 3.1 通知变成学习行动卡

1. 用户登录后，从首页进入通知输入页。
2. 用户输入文字、选择通知图片、上传音频，或直接按住说话。
3. Android 通过异步 Service 调用后端：
   - 文字：大模型抽取任务字段；
   - 图片：vivo OCR 获取原文，再执行字段抽取；
   - 音频：vivo ASR 转写，再执行字段抽取。
4. 后端对 DDL、原文证据和结构化字段进行校验，避免把发布日期、原定日期等误当截止时间。
5. 用户在确认页修改标题、课程、DDL、材料、子任务、预计用时和提醒设置。
6. Repository 在 `diskIO` 单线程事务中写入任务、子任务和提醒。
7. 数据库成功后，在后台调用 `AlarmManager`；提醒失败不会回滚已经保存的任务。
8. 最终回到任务页和首页，展示任务、风险、计划和提醒状态。

### 3.2 小V对话驱动任务操作

1. Android 把用户消息、最近对话、当前任务快照、稳定 `taskId` 和 `operationId` 发给后端。
2. 后端统一判断本轮是普通回答、需要澄清，还是任务操作/学习规划提案。
3. 普通回答直接流式展示；操作提案在 Android 弹出目标任务、字段和值的确认界面。
4. 用户可以确认、取消，或补充约束后重新生成方案。
5. 用户确认后，Android Repository 执行真实 SQLite/提醒操作。
6. `operationId` 与业务数据在同一事务中记录，重试不会重复创建任务、计划或专注会话。

## 4. 系统架构

```text
┌──────────────────────── Android 客户端 ────────────────────────┐
│ XML UI / Fragment                                              │
│          ↓                                                     │
│ ViewModel + LiveData<AppResult<T>>                             │
│          ↓                                                     │
│ Repository：业务编排、事务、一致性、线程切换                  │
│          ↓                         ↓                           │
│ DAO + SQLiteOpenHelper        可替换 Service 接口              │
│ 本地任务/计划/聊天/统计        AI、ASR、提醒、规划、鉴权       │
│                                    ↓                           │
│                         HttpURLConnection / AlarmManager       │
└───────────────────────────────┬────────────────────────────────┘
                                │ HTTPS + JWT
┌───────────────────────────────▼────────────────────────────────┐
│ FastAPI 后端                                                    │
│ API Router → 鉴权/限流 → 领域服务 → vivo LLM / OCR / ASR      │
│                    ↓                                           │
│              账号 SQLite（仅账号数据）                         │
└───────────────────────────────┬────────────────────────────────┘
                                │ Docker 内部网络
                    Nginx → FastAPI → 健康检查
```

### 4.1 Android 分层

| 层 | 主要职责 | 关键约束 |
|---|---|---|
| UI | 展示、输入、权限申请、页面跳转 | 不直接访问数据库或系统调度服务 |
| ViewModel | 暴露 `LiveData<AppResult<T>>`，转发 Repository 结果 | 不持有 Activity，不绕过 Repository |
| Repository | 业务编排、事务、空结果语义、系统服务联动 | 所有 public 方法使用异步回调 |
| DAO | 同步执行单表或关联表 SQL | 只能由 Repository 在 `diskIO` 中调用 |
| Service | OCR、ASR、问答、规划、鉴权、提醒等可替换能力 | 天然异步能力从接口层就采用异步签名 |
| ServiceLocator | 懒加载并缓存应用级依赖 | 只保存 Application Context，不承载业务逻辑 |

统一结果类型为：

```text
LOADING  请求进行中
SUCCESS  请求完成且数据有效
EMPTY    请求完成但业务数据为空
ERROR    请求未完成
```

数据库与系统服务组成的复合操作遵循“数据库事实优先”：数据库失败才返回 `ERROR`；数据库成功后，即使提醒调度失败，也返回带部分失败信息的 `SUCCESS`，确保 UI 与真实落库状态一致。

### 4.2 线程模型

- `diskIO`：单线程执行全部 SQLite 读写，保证写入串行化。
- `networkIO`：多线程执行 HTTP、OCR/ASR/大模型和可能阻塞的系统服务调用。
- `mainThread`：只负责 LiveData/UI 回调。
- `NotificationManager.notify()` 只负责轻量通知展示，可由当前回调线程直接触发。
- `ReminderReceiver` 不同步查询数据库，而是调用标准异步 Repository 接口。

### 4.3 数据归属

| 数据 | 存储位置 | 说明 |
|---|---|---|
| 账号、密码哈希 | 后端 `auth.db` | 密码只保存 Argon2 哈希 |
| JWT 会话 | Android SharedPreferences | 使用异步 `apply()` 持久化 |
| 学习任务、子任务、提醒 | Android SQLite | 设备本地为当前业务事实源 |
| 计划、专注会话、操作幂等记录 | Android SQLite | 与任务操作保持事务一致性 |
| 聊天记录、个人资料、统计基础数据 | Android SQLite | 后端不保存完整学习档案 |
| vivo AppKey、JWT 密钥、邀请码 | 后端环境变量 | 不进入 APK，不提交仓库 |

## 5. Android 客户端

### 5.1 技术栈

| 项目 | 配置 |
|---|---|
| 语言 | Java 17 |
| UI | XML Layout + Material Components |
| Minimum SDK | API 24（Android 7.0） |
| Compile / Target SDK | API 35 |
| 构建 | Gradle 8.11.1 + Android Gradle Plugin 8.9.0，Groovy DSL |
| 状态传递 | ViewModel 思路 + LiveData + `AppResult<T>` |
| 数据库 | SQLiteOpenHelper，当前数据库版本 13 |
| 并发 | ExecutorService + Handler(MainLooper) |
| 网络 | HttpURLConnection |
| 依赖管理 | 轻量 `ServiceLocator` |
| 系统能力 | AlarmManager、NotificationManager、BroadcastReceiver、文档选择器、录音 |

### 5.2 页面

| 页面 | 主要功能 |
|---|---|
| `AuthActivity` | 注册、登录、恢复会话、处理鉴权过期 |
| `MainActivity` | 首页、任务、小V、我的等主导航容器 |
| `HomeFragment` | 今日任务、逾期任务、风险建议、主动提示、分钟级刷新 |
| `InputFragment` | 文字/图片/音频输入、长按录音、识别状态和失败反馈 |
| `ConfirmFragment` | 字段确认、证据来源、DDL 校验、计划预览和保存 |
| `TaskFragment` | 状态筛选、任务操作、子任务、专注计时 |
| `AskVFragment` | 流式对话、语音转写、任务/规划提案确认、失败重试 |
| `MineFragment` | 个人资料、学习统计、提醒设置、数据导出与清除 |

### 5.3 本地数据库

数据库文件名为 `xiaov_task.db`，主要表如下：

| 表 | 职责 |
|---|---|
| `learning_card` | 学习行动卡、DDL、来源证据、预计时长、计划与完成状态 |
| `sub_task` | 行动卡的有序子任务 |
| `reminder` | 本地提醒、状态及外部事件 ID 预留 |
| `chat_message` | 对话内容、请求状态、失败信息 |
| `user_profile` | 用户本地学习资料 |
| `focus_session` | 专注开始、暂停、结束和实际时长 |
| `task_operation` | Function Calling 操作幂等记录 |
| `study_plan_block` | 一个任务对应的多个独立执行时间块 |

数据库升级采用增量迁移；`external_event_id` 和 `external_source` 已预留给未来系统日历同步。

### 5.4 提醒一致性

- `PendingIntent.requestCode` 使用 `Reminder.id`，支持一张行动卡拥有多个提醒。
- 保存任务时先提交 SQLite，再检查权限并调度系统提醒。
- 完成、取消、删除任务时同步取消关联提醒，避免孤儿 Alarm。
- 系统目标已经不存在时，取消操作按幂等成功处理。
- 开机、应用升级、精确闹钟权限变化后，通过恢复协调器重建有效提醒。

## 6. FastAPI 后端

### 6.1 技术栈

| 项目 | 配置 |
|---|---|
| 运行时 | Python 3.12 |
| Web 框架 | FastAPI + Uvicorn |
| 配置 | Pydantic Settings + `.env` |
| 上游 HTTP | httpx |
| ASR 上游 | websockets |
| 鉴权 | JWT + pwdlib Argon2 |
| 账号数据库 | SQLite |
| 测试 | pytest |
| 外部 AI | vivo LLM、OCR、实时短语音 ASR |

后端按任务类型路由模型：快速抽取和普通对话使用轻量模型，复杂规划与结构修复使用推理模型；可选灾备模型默认关闭。模型名只由后端配置，Android 不指定模型。

### 6.2 API

统一前缀为 `/api/v1`。

| 方法 | 路径 | 作用 | 鉴权 |
|---|---|---|---|
| `GET` | `/health` | 服务健康检查 | 否 |
| `POST` | `/auth/register` | 邀请码注册并返回 JWT | 否 |
| `POST` | `/auth/login` | 登录并返回 JWT | 否 |
| `GET` | `/auth/me` | 获取当前账号 | 是 |
| `POST` | `/ai/notice/recognize` | 识别文字通知 | 是 |
| `POST` | `/ai/notice/recognize-image` | OCR 图片并抽取任务 | 是 |
| `POST` | `/ai/notice/recognize-audio` | ASR 音频并抽取任务 | 是 |
| `POST` | `/ai/audio/transcribe` | 只转写小V语音输入 | 是 |
| `POST` | `/ai/chat` | 普通聚合式问答 | 是 |
| `POST` | `/ai/chat/stream` | 流式问答 | 是 |
| `POST` | `/ai/task/parse-action` | 解析任务操作和学习规划提案 | 是 |

除健康检查和注册/登录外，AI 请求需要携带：

```http
Authorization: Bearer <access_token>
```

比赛部署默认采用进程内限流：每用户每分钟请求数、每用户并发数和全局并发数均可配置。该实现面向单容器、单 Uvicorn worker；多 worker 或横向扩容时应迁移到 Redis 等共享限流存储。

### 6.3 AI 安全边界

- AppKey 只保存在后端。
- 大模型生成的是回复或提案，不直接连接 Android SQLite。
- 任务变更由用户二次确认后在客户端执行。
- DDL 等高风险字段要求原文证据，并通过确定性逻辑复核。
- 后端限制图片、音频大小与音频格式，拒绝把压缩音频伪装为 PCM/WAV。
- 真实模型评测与普通单元测试分离，避免 CI 意外消耗额度。

## 7. 仓库结构

```text
code/
├── Android/                         # Android Java 客户端
│   └── app/src/
│       ├── main/java/com/example/xiaovtask/
│       │   ├── app/                 # Application
│       │   ├── common/              # AppResult、AppCallback
│       │   ├── constant/            # 状态、Key、ReasonCode
│       │   ├── data/local/          # SQLiteOpenHelper 与 DAO
│       │   ├── di/                  # ServiceLocator
│       │   ├── model/               # 领域模型与复合操作结果
│       │   ├── receiver/            # 提醒触发与恢复
│       │   ├── repository/          # 异步业务编排
│       │   ├── service/             # AI、ASR、问答、规划、提醒、鉴权
│       │   ├── ui/                  # Activity、Fragment、ViewModel、Adapter
│       │   └── util/                # 执行器、校验、风险和时间算法
│       └── test/                    # JVM 单元测试
├── backend/                         # FastAPI 服务
│   ├── app/
│   │   ├── api/                     # 路由与依赖
│   │   ├── core/                    # 配置与安全
│   │   ├── data/                    # 账号数据库
│   │   ├── schemas/                 # 请求/响应模型
│   │   └── services/                # AI、OCR、ASR、鉴权、限流和业务服务
│   ├── evals/                       # 真实模型评测集和脚本
│   └── tests/                       # pytest 测试
├── deploy/                          # Docker Compose、Nginx、Certbot、部署脚本
├── docs/                            # 计划、验收、开发日志、面试记录
├── CLAUDE.md                        # 项目开发铁律
└── README.md                        # 本文档
```

## 8. 本地运行

### 8.1 环境要求

- Android Studio，Android SDK 35
- JDK 17
- Python 3.12
- 一台 Android 7.0 及以上设备或模拟器
- 使用真实 AI 能力时，需要有效的 vivo AppID/AppKey

### 8.2 启动后端

```bash
cd backend
python3.12 -m venv .venv
source .venv/bin/activate
pip install -r requirements-dev.txt
cp .env.example .env
```

至少为注册与真实 AI 调用配置以下变量：

```text
VIVO_APP_ID=...
VIVO_APP_KEY=...
JWT_SECRET=至少32字符的随机值
REGISTRATION_INVITE_CODE=...
```

不要提交 `.env`。启动服务：

```bash
uvicorn app.main:app --reload --host 0.0.0.0 --port 8000
```

验证：

```bash
curl http://127.0.0.1:8000/api/v1/health
```

接口文档默认位于 `http://127.0.0.1:8000/docs`。

### 8.3 连接 Android

USB 真机或支持 `adb reverse` 的模拟器可执行：

```bash
adb reverse tcp:8000 tcp:8000
```

构建 Debug：

```bash
cd Android
./gradlew assembleDebug -PXIAOV_BACKEND_URL=http://127.0.0.1:8000
```

Debug 还保留 `127.0.0.1:8000` 和模拟器 `10.0.2.2:8000` 开发回退地址。Release 只使用 `XIAOV_BACKEND_URL` 指定的单一地址，防止账号凭据被发送到开发回退端点。

## 9. 构建与测试

### 9.1 Android

```bash
cd Android
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
```

Android 单元测试主要覆盖：

- 风险、压力、专注时长和学习统计计算；
- 时间空档、冲突检测和计划校验；
- 学习行动卡输入校验与任务状态变更策略；
- Function Calling 卡片构建、主动消息和 ViewModel 行为；
- 录音文件、录音会话和提醒恢复策略。

### 9.2 后端

```bash
cd backend
source .venv/bin/activate
python -m pytest -q
```

后端测试覆盖健康检查、鉴权、限流、通知识别、问答、任务操作、模型路由、vivo OCR/ASR 适配和生产配置。

真实模型评测需要显式配置密钥后手工运行：

```bash
cd backend
PYTHONPATH=. .venv/bin/python evals/evaluate_ai_core.py
```

该评测会产生真实远程调用和额度消耗，不属于普通测试命令。

完整人工验收步骤见 [`docs/demo-acceptance-checklist.md`](docs/demo-acceptance-checklist.md)。

## 10. Release 与生产部署

Release 构建必须显式提供唯一后端地址：

```bash
cd Android
./gradlew assembleRelease -PXIAOV_BACKEND_URL=https://<后端地址>
```

生产后端采用：

```text
Internet → Nginx :443 → FastAPI :8000
                         ↓
                 Docker 持久化卷/auth.db
```

部署方案具备：

- `linux/amd64` 后端镜像；
- 非 root 用户运行；
- 只读容器根文件系统；
- 后端端口不直接暴露到公网；
- Docker 健康检查和日志轮转；
- Nginx HTTPS 反向代理；
- Certbot IP 证书申请与自动续期；
- 账号 SQLite 命名卷持久化。

详细步骤见 [`deploy/README.md`](deploy/README.md)。更新镜像时只能替换镜像和容器，不能删除保存 `auth.db` 的 volume。

## 11. 关键配置

### 11.1 后端环境变量

| 类型 | 变量 |
|---|---|
| vivo | `VIVO_APP_ID`、`VIVO_APP_KEY`、模型名、OCR/ASR 地址与超时 |
| JWT | `JWT_SECRET`、`JWT_ISSUER`、`JWT_EXPIRE_MINUTES` |
| 注册 | `REGISTRATION_INVITE_CODE`、`MAX_REGISTERED_USERS` |
| 限流 | `AI_RATE_LIMIT_PER_MINUTE`、`AI_MAX_CONCURRENT_PER_USER`、`AI_MAX_CONCURRENT_GLOBAL` |
| 存储 | `AUTH_DATABASE_PATH` |

完整模板见 [`backend/.env.example`](backend/.env.example)。

### 11.2 Android 构建参数

`XIAOV_BACKEND_URL` 必须以 `http://` 或 `https://` 开头，末尾斜杠会在构建时去除。正式部署应优先使用 HTTPS；当前仓库仍为比赛临时 HTTP 演示保留明文网络能力，上线前应恢复 Release 禁止明文并验证证书链。

## 12. 项目必须保持的工程原则

1. 主线程不执行数据库、文件、网络或可能阻塞的跨进程系统调用。
2. SQLite 写入统一走 `AppExecutors.diskIO` 单线程。
3. Repository 的 public 方法统一使用 `AppCallback<T>` 异步签名。
4. UI 不直接创建 DAO、Repository、Scheduler，也不二次判断集合是否为空。
5. 数据库与系统服务的两段式操作以数据库结果为事实源。
6. 所有真实系统能力在执行前先检查可用性，权限申请只发生在 UI 层。
7. 任务删除、取消、完成必须联动撤销提醒，取消操作保持幂等。
8. Mock 与真实实现共享接口，替换能力时不改上层业务流程。
9. 用户可见错误必须反馈，异常不能静默吞掉。
10. 每个功能完成后同步维护 `docs/dev-log.md` 和 `docs/interview-notes.md`。

完整规范见 [`CLAUDE.md`](CLAUDE.md)。

## 13. 当前边界与后续方向

当前版本仍有以下明确边界：

- 通知来源以用户主动输入文字、图片和语音为主，尚未接入 Android 系统通知监听和具体学习平台。
- 学习任务与聊天数据保存在单设备本地，尚无多设备同步、云备份和协同能力。
- 提醒以 `AlarmManager` 为主；系统日历字段已经预留，但 CalendarProvider 双向同步尚未实现。
- 后端账号库与进程内限流按比赛规模设计；多实例部署需要迁移共享数据库和 Redis 限流。
- AI 能力依赖网络和 vivo 服务额度，仍需持续扩充真实模型回归集与失败降级策略。
- Release 当前保留比赛阶段明文 HTTP 兼容配置，正式公开发布前必须完成 HTTPS 收口。
- 自动采集通知涉及隐私、权限和平台合规，接入前需要补充明确授权、来源提示和数据最小化策略。

建议后续优先级：

1. 完成 HTTPS 强制与发布配置自动校验。
2. 增加 Android 仪器测试，覆盖确认、权限、Alarm 触发和数据库迁移。
3. 引入可观测性：请求 ID、结构化日志、关键链路耗时和匿名错误统计。
4. 设计可选的加密同步层，而不是直接把本地学习数据搬到账号服务。
5. 在用户授权和系统兼容性验证后接入系统通知或学习平台来源。

## 14. 相关文档

- [`docs/demo-acceptance-checklist.md`](docs/demo-acceptance-checklist.md)：完整 Demo 人工验收清单
- [`docs/V1_FINAL_DEVELOPMENT_PLAN.md`](docs/V1_FINAL_DEVELOPMENT_PLAN.md)：V1 功能设计与里程碑
- [`docs/dev-log.md`](docs/dev-log.md)：逐功能开发记录和测试结果
- [`docs/interview-notes.md`](docs/interview-notes.md)：技术要点与面试复盘
- [`backend/README.md`](backend/README.md)：后端配置、AI 接口和评测细节
- [`deploy/README.md`](deploy/README.md)：生产部署、证书、更新与回滚

