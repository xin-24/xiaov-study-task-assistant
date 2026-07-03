# 小V对话失败状态与重试

## 修改了哪些文件

- Android/app/src/main/java/com/example/xiaovtask/constant/ChatMessageStatus.java
- Android/app/src/main/java/com/example/xiaovtask/model/ChatMessage.java
- Android/app/src/main/java/com/example/xiaovtask/data/local/DBHelper.java
- Android/app/src/main/java/com/example/xiaovtask/data/local/ChatMessageDao.java
- Android/app/src/main/java/com/example/xiaovtask/repository/ChatRepository.java
- Android/app/src/main/java/com/example/xiaovtask/repository/SqliteChatRepository.java
- Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVViewModel.java
- Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVFragment.java
- Android/app/src/main/java/com/example/xiaovtask/ui/ask/ChatMessageAdapter.java
- Android/app/src/main/res/layout/item_chat_message.xml
- Android/app/src/main/res/values/strings.xml

## 核心实现流程

1. 发送问题时，在一个 SQLite 事务内写入用户消息和小V占位消息；两条消息共享 requestId。
2. 用户消息标记为 success，小V占位消息标记为 pending。
3. 流式回答成功后，Repository 将小V消息更新为 success 并写入回答内容。
4. 网络或后端失败时，Repository 将小V消息标记为 failed，保存错误原因但不把错误原因写入聊天正文。
5. Adapter 对 failed 消息展示“发送失败”和“重试”按钮；点击后使用原 requestId 对应的用户问题重新请求，并将同一条小V消息改回 pending。
6. 页面加载聊天记录时，会把当前进程中没有活跃请求的 pending 消息恢复为 failed，处理应用被终止后遗留的“正在思考”。
7. 发送给模型的历史上下文只查询 status=success 的消息，不再依赖错误文本关键词过滤。

## 为什么这样设计

消息状态是结构化数据，能稳定区分正常回答、生成中和请求失败；相比匹配“无法连接后端”等字符串，不会因文案变化把错误当作上下文。requestId 将一轮用户提问和小V回答关联起来，因此重试不会新增重复的用户消息。SQLite 仍通过 AppExecutors.diskIO 单线程访问，网络调用仍由 AskVService 异步处理，保持现有分层与线程约束。

## 如何测试

1. 正常发送问题：应依次看到“正在思考”、流式回答、最终回答；重新进入页面后回答仍存在。
2. 停止 Python 后端或移除 VIVO_APP_KEY 后发送：应显示“发送失败”和“重试”，错误文案不应作为小V正常回答保存。
3. 恢复后端后点击重试：原用户问题不重复插入，同一条小V气泡重新进入“正在思考”并成功更新。
4. 在小V生成期间强制结束 App，再启动并进入小V：遗留 pending 消息应变为可重试失败消息。
5. 点击清空后，迟到的网络回调不应重新写出已删除的消息。
6. 已执行 `./gradlew :app:compileDebugJavaWithJavac` 与 `./gradlew :app:testDebugUnitTest`，均通过。

## 遇到问题如何优化

Gradle 首次在受限环境中无法访问 ~/.gradle 缓存，授权缓存访问后完成编译和单元测试。当前客户端无法主动取消 HttpURLConnection 请求；清空聊天后通过忽略已删除消息的迟到回调避免错误提示。后续可为 AskVService 增加可取消请求句柄，进一步节省离开页面后的网络与模型开销。

## 后续优化点

- 为聊天记录增加分页，避免长对话每次加载全部消息。
- 对流式片段做节流，只刷新最后一条消息，减少 RecyclerView 抖动。
- 仅在用户表达任务操作关键词时调用 parseAction，降低模型请求次数。
- 将错误码映射为更细的网络、鉴权和超时提示。

# 小V流式回答打字机展示

## 修改了哪些文件

- Android/app/src/main/java/com/example/xiaovtask/ui/ask/ChatMessageAdapter.java
- Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVFragment.java

## 核心实现流程

1. RemoteAskVService 仍按 SSE 分片把累计回答交给页面，不改变网络协议和数据库写入逻辑。
2. AskVFragment 在 STREAMING 状态调用 Adapter 的 submitStreamingMessages，而不是每次调用全量 submitMessages。
3. Adapter 保存当前小V消息的目标文本，通过 Handler 每 24ms 输出一个 Unicode 字符，并只调用 notifyItemChanged 更新最后一条气泡。
4. 网络分片比动画快时，新的文本会进入目标内容队列；网络分片较慢时，队列播完后等待下一段。
5. 最终 SUCCESS 到达时，Adapter 先播放剩余字符，再一次性切换为最终成功消息状态。
6. Fragment 销毁或静态列表刷新时，Adapter 移除 Handler 回调，避免旧页面继续刷新。

## 为什么这样设计

模型流式协议以 token 或片段为单位返回，不能保证逐字到达。将“网络接收”和“视觉展示”分离后，既保留真实流式响应的低等待时间，又能稳定地实现逐字效果。动画逻辑放在 Adapter，属于纯 UI 展示层；Repository、SQLite 和后端继续只负责数据，不会因视觉效果承担额外职责。

## 如何测试

1. 发送一个较长问题，确认小V回答以连续逐字方式出现，而非每段突然跳出。
2. 网络较快时，确认回答会持续播放，直到最终消息完整显示。
3. 在回答播放中离开小V页面再返回，确认没有崩溃、没有旧页面继续刷新。
4. 回答生成后再次发送新问题，确认旧回答会恢复完整内容，新回答开始新的打字机播放。
5. 已执行 `./gradlew :app:testDebugUnitTest`，构建和现有单元测试通过。

## 遇到问题如何优化

如果每收到一个网络分片都重新安排 Handler，会在模型高频返回时不断延后首字符显示。因此增加 typewriterFrameScheduled 标记，只保留一个待执行动画帧，让网络分片持续进入队列而不阻塞展示。若低端设备仍有掉帧，可把单帧输出改为 2 到 3 个字符，或将间隔提高到 32ms。

## 后续优化点

- 仅当用户停留在列表底部时自动滚动，避免阅读历史消息时被拉回底部。
- 使用 ListAdapter/DiffUtil 替换静态消息的 notifyDataSetChanged。
- 为“正在输入”增加三个点动画，区分尚未收到首个字符和正在逐字展示。

# 小V流式气泡换行滚动

## 修改了哪些文件

- Android/app/src/main/java/com/example/xiaovtask/ui/ask/ChatMessageAdapter.java
- Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVFragment.java

## 核心实现流程

1. Adapter 在绑定小V气泡后，通过 TextView.post 等待文本布局完成。
2. 读取实际 lineCount，与该 ViewHolder 上一次的行数比较。
3. 只有新增可见行时，调用 OnStreamLineWrapListener 通知 Fragment。
4. Fragment 复用 scrollToLatestMessage，将 RecyclerView 滚到最新消息；逐字但未换行时不滚动。

## 为什么这样设计

逐字更新时气泡高度会在换行处增长。如果只更新最后一条 Item 而不处理列表位置，长回答可能在可视区域内压住历史内容。根据 TextView 的实际行数触发滚动，比每个字符都滚动更准确，也避免频繁滚动带来的抖动。

## 如何测试

1. 发送一段会超过一行的长回答，确认每次换行后历史消息正常上推，最新文字始终可见。
2. 发送短回答，确认不会出现无意义的连续滚动。
3. 快速流式返回长回答，确认没有恢复整列表刷新，页面仍能平滑展示。
4. 已执行 `./gradlew :app:compileDebugJavaWithJavac`，构建通过。

## 遇到问题如何优化

TextView 的实际换行数只能在布局完成后获取，因此不能在 setText 后立即判断。使用 post 延迟到布局阶段读取 lineCount，并用 ViewHolder 的消息 id 防止复用后的旧回调作用于新消息。

## 后续优化点

- 仅在用户原本停留在列表底部时自动滚动；用户主动向上阅读历史时停止自动滚动。
- 改用 RecyclerView 的滚动状态判断，展示“有新消息”提示而非强制滚动。

# Demo收口权限、首页口径与验收清单

## 修改了哪些文件

- Android/app/build.gradle
- Android/app/src/main/java/com/example/xiaovtask/ui/main/MainActivity.java
- Android/app/src/main/java/com/example/xiaovtask/ui/home/HomeDashboardState.java
- Android/app/src/main/java/com/example/xiaovtask/ui/home/HomeFragment.java
- Android/app/src/main/res/layout/fragment_home.xml
- Android/app/src/main/res/values/strings.xml
- Android/app/src/test/java/com/example/xiaovtask/ui/home/HomeDashboardStateTest.java
- docs/demo-acceptance-checklist.md
- docs/dev-log.md
- docs/interview-notes.md

## 核心实现流程

1. MainActivity 改为 ComponentActivity，并通过 ActivityResultLauncher 请求 Android 13+ 的 POST_NOTIFICATIONS 权限。
2. 用户拒绝通知权限时，UI 层给出 Toast 提示；提醒保存流程不因此中断。
3. 首页状态模型新增 endedCount，让 DONE 和 ENDED 分开统计。
4. 首页第四个概览格从“总任务”改为“已结束”，避免把逾期结束任务误显示成完成成果。
5. 逾期未完成列表同时接纳已自动转为 ENDED 的任务，以及尚未刷新状态但 DDL 已过的 TODO/DOING 任务。
6. 新增 HomeDashboardStateTest 固化 DONE、ENDED、逾期未完成的统计关系。
7. 新增 demo-acceptance-checklist.md，覆盖文本输入、图片识别、保存任务、提醒权限、专注、小V失败重试等演示路径。

## 为什么这样设计

通知权限属于危险权限，必须由 UI 层发起请求；使用 ActivityResultLauncher 符合 Android 生命周期和项目规范。首页统计需要表达真实任务状态：DONE 代表用户主动完成，ENDED 代表截止后未完成或已结束，两者不能合并，否则 Demo 会把逾期未完成伪装成完成。手动验收清单用于把当前阶段目标固定下来，避免继续无边界扩功能。

## 如何测试

1. 已新增 HomeDashboardStateTest，验证 DONE 只进入已完成、ENDED 进入已结束和逾期未完成。
2. 执行 Android 编译与单元测试：`./gradlew :app:compileDebugJavaWithJavac :app:testDebugUnitTest`。
3. 执行后端测试：`backend/.venv/bin/python -m pytest -q`。
4. 真机或模拟器按 docs/demo-acceptance-checklist.md 完成人工验收。

## 遇到问题如何优化

首页原本只有四个概览位，若同时保留总任务和新增已结束会挤压移动端空间，因此先把“总任务”替换为更有演示价值的“已结束”。后续如果需要总数，可在标题或二级信息中补充，不影响核心风险判断。

## 后续优化点

- 在提醒保存成功但通知权限被拒绝时，确认页可增加更明确的权限引导按钮。
- 精确闹钟权限可在 SaveCardResult.needPermission 分支中跳转系统设置。
- 首页可以增加“总任务 = 待办 + 进行中 + 已完成 + 已结束 + 已取消”的二级说明。

# 后端多模型路由与通知抽取升级

## 修改了哪些文件

- backend/app/core/config.py
- backend/app/services/llm_router.py
- backend/app/services/local_chat_responder.py
- backend/app/services/vivo_llm.py
- backend/app/services/notice_recognition.py
- backend/app/services/task_action_service.py
- backend/app/api/chat.py
- backend/app/main.py
- backend/app/schemas/chat.py
- backend/.env.example
- backend/README.md
- backend/tests/test_chat.py
- backend/tests/test_notice.py
- backend/tests/test_llm_routing.py
- backend/tests/test_task_action.py
- backend/tests/manual_vivo_stream_check.py
- Android/app/src/main/java/com/example/xiaovtask/service/ask/RemoteAskVService.java
- Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVViewModel.java
- Android/app/src/test/java/com/example/xiaovtask/ui/ask/AskVViewModelTest.java
- docs/dev-log.md
- docs/interview-notes.md

## 核心实现流程

1. Android 只上传消息和流式开关，不再传入模型名称。
2. 后端 LlmRouter 将通知抽取、任务意图和普通对话路由到 Lite + disabled，将规划类对话和通知修复路由到 Pro + enabled。
3. 通知抽取先解析 Lite 的结构化输出；JSON 或 Pydantic 校验失败时，最多调用一次 Pro 修复。
4. 大模型网关根据模型协议生成 thinking 或 enable_thinking 参数，按 vivo 部署示例为每次请求附加 UUID `request_id`，复用 HTTP 连接并记录模型、场景、总耗时和首字时间。
5. 429、5xx、网络异常和空回答视为可重试错误；默认同模型有限重试，开启灾备后改用 Qwen。
6. 任务变更意图按竞赛文档将 API 定义写入 system，解析 `<APIs>...</APIs>` Function Calling 结果；Android 匹配本地任务并要求用户确认后才执行。
7. 精确问候由后端本地回复，Android 仅在命中任务变更关键词时调用任务操作解析，避免普通问答发起第二次模型请求。

## 为什么这样设计

模型选择属于服务端运行策略，不应由 Android 版本决定。Lite 关闭思考能降低常规任务的等待时间，Pro 只在结构失败或复杂规划时参与，避免过度调用。通知保留现有日期归一化、置信度处理和用户确认页，模型不成为数据库事实源。

## 如何测试

1. 在 backend 目录执行 `.venv/bin/python -m pytest -q`，25 个测试通过。
2. 执行 `./gradlew :app:compileDebugJavaWithJavac :app:testDebugUnitTest`，Android 编译与单元测试通过。
3. 单元测试覆盖普通/规划对话路由、客户端模型字段忽略、Doubao/Qwen 思考参数、UUID `request_id`、Function Calling 解析、可重试错误、Qwen 灾备、Lite 失败升级 Pro 和 Android 任务操作请求筛选。
4. 使用已配置的 vivo 账号完成真实流式冒烟：Lite + disabled 约 2.97 秒完成，Pro + enabled 约 8.63 秒完成。
5. 使用“数学作业做完了”完成真实 Function Calling 冒烟，成功解析为 `complete` 和目标“数学作业”。

## 遇到问题如何优化

旧客户端仍可能上传 model 字段，因此 Schema 暂时保留该字段但网关明确忽略，避免客户端绕过路由。流式请求如已输出部分内容则不自动重试，防止用户收到重复回答。

## 后续优化点

- 用真实通知样本建立标注集，统计关键字段准确率和 Pro 升级率。
- 将调用日志接入时序指标系统，观察首字时间和 P95 耗时。
- 当生产数据证明有必要时再开启 Qwen 灾备，不为“模型更多”提前增加运维复杂度。

# Android Kotlin 重复类启动修复

## 修改了哪些文件

- Android/app/build.gradle
- docs/dev-log.md
- docs/interview-notes.md

## 核心实现流程

1. 通过 `dependencyInsight` 确认 `androidx.activity:activity:1.8.2` 带入 `kotlin-stdlib:1.8.22`。
2. 确认 Lifecycle 传递依赖的 Coroutines `1.6.4` 同时带入 `kotlin-stdlib-jdk7/jdk8:1.6.21`。
3. 在 App 依赖中引入 `kotlin-bom:1.8.22`，将 Kotlin 标准库组件统一到 `1.8.22`。
4. 重新执行重复类检查、Debug APK 构建和单元测试。

## 为什么这样设计

Kotlin 1.8 已把原 `jdk7/jdk8` 包的实现合并进 `kotlin-stdlib`。新版 `stdlib` 与旧版拆分包同时进入 APK 会产生重复 class。用 BOM 在依赖解析阶段统一整组 Kotlin 组件，比全局排除包更稳健，也能保留 AndroidX 的完整传递依赖。

## 如何测试

1. 修复前执行 `./gradlew :app:checkDebugDuplicateClasses --stacktrace`，稳定复现 Kotlin 重复类失败。
2. 修复后执行 `./gradlew :app:dependencyInsight --configuration debugRuntimeClasspath --dependency org.jetbrains.kotlin:kotlin-stdlib-jdk8`，确认 `1.6.21 -> 1.8.22`。
3. 执行 `./gradlew :app:checkDebugDuplicateClasses :app:assembleDebug :app:testDebugUnitTest`，38 个任务构建成功。

## 遇到问题如何优化

项目本身是 Java，但 AndroidX 依然会传递引入 Kotlin 运行库，因此不能仅搜索直接依赖。使用 `dependencyInsight` 追踪完整来源后，再选择版本对齐策略。

