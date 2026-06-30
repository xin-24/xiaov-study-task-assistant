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