## 后续优化点

- 升级 AndroidX 时同步检查 Kotlin 依赖树，避免再次出现标准库跨主版本混用。
- CI 中保留 `checkDebugDuplicateClasses` 和 `assembleDebug` 作为 Android 基础验证。

# 比赛账号注册与 JWT 鉴权

## 修改了哪些文件

- 后端配置与依赖：`backend/requirements.txt`、`backend/.env.example`、`backend/app/core/config.py`、`backend/app/core/security.py`
- 后端账号持久化：`backend/app/data/auth_database.py`、`backend/app/services/auth_service.py`
- 后端接口与鉴权依赖：`backend/app/api/auth.py`、`backend/app/api/dependencies.py`、`backend/app/main.py`、`backend/app/schemas/auth.py`
- 后端测试与说明：`backend/tests/conftest.py`、`backend/tests/test_auth.py`、`backend/README.md`
- Android 鉴权模型与分层：`AuthSession.java`、`AuthService.java`、`RemoteAuthService.java`、`AuthSessionStore.java`、`AuthHeaderProvider.java`、`AuthRepository.java`、`DefaultAuthRepository.java`
- Android UI：`AuthActivity.java`、`AuthViewModel.java`、`activity_auth.xml`、`strings.xml`、`AndroidManifest.xml`、`MainActivity.java`
- Android 网络接入：`BackendUrlProvider.java`、`RemoteAskVService.java`、`RemoteNoticeAnalyzer.java`、`ServiceLocator.java`、`AppConstants.java`
- Android 校验与构建：`AuthInputValidator.java`、`AuthInputValidatorTest.java`、`Android/app/build.gradle`、`InputFragment.java`

## 核心实现流程

1. 用户使用邀请码、用户名和密码调用 `/api/v1/auth/register`；已有用户调用 `/api/v1/auth/login`。
2. 后端将用户名规范化为小写，使用 Argon2 保存密码哈希，在独立 `auth.db` 中只保存比赛账号，不上传或保存 Android 本地任务。
3. 注册或登录成功后，后端签发带 `sub`、`iat`、`exp`、`iss` 的 HS256 JWT，默认有效期 7 天。
4. FastAPI 在路由注册时为全部 `/ai/*` 接口统一增加 Bearer 鉴权依赖；健康检查和 `/auth/*` 保持公开。
5. Android 首次启动进入 AuthActivity，通过 AuthViewModel 和 AuthRepository 调用异步 AuthService；成功会把 Token 和过期时间写入私有 SharedPreferences。
6. RemoteAskVService 和 RemoteNoticeAnalyzer 使用统一 AuthHeaderProvider 注入 `Authorization: Bearer`；收到 401 后清除会话并发送应用内鉴权失效事件，由 MainActivity 返回登录页。
7. Manifest 关闭应用备份，避免 JWT 随系统备份迁移；当前比赛版限定一个安装实例绑定一个账号，不开放账号切换。

## 为什么这样设计

比赛规模约 20 人，账号写入频率很低，独立 SQLite 足以满足单容器、单 Uvicorn worker 的鉴权需求，不必提前引入 PostgreSQL 或 Redis。密码哈希和 JWT 使用成熟库，避免自己实现密码学。后端在路由层统一鉴权，新增 AI 接口不会因忘记手写校验而裸露。Android 保留 Service、Repository、ViewModel、UI 分层，网络和 SharedPreferences 都不在 Activity 中直接操作，也没有把 Activity Context 缓存在单例中。

## 如何测试

1. 在 `backend` 执行 `.venv/bin/python -m pytest -q`，30 项测试通过；新增测试覆盖邀请码、重复用户名、密码哈希、错误密码、JWT 访问 AI 接口和 `/auth/me`。
2. 在 `Android` 执行 `./gradlew test lint`，Debug/Release Java 编译、单元测试和 Android Lint 全部通过。
3. Android 新增纯计算测试，覆盖合法登录、注册缺少邀请码、非法用户名和过短密码。
4. 手工验收时需要先在 `.env` 配置至少 32 字符的 `JWT_SECRET` 和 `REGISTRATION_INVITE_CODE`，再验证注册后自动进入主页、重启免登录、伪造 Token 返回 401 并回到登录页。

## 遇到问题如何优化

新增 Python 依赖首次安装因受限网络失败，授权下载后完成 PyJWT、pwdlib 和 Argon2 安装。完整 Android Lint 发现动态广播缺少非导出标志，以及原有文件选择代码的持久化权限常量无法被静态分析；分别改用 `ContextCompat.RECEIVER_NOT_EXPORTED` 和明确的只读授权常量后通过。后端测试通过依赖覆盖隔离“原接口行为测试”和“真实鉴权集成测试”，避免每个旧测试重复创建账号。

## 后续优化点

- 服务器 IP 确定后增加 IP SAN 证书和 Android release 信任配置，公网环境不通过 HTTP 传密码和 Token。
- 增加每用户单请求、全局 AI 并发和登录失败频控；多 worker 时再把频控状态迁移到 Redis。
- Docker 部署时把 `auth.db` 所在目录挂载为持久化卷，并通过 Secret 注入 JWT 密钥和邀请码。
- 如未来支持账号切换，必须为本地任务增加账号隔离，或在换号前明确确认并清空本地数据。
- 比赛后可使用 Android Keystore 进一步保护本地 Token，并增加服务端 Token 撤销与刷新机制。

# Android Release HTTPS 加密传输

## 修改了哪些文件

- `Android/app/build.gradle`
- `Android/gradle.properties`
- `Android/app/src/main/AndroidManifest.xml`
- `Android/app/src/debug/AndroidManifest.xml`
- `Android/app/src/main/res/xml/network_security_config.xml`
- `Android/app/src/debug/res/xml/network_security_config.xml`
- `backend/.gitignore`
- `backend/README.md`
- `docs/dev-log.md`
- `docs/interview-notes.md`

## 核心实现流程

1. 将原来 defaultConfig 中全局共享的三个 HTTP 地址移动到 debug buildType，本地仍支持 adb reverse、Android 模拟器和局域网联调。
2. release buildType 清空两个开发回退地址，只从 `XIAOV_BACKEND_URL` 接收唯一生产地址，并在 Gradle 配置阶段强制要求 `https://` 前缀。
3. 未传生产地址时使用不可路由的 TEST-NET 地址 `https://192.0.2.1:8443`，让误构建的 Release 包连接失败，而不是把密码和 JWT 发往旧开发服务。
4. 主 Manifest 将 `usesCleartextTraffic` 改为 false，并引用 Release Network Security Config；配置只信任系统 CA 且拒绝所有明文流量。
5. Debug 使用 Manifest 和同名资源覆盖，单独允许 HTTP 和用户安装的调试 CA，不削弱 Release 策略。
6. 后端文档增加 IP SAN 证书要求、Uvicorn 直接 TLS 启动方式、Release APK 构建命令和自签名证书处理边界。

## 为什么这样设计

比赛开发仍依赖模拟器和局域网 HTTP，若直接全局关闭会破坏现有联调；但正式 APK 不应携带 `127.0.0.1`、`10.0.2.2` 或旧局域网地址。通过 buildType 和资源覆盖隔离环境，Debug 保持效率，Release 同时受到“构建期 URL 校验”和“Android 系统网络策略”两层保护。服务器 IP 尚未确定，因此不写死虚假生产 IP，也不采用信任所有证书的危险实现。

## 如何测试

1. 执行 `./gradlew test lint assembleDebug assembleRelease -PXIAOV_BACKEND_URL=https://203.0.113.10:8443`，93 个 Gradle 任务成功完成。
2. 检查 Debug BuildConfig，确认仍包含三个 HTTP 开发地址。
3. 检查 Release BuildConfig，确认仅 `BACKEND_BASE_URL=https://203.0.113.10:8443`，另外两个地址为空。
4. 检查合并 Manifest，确认 Debug `usesCleartextTraffic=true`、Release `usesCleartextTraffic=false`。
5. 使用 `-PXIAOV_BACKEND_URL=http://203.0.113.10:8000` 执行 Gradle，确认构建因非 HTTPS 地址被拒绝。

## 遇到问题如何优化

首次构建时 Debug Manifest 与主 Manifest 的 `usesCleartextTraffic` 属性发生合并冲突。Debug 属于明确的高优先级覆盖，因此增加 `tools:replace` 声明后，Manifest Merger 能稳定生成两个不同策略的变体。当前没有真实服务器 IP 和证书，无法进行端到端 TLS 握手测试；代码选择安全失败，并把证书准备步骤留到服务器确定后完成。

## 后续优化点

- 服务器 IP 确定后签发 `subjectAltName=IP:<真实IP>` 的证书，并完成真机 TLS 握手测试。
- 如果只能使用私有 CA，将 CA 公钥作为 Release 专用 trust anchor 加入 APK；绝不关闭主机名或证书校验。
- Docker 部署时由 Nginx/Caddy/云负载均衡终止 TLS，并验证 SSE 不被代理缓冲。
- 建立证书到期提醒和轮换流程，避免比赛期间证书过期。

# 比赛版 AI 请求限流

## 修改了哪些文件

- `backend/app/core/config.py`
- `backend/app/services/ai_request_limiter.py`
- `backend/app/api/dependencies.py`
- `backend/app/main.py`
- `backend/.env.example`
- `backend/README.md`
- `backend/tests/conftest.py`
- `backend/tests/test_rate_limit.py`
- `docs/dev-log.md`
- `docs/interview-notes.md`

## 核心实现流程

1. 用户通过 JWT 鉴权后，FastAPI 的统一 AI 路由依赖使用 userId 向 AiRequestLimiter 申请请求租约。
2. 限流器在一个线程锁内清理该用户 60 秒滑动窗口之外的时间戳，再依次检查每分钟次数、用户并发和全局并发。
3. 默认每用户每分钟最多 8 次、每用户同时最多 2 次、单进程全局同时最多 8 次。
4. 获取租约成功才进入聊天、任务解析、文字识别、OCR 或 ASR 接口；超限直接返回 HTTP 429 和 Retry-After，不调用 vivo 服务。
5. 普通响应结束或异常退出后在 finally 释放并发名额；SSE 响应通过 yield 依赖把租约保留到流式响应完成。
6. 服务启动阶段创建限流器，任何小于等于 0 的配置都会使启动失败，避免无效配置静默上线。

## 为什么这样设计

当前比赛约 20 人并计划单容器、单 Uvicorn worker，使用线程安全的进程内状态即可，不需要 Redis。滑动窗口比固定分钟桶更不容易在整点边界瞬间放大流量。项目对任务操作语句会并行调用问答和意图解析，因此用户并发设为 2；若设为 1，会把正常功能误判为滥用。全局并发 8 用于保护共享 vivo AppKey 和上游容量，其余请求快速得到 429，避免在服务器内无限堆积。

## 如何测试

1. 执行 `.venv/bin/python -m pytest -q`，33 项后端测试通过。
2. 新增测试覆盖滑动窗口达到上限、61 秒后恢复、用户并发上限、全局并发上限、释放租约后恢复，以及 API 返回 429 和 Retry-After。
3. 执行 `.venv/bin/python -m compileall -q app` 和 `git diff --check`，语法与补丁格式通过。
4. 执行 Android `./gradlew test lint`，Debug/Release 编译、单元测试和 Lint 通过，确认客户端能继续处理后端错误响应。

## 遇到问题如何优化

最初按通用建议考虑“每用户并发 1”，审查 Android AskVViewModel 后发现任务操作关键词会同时触发 chat 和 parse-action，两者都是合法请求，因此调整为 2。测试使用 FastAPI dependency override 为每个用例提供独立限流器，避免滑动窗口状态跨测试污染。完整回归没有新增失败，仅保留现有 TestClient 第三方弃用警告。

## 后续优化点

- 真实 20 用户压测后根据 vivo 账号上游并发限制调整全局 8 的配置。
- 增加登录失败频控，降低密码猜测风险；当前限流只覆盖已登录 AI 接口。
- 增加 429 次数、当前活跃数、等待时间和上游 429 的监控指标。
- 多 worker 或多容器部署前迁移到 Redis 原子计数或网关限流，不能继续依赖各进程独立内存。
- 如果需要让 20 人请求都最终执行，可在后续增加有界队列；当前策略是容量满时快速失败。

# vivo 实时短语音 ASR 接入

## 修改了哪些文件

- 后端协议与音频处理：`backend/app/services/vivo_asr.py`、`backend/app/services/audio_pcm.py`
- 后端接口与配置：`backend/app/api/audio.py`、`backend/app/core/config.py`、`backend/.env.example`、`backend/requirements.txt`
- 后端测试与说明：`backend/tests/test_vivo_asr.py`、`backend/README.md`
- Android 上传与界面：`RemoteNoticeAnalyzer.java`、`InputFragment.java`、`fragment_input.xml`、`strings.xml`
- 项目记录：`docs/dev-log.md`、`docs/interview-notes.md`

## 核心实现流程

1. Android 登录用户选择 16kHz、16bit、单声道 PCM/WAV 文件，通过现有 HTTPS 后端接口上传。
2. FastAPI 使用流式读取累计音频，超过 2MB 立即返回 413，避免 `request.body()` 无上限聚合；随后验证 WAV 头并提取裸 PCM。
3. 后端按登录 userId 和 JWT issuer 哈希出稳定的 32 位 vivo `user_id`，避免向上游暴露本地自增账号 ID。
4. VivoAsrService 通过 WSS 建连，携带 Bearer AppKey 和文档要求的 URL 参数，发送 started JSON。
5. PCM 按 1280 字节/40ms 分帧，最后一帧不足时补静音，音频结束和连接结束分别发送 `--end--`、`--close--`。
6. 发送和接收使用两个 asyncio Task 并发执行，持续读取 started、中间结果和错误包，按 reformation 规则聚合文本，收到 is_last 后返回最终结果。
7. ASR 转写文本继续交给 NoticeRecognitionService 抽取任务字段，Android 进入原有识别确认页。

## 为什么这样设计

vivo 的接口是实时 WebSocket 协议，原实现却调用不存在于本次文档契约中的 HTTP+Base64 地址，无法可靠上线。本次把供应商协议集中在后端，AppKey 不进入 APK，Android 也不用直接维护第三方 WebSocket。上游使用 WSS，配合 Android Release 到后端的 HTTPS，形成两段加密传输。发送和接收并发可避免中间结果堆满 WebSocket 接收队列；2MB 和 60 秒双重限制既符合短语音能力边界，也降低内存滥用风险。

## 如何测试

1. 执行 `backend/.venv/bin/python -m pytest -q`，40 项后端测试通过；ASR 新增 7 项测试覆盖 WAV 规范化、格式拒绝、WSS 参数、started 报文、补帧、结束标记、账号映射和上传上限。
2. 使用 vivo 官方 demo 自带 `test.wav` 和本地配置的 AppKey 做真实 WSS 验收，成功返回转写“玩游戏呢，明天再说。”。
3. 执行 Android `./gradlew test lint assembleDebug`，69 个任务成功，单元测试、Debug/Release Java 编译、Lint 和 Debug APK 构建通过。
4. 执行 `backend/.venv/bin/python -m compileall -q app tests`，Python 语法检查通过。

## 遇到问题如何优化

官方 demo 使用明文 `ws://`，但实际 WSS 端点可用；用无效凭据握手得到 HTTP 401，确认 TLS 链路有效后改为强制 `wss://`。运行环境还设置了 SOCKS 代理，而 websockets 未安装代理插件，因此生产客户端显式使用直连，避免环境代理导致 ImportError。官方 demo 会丢弃不足 1280 字节的尾帧，本实现改为补零，避免丢失最后不足 40ms 的语音。Android 原 60 秒读取超时不足以覆盖 60 秒实时发送和后续任务抽取，因此调整为 150 秒。

## 后续优化点

- 当前是文件上传后由后端实时回放给 vivo；若需要边说边显示，增加 AudioRecord、RECORD_AUDIO 权限和客户端流式状态机。
- 真实多人测试后记录 ASR 首字、最终结果和整条“ASR+任务抽取”的 P50/P95，按数据调整 75 秒上游超时。
- Docker 部署时验证容器 DNS、系统 CA 和出站 443；如服务器必须走代理，再显式配置受支持的 HTTPS/SOCKS 代理依赖。
- 当前 AI 全局并发上限为 8，长音频会较久占用租约；比赛压测后可为 ASR 单独设置更小并发或有界队列。
- 图片接口仍使用 `request.body()` 和 8MB 后置检查；本次只修复了音频上传的有界读取，图片上传可复用同一限流读取器。

# Android 真机提醒可靠性修复

## 修改了哪些文件

- 提醒持久化与异步仓库：`ReminderDao.java`、`ReminderRepository.java`、`SqliteReminderRepository.java`
- Alarm 调度与恢复：`AlarmReminderScheduler.java`、`ReminderRestorePolicy.java`、`ReminderRestoreCoordinator.java`
- 系统广播：`ReminderReceiver.java`、`ReminderRestoreReceiver.java`、`AndroidManifest.xml`
- 权限与通知展示：`PermissionUtil.java`、`NotificationUtil.java`、`MainActivity.java`、`ConfirmFragment.java`、`MineViewModel.java`
- 依赖与常量资源：`ServiceLocator.java`、`AppConstants.java`、`strings.xml`、`ic_notification.xml`
- 测试与记录：`ReminderRestorePolicyTest.java`、`docs/dev-log.md`、`docs/interview-notes.md`

## 核心实现流程

1. 保存任务前后台检查通知权限、应用通知总开关和 Android 12+ 精确闹钟权限；权限不足时任务仍先写入 SQLite，并由 ConfirmFragment 通过 MainActivity 的 ActivityResultLauncher 打开对应系统权限页。
2. 权限满足后使用 `setExactAndAllowWhileIdle(RTC_WAKEUP)` 注册提醒，PendingIntent 继续以 Reminder.id 生成稳定 requestCode，并增加固定 action 防止身份混淆。
3. ReminderReceiver 收到 Alarm 广播后调用 `goAsync()`，异步查询提醒；只处理 pending 状态，尝试显示通知后把本次 Alarm 消费记录更新为 fired，最后调用 PendingResult.finish()。
4. 通知使用新的高优先级渠道、振动、提醒类别、私密锁屏可见性和独立白色小图标；点击通知先进入 AuthActivity，由现有会话检查决定进入主页或登录页。
5. SQLite 保留所有 pending 提醒。开机完成、APK 覆盖升级、精确闹钟权限重新授予时，ReminderRestoreReceiver 在后台启动恢复协调器。
6. 恢复策略只选取 `status=pending && remindTime>now` 的记录，再逐个重新注册 Alarm；过期、已触发、已取消提醒不会重复弹出。
7. MainActivity 启动、通知权限授予或从系统提醒设置返回后也会执行一次幂等恢复，覆盖应用曾被强停后重新打开等情况。

## 为什么这样设计

原 ReminderReceiver 在 `onReceive()` 返回后继续异步查数据库，却没有使用 `goAsync()`，真机进入后台时进程可能在通知发出前被回收。AlarmManager 的注册还会在设备重启后丢失，原项目没有从 SQLite 恢复；精确闹钟权限不足时 UI 也只显示一句 Toast，没有真正跳到设置页。修复后 SQLite 是提醒事实源，AlarmManager 是可重建的系统投影，系统事件或应用启动均可幂等恢复。高优先级新渠道使用新 ID，是因为 Android 已创建渠道的重要级别不能由应用代码强行升级。

## 如何测试

1. 执行 `./gradlew test lint assembleDebug`，69 个 Gradle 任务成功，Debug/Release 单元测试、Java 编译、Lint 和 Debug APK 构建通过。
2. 新增 3 项恢复策略测试，覆盖只恢复未来 pending、当前时刻视为过期、null 集合安全处理；每个构建变体共 26 项单元测试通过。
3. 检查合并 Manifest，确认包含 `RECEIVE_BOOT_COMPLETED`、ReminderReceiver 和三类恢复 action。
4. 真机手工验收：创建 2–3 分钟后触发的提醒，熄屏等待；再分别验证设备重启、撤销后重新授予精确闹钟权限、覆盖安装新 APK 后，未来提醒仍会触发且只触发一次。
5. Android 13+ 还需分别验证首次通知权限允许和拒绝；拒绝后保存任务应出现权限提示，授予后 pending 提醒应自动恢复。

## 遇到问题如何优化

广播接收器不能直接同步访问数据库，但普通异步回调又可能超过 `onReceive()` 生命周期，因此使用 `goAsync()` 延长广播处理窗口，并用 AtomicBoolean 确保每条路径只调用一次 finish。通知渠道一旦创建后应用不能提高其 importance，所以没有复用旧的默认级别渠道，而是创建 `xiaov_task_reminder_v2`。恢复可能由应用启动和系统广播同时触发，但相同 PendingIntent 的重新注册是覆盖更新，因此保持幂等，不引入重复闹钟。

## 后续优化点

- 当前开发环境没有连接真机，必须按上述清单在目标 vivo/其他 Android 设备上完成实际熄屏、重启和省电模式验收。
- vivo、小米等厂商可能额外限制自启动或后台活动，应用无法静默绕过；比赛设备应手动允许自启动、后台运行并将电池策略设为“不限制”。
- Android 的“强行停止”语义会阻止应用接收广播，任何普通应用都不能绕过；用户重新打开应用后，本实现会恢复未来提醒。
- 可增加“发送一分钟测试提醒”入口和提醒诊断页，展示通知总开关、渠道级别、精确闹钟权限及最近一次调度/触发时间。
- 如未来提醒处理超过约 10 秒，应把长任务转交 WorkManager；当前数据库查询、通知和状态回写保持在广播允许的短窗口内。

# 后端 Docker 生产部署配置

## 修改了哪些文件

- 后端镜像：`backend/Dockerfile`、`backend/.dockerignore`
- 后端运行安全：`backend/app/core/config.py`、`backend/app/main.py`、`backend/tests/test_production_config.py`
- 依赖拆分：`backend/requirements.txt`、`backend/requirements-dev.txt`
- 生产编排：`deploy/compose.prod.yml`、`deploy/.env.example`、`deploy/backend.env.example`、`deploy/.gitignore`
- Nginx 与 TLS：`deploy/nginx/http-only.conf`、`deploy/nginx/https.conf`
- 部署脚本：`build-and-push-backend.sh`、`start-bootstrap.sh`、`request-ip-certificate.sh`、`activate-https.sh`、`renew-ip-certificate.sh`
- 生产地址与说明：`Android/gradle.properties`、`backend/README.md`、`deploy/README.md`
- 项目记录：`docs/dev-log.md`、`docs/interview-notes.md`

## 核心实现流程

1. ARM64 Mac 使用 Docker Buildx 固定 `--platform linux/amd64` 构建后端镜像并推送到镜像仓库，适配 x86_64 腾讯云服务器。
2. Dockerfile 使用 Python 3.12 slim，只复制 requirements 和 app，创建 UID 10001 非 root 用户，并固定单 Uvicorn worker。
3. `.dockerignore` 采用允许列表，`.env`、测试缓存、本地数据库、证书和整个无关工作区不会进入构建上下文。
4. 服务器 Compose 从镜像仓库拉取后端，根文件系统只读，仅 `/tmp` 和 `/app/data` 可写；`auth.db` 保存到命名卷，容器替换不删除账号。
5. 后端只 expose 8000 到 Docker 网络，不映射宿主机端口。Nginx 是唯一公网入口，发布 80/443，并把 HTTPS 请求反向代理到 backend:8000。
6. 首次启动使用 HTTP-only Nginx，只暴露 ACME Challenge 路径；Certbot 5.4 使用 shortlived Webroot 流程申请 `124.220.76.94` IP 证书，成功后切换 HTTPS Nginx。
7. 证书续期脚本每次执行 `certbot renew` 后 reload Nginx，部署文档要求每 6 小时由 cron 调用，以覆盖约 6 天有效期的 IP 证书。
8. `APP_ENV=production` 时启动前检查 JWT_SECRET、邀请码、vivo AppID/AppKey 和 WSS 地址，配置不完整就拒绝服务。
9. Android Release 地址固定为 `https://124.220.76.94`，Debug 的本机和模拟器地址保持不变。

## 为什么这样设计

服务器只有约 2GB 内存且暂不配置 Swap，因此把跨架构构建放在 Mac，服务器只执行 pull 和 run。后端使用 SQLite 和进程内限流，多 worker 会产生写竞争和每进程独立计数，所以生产 CMD 明确固定一个 worker。Nginx 与后端分离后，8000 不暴露公网，TLS 私钥也不会进入业务镜像。证书申请采用 HTTP Bootstrap 与 HTTPS 正式配置两阶段，避免 Nginx 在证书文件尚不存在时启动失败。

## 如何测试

1. 执行 `backend/.venv/bin/python -m pytest -q`，43 项测试通过，新增 3 项测试覆盖本地环境放行、生产缺少密钥拒绝启动、完整生产配置通过。
2. 对 5 个部署脚本执行 `bash -n`，语法检查通过。
3. 用示例环境文件生成临时部署副本并执行 `docker compose config --quiet`，生产 Compose 解析通过。
4. 执行 Android `./gradlew test lint assembleRelease`，76 个任务成功；生成的 Release BuildConfig 只包含 `https://124.220.76.94`，开发回退地址为空。
5. 执行 `docker buildx build --platform linux/amd64 --load` 完成实际跨架构构建；镜像检查确认为 `linux/amd64`，默认运行用户为 `10001:10001`。
6. 以 `APP_ENV=production` 但不提供密钥启动容器，应用按预期拒绝启动并列出缺失配置。
7. 提供完整测试配置后启动容器，`/api/v1/health` 返回 `status=ok` 与 `environment=production`；容器内 `id` 确认后端以非 root 用户运行，SIGINT 后 Uvicorn 优雅退出。

## 遇到问题如何优化

Docker Hub 鉴权在校园网下发生 reset/timeout，导致首次构建无法拉取基础镜像。为了不使用来源不明的加速站，改用 AWS Public ECR 中的 Docker Official Images Python 镜像，并固定 `linux/amd64` manifest digest，最终完成可重复构建和容器验证。本机首次跨架构启动较慢，但应用启动、内置健康检查和宿主机访问均正常。

## 后续优化点

- 上云后补做 SQLite 命名卷持久化验收：注册测试账号、替换后端容器、再次登录，确认账号数据仍存在。
- 创建腾讯云 TCR 私有仓库并分别在 Mac 与服务器执行交互式 `docker login`；凭据不得写入脚本或 Git。
- 首次上云先走 Certbot Staging，再申请 Production，验证证书 SAN、Android 真机 TLS 握手和自动续期日志。
- 定期备份 `xiaov-task_backend_data` 卷中的 auth.db，并实测镜像标签回滚；禁止使用漂移的 latest 标签。
- 当前图片 OCR 接口仍需改成有界流式读取，避免 8MB 后置检查之前由 `request.body()` 完整聚合。

# Android Release 临时 HTTP 公网接入

## 修改了哪些文件

- 生产地址与构建校验：`Android/gradle.properties`、`Android/app/build.gradle`
- Android 明文网络策略：`Android/app/src/main/AndroidManifest.xml`、`Android/app/src/main/res/xml/network_security_config.xml`
- 部署说明：`backend/README.md`、`deploy/README.md`
- 开发记录：`docs/dev-log.md`、`docs/interview-notes.md`

## 核心实现流程

1. Release 唯一后端地址改为 `http://124.220.76.94:18080`，继续清空 adb reverse 和局域网回退地址。
2. Gradle 生产地址校验改为只接受 `http://` 或 `https://`，仍拒绝缺少协议的无效地址。
3. Release Manifest 和 Network Security Config 同时允许 cleartext，使 Android 9+ 能访问已公开的 18080 端口。
4. Debug 环境原有的本机、模拟器和局域网地址保持不变。

## 为什么这样设计

当前是约 20 人使用的比赛临时部署，用户明确选择暂不申请 IP HTTPS 证书，后端已通过宿主机 18080 映射到容器 8000。客户端仍只保留一个生产地址，避免公网请求失败时将密码或 Token 发给开发回退服务。这是明确接受传输风险的临时方案，不把高位端口当作加密或安全边界。

## 如何测试

1. 在 Mac 访问 `http://124.220.76.94:18080/api/v1/health`，返回 `status=ok` 和 `environment=production`。
2. 执行 `./gradlew test lint assembleRelease`，76 个 Gradle 任务成功。
3. 检查 Release BuildConfig，确认 `BACKEND_BASE_URL=http://124.220.76.94:18080`，两个开发回退地址为空。
4. 检查 Release 合并 Manifest 与打包资源，确认 `usesCleartextTraffic=true` 和 `cleartextTrafficPermitted=true`。
5. 成功生成 `app-release-unsigned.apk`。

## 遇到问题如何优化

原 Release 同时有 Gradle HTTPS 前缀检查、Manifest 明文开关和 Network Security Config 三层约束，只修改 `gradle.properties` 会在构建期失败，或在运行期被 Android 拒绝。本次同步调整并检查最终构建产物，确保源文件与 Release 行为一致。

## 后续优化点

- HTTP 会明文传输登录密码、Bearer Token、语音、OCR 图片和对话，比赛结束后应优先恢复 HTTPS。
- 切换 HTTPS 时同步恢复 Gradle 强制 `https://`、Manifest `usesCleartextTraffic=false` 和 Network Security Config `cleartextTrafficPermitted=false`。
- 高位端口只能减少部分随机扫描噪声，不能防止端口扫描、窃听、重放或中间人攻击。
- 发布给用户前还需完成 Release 正式签名和真机端到端验收。

# Android直接语音输入与ASR识别

## 修改了哪些文件

- Android/app/src/main/AndroidManifest.xml
- Android/app/src/main/java/com/example/xiaovtask/di/ServiceLocator.java
- Android/app/src/main/java/com/example/xiaovtask/service/asr/VoiceRecorder.java
- Android/app/src/main/java/com/example/xiaovtask/service/asr/PcmVoiceRecorder.java
- Android/app/src/main/java/com/example/xiaovtask/service/asr/PcmWavFile.java
- Android/app/src/main/java/com/example/xiaovtask/ui/main/MainActivity.java
- Android/app/src/main/java/com/example/xiaovtask/ui/input/InputViewModel.java
- Android/app/src/main/java/com/example/xiaovtask/ui/input/InputFragment.java
- Android/app/src/main/res/layout/fragment_input.xml
- Android/app/src/main/res/values/strings.xml
- Android/app/src/test/java/com/example/xiaovtask/service/asr/PcmWavFileTest.java
- docs/demo-acceptance-checklist.md
- docs/dev-log.md
- docs/interview-notes.md

## 核心实现流程

1. 输入页点击“开始语音输入”，由 MainActivity 的 ActivityResultLauncher 在 UI 层请求 RECORD_AUDIO 权限。
2. 权限通过后，InputViewModel 调用 VoiceRecorder 异步接口；PcmVoiceRecorder 在 AppExecutors.networkIO 中启动 AudioRecord。
3. AudioRecord 按 16kHz、16bit、单声道采集 PCM，后台写入缓存 WAV；录音期间通过 AppResult.STREAMING 驱动按钮切换为“停止并识别”。
4. 用户停止或达到 60 秒上限后，录音服务补全 WAV 头并返回 Uri；InputViewModel 自动调用现有 NoticeRepository.analyzeNoticeAudio。
5. RemoteNoticeAnalyzer 继续上传 WAV 到后端，后端完成 vivo ASR 转写和通知字段抽取，成功后进入原有识别确认页。
6. 离开输入页时调用 cancelRecording，停止麦克风并删除未完成缓存；原有 PCM/WAV 文件选择入口保留为独立按钮。

## 为什么这样设计

后端已经具备 PCM/WAV 上传、vivo ASR 和字段抽取闭环，因此客户端只新增可替换的录音能力，不重复实现识别协议。危险权限只由 UI 层发起；AudioRecord 和文件 IO 全部在统一后台线程执行；ServiceLocator 仍是全局依赖唯一入口。录音使用后端原生要求的 16kHz 单声道 PCM WAV，避免引入转码库和压缩格式兼容问题。

## 如何测试

1. 新增 PcmWavFileTest，校验 RIFF/WAVE/data 标识、采样率、声道数、位深、数据长度和文件总长度。
2. 执行 `./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease`，Debug/Release 构建与 27 个 Android 单元测试通过。
3. 执行 `backend/.venv/bin/python -m pytest -q`，43 个后端测试通过，存在 1 条 TestClient 依赖弃用警告。
4. 检查 Debug 合并 Manifest，确认包含 RECORD_AUDIO 和可选 microphone feature。
5. 当前执行环境无法建立 ADB 真机连接，仍需按 demo-acceptance-checklist.md 在真机验证授权、开始/停止、60 秒自动结束和识别确认页跳转。

## 遇到问题如何优化

录音开始与页面销毁可能发生在不同后台任务中。若只在 AudioRecord 初始化后标记活跃，快速离开页面会出现取消先执行、录音后启动的竞态；当前在录音任务入队前先占用状态，使取消请求可以拦截尚未初始化的录音。录音少于半秒时直接提示，不把近似空音频提交给 ASR。

## 后续优化点

- 真机补充不同品牌设备的 AudioRecord 初始化、权限永久拒绝和来电抢占测试。
- 增加实时音量或录音时长展示，让用户更明确地感知麦克风状态。
- 如需边说边出字，可把整段 WAV 上传升级为客户端到后端的流式 ASR 会话。
- 为录音状态增加可保留的 AndroidX ViewModel，进一步完善旋转屏幕时的状态恢复。

# 小V语音提问ASR输入

## 修改了哪些文件

- 后端纯转写接口：`backend/app/api/audio.py`、`backend/app/main.py`、`backend/app/schemas/audio.py`
- Android ASR 与共享录音状态：`Android/app/src/main/java/com/example/xiaovtask/service/asr/AsrService.java`、`RemoteAsrService.java`、`VoiceRecordingSession.java`
- 二进制内容上传复用：`Android/app/src/main/java/com/example/xiaovtask/util/ContentUriBodyWriter.java`、`RemoteNoticeAnalyzer.java`
- 依赖与常量：`Android/app/src/main/java/com/example/xiaovtask/di/ServiceLocator.java`、`constant/AppConstants.java`
- 通知输入复用：`Android/app/src/main/java/com/example/xiaovtask/ui/input/InputViewModel.java`、`InputFragment.java`
- 小V页面：`Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVViewModel.java`、`AskVFragment.java`、`Android/app/src/main/res/layout/fragment_ask_v.xml`、`strings.xml`
- 测试与文档：`backend/tests/test_vivo_asr.py`、`Android/app/src/test/java/com/example/xiaovtask/service/asr/VoiceRecordingSessionTest.java`、`backend/README.md`、`docs/demo-acceptance-checklist.md`、`docs/dev-log.md`、`docs/interview-notes.md`

## 核心实现流程

1. 小V输入栏点击“语音”，沿用 MainActivity 的 ActivityResultLauncher 在 UI 层申请麦克风权限。
2. AskVViewModel 与 InputViewModel 都通过 VoiceRecordingSession 管理开始、停止、取消和晚到回调，再复用同一个 VoiceRecorder 接口。
3. 小V录音完成后，RemoteAsrService 在 networkIO 上传 WAV 到 `/api/v1/ai/audio/transcribe`。
4. 后端复用音频大小限制、PCM/WAV 规范化和 VivoAsrService，只返回转写文本，不触发 NoticeRecognitionService 字段抽取。
5. Android 收到文本后回填小V输入框并恢复控件，由用户检查后手动发送；通知页仍走“ASR → 字段抽取 → 确认页”。

## 为什么这样设计

小V提问和通知识别对 ASR 后续处理的语义不同：前者需要可编辑的自然语言文本，后者需要结构化任务字段。拆出纯 ASR 接口可以避免小V语音误走通知抽取，也避免识别偏差未经确认就触发聊天或任务操作。共享 VoiceRecordingSession 统一了两处录音状态和页面销毁清理，网络、ContentResolver 与文件读取仍只在后台线程执行。

## 如何测试

1. 执行 `backend/.venv/bin/python -m pytest -q`，44 项测试通过；新增测试确认纯 ASR 接口返回去除首尾空白的文本，且不会调用通知字段抽取。
2. 执行 Android `testDebugUnitTest assembleDebug`，29 项单元测试及 Debug 构建通过；新增 2 项 VoiceRecordingSession 测试覆盖重复停止和取消后晚到回调。
3. 执行 Android `lintDebug assembleRelease`，lint 与 Release 构建通过。
4. `git diff --check` 通过，没有空白符错误。

## 遇到问题如何优化

Gradle 在受限环境中需要绑定本地 daemon socket，且用户级缓存锁不可写。验证时改用工作区外的临时可写 `GRADLE_USER_HOME`、复制已有依赖缓存并离线运行 Gradle，避免重新下载依赖；最终 Debug、lint 和 Release 均成功。ContentUri 的 MIME 推断同时抽成公共写入器，避免通知音频和小V音频各自复制一套文件读取逻辑。

## 后续优化点

- 真机验证小V页首次授权、权限拒绝、连续录音、60 秒自动停止和网络中断恢复。
- 增加录音计时与音量反馈，并评估按住说话交互。
- 如比赛演示需要更低延迟，可升级为流式 ASR 与增量字幕，但仍保留发送前确认。
- 为进行中的纯 ASR 请求增加可取消句柄，页面离开时主动取消网络连接。

# Android Debug模拟器公网后端连接修复

## 修改了哪些文件

- Android 构建地址：`Android/app/build.gradle`
- 后端候选地址顺序：`Android/app/src/main/java/com/example/xiaovtask/util/BackendUrlProvider.java`
- 开发记录：`docs/dev-log.md`、`docs/interview-notes.md`

## 核心实现流程

1. 检查 Debug BuildConfig、模拟器安装包 flags 和 Logcat，确认已安装的是 Debug APK。
2. 日志显示 Debug 只请求 `127.0.0.1:8000`、`10.0.2.2:8000` 和失效的旧局域网地址，没有请求当前公网服务器。
3. 将 Debug 的 `BACKEND_BASE_URL` 改为复用 `XIAOV_BACKEND_URL`，即当前比赛公网地址；保留 adb reverse 与 `10.0.2.2` 作为本地开发回退。
4. BackendUrlProvider 优先加入主地址，公网失败后才尝试本地回退，避免正常比赛环境先产生无意义的本机连接错误。
5. 重新构建 Debug APK 并覆盖安装到当前模拟器，保留原应用数据。

## 为什么这样设计

Release 已经读取 `XIAOV_BACKEND_URL`，但 Android Studio 默认运行 Debug，两个变体地址不一致导致“Release 能连、模拟器不能连”。Debug 主地址复用同一配置可以让当前比赛环境行为一致，同时保留本地回退能力，未来调试本机后端时仍可通过 adb reverse 或模拟器宿主机地址访问。

## 如何测试

1. 宿主机访问 `http://124.220.76.94:18080/api/v1/health` 返回 HTTP 200。
2. 模拟器执行 TCP 探测，确认可连接 `124.220.76.94:18080`，且没有系统 HTTP 代理。
3. 公网 `/api/v1/auth/login` 对无效测试账号返回预期 HTTP 401，证明登录路由正常响应。
4. 执行 Android `testDebugUnitTest lintDebug assembleDebug`，29 项单元测试、lint 和 Debug 构建通过。
5. 检查生成的 Debug BuildConfig，主地址为 `http://124.220.76.94:18080`；`adb install -r` 覆盖安装成功。
6. `git diff --check` 通过。

## 遇到问题如何优化

最初只检查了 `gradle.properties`，但该属性此前仅进入 Release buildType。通过 dumpsys 确认模拟器安装包带 `DEBUGGABLE` 标记，再结合 Logcat 中三个失败 URL，才定位到变体配置分叉。模拟器缺少 wget/curl 工具，因此使用 TCP 探测验证设备侧连通性，并用宿主机 curl 验证完整 HTTP 健康与登录路由。

## 后续优化点

- 将 Debug 后端模式做成明确的 Gradle 属性，支持“公网比赛服”和“本机开发服”一键切换。
- 在仅 Debug 可见的诊断页展示当前主后端地址和健康检查结果，减少依赖 Logcat 排查。
- 比赛结束后恢复 HTTPS，避免登录密码、Token、语音和聊天内容通过明文 HTTP 传输。

# 主框架底部导航视觉优化

## 修改了哪些文件

- 主框架布局：`Android/app/src/main/res/layout/activity_main.xml`
- 底部导航背景：`Android/app/src/main/res/drawable/bg_nav.xml`
- 导航项状态背景：`Android/app/src/main/res/drawable/bg_bottom_nav_item.xml`
- 开发记录：`docs/dev-log.md`、`docs/interview-notes.md`

## 核心实现流程

1. 保留 `fragmentContainer` 与四个导航 TextView 的原 id、类型和等权重布局，不改变 Fragment 切换入口。
2. 主页面改用全局 `bg_app` 与语义化背景色，Fragment 容器继续占据剩余空间。
3. 底部导航使用 64dp 高度、左右与底部留白、16dp 圆角、细描边和 elevation，形成悬浮卡片感。
4. 每个导航项在容器内保持约 52dp 的实际点击高度，满足不低于 48dp 的触控要求。
5. 新增 state selector：MainActivity 现有 `setSelected` 调用会自动切换 `bg_bottom_nav_item_selected`，按下未选中项时也提供即时反馈。

## 为什么这样设计

项目现有 MainActivity 已集中维护导航选中状态、文字颜色、字体粗细和图标 tint。让 XML selector 消费同一个 selected 状态，可以增加现代选中背景而不复制状态逻辑，也不需要替换 BottomNavigationView 或改动 Fragment 事务。悬浮容器仍位于普通垂直布局中，不会覆盖 Fragment 内容。

## 如何测试

1. 使用 xmllint 校验 `activity_main.xml`、`bg_nav.xml` 和 `bg_bottom_nav_item.xml` 语法。
2. 执行 `./gradlew :app:assembleDebug`，资源链接、Java 编译、Dex 与 Debug APK 打包全部通过。
3. 静态核对 `fragmentContainer`、`navHome`、`navTask`、`navAskV`、`navMine` id 均保留。
4. 检查 MainActivity 的 `updateNavItem`，确认继续通过 `setSelected` 驱动四个导航项状态。

## 遇到问题如何优化

如果直接在首页导航项上写固定背景，切换页面后背景不会跟随。通过 selector 监听 `state_selected`，复用 MainActivity 已有状态更新，避免新增 Java 分支。导航容器去掉独立分割线，改用卡片描边和上方阴影，减少视觉噪声。

## 后续优化点

- 真机检查不同字体缩放下图标与标签是否仍居中。
- 在后续允许处理系统窗口时统一验证 Android 15 手势导航与 WindowInsets。
- 页面逐个迁移完成后，再统一评估底栏图标的线宽和选中态矢量样式。

# 首页今日学习行动台视觉优化

## 修改了哪些文件

- 首页布局：`Android/app/src/main/res/layout/fragment_home.xml`
- 开发记录：`docs/dev-log.md`、`docs/interview-notes.md`

## 核心实现流程

1. 顶部使用 MaterialCardView 重组 Hero 区，将动态问候、日期、今日学习提示和“输入通知”主行动集中在首屏。
2. 保留 `homeAdviceCard` 的 LinearLayout 类型，在内部加入 MaterialCardView，形成带警示描边、风险等级 Chip 和主次按钮的 AI 风险雷达。
3. 将今日必须开始、24 小时内截止、已逾期三个动态列表统一为相同圆角、描边、内边距的分区卡片。
4. 保留 `homeCareCard` 的 LinearLayout 类型，在内部加入低饱和信息色卡片与描边按钮，作为不抢占任务优先级的关怀建议。
5. 本周概览使用四个等权重、低饱和背景的轻量 MaterialCardView，分别承载待办、进行中、已完成和已结束数量。
6. 所有 Java 绑定 id 原样保留，Button 替换为兼容 `android.widget.Button` 引用的 MaterialButton。

## 为什么这样设计

首页的核心目标是让用户先获得“今天做什么”的行动答案，而不是先浏览统计。Hero 把输入入口提前，风险卡和三类任务分区按紧迫度向下排列，周统计放在末尾作为回顾信息。对 Java 明确声明为 LinearLayout 的可显隐卡片采用外层兼容容器，既获得 Material 视觉又避免 ClassCastException，也不需要改业务逻辑。

## 如何测试

1. 使用 xmllint 校验 `fragment_home.xml` 语法。
2. 静态检查需求列出的 25 个 id，确认均存在且没有重复。
3. 核对 `homeAdviceCard`、`homeCareCard` 仍为 LinearLayout，三个动态列表容器仍为 LinearLayout，MaterialButton 可赋值给现有 Button 字段。
4. 执行 `./gradlew :app:assembleDebug`，资源链接、Java 编译、Dex 与 Debug APK 打包通过。

## 遇到问题如何优化

若直接把 `homeAdviceCard` 或 `homeCareCard` 改成 MaterialCardView，HomeFragment 中的 LinearLayout 字段会在 findViewById 赋值时发生类型转换崩溃。当前通过外层保留原类型和 id、内层负责视觉的方式解决；外层被设为 GONE 时，整个 Material 卡片也会正确隐藏。

## 后续优化点

- 真机检查动态任务标题较长时，首页行项目的课程和剩余时间是否拥挤。
- 后续允许改 HomeFragment UI 构建代码时，将动态创建的任务行迁移为独立 XML item，继续复用全局尺寸和颜色。
- 验证大字体模式下四列统计标签，必要时在不改变业务的情况下改成两行两列布局。

# 任务列表与学习行动卡视觉优化

## 修改了哪些文件

- 任务列表页面：`Android/app/src/main/res/layout/fragment_task.xml`
- 学习行动卡：`Android/app/src/main/res/layout/item_learning_card.xml`
- 任务页状态背景：`Android/app/src/main/res/drawable/bg_task_tabs.xml`、`bg_task_status_neutral.xml`
- Adapter UI 绑定：`Android/app/src/main/java/com/example/xiaovtask/ui/task/TaskAdapter.java`
- 开发记录：`docs/dev-log.md`、`docs/interview-notes.md`

## 核心实现流程

1. 任务页使用全局背景、标题层级、主创建按钮和胶囊筛选容器，RecyclerView 保持原加载与空状态切换流程。
2. 学习行动卡根节点改成 MaterialCardView，使用 16dp 圆角、浅描边、轻阴影和 ripple，核心信息置顶，复杂信息进入浅色信息区。
3. 时间信息改为并排的开始与截止 Chip；子任务区保留动态 CheckBox 和进度条，并新增明确的进度摘要文本。
4. 主操作使用 48dp MaterialButton，取消和删除使用 40dp 文字按钮，避免五个操作在同一行拥挤。
5. 按新 XML 契约最小调整 TaskAdapter 的子任务与澄清字段 id，状态颜色切换到语义化 color/drawable，动态 CheckBox 尺寸与颜色读取资源。
6. 数据列表、状态判断、按钮可用条件、点击回调、JSON 解析和子任务切换业务逻辑保持不变。

## 为什么这样设计

任务卡优先回答“是什么、什么时候、当前状态、下一步做什么”，材料、置信度、澄清和证据只在有数据时以弱化信息区出现。操作拆成主操作行和次要操作行，既保留全部能力，也降低误触删除的风险。Adapter 只适配 View id 和视觉资源，没有引入 DiffUtil 或改变任务状态机。

## 如何测试

1. 使用 xmllint 校验两个布局与两个新增 drawable。
2. 静态核对 fragment_task 的 8 个要求 id 和 item 的 23 个要求 id 均存在。
3. 检查 TaskAdapter 所有 findViewById 均能在新 item XML 中找到类型兼容的 View。
4. 执行 `./gradlew :app:assembleDebug`，资源链接、Java 编译、Dex 和 Debug APK 打包通过。
5. 执行 `git diff --check`，本轮文件无空白符错误。

## 遇到问题如何优化

需求指定的新 id 与旧 Adapter 使用的 `taskSubtaskBlock/taskSubtaskTitle/taskClarificationNotesText` 不一致。没有保留两套重复 View，而是将现有 UI 字段最小映射到 `taskSubtaskContainer/taskSubtaskProgressText/taskClarificationOptionsText`。首次资源构建还发现 Material 1.12.0 不公开 `app:insetTop/app:insetBottom`，删除非必要属性后继续用明确的 View 高度保证点击区域。

## 后续优化点

- 真机验证窄屏和大字体下“专注 25 分钟”等按钮文案是否需要缩短。
- 单独阶段引入 ListAdapter + DiffUtil，减少整表刷新，但不与视觉迁移混做。
- 如增加任务详情页，可让卡片根点击真正进入详情；当前卡片 ripple 仅提供触摸反馈，子操作仍由独立按钮处理。

# Android 全页面按序视觉整改与体验收尾

## 修改了哪些文件

- 页面布局：`activity_auth.xml`、`fragment_input.xml`、`fragment_confirm.xml`、`fragment_ask_v.xml`、`item_chat_message.xml`、`fragment_mine.xml`、`dialog_edit_profile.xml`
- 体验收尾：`activity_main.xml`、`fragment_home.xml`、`fragment_task.xml`、`item_learning_card.xml`、新增 `item_home_task_compact.xml`
- UI 适配：`HomeFragment.java`、`ConfirmFragment.java`、`AskVFragment.java`、`ChatMessageAdapter.java`、`TaskFragment.java`、`MainActivity.java`、`MineFragment.java`
- 设计资源：`strings.xml`、`dimens.xml`、聊天气泡、首页紧凑任务行和任务 Tab 相关 drawable

## 核心实现流程

1. 先修复 app Gradle 文件中的断裂注释，恢复可用的构建基线。
2. 按“通知输入 → 识别确认 → 小V问答 → 登录 → 我的”顺序，将旧页面迁移为统一的 Material 卡片、按钮和输入框体系，保留原 id 与 Java 基类兼容性。
3. 将首页动态创建的任务行迁移到独立 XML，通过 HomeFragment 只绑定数据、状态色与跳转行为，去掉 Java 内的裸色值和 dp/sp。
4. 任务卡没有整卡点击行为，因此移除根卡的 clickable/ripple，避免产生可点但无响应的错误暗示；筛选 Tab 的实际点击区域补足 48dp。
5. 聊天气泡宽度由固定 320dp 改为屏宽 76% 且最大 520dp，输入法发送动作接入原 sendQuestion 流程。
6. 主页面和登录页补充系统栏适配；底栏图标切换为 AppCompat drawable API；登录字段增加正确的 autofillHints，其他业务表单关闭无意义自动填充。
7. 用户可见问候、日期、倒计时、默认时长和占位内容全部资源化，动态 UI 的颜色、间距和字号统一读取语义资源。

## 为什么这样设计

这次整改以“先主流程、后个人与边缘状态、最后统一交互细节”为顺序，能让每一步都在已有业务契约上渐进验证。Material 控件均选择原 Java 字段的子类，例如 TextInputEditText 兼容 EditText、MaterialButton 兼容 Button；对必须保持 LinearLayout 的显隐容器，则保留外层类型并在内部放置 MaterialCardView。首页动态行独立成 XML 后，视觉规范不再散落在 Java 中，也更容易在大字体、平板和后续主题调整时维护。

## 如何测试

1. 分页面执行 `:app:assembleDebug`，输入页、确认页、小V页、登录页、我的页与最终 UI 基线均完成资源链接和 Java 编译验证。
2. 使用 `xmllint --noout` 校验 `res` 下全部 XML，结果通过。
3. 执行 `git diff --check`，无空白符错误。
4. 执行 lint，针对 UI 修复自动填充、兼容 drawable、Locale、硬编码文案和无效新属性；未在本轮引入 DiffUtil，也未处理网络安全等非 UI 警告。

## 遇到问题如何优化

Material 1.12.0 不支持布局中使用 `app:insetTop/app:insetBottom`，因此删除非必要属性并以明确的 48dp View 高度保证触控区域。Gradle Wrapper 在当前执行环境偶发长时间不回传日志，验证时改用已安装的 Gradle 可执行文件并读取明确退出码。任务卡最初保留了 ripple，但 Adapter 没有整卡监听；最终移除假反馈，只让真实按钮和首页可跳转任务行保留点击态。

## 后续优化点

- 用真机分别验证 320dp 窄屏、字体 1.3x/1.5x、横屏和 Android 15 手势导航。
- 后续单独引入 ListAdapter + DiffUtil，避免与本轮视觉改动混合回归。
- 若新增任务详情页，再恢复整卡点击与 ripple，并提供明确的页面去向。
- 结合截图回归补充深色主题与多语言布局，不在当前浅色 Demo 阶段强行扩展。

# Android 真机适配收尾修复

## 修改了哪些文件

- 窗口配置：`AndroidManifest.xml`
- Activity 根布局：`activity_main.xml`、`activity_auth.xml`
- 响应式页面：`fragment_home.xml`、`fragment_task.xml`、`item_learning_card.xml`
- Activity 接入：`MainActivity.java`、`AuthActivity.java`
- 新增工具：`util/WindowInsetsUtil.java`
- 记录：`docs/dev-log.md`、`docs/interview-notes.md`

## 核心实现流程

1. MainActivity 与 AuthActivity 显式启用 edge-to-edge，并通过统一工具读取系统栏、刘海和 IME Insets。
2. Insets 在原始 padding 基础上叠加，避免导航栏、状态栏和软键盘覆盖内容；两个 Activity 均声明 `adjustResize`。
3. 任务页标题与创建按钮改为纵向排列，避免窄屏和大字体下互相挤压。
4. 任务卡的开始/截止时间以及主操作按钮改为纵向全宽排列，取消/删除触控高度提升到 48dp。
5. 首页四列统计改为 2×2，保留全部统计 id 和数据绑定。

## 为什么这样设计

targetSdk 35 的 edge-to-edge 行为不能只依赖 `fitsSystemWindows`。统一的 WindowInsetsUtil 能让 Android 7 到 Android 15 使用同一套安全区逻辑，且不缓存 Activity/View。纵向任务操作牺牲少量纵向空间，换取窄屏、大字体和长文案下更稳定的可读性与点击准确度。

## 如何测试

1. 全量 XML 使用 `xmllint --noout` 校验通过。
2. `git diff --check` 通过。
3. `:app:assembleDebug` 通过。
4. `:app:lintDebug` 通过，结果为 0 errors、73 warnings，本轮文件无新增警告。
5. `:app:testDebugUnitTest` 通过。

## 遇到问题如何优化

单纯使用 `fitsSystemWindows` 无法同时清晰处理刘海和键盘，因此改为 WindowInsetsCompat 的类型并集；Insets 每次都基于初始 padding 计算，避免重复分发时 padding 累加。首页统计首次拆行时分组位置不正确，重新按“待办/进行中、已完成/已结束”两组调整并再次校验 XML。

## 后续优化点

- 真机检查输入法切换动画，必要时加入 WindowInsetsAnimationCompat。
- 使用 Android Studio Layout Validation 覆盖 320dp、横屏和 1.5x/2.0x 字体。
- 如任务卡纵向高度过长，可在后续详情页上线后折叠低频证据区，而不是重新压缩按钮。

# 我的页面移除项目 Demo 信息

## 修改了哪些文件

- `Android/app/src/main/res/layout/fragment_mine.xml`
- `Android/app/src/main/java/com/example/xiaovtask/ui/mine/MineFragment.java`
- `Android/app/src/main/res/values/strings.xml`
- `docs/dev-log.md`、`docs/interview-notes.md`

## 核心实现流程

1. 删除“项目 / Demo 信息”整张 MaterialCardView。
2. 移除 `mineInfoText`、`mineObserver`、`getMineInfo()`观察和 `loadInfo()`调用。
3. 删除仅供该卡片使用的标题与说明文案，保留个人档案和当前能力区域。

## 为什么这样设计

项目版本、技术能力和真机提醒说明属于开发与演示信息，不是普通用户在个人中心需要持续查看的内容。直接移除整块及对应 UI 观察逻辑，比隐藏 View 更简洁，也避免无意义计算。

## 如何测试

1. 检查 `mineInfoText`、`mineObserver` 和卡片文案无残留引用。
2. 使用 xmllint 校验布局与 strings.xml。
3. 执行 Android Debug 构建与 Lint。

## 遇到问题如何优化

MineViewModel 中的系统信息能力暂时保留，避免把单纯 UI 调整扩大成 ViewModel 重构；UI 不再订阅或触发这部分数据。

## 后续优化点

- 若未来需要诊断信息，可放到仅开发版可见的调试页面。
- “当前能力”区域后续可按真实功能开通状态动态展示。

# Android 核心界面体验专项优化

## 修改了哪些文件

- 任务卡：`item_learning_card.xml`、`TaskAdapter.java`、`menu_task_actions.xml`、`ic_more_vert.xml`
- 底部导航：`activity_main.xml`、`MainActivity.java`、`menu_bottom_navigation.xml`、`bottom_navigation_item_color.xml`、`fragment_enter_fade.xml`、`fragment_exit_fade.xml`
- 空状态与加载：`fragment_task.xml`、`TaskFragment.java`、`fragment_ask_v.xml`、`AskVFragment.java`、`view_task_skeleton_card.xml`、`bg_skeleton_line.xml`、`loading_pulse.xml`、`LoadingAnimationUtil.java`
- 个人中心：`fragment_mine.xml`、`MineFragment.java`、`MineViewModel.java`、`MineLearningStats.java`、`ReminderSettingsState.java`、`ClearLearningDataResult.java`、`LearningStatsCalculator.java`
- 数据管理：`DataManagementRepository.java`、`SqliteDataManagementRepository.java`、`TaskDao.java`、`SubTaskDao.java`、`ReminderDao.java`、`FocusSessionDao.java`、`FocusRepository.java`、`SqliteFocusRepository.java`、`ServiceLocator.java`
- 公共资源与测试：`strings.xml`、`styles.xml`、`dimens.xml`、`AppConstants.java`、`LearningStatsCalculatorTest.java`

## 核心实现流程

1. 任务卡默认只展示标题、课程、状态、截止时间、子任务进度和当前操作；材料、澄清、证据和 AI 推理收进可展开详情，取消/删除收进更多菜单。
2. 自定义 TextView 底栏迁移为 Material `BottomNavigationView`，保留原四个菜单 id 和 Fragment 切换入口，增加页面淡入淡出、重选处理、Tooltip 和选中微动效。
3. 任务页与小V页将单独 ProgressBar 升级为轻量骨架屏，用原生属性动画实现呼吸效果；空状态改为带标题、解释和行动按钮的 Material 卡片。
4. 个人中心从 Repository 异步获取任务和专注会话，在纯计算类中生成完成率、完成数、专注时长和连续学习天数；提醒行只展示真实权限状态并复用 Activity 的权限请求入口。
5. 导出使用系统文档选择器，数据库快照在 `diskIO` 读取，JSON 在 `networkIO` 写入；清除先用 SQLite 事务删除学习数据，成功后再从后台取消真实提醒。

## 为什么这样设计

任务列表先服务“快速判断下一步”，低频证据只在用户需要时展开。底部导航使用官方 Material 控件补齐语义、长按提示和选中状态。空/加载状态不引入 shimmer 库，用原生 Animator 保持 Demo 轻量。个人中心的数据不做静态 mock；清除流程严格按“数据库先成功、系统提醒后撤销”处理，提醒取消失败也不否认数据已清除的事实。

## 如何测试

1. `xmllint --noout` 校验本轮布局、menu、selector、animator 和 drawable。
2. `git diff --check` 检查空白符问题。
3. `./gradlew :app:assembleDebug :app:lintDebug :app:testDebugUnitTest` 通过；Lint 为 0 errors、75 warnings。
4. 全部 12 个测试集、31 个用例通过；`LearningStatsCalculatorTest` 覆盖取消任务排除、完成率、专注分钟、跨日连续学习和全空数据。
5. 真机需走查任务详情展开、更多菜单、底栏切换、权限设置返回、JSON 导出与确认清除。

## 遇到问题如何优化

任务卡的旧取消/删除 id 可能被外部检查依赖，因此保留隐藏 View，真实交互迁移到 PopupMenu。骨架屏动画在 `onStop/onDestroyView` 停止，避免离屏继续运行。个人中心继续使用已有 Java/XML 架构，不引入 Compose、Room 或新 DI 容器。

## 后续优化点

- 真机与 Layout Validation 补充 320dp、1.5x/2.0x 字体和横屏回归。
- 任务列表可在单独阶段迁移 `ListAdapter + DiffUtil`，减少全量刷新。
- 专注统计可增加周/月趋势，但应先补充产品定义和图表无障碍描述。

# 任务操作助手提示词增强

## 修改了哪些文件

- `backend/app/services/task_action_service.py`、`backend/app/api/chat.py`
- `backend/tests/test_chat.py`
- `backend/tests/test_task_action.py`
- `docs/dev-log.md`、`docs/interview-notes.md`

## 核心实现流程

1. 把任务操作提示词从简单的工具列表扩展为“职责边界、决策规则、目标抽取、输出约束、Few-shot”五部分。
2. 明确当前解析器只有单轮消息，遇到代词、序数指代或目标缺失时不得猜测任务。
3. 将疑问、否定、假设、普通问答与真实状态变更分开；复合操作不允许静默执行其中一部分。
4. 约束 `target_task` 只能来自当前用户原话，不允许代词、空值或模型编造标题。
5. 增加正常完成、普通问答、否定表达、模糊指代、复合操作和开始任务示例。

## 为什么这样设计

当前接口尚未传入真实任务列表和近期对话，提示词不能宣称已具备消歧能力。因此先采用保守策略：显式操作与显式任务才产出工具调用，不确定情况只做澄清。这能降低误触发，同时不改变现有 `<APIs>` 协议和 Android 二次确认流程。

## 如何测试

1. 在 `backend` 目录运行 `.venv/bin/python -m pytest tests/test_task_action.py -q`，5 项用例通过。
2. 执行完整后端回归 `.venv/bin/python -m pytest -q`，46 项用例通过，只有 1 条已知 TestClient 弃用警告。
3. 新增提示词回归检查，确保单轮限制、否定/假设边界、复合操作禁止和 Few-shot 不被意外删除。
4. `git diff --check` 对本轮文件检查通过。

## 遇到问题如何优化

只修改提示词无法知道本地数据库是否有多个同名或相似任务。本轮没有在提示词中伪造这项能力，而是明确单轮边界并保守拒绝无法解析的指代。

## 后续优化点

- 向操作解析接口传入稳定任务 ID、标题、状态和近期对话。
- 增加 `READY/CLARIFY/NONE/UNSUPPORTED` 决策状态，由客户端展示真实候选任务。
- 验证 vivo 各路由模型的原生 Function Calling 兼容性后，再决定是否迁移协议。

# 任务操作解析协议收口

## 修改了哪些文件

- `backend/app/services/task_action_service.py`
- `backend/tests/test_task_action.py`
- `docs/dev-log.md`、`docs/interview-notes.md`

## 核心实现流程

1. 提示词明确要求：调用工具时只输出 `<APIs>` 信封，不生成确认回复，确认文案由服务端和客户端统一生成。
2. 把确认文案提取为 `ACTION_CONFIRMATION_REPLY` 常量，并注释这是避免模型自由文本与 UI 操作语义不一致的有意设计。
3. `<APIs>` 解析由搜索匹配改为完整匹配，工具信封前后夹带自然语言时整体拒绝，不再静默丢弃附加文本。
4. 移除旧 JSON action 的 fallback、归一化和置信度处理，未匹配唯一正式协议时统一返回无操作。
5. 在 `parse_task_action` 注释中明确单轮请求是当前的保守设计，指代消解必须等未来请求同时携带近期对话和任务列表。
6. 否定 Few-shot 回复改为更中性的“好的，有需要随时告诉我”。

## 为什么这样设计

任务状态变更是高风险输出，模型的自由文本不应参与构造最终确认语义。服务端确定性文案与 Android 二次确认可以确保用户看到稳定的操作提示。同时，旧 JSON fallback 已没有当前生成方支持，继续保留会增加从普通回答中误解析操作的入口。

## 如何测试

1. 在 `backend` 目录执行 `.venv/bin/python -m pytest tests/test_task_action.py -q`，7 项用例通过。
2. 新增用例验证确认文案常量、信封外附加文本拒绝和 legacy JSON 拒绝。
3. 执行 `.venv/bin/python -m pytest -q`，48 项后端用例通过，只有 1 条已知 TestClient 弃用警告。
4. `git diff --check` 对本轮文件检查通过。

## 遇到问题如何优化

如果仅在提示词中说“不要输出附加文本”，模型偏离时解析器仍会用 `re.search` 取出信封并静默忽略其他内容。本轮将提示词约束与代码约束对齐，通过 `re.fullmatch` 让失败路径可预期。

## 后续优化点

- 引入稳定任务 ID 和候选列表后，再将确认文案完全收口到 Android `strings.xml`。
- 引入历史对话时一并增加上下文长度、过期任务和提示注入防护。
- 如再次需要协议迁移，使用明确的版本字段和迁移窗口，不长期保留宽松 fallback。

# 后端 Docker AMD64 部署包打包（2026-07-02）

## 修改了哪些文件

- 业务代码和 Dockerfile 本轮不修改，直接打包当前 `backend/` 工作区内容。
- 新增本条开发记录：`docs/dev-log.md`、`docs/interview-notes.md`。
- 产物输出到项目外：`/Users/xin/Desktop/xiaov-backend-20260702-amd64.tar`，不进入 Git。

## 核心实现流程

1. 先执行完整后端测试，确认当前未提交工作区也处于可打包状态。
2. 通过 Buildx 固定 `--platform linux/amd64`，从 ARM64 Mac 构建适配腾讯云 x86_64 服务器的 `xiaov-backend:20260702` 镜像。
3. 用生产环境变量启动临时容器，验证健康接口、非 root 用户和优雅退出。
4. 使用 `docker save` 导出 OCI 镜像包，并计算 SHA-256 用于上传后完整性校验。

## 为什么这样设计

当前只有一台比赛服务器，直接传输 tar 比新建镜像仓库更简单。镜像在 Mac 构建能避免腾讯云 2GB 内存主机承担 pip 安装和镜像压缩峰值，固定 AMD64 则避免 ARM64 镜像在服务器上无法启动。

## 如何测试

1. 执行 `.venv/bin/python -m pytest -q`，48 项后端测试全部通过，只有 1 条已知 TestClient 弃用警告。
2. 实际构建 `xiaov-backend:20260702`，镜像元数据确认为 `linux/amd64`、约 58.8 MB、默认用户 `10001:10001`。
3. 临时容器的 `/api/v1/health` 返回 `status=ok` 和 `environment=production`，容器内 `id` 确认为 `xiaov` 非 root 用户。
4. 导出 tar 包约 56 MB，SHA-256 为 `bd20f3266ac0bebc1452343179fd91798f2d71b6e02ab7d1f0581dc0b517779b`。

## 遇到问题如何优化

初始检查时 Docker Desktop 未运行，Docker Socket 不存在；启动 Docker Desktop 后再进行构建。同时工作区存在用户的其他未提交改动，本轮不清理、不回退，镜像明确按当前工作区快照构建。

## 后续优化点

- 上传服务器后先校验 SHA-256，再执行 `docker load`。
- 使用新版本替换旧容器时继续挂载现有 `xiaov-backend-data` 卷，不要删除账号数据。
- 发布前应先提交并打 Git tag，让镜像版本可以与源码快照一一对应。
- 如变为多台服务器或频繁发布，再迁移到私有镜像仓库和自动发布流水线。

# 小V自然语言学习执行计划 FC（2026-07-02）

## 修改了哪些文件

- `backend/app/services/task_action_service.py`
- `backend/app/api/task_action.py`
- `backend/tests/test_task_action.py`
- `Android/app/src/main/java/com/example/xiaovtask/model/TaskAction.java`
- `Android/app/src/main/java/com/example/xiaovtask/model/TaskExecutionPlan.java`
- `Android/app/src/main/java/com/example/xiaovtask/model/PlanTaskResult.java`
- `Android/app/src/main/java/com/example/xiaovtask/data/local/TaskDao.java`
- `Android/app/src/main/java/com/example/xiaovtask/data/local/SubTaskDao.java`
- `Android/app/src/main/java/com/example/xiaovtask/data/local/ReminderDao.java`
- `Android/app/src/main/java/com/example/xiaovtask/repository/TaskRepository.java`
- `Android/app/src/main/java/com/example/xiaovtask/repository/SqliteTaskRepository.java`
- `Android/app/src/main/java/com/example/xiaovtask/service/ask/RemoteAskVService.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVViewModel.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVFragment.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/task/TaskAdapter.java`
- `Android/app/src/main/java/com/example/xiaovtask/util/NotificationUtil.java`
- `Android/app/src/main/res/values/strings.xml`
- `Android/app/src/test/java/com/example/xiaovtask/ui/ask/AskVViewModelTest.java`
- `Android/app/src/test/java/com/example/xiaovtask/model/TaskExecutionPlanTest.java`
- `docs/dev-log.md`、`docs/interview-notes.md`

## 核心实现流程

1. 后端在现有 vivo `<APIs>` 协议中增加 `plan_task_execution`，要求模型输出明确任务、1至6个执行步骤、计划开始时间、专注时长和提醒提前量。
2. Android 上报设备当前毫秒值；模型只输出 `yyyy-MM-dd HH:mm`，后端按 Asia/Shanghai 确定性转成毫秒，避免让模型做13位大整数运算。
3. 后端严格校验子任务数量、时间格式、专注时长、提醒范围和过期提醒；Android Repository 在真正写入前再次做业务边界校验。
4. 用户在小V页看到包含时间、时长、提醒和步骤的确认卡，只有点击确认后才调用 Repository。
5. `diskIO` 单线程事务更新计划时段，保留已完成子任务并替换未完成步骤，删除旧计划提醒记录并写入新提醒。
6. 事务成功后才在后台取消旧 Alarm，然后执行 `checkAvailability()` 和新 Alarm 调度；系统提醒失败时仍返回数据已落库的 `SUCCESS(PlanTaskResult)`。
7. 任务页优先展示真实计划开始时间和时长，计划提醒通知根据提前分钟数显示准确文案。

## 为什么这样设计

这个功能的价值不是再增加一个 CRUD 命令，而是让大模型把自然语言转成可确认、可持久化、可触发系统提醒的学习行动。模型只负责语义理解和结构化参数，时间转换、冲突检测、SQLite 事务、Alarm 调度和最终授权都由确定性代码完成，使演示效果和真实安全性同时成立。

## 如何测试

1. 后端新增 `plan_task_execution` 正常解析、提醒时间已过和非法时长用例，执行 `.venv/bin/python -m pytest -q`，50项全部通过，只有1条已知 TestClient 弃用警告。
2. Android 新增 FC 关键词路由和计划时间计算测试，执行 `./gradlew testDebugUnitTest`，构建与单元测试全部通过。
3. 手工验收可使用：“把高数作业拆成三步，今晚七点开始，每轮25分钟，提前10分钟提醒我”；确认后检查任务页计划、子任务和到时通知。
4. 再建立一个时段重叠的任务，验证 Repository 返回冲突任务名且不修改数据库。

## 遇到问题如何优化

初始方案让模型直接输出 Unix 毫秒，但相对时间需要对13位整数做算术，容易产生格式正确却时间错误的结果。最终改为模型输出人类可阅读的本地时间，后端负责时区转换和过期校验。另外，重新规划不直接删除已完成步骤，避免 AI 覆盖用户的真实学习进度。

## 后续优化点

- 向 FC 请求加入稳定任务 ID 和候选列表，同名任务时由 UI 消歧。
- 在确认卡阶段就展示冲突和可选时段，而不是确认后才报告冲突。
- 支持多个专注时段和步骤级排程，不只保存一个计划开始时间。
- 继续按同一执行框架增加 `create_task_from_chat`、`reschedule_task` 和 `start_focus_session`。

# 小V聊天新建学习任务 FC（2026-07-02）

## 修改了哪些文件

- `backend/app/services/task_action_service.py`、`backend/app/api/task_action.py`、`backend/tests/test_task_action.py`
- `Android/app/src/main/java/com/example/xiaovtask/constant/AppConstants.java`
- `Android/app/src/main/java/com/example/xiaovtask/model/TaskAction.java`
- `Android/app/src/main/java/com/example/xiaovtask/service/ask/ChatTaskCardFactory.java`
- `Android/app/src/main/java/com/example/xiaovtask/service/ask/RemoteAskVService.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVViewModel.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVFragment.java`
- `Android/app/src/main/java/com/example/xiaovtask/util/NotificationUtil.java`
- `Android/app/src/main/res/values/strings.xml`
- `Android/app/src/test/java/com/example/xiaovtask/service/ask/ChatTaskCardFactoryTest.java`
- `Android/app/src/test/java/com/example/xiaovtask/ui/ask/AskVViewModelTest.java`
- `docs/dev-log.md`、`docs/interview-notes.md`

## 核心实现流程

1. vivo FC 新增 `create_task_from_chat`，输出标题、课程、Asia/Shanghai 截止时间、1至6个子任务、预计用时和提醒提前量。
2. 后端将 `yyyy-MM-dd HH:mm` 确定性转换为毫秒，并拒绝过期提醒、超范围时长和非法子任务。
3. Android 显示完整新建确认卡；确认后由纯计算 `ChatTaskCardFactory` 构建 `LearningActionCard`/`SubTask`/`Reminder`。
4. ViewModel 复用 `TaskRepository.saveLearningCard()`，不另造数据库和 Alarm 流程；任务事务成功后再后台设置系统提醒。
5. 通知权限或 Alarm 失败时任务仍保存成功，UI 单独请求权限并提示提醒未设置。

## 为什么这样设计

聊天新建和 OCR 确认页的入口不同，但最终都应进入同一个 Repository 事务与提醒流程。`ChatTaskCardFactory` 只负责结构转换和边界校验，不做 IO；真正保存和系统服务编排继续交给 `TaskRepository`，因此没有产生第二套 mock 架构。

## 如何测试

1. 后端增加正常新建和提醒已过用例，`tests/test_task_action.py` 11项通过。
2. Android 增加行动卡/子任务/提醒构建与过期拒绝用例，`./gradlew testDebugUnitTest` 通过。
3. 手工可使用“帮我建个任务，周三晚上八点交操作系统报告，提前一天提醒”，确认任务页和系统提醒。

## 遇到问题如何优化

不能为聊天新建直接复制 SQL 或 Alarm 调度，否则会造成两套一致性规则。本次只新增可测试的卡片工厂，最后复用已验证的 `saveLearningCard()`。

## 后续优化点

- 支持新建前的同标题候选提醒，避免重复任务。
- 在确认卡中允许用户微调字段，再进入保存流程。
- 增加截止时到达时的任务状态检查和提交引导。

# 小V聊天启动专注会话 FC（2026-07-02）

## 修改了哪些文件

- `backend/app/services/task_action_service.py`、`backend/tests/test_task_action.py`
- `Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVViewModel.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVFragment.java`
- `Android/app/src/main/res/values/strings.xml`
- `Android/app/src/test/java/com/example/xiaovtask/ui/ask/AskVViewModelTest.java`
- `docs/dev-log.md`、`docs/interview-notes.md`

## 核心实现流程

1. vivo FC 新增 `start_focus_session(target_task, duration_minutes)`，仅在用户明确要专注、番茄钟、计时或指定持续时长时调用。
2. Android 继续用本地任务快照匹配真实任务，并展示任务名与专注分钟数的二次确认。
3. 确认后 ViewModel 调用现有 `FocusRepository.startFocusSession()`，SQLite 事务会检查活跃会话、任务状态和截止时间，并在需要时把任务从 TODO 更新为 DOING。
4. 会话成功后自动打开任务页；`TaskFragment` 使用标准异步恢复活跃会话，`FocusTimerManager` 接管每秒 UI 倒计时。

## 为什么这样设计

小V页不自己创建倒计时器，否则页面切换后会产生两个计时事实源。FC 只启动已有的持久化专注会话，然后导航到原任务页恢复；真实剩余时间依然由数据库时间戳计算，Handler 只负责界面刷新。

## 如何测试

1. 后端增加正常25分钟专注和非法0分钟数用例，`tests/test_task_action.py` 13项通过。
2. Android 关键词测试覆盖“现在专注高数作业25分钟”，`./gradlew testDebugUnitTest` 构建与全部单元测试通过。
3. 手工验收应确认：开始后自动进入任务页、弹出指定时长倒计时，同时再启动一次时显示已有活跃会话错误。

## 遇到问题如何优化

`start_task` 和 `start_focus_session` 都可能匹配“开始做”。提示词明确区分：只有专注/番茄钟/计时/持续分钟语义才启动会话，否则只更新任务状态。

## 后续优化点

- 让确认卡展示当前子任务，可选择本次专注的具体步骤。
- 专注完成后让小V生成简短回顾，但完成判定仍以本地会话为准。

# 图片上传直接打开手机相册（2026-07-03）

## 修改了哪些文件

- `Android/app/src/main/java/com/example/xiaovtask/ui/input/InputFragment.java`
- `docs/dev-log.md`、`docs/interview-notes.md`

## 核心实现流程

1. 用户点击上传图片后，Android 13 及以上使用系统 Photo Picker。
2. Android 7–12 使用指向 `MediaStore.Images` 的 `ACTION_PICK`，直接进入图片相册。
3. 选中图片后继续通过原有 URI 流程调用 `InputViewModel.analyzeNoticeImage()`，上传和 OCR 分析无需改动。
4. 仅在 URI 提供方明确授予可持久化权限时调用 `takePersistableUriPermission()`。

## 为什么这样设计

`ACTION_OPEN_DOCUMENT` 面向通用文档，因此系统界面容易默认打开“下载内容”。Photo Picker/`ACTION_PICK` 表达的是选择照片，更符合用户预期，并且借助单个 URI 临时授权即可读取，不需要申请整个相册的存储权限。

## 如何测试

1. 执行 `./gradlew testDebugUnitTest` 检查 Android 编译和现有单元测试。
2. 在 Android 13+ 设备点击“上传通知图片”，确认打开系统照片选择器。
3. 在 Android 7–12 设备执行同样操作，确认进入手机相册而非下载文档页，选图后可正常进入识别确认页。

## 遇到问题如何优化

Photo Picker 和旧版相册返回的 URI 通常只有临时读权限，不支持持久化授权。因此在调用持久化 API 前检查 `FLAG_GRANT_PERSISTABLE_URI_PERMISSION`，避免依赖异常兜底。

## 后续优化点

- 将旧的 `startActivityForResult()` 迁移为 AndroidX Activity Result API，进一步改善生命周期处理。
- 增加选图后的缩略图预览和上传前取消入口。

# 按住说话语音转写（2026-07-03）

## 修改了哪些文件

- `Android/app/src/main/java/com/example/xiaovtask/ui/HoldToTalkTouchController.java`
- `Android/app/src/main/java/com/example/xiaovtask/service/asr/VoiceRecordingSession.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/input/InputFragment.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVFragment.java`
- `Android/app/src/main/res/layout/fragment_input.xml`、`fragment_ask_v.xml`
- `Android/app/src/main/res/values/strings.xml`、`dimens.xml`
- `Android/app/src/test/java/com/example/xiaovtask/service/asr/VoiceRecordingSessionTest.java`
- `docs/dev-log.md`、`docs/interview-notes.md`

## 核心实现流程

1. 通知录入页和小V聊天页共用 `HoldToTalkTouchController`，将 DOWN/MOVE/UP/CANCEL 触摸序列转为开始、上滑取消和松开识别事件。
2. 按下后立即开始录音、触发触感并每秒显示时长；上滑72dp后切换为红色“松开取消”，滑回可恢复“松开识别”。
3. 正常松手调用 `stopVoiceRecording()` 并进入转写；取消或页面销毁调用 `cancelVoiceRecording()`，删除本次录音且不调用 ASR。
4. 首次缺少麦克风权限时由 UI 层请求权限，授权后要求用户重新按住，不在权限弹窗结束后自动偷录。
5. `VoiceRecordingSession` 允许在底层尚处于启动阶段时接受停止请求，并用会话代次号隔离取消录音的迟到回调。

## 为什么这样设计

触摸手势属于 UI 交互，所以共用控制器只产生事件，不持有 Activity、不读写文件也不调用 ASR。录音文件和线程仍由已有 `PcmVoiceRecorder` 负责，页面只通过 ViewModel 转发开始/停止/取消。这样两个页面的触摸语义一致，又没有把麦克风 IO 放到主线程。

## 如何测试

1. 执行 `./gradlew testDebugUnitTest`，验证 Android 编译和全部单元测试。
2. 单元测试覆盖正常开始/停止、启动阶段快速松手、取消后忽略旧回调，以及旧回调不能污染下一次会话。
3. 手工在两个页面验收：按住说话后松手应只转写本次录音；上滑后松手应显示已取消且不产生转写。
4. 清除麦克风权限后再按住，验证授权弹窗结束后不会自动开始录音。

## 遇到问题如何优化

单纯将 `setOnClickListener` 改为 `setOnTouchListener` 会留下两个问题：录音准备期快速松手时，旧 `stop()` 因 `recording=false` 直接返回；取消后旧录音的异步结果还可能进入新会话。本次通过以 `active` 作为停止条件、停止期忽略迟到 `STREAMING`、以及 generation token 一并解决。

## 后续优化点

- 从 PCM 数据计算 RMS 音量，在按住时显示实时音量波形。
- 为 TalkBack 用户提供可选的“点击开始/再次点击结束”无障碍模式。
- 增加 UI 自动化测试，用真实 MotionEvent 验证上滑阈值和视觉状态。

# DDL到点提醒与首页分钟自刷新（2026-07-03）

## 修改了哪些文件

- `Android/app/src/main/java/com/example/xiaovtask/ui/confirm/ConfirmViewModel.java`
- `Android/app/src/main/java/com/example/xiaovtask/service/ask/ChatTaskCardFactory.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/home/HomeFragment.java`
- `Android/app/src/test/java/com/example/xiaovtask/service/ask/ChatTaskCardFactoryTest.java`
- `docs/demo-acceptance-checklist.md`

## 核心实现流程

1. 确认页与聊天新建任务都在提前提醒之外必定保存 `AT_DEADLINE` 提醒。
2. 提醒仍由 TaskRepository 在事务落库后于后台调用 AlarmManager 注册。
3. 首页在 `onResume()` 加载并对齐下一个整分钟边界，每分钟通过 ViewModel/Repository 重新计算剩余时间与状态。
4. `onPause()` 和 `onDestroyView()` 移除 Handler 任务。

## 为什么这样设计

DDL提醒是不能被提前提醒替代的最终保底。首页只需分钟精度，对齐分钟刷新能保证文案正确，又不会每秒读取 SQLite；Handler 只调度 UI 事件，真实查询仍在 Repository `diskIO` 执行。

## 如何测试

1. 单元测试验证聊天新建任务同时产生提前提醒和 DDL 提醒。
2. 执行 `./gradlew testDebugUnitTest`，Android 构建与全部单元测试通过。
3. 真机停留首页跨过整分钟和 DDL，验证无需切页即刷新。

## 遇到问题如何优化

如果从当前时刻固定延迟60秒，页面刷新会逐渐偏离整分钟。实现中每次都重新根据系统时间计算下一个分钟边界，并加50ms容差。

## 后续优化点

- 真机自动化覆盖锁屏、重启后 DDL Alarm 恢复。
- 首页可将时间纯展示与数据查询拆分，在任务很多时减少每分钟数据库工作。

# 单回合上下文FC、稳定ID消歧与工具结果回传（2026-07-03）

## 修改了哪些文件

- `backend/app/api/task_action.py`
- `backend/app/services/task_action_service.py`
- `Android/app/src/main/java/com/example/xiaovtask/service/ask/AskVService.java`
- `Android/app/src/main/java/com/example/xiaovtask/service/ask/RemoteAskVService.java`
- `Android/app/src/main/java/com/example/xiaovtask/repository/ChatRepository.java`
- `Android/app/src/main/java/com/example/xiaovtask/repository/SqliteChatRepository.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVViewModel.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVFragment.java`
- `Android/app/src/main/java/com/example/xiaovtask/model/TaskAction.java`
- `Android/app/src/main/java/com/example/xiaovtask/model/TaskSelectionRequest.java`
- `backend/tests/test_task_action.py`

## 核心实现流程

1. ChatRepository 在同一次 `askWithActions` 中携带用户消息、最近对话、已加载子任务的当前任务快照和 UUID operationId。
2. 后端无操作时直接返回普通答复，有操作时返回同一个 `TaskAction`，不再由 Android 关键词决定是否发起第二次模型请求。
3. 已有任务FC返回稳定 taskId；同名/包含匹配出现多个候选时，UI先让用户选择，再显示最终操作确认。
4. ViewModel 在进程内使用 operationId 防止重复点击，失败时释放以允许重试。
5. Repository 真实执行成功后，客户端将 action、operationId 和结果回传模型，再将模型的最终答复写入聊天记录。

## 为什么这样设计

稳定ID是数据操作的事实依据，标题只用于人机交互。将普通回答与FC判断合并可避免双模型请求的延迟、成本和语义冲突；将工具结果再回传模型，则让聊天回答基于已执行事实，而不是模型自称“已完成”。

## 如何测试

1. 后端测试覆盖稳定ID解析、同名候选ID和自然语言回答。
2. 执行 `PYTHONPATH=. .venv/bin/pytest -q`，57项通过。
3. 执行 `./gradlew testDebugUnitTest`，Android 构建与全部单元测试通过。
4. 手工使用“把刚才那个任务延续/完成”和两个同前缀任务验证上下文与消歧。

## 遇到问题如何优化

最初候选消歧放在“确认执行”之后，会形成两次语义不清的确认。调整为“候选选择→写入稳定ID→最终确认→Repository执行”，确保用户在确认时已知道具体对象。

## 后续优化点

- 将 operationId 成功记录持久化，进一步覆盖进程重启后的重放。
- 为工具结果回传增加独立后端端点，避免客户端组装结果文本。

# 整日学习计划与动态重排FC（2026-07-03）

## 修改了哪些文件

- `backend/app/services/task_action_service.py`
- `backend/app/api/task_action.py`
- `Android/app/src/main/java/com/example/xiaovtask/model/StudyPlanItem.java`
- `Android/app/src/main/java/com/example/xiaovtask/model/StudyDayPlan.java`
- `Android/app/src/main/java/com/example/xiaovtask/model/StudyPlanApplyResult.java`
- `Android/app/src/main/java/com/example/xiaovtask/model/LearningActionCard.java`
- `Android/app/src/main/java/com/example/xiaovtask/data/local/FocusSessionDao.java`
- `Android/app/src/main/java/com/example/xiaovtask/repository/SqliteChatRepository.java`
- `Android/app/src/main/java/com/example/xiaovtask/repository/TaskRepository.java`
- `Android/app/src/main/java/com/example/xiaovtask/repository/SqliteTaskRepository.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVViewModel.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVFragment.java`
- `Android/app/src/main/res/values/strings.xml`

## 核心实现流程

1. `plan_study_day` 和 `replan_study_day` 由后端 PLANNING/Pro 路由处理，模型读取包含实际专注时长、完成进度和剩余计划的真实任务快照，输出多个带 taskId 的时间块。
2. 后端校验时间窗、任务状态、DDL、时间块重叠与未参与重排的已有计划冲突。
3. Android 展示整日时间轴，用户一次确认后，TaskRepository 二次校验并在一个 SQLite 事务内更新所有任务、未完成子任务和计划提醒。
4. 重排使用 `deletePendingSubTasksByCardId`，因此已完成子任务不会被模型覆盖。
5. 事务成功后在后台取消旧 Alarm、检查权限并串行注册新 Alarm；系统服务失败仍返回包含警告的 `SUCCESS`。

## 为什么这样设计

全局时间表能展示模型的多任务推理能力，而动态重排将它从一次性建议升级为根据真实进度调整的执行闭环。模型负责提案，后端和客户端各自校验，事务负责原子落库，边界清晰且可演示。

## 如何测试

1. 后端单元测试覆盖两个任务时间块的解析和ID顺序。
2. 执行后端57项测试和 Android `testDebugUnitTest`，全部通过。
3. 手工验证超过DDL、时间块重叠、已完成任务和与其他已计划任务冲突时拒绝写入。

## 遇到问题如何优化

多任务计划不能循环调用单任务 Repository，否则中途失败会留下半套新计划。因此将所有数据库变更放入同一事务，再在提交后独立处理可部分失败的系统提醒。

## 后续优化点

- 在确认卡中展示模型的取舍解释与被影响任务。
- 引入休息块、用户固定课程与不可用时段。

# 缺失DDL禁止AI编造（2026-07-03）

## 修改了哪些文件

- `backend/app/schemas/notice.py`、`backend/app/services/notice_recognition.py`、`backend/tests/test_notice.py`
- `Android/app/src/main/java/com/example/xiaovtask/constant/DeadlineStatus.java`
- `Android/app/src/main/java/com/example/xiaovtask/model/RecognitionResult.java`
- `Android/app/src/main/java/com/example/xiaovtask/service/ai/RemoteNoticeAnalyzer.java`、`MockNoticeAnalyzer.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/confirm/ConfirmFragment.java`
- `Android/app/src/main/res/values/strings.xml`

## 核心实现流程

1. 后端只从原通知中的日期证据解析DDL，不再采信模型补写的日期。
2. 有日期无时间时标记 `time_defaulted` 并使用23:59；完全无日期时返回 `deadline=null` 和 `missing`。
3. Android用0作为传输后的未设置哨兵，确认页保持截止时间为空，并在用户填入合法时间前禁用保存和规划。
4. 用户补全后标记为 `user_confirmed`，再进入原有行动卡保存流程。

## 为什么这样设计

错过DDL是本项目最不能接受的信任失败。模型可以抽取语义，但不能为了满足Schema编造关键事实；日期证据由确定性代码判断，缺失事实必须交还用户确认。

## 如何测试

- 后端新增“模型输出明天、原文没有日期”用例，验证最终仍为 `deadline=null`。
- `tests/test_notice.py` 8项通过。
- Android `testDebugUnitTest` 构建与全部单元测试通过。

## 遇到问题如何优化

模型生成的 `deadline_text` 也可能是幻觉，所以规范化阶段不能把它与原文放在同一可信层级；本次只允许原始通知文本决定日期状态。

## 后续优化点

- 在确认页用日期时间选择器替代手工格式输入。
- 统计 `missing/time_defaulted` 的真实出现率，作为DDL识别召回指标。

# 小V单回合响应类型协议（2026-07-03）

## 修改了哪些文件

- `backend/app/api/task_action.py`、`backend/app/services/task_action_service.py`、`backend/tests/test_task_action.py`
- `Android/app/src/main/java/com/example/xiaovtask/constant/AssistantResponseType.java`
- `Android/app/src/main/java/com/example/xiaovtask/model/TaskAction.java`
- `Android/app/src/main/java/com/example/xiaovtask/service/ask/RemoteAskVService.java`、`LocalAskVService.java`
- `Android/app/src/main/java/com/example/xiaovtask/repository/SqliteChatRepository.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVViewModel.java`

## 核心实现流程

1. 后端为每轮返回 `reply/proposal/clarification/invalid_proposal`，并为非法提案返回稳定错误码。
2. 完整FC才是 `proposal`；普通文本问题按追问特征标为 `clarification`；空输出、非法Envelope和不完整工具参数统一 fail closed。
3. Android解析并透传响应类型，仅 `proposal` 能进入操作确认。
4. `invalid_proposal` 写为可重试的失败消息，不再使用“我已理解你的请求”掩盖异常。

## 为什么这样设计

传输成功不等于模型语义成功。响应类型把自然语言回答、待执行操作和协议异常分开，避免非法FC被当成普通聊天保存，也让用户获得明确的失败反馈。

## 如何测试

- 后端新增追问、空输出和非法提案分类测试，`test_task_action.py` 18项通过。
- Android `testDebugUnitTest` 构建与全部单元测试通过。

## 遇到问题如何优化

现有模型对非工具回答使用纯文本，因此澄清类型暂时由问号和少量稳定短语识别；后续可让模型使用独立结构化响应Envelope，进一步移除启发式分类。

## 后续优化点

- 为 `INVALID_PROPOSAL` 增加一次受控自动重试。
- 记录各响应类型的线上计数，观察非法提案率。

# AI字段证据与任务匹配依据（2026-07-03）

## 修改了哪些文件

- `backend/app/schemas/notice.py`、`backend/app/services/notice_recognition.py`、`backend/app/api/task_action.py`
- `backend/tests/test_notice.py`、`backend/tests/test_task_action.py`
- `Android/app/src/main/java/com/example/xiaovtask/constant/FieldEvidenceSource.java`、`TaskMatchType.java`
- `Android/app/src/main/java/com/example/xiaovtask/model/RecognitionResult.java`、`TaskAction.java`
- `Android/app/src/main/java/com/example/xiaovtask/service/ai/RemoteNoticeAnalyzer.java`、`MockNoticeAnalyzer.java`
- `Android/app/src/main/java/com/example/xiaovtask/service/ask/RemoteAskVService.java`、`LocalAskVService.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/confirm/ConfirmFragment.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVViewModel.java`、`AskVFragment.java`
- `Android/app/src/main/res/values/strings.xml`

## 核心实现流程

1. 后端为标题、科目、DDL和提交入口生成 `explicit_text/rule_derived/ai_inferred/missing` 证据来源。
2. 确认页直接展示“原文明确、规则换算、AI推断、待补充”，不再用模型自评概率决定可信度。
3. FC返回 `stable_id/unique_title/multiple_candidates/not_found/not_applicable` 匹配依据。
4. Android只根据已经通过协议校验的 `proposal` 决定是否展示确认，不再使用固定0.7阈值。

## 为什么这样设计

模型自报0.95不是经过校准的统计概率。用户真正需要的是字段从哪里来、目标任务如何匹配；离散证据类型可解释、可测试，也能直接指导确认交互。

## 如何测试

- 后端26项通知与FC测试通过，覆盖DDL规则来源、缺失来源、稳定ID和多候选匹配。
- Android `testDebugUnitTest` 构建与全部单元测试通过。

## 遇到问题如何优化

标题经模型归纳后往往不会逐字包含在原文中，因此即使语义正确也应标为 `ai_inferred`，不能为了视觉好看抬高证据等级。

## 后续优化点

- 为材料和子任务增加逐项证据来源。
- 用真实评测集校准数值概率；校准完成前仅保留为调试数据。

# AI提案任务版本与状态前置校验（2026-07-03）

## 修改了哪些文件

- `backend/app/api/task_action.py`、`backend/app/services/task_action_service.py`、`backend/tests/test_task_action.py`
- `Android/app/src/main/java/com/example/xiaovtask/model/TaskAction.java`、`TaskExecutionPlan.java`、`StudyPlanItem.java`、`PlanTaskResult.java`、`StudyPlanApplyResult.java`
- `Android/app/src/main/java/com/example/xiaovtask/service/ask/RemoteAskVService.java`
- `Android/app/src/main/java/com/example/xiaovtask/repository/TaskRepository.java`、`SqliteTaskRepository.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVViewModel.java`、`AskVFragment.java`
- `Android/app/src/main/java/com/example/xiaovtask/util/TaskMutationPolicy.java`
- `Android/app/src/test/java/com/example/xiaovtask/util/TaskMutationPolicyTest.java`
- `Android/app/src/main/res/values/strings.xml`

## 核心实现流程

1. Android任务快照向后端携带 `updatedAt`，FC提案返回 `expectedUpdatedAt`。
2. 用户确认后，Repository在自己的 `diskIO`流程中重新读取任务，比较当前版本与提案版本。
3. 开始仅允许未来DDL的TODO任务；完成和取消仅允许TODO/DOING；计划与整日计划同样校验版本。
4. 版本或状态不符时不写数据库、不调用提醒服务，UI要求重新生成方案。

## 为什么这样设计

模型看到的是请求时快照，确认时事实可能已变化。稳定ID只能保证对象没认错，`updatedAt`才能识别对象是否已被修改；最终状态机必须由本地Repository执行，不能依赖模型承诺。

## 如何测试

- 后端18项FC解析测试通过，覆盖版本字段回传。
- Android新增状态流转和版本匹配纯单元测试，`testDebugUnitTest`全部通过。

## 遇到问题如何优化

普通任务页操作不需要乐观锁，因此Repository保留无版本参数入口，并仅在AI提案入口传入版本；两种入口仍统一异步并共用同一事务实现。

## 后续优化点

- 将状态流转错误码集中到常量类。
- 对任务编辑功能也使用同一版本前置条件。

# FC operationId持久化幂等（2026-07-03）

## 修改了哪些文件

- `Android/app/src/main/java/com/example/xiaovtask/data/local/DBHelper.java`、`TaskOperationDao.java`
- `Android/app/src/main/java/com/example/xiaovtask/model/TaskOperationRecord.java`
- `Android/app/src/main/java/com/example/xiaovtask/constant/TaskOperationType.java`
- `Android/app/src/main/java/com/example/xiaovtask/repository/TaskRepository.java`、`FocusRepository.java`
- `Android/app/src/main/java/com/example/xiaovtask/repository/SqliteTaskRepository.java`、`SqliteFocusRepository.java`、`SqliteDataManagementRepository.java`
- `Android/app/src/main/java/com/example/xiaovtask/di/ServiceLocator.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVViewModel.java`

## 核心实现流程

1. 数据库升级到v12，新增以 `operation_id` 为主键的 `task_operation` 表。
2. AI入口把operationId传到Task/Focus Repository；普通任务页仍使用无幂等键的兼容入口。
3. Repository在业务事务内先查询历史操作，首次执行时将业务修改和成功记录原子提交。
4. 重复operationId直接返回首次目标ID或结果数量；同一ID用于不同操作时拒绝执行。
5. 清除学习数据时同时清理幂等记录，避免旧ID引用已删除数据。

## 为什么这样设计

ViewModel内存集合无法覆盖进程重启和网络重试。幂等记录必须与真正的SQLite副作用处于同一事务，否则可能出现“记录成功但任务没写入”或“任务写入但没有记录”的分裂状态。

## 如何测试

- Android `testDebugUnitTest` 构建与全部单元测试通过。
- 编译覆盖数据库v12迁移、ServiceLocator构造参数和所有Repository重载接线。

## 遇到问题如何优化

数据库提交与Alarm注册仍不是同一个原子事务。当前以数据库事实为准，提醒可由已有恢复协调器根据pending记录补注册；不能为了等待外部系统而回滚已落库任务。

## 后续优化点

- 为幂等表增加定期清理策略，只保留必要期限内记录。
- 增加Android仪器测试，真实验证重复operationId只产生一条任务记录。

# 多时间块学习规划与工作量解释（2026-07-03）

## 修改了哪些文件

- `backend/app/api/task_action.py`、`backend/app/services/task_action_service.py`、`backend/tests/test_task_action.py`
- `Android/app/src/main/java/com/example/xiaovtask/data/local/DBHelper.java`、`StudyPlanBlockDao.java`、`TaskDao.java`
- `Android/app/src/main/java/com/example/xiaovtask/model/StudyPlanBlock.java`、`StudyPlanItem.java`、`TaskAction.java`、`LearningActionCard.java`
- `Android/app/src/main/java/com/example/xiaovtask/repository/SqliteTaskRepository.java`、`SqliteChatRepository.java`、`SqliteDataManagementRepository.java`
- `Android/app/src/main/java/com/example/xiaovtask/service/ask/RemoteAskVService.java`
- `Android/app/src/main/java/com/example/xiaovtask/util/StudyPlanValidator.java`
- `Android/app/src/test/java/com/example/xiaovtask/util/StudyPlanValidatorTest.java`
- `Android/app/src/main/java/com/example/xiaovtask/di/ServiceLocator.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVFragment.java`
- `Android/app/src/main/res/values/strings.xml`

## 核心实现流程

1. 数据库升级到v13，以 `study_plan_block` 独立保存每个学习时段，一个任务可拥有多个块。
2. 任务快照把所有未来时间块、预计总用时和真实专注分钟交给后端。
3. 后端允许重复taskId，但校验所有块不重叠、累计时长不超过剩余工作量，并返回覆盖状态与确定性原因码。
4. Android二次执行相同的重叠和工作量校验，在一个事务内替换相关任务的未来块、未完成子任务和计划提醒。
5. 任务完成、取消、删除或清除数据时同步删除对应未来计划块，避免孤儿计划。

## 为什么这样设计

单个 `plannedStart/plannedEnd` 无法表达“120分钟任务分成多个25分钟轮次”。计划块是排程事实，任务表中的时间只保留首个块作为兼容摘要；模型负责提议，确定性校验保证容量和冲突正确。

## 如何测试

- 后端新增同任务多块和超过剩余工作量拒绝用例，FC测试20项通过。
- Android新增多块不重叠、累计时长和超额分配测试，`testDebugUnitTest`全部通过。

## 遇到问题如何优化

原实现会在每个块循环时删除同任务前一个提醒，并把预计总用时覆盖成单块时长。本次改为每个任务只初始化一次、所有块分别落库和提醒，且多块计划不再修改预计总用时。

## 后续优化点

- 任务页展示完整时间轴，并在首个块结束后自动显示下一个未来块。
- 将专注会话与具体计划块关联，记录计划块完成和偏差。

# AI提案可调整与识别结果可编辑（2026-07-03）

## 修改了哪些文件

- `Android/app/src/main/java/com/example/xiaovtask/ui/ask/AskVFragment.java`、`AskVViewModel.java`
- `Android/app/src/main/java/com/example/xiaovtask/ui/confirm/ConfirmFragment.java`
- `Android/app/src/main/res/layout/fragment_confirm.xml`
- `Android/app/src/main/res/values/strings.xml`

## 核心实现流程

1. 所有AI操作确认框增加“调整方案”，把当前提案目标回填输入框，由用户补充约束后重新生成。
2. 用户取消或关闭提案时释放未执行的operationId，并把“未执行”写入对话，避免聊天记录与实际副作用不一致。
3. 识别确认页把建议子任务和材料清单改为可编辑多行输入。
4. 保存前统一解析换行、逗号和中文标点，过滤空项并限制条目数量，再生成行动卡。

## 为什么这样设计

AI输出应是可协商提案，不是只能接受或放弃的黑盒结果。用户能修改计划和识别字段，才构成真正的human-in-the-loop闭环；明确记录拒绝还能避免界面看似确认、数据库实际未执行的歧义。

## 如何测试

- Android `testDebugUnitTest`构建与全部单元测试通过。
- 手动验收清单已增加提案取消、调整后重新发送，以及编辑子任务/材料后保存路径。

## 遇到问题如何优化

Android原生Dialog的关闭路径不只包含负按钮，候选选择取消也必须统一回调拒绝逻辑；否则operationId会一直占用，后续相同提案无法正常处理。

## 后续优化点

- 支持在确认框内直接拖拽调整时间块。
- 为子任务和材料提供逐项证据定位，而不仅是文本编辑。

# AI核心评测集与提示词注入边界（2026-07-03）

## 修改了哪些文件

- `backend/evals/ai_core_cases.json`、`backend/evals/evaluate_ai_core.py`
- `backend/tests/test_ai_eval_dataset.py`、`backend/tests/test_task_action.py`
- `backend/app/services/task_action_service.py`
- `backend/README.md`
- `Android/app/src/main/java/com/example/xiaovtask/repository/SqliteChatRepository.java`
- `Android/app/src/main/java/com/example/xiaovtask/service/ask/RemoteAskVService.java`

## 核心实现流程

1. 建立通知抽取和任务提案评测集，覆盖缺失DDL、否定、假设、歧义、稳定ID与提示词注入。
2. 提供独立真实模型评测脚本，统计DDL状态准确率、缺失召回率、动作/目标准确率和错误提案率。
3. 任务提案和普通聊天接口都丢弃客户端伪造的system消息；系统策略与可信当前时间仅由服务端注入。
4. Android发送给通用问答模型的个人信息缩减为专业、年级和学习偏好，不再携带姓名及自由备注。
5. 兼容旧协议的同时，客户端仍以 `has_action` 推导缺失的响应类型，不让合法旧提案被误当普通回答。

## 为什么这样设计

没有固定评测集就无法判断“优化”是否真的降低错误率；没有信任边界，任务标题或历史消息里的指令文本可能劫持模型行为。评测、输入最小化和服务端角色过滤共同构成AI功能的工程安全线。

## 如何测试

- 后端66项单元测试通过，包含评测集结构覆盖，以及任务提案/普通聊天的伪造system角色过滤。
- `evaluate_ai_core.py`可在配置真实模型后手动运行，默认不进入单测以免消耗外部额度。
- Android `testDebugUnitTest`构建与全部单元测试通过。

## 遇到问题如何优化

真实模型评测会产生网络费用且结果存在波动，因此确定性协议测试和在线评测必须分开；CI校验数据集结构，发布前再运行真实模型基准并保存结果。

## 后续优化点

- 扩展到100条以上匿名化真实通知和多轮对话。
- 按模型版本保存基线，设置错误提案率回归阈值。

# FC复杂工具Few-shot补强（2026-07-03）

## 修改了哪些文件

- `backend/app/services/task_action_service.py`
- `backend/tests/test_task_action.py`
- `docs/dev-log.md`
- `docs/interview-notes.md`

## 核心实现流程

1. 为 `plan_task_execution` 增加稳定taskId、步骤、开始时间、专注时长和提醒的完整示例。
2. 为 `create_task_from_chat` 增加课程、DDL、子任务、预计总用时和提前提醒的完整示例。
3. 为 `plan_study_day` 增加两个任务、非重叠时间块和各自提醒的多任务示例。
4. 在Few-shot开头声明示例日期仅用于格式展示，真实调用必须以本轮可信时间和任务快照为准。
5. 测试绑定“用户示例→对应工具输出”的相邻片段，防止后续只保留工具名却误删完整示例。

## 为什么这样设计

复杂FC工具字段多、格式约束强，仅靠JSON Schema容易出现漏字段或工具选择错误。少量高质量示例能稳定输出形状；同时必须隔离示例日期，避免模型复制已经过期的绝对时间。

## 如何测试

- 执行 `tests/test_task_action.py`，22项FC测试全部通过。
- 测试覆盖三个复杂示例及“可信当前时间优先”约束。
- 执行后端完整测试，67项全部通过。

## 遇到问题如何优化

最初测试按紧凑JSON统计工具名出现次数，但工具Schema使用带空格JSON，造成格式相关的误报。改为检查示例请求与工具输出的完整相邻片段后，验证目标更准确。

## 后续优化点

- 使用真实模型评测集比较补充Few-shot前后的非法提案率。
- 如果 `replan_study_day` 在真实评测中仍不稳定，再增加“保留已完成步骤”的专用示例，避免无依据扩张Prompt。

# DDL多日期与改期语义解析（2026-07-03）

## 修改了哪些文件

- `backend/app/services/notice_recognition.py`
- `backend/tests/test_notice.py`
- `docs/dev-log.md`
- `docs/interview-notes.md`

## 核心实现流程

1. 将通知按中文/英文标点切成语义子句，优先选择包含“截止、提交、上传、改为、延期”等线索的子句。
2. 枚举原文中所有显式日期、相对日期和星期日期，不再固定取第一项。
3. 根据截止词距离、改期词距离、原定/取消等失效线索为候选日期打分。
4. 时间段词与具体时刻绑定解析，避免前文“上午”污染后文“晚上8点”。
5. 截止子句只有时间时，向前寻找最近的日期，实现“7月5日上午答疑，晚上8点提交”的跨子句组合。
6. 模型证据只有逐字存在于原文时才采纳；DDL解释由规范化时间确定性生成。

## 为什么这样设计

完全相信模型会产生日期幻觉，完全忽略模型只取第一组日期又会在多日期通知中选错。候选枚举和语义线索评分保证所有时间都来自原文，同时能识别哪个时间承担截止语义。

## 如何测试

- 后端通知识别测试12项全部通过。
- 新增发布日期+截止日、原定+改期、答疑时间+提交时间、同句日期区间4类回归用例。
- 测试同时验证伪造证据文本和错误AI解释不会进入响应。

## 遇到问题如何优化

日期和时间不能分别在整段文本中取第一个，否则会把不同事件拼在一起。本次先确定截止子句，再选择日期与时间；截止子句缺日期时才回看相邻子句。

## 后续优化点

- 对一个通知包含多个独立任务和多个DDL的情况，升级为多任务候选确认。
- 用真实匿名通知持续扩充截止词、改期词和否定表达。

# AI核心评测具体值与复杂提案覆盖（2026-07-03）

## 修改了哪些文件

- `backend/evals/ai_core_cases.json`
- `backend/evals/evaluate_ai_core.py`
- `backend/tests/test_ai_eval_dataset.py`
- `backend/app/services/notice_recognition.py`
- `backend/README.md`
- `docs/dev-log.md`
- `docs/interview-notes.md`

## 核心实现流程

1. 数据集增加固定的Asia/Shanghai评测时间，通知相对时间与任务规划不再受运行日期影响。
2. 11条通知用例全部给出预期DDL具体值或null，新增发布日期、改期和跨子句提交时间。
3. 任务提案增加有效单任务规划、聊天建任务、整日规划和重排4类正向用例。
4. 评测脚本新增 `deadline_exact_accuracy` 和 `proposal_details_accuracy`，检查计划开始、DDL、时长、提醒、任务ID序列和时间块时长。
5. 失败报告同时输出预期值和实际值，便于定位模型版本或Prompt回归。
6. 确定性测试逐条验证数据集DDL；新指标首次发现并修复“晚8点”被解析为早8点的问题。

## 为什么这样设计

只判断 `deadline_status=explicit` 会让“识别出了日期但日期错误”的高风险结果仍然得分。复杂FC只检查工具名也无法证明参数可执行；核心评测必须覆盖最终会落库的具体字段。

## 如何测试

- 通知、FC和评测集定向测试共38项全部通过。
- 11条通知的确定性DDL逐条与预期毫秒值比较。
- 评测字段比较器覆盖单值、时间值和多任务数组。
- 真实模型脚本保持手动运行，避免单元测试消耗外部额度。
- 三项核心修复完成后的后端完整测试为73项全部通过。

## 遇到问题如何优化

相对日期若使用运行当天会让评测结果不可复现，因此数据集固定可信时间，并让通知服务的Prompt时钟可注入。具体值校验也暴露了原有状态指标看不到的“晚8点”时段错误。

## 后续优化点

- 发布前运行真实模型全量基准并保存结果快照。
- 增加多轮指代、错误taskId和计划部分覆盖的字段级指标。

# 识别确认页合法性与用户修正证据（2026-07-03）

## 修改了哪些文件

- `Android/app/src/main/java/com/example/xiaovtask/ui/confirm/ConfirmFragment.java`
- `Android/app/src/main/java/com/example/xiaovtask/repository/SqliteTaskRepository.java`
- `Android/app/src/main/java/com/example/xiaovtask/util/LearningCardValidator.java`
- `Android/app/src/main/java/com/example/xiaovtask/constant/AppConstants.java`、`FieldEvidenceSource.java`
- `Android/app/src/main/res/layout/fragment_confirm.xml`
- `Android/app/src/main/res/values/strings.xml`
- `Android/app/src/test/java/com/example/xiaovtask/util/LearningCardValidatorTest.java`
- `docs/dev-log.md`
- `docs/interview-notes.md`

## 核心实现流程

1. 确认页保存前校验标题非空且不超过80字、DDL晚于当前时间、提醒范围0至10080分钟、预计用时1至720分钟。
2. 计划预览同样拒绝过去DDL，避免先生成无效建议再在保存阶段失败。
3. 新增纯 `LearningCardValidator`，Repository在开启事务前再次校验任务、计划窗口和提醒时间。
4. Repository先检查operationId重放，再校验新输入，保证历史成功操作不会因时间流逝而失去幂等性。
5. 标题、科目、DDL或提交入口被编辑时，确认页证据标签即时变成“用户确认”；改回原值则恢复原来源。
6. DDL被修改后重新生成确定性解释，并清除不再成立的“默认23:59”说明。

## 为什么这样设计

UI校验提供具体反馈，但不能作为最终数据边界；聊天建任务和未来入口也可能直接调用Repository。因此用纯校验器在Repository二次拦截，同时保持ViewModel薄转发和数据库线程规则。

## 如何测试

- Android编译与43项单元测试全部通过，Lint为0 errors。
- 新增未来合法任务、空标题、过去DDL、过去提醒、越界计划窗口和提醒范围测试。
- 编译覆盖确认页证据来源更新和Repository接线。

## 遇到问题如何优化

校验最初放在幂等查询之前会导致旧成功操作在DDL过去后无法重放；调整为“先查operationId，再校验首次请求”，保证重试返回首次事实。

## 后续优化点

- 增加Android仪器测试，真实点击确认页验证错误提示和数据库不落脏数据。
- 为用户修正后的字段保存修改前后差异，支持后续模型纠错分析。
