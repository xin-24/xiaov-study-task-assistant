# 小V对话失败状态与重试

## 这个功能我做了什么

我为本地聊天消息增加了 pending、success、failed 三种状态和 requestId。发送时用户消息与小V占位消息在同一事务中保存；回答成功后更新为 success，网络失败后更新为 failed。页面会为失败消息展示重试按钮，重试复用原始用户问题和同一条小V消息，不会产生重复聊天记录。应用异常终止留下的 pending 消息会在下次加载时恢复为 failed。

## 核心技术点

- SQLiteOpenHelper 数据库版本升级与 ALTER TABLE 迁移。
- 使用 requestId 建立一轮用户消息和助手消息的关联。
- Repository 在 diskIO 串行执行 SQLite 操作，在后台发起 AskVService 调用，最终回主线程刷新 UI。
- AppResult 的 LOADING、STREAMING、SUCCESS、ERROR 状态驱动页面展示。
- RecyclerView Adapter 根据消息状态渲染“正在思考”或“发送失败/重试”。

## 面试官可能问什么

1. 为什么不直接把网络错误当作一条聊天消息？
2. 为什么需要 requestId，不能只找上一条用户消息吗？
3. 如何处理应用在流式输出过程中被杀掉？
4. 数据库升级怎样避免影响已有用户聊天记录？
5. 为什么聊天上下文只使用 success 消息？

## 参考回答

1. 网络错误不是模型回答。把它存为正常回答会污染模型上下文，也让 UI 无法提供正确的重试交互，因此应使用独立状态和错误字段表达。
2. 只找上一条用户消息在连续发送、历史排序变化或未来支持多会话时不可靠。requestId 是明确的关联键，能保证重试准确定位原始提问。
3. 小V占位消息持久化为 pending。进程重启后内存中的活跃请求集合为空，Repository 将遗留 pending 标记为 failed，用户可以主动重试。
4. 将数据库版本从 10 升到 11，对已有 chat_message 表执行 ADD COLUMN，并为旧记录提供 success 默认值；新安装则直接按完整表结构创建。
5. failed 消息的正文不是有效对话内容，pending 消息也没有完整回答。只传 success 能避免模型看到错误文案和半截输出。

## 我必须理解的知识点

- 数据库事务：用户问题和小V占位消息必须要么同时写入，要么同时失败。
- 数据库迁移：已安装用户不会重新执行 onCreate，字段变更必须写在 onUpgrade。
- 幂等重试：重试更新原消息而不是重复创建消息，避免数据膨胀。
- 异步回调：网络和 SQLite 不在主线程执行，UI 更新必须回到主线程。
- 状态机：pending → success 或 pending → failed，failed 可以再次变为 pending。

# 小V流式回答打字机展示

## 这个功能我做了什么

我把模型返回的分段流式文本改为前端逐字展示。网络层收到的仍是 SSE 片段，Adapter 将片段累计成目标文本，再通过主线程 Handler 每 24ms 输出一个 Unicode 字符，只更新最后一条小V气泡。最终回答到达后会等待队列播放完成，再切换为成功状态。

## 核心技术点

- SSE 网络分片与 UI 打字机动画解耦。
- Handler(MainLooper) 定时更新 UI，保证 View 只在主线程修改。
- notifyItemChanged 只更新最后一个 RecyclerView Item，避免每个分片 notifyDataSetChanged。
- 使用 typewriterFrameScheduled 防止高频网络分片不断重置动画定时器。
- Fragment 销毁时移除 Handler 回调，避免内存泄漏和无效 UI 更新。

## 面试官可能问什么

1. 为什么模型流式返回不是一个字一个字？
2. 为什么不能每收到一段就刷新整个 RecyclerView？
3. 为什么打字机逻辑放在 Adapter，而不是 Repository？
4. 高频网络片段如何避免动画被不断推迟？
5. 如何避免页面销毁后 Handler 继续更新 View？

## 参考回答

1. 大模型通常按 token 或网络分片返回，一段可能包含多个字；逐字效果属于客户端视觉层能力。
2. 全量刷新会重新绑定所有消息、反复滚动列表，消息多时会造成掉帧。只更新最后一条能将刷新范围限制在正在变化的气泡。
3. Repository 的职责是获取和保存数据，逐字展示不改变业务数据，把它放在 Adapter 能保持分层清晰。
4. 使用一个“动画帧已安排”标记。新的片段只更新目标文本，不重复 postDelayed；当前帧执行后再安排下一帧。
5. 在 Fragment.onDestroyView 调用 Adapter.release，移除主线程 Runnable，避免旧 View 被持续引用或刷新。

## 我必须理解的知识点

- Token 流式输出与打字机动画是两个独立概念。
- Android Handler 用于在主线程延迟执行 UI 任务。
- Unicode 码点：用 offsetByCodePoints 而非简单固定截取，避免把 emoji 等代理对拆开。
- RecyclerView 局部更新：notifyItemChanged 比 notifyDataSetChanged 更适合高频单项变化。

# 小V流式气泡换行滚动

## 这个功能我做了什么

我解决了流式打字时长文本气泡增高、历史消息没有及时上推的问题。Adapter 在 TextView 完成布局后检查实际行数；当小V消息新增一行时通知 Fragment 滚动到最新消息，而不是每个字符都滚动。

## 核心技术点

- TextView.post：等待本次 setText 后的布局完成。
- TextView.getLineCount：读取真实换行数，不依赖字符数量估算。
- RecyclerView ViewHolder 复用保护：用绑定消息 id 忽略过期回调。
- 按“新增行”而不是按“新增字符”驱动自动滚动。

## 面试官可能问什么

1. 为什么不能根据字符串长度判断是否换行？
2. 为什么要等 TextView 布局完成后再读 lineCount？
3. 为什么不能每个字符都调用 scrollToPosition？

## 参考回答

1. 实际换行还取决于字体、屏幕宽度、气泡 padding 和用户字体缩放，字符串长度不可靠。
2. setText 后布局异步进行，立即读取 lineCount 可能得到旧值或 0，因此通过 post 等待下一轮主线程布局。
3. 每字符滚动会造成大量 RecyclerView 布局和滚动任务，表现为抖动；按新增行滚动能兼顾可见性和性能。

## 我必须理解的知识点

- Android View 的测量、布局、绘制是异步 UI 流程。
- RecyclerView 会复用 ViewHolder，异步回调必须校验当前绑定的数据身份。
- 自动滚动是 UI 策略，应与网络和数据库层分离。

# Demo收口权限、首页口径与验收清单

## 这个功能我做了什么

我为 Android 13+ 增加了通知权限请求入口，修正了首页统计口径，把“已完成”和“已结束”分开，并让逾期未完成任务稳定出现在首页逾期分组。同时补了一份 Demo 手动验收清单，明确当前收口版本要验证的核心路径。

## 核心技术点

- ActivityResultLauncher 请求运行时危险权限。
- POST_NOTIFICATIONS 只在 Android 13+ 需要动态申请。
- DONE 和 ENDED 是不同业务状态：DONE 是用户完成，ENDED 是截止后结束或未完成。
- 首页状态模型负责空态和统计口径，UI 只渲染结果。
- 单元测试固化统计口径，防止后续把 ENDED 再误计入已完成。

## 面试官可能问什么

1. 为什么通知权限要在 Activity 请求，而不是 Scheduler 或 Repository？
2. 为什么提醒保存成功但通知权限被拒绝时，整体不返回 ERROR？
3. 为什么要区分 DONE 和 ENDED？
4. 为什么首页逾期分组要包含 ENDED？
5. 手动验收清单和自动化测试分别解决什么问题？

## 参考回答

1. POST_NOTIFICATIONS 是运行时危险权限，请求权限必须由 UI 层发起；Repository 和 Scheduler 只能报告权限状态，不能持有页面引用或弹系统权限框。
2. 学习任务已经写入数据库时，请求本身已经完成。提醒或通知属于系统服务副作用，失败后应在复合结果里提示，而不是让 UI 误以为保存失败。
3. DONE 表示用户主动完成，可用于成就和完成率；ENDED 表示任务截止后结束，不应该计入完成成果。
4. 任务被自动转为 ENDED 后，原始 TODO/DOING 状态不再存在。如果逾期分组不包含 ENDED，首页就看不到逾期未完成任务。
5. 自动化测试适合固定纯逻辑口径，比如统计分类；手动验收适合覆盖多端联动、权限弹窗、后端服务、系统通知和用户演示流程。

## 我必须理解的知识点

- Android 13 的 POST_NOTIFICATIONS 权限模型。
- ActivityResultLauncher 的生命周期约束。
- 数据库主状态和 UI 展示状态不能混用。
- 复合操作成功语义：数据库成功后整体成功，系统服务结果放在 data 中。
- Demo 收口不是继续加功能，而是固定验收路径、修掉会影响演示可信度的问题。

# 后端多模型路由与通知抽取升级

## 这个功能我做了什么

我把 Android 硬编码 DeepSeek 的单模型调用改成后端统一路由。普通对话、任务意图和通知首次抽取使用 Lite 并关闭思考；复杂规划和通知结构修复使用 Pro 并开启思考。调用层按 vivo 示例携带 UUID `request_id`，任务变更按竞赛文档的 `<APIs>...</APIs>` Function Calling 格式封装和解析。同时增加精确问候本地回复、连接复用、有限重试、可选 Qwen 灾备和调用日志。

## 核心技术点

- 策略路由：业务代码依赖 FAST/REASONING/FALLBACK 角色，不依赖具体模型名。
- 协议适配：Doubao 使用 `thinking.type`，Qwen 使用 `enable_thinking`。
- vivo 请求契约：Bearer AppKey、UTF-8 JSON 和单次请求 UUID `request_id`。
- Function Calling：在 system 中使用 JSON 定义 API，解析 assistant 返回的 `<APIs>...</APIs>`，预留 `role=function` 结果回传角色。
- 结构化输出防御：JSON 解析、Pydantic 校验和确定性日期归一化组成多层校验。
- 有界重试：只有 429、5xx、网络异常和空回答可重试，流式已输出内容后不重试。
- 连接池：懒加载共享 AsyncClient，由 FastAPI lifespan 在停机时关闭。
- 可观测性：记录 requestId、业务场景、模型、思考状态、总耗时和首字耗时。

## 面试官可能问什么

1. 为什么不让 Android 直接选择模型？
2. 为什么通知抽取不一开始就用 Pro 开思考？
3. 什么错误可以重试，什么错误不应该重试？
4. 为什么流式回答输出一部分后不再自动重试？
5. 模型返回合法JSON是否就表示结果正确？
6. 如何证明多模型路由确实改善了用户体验？

## 参考回答

1. 模型选择、灾备和思考参数是服务端策略。放在后端可以不发布 App 就切换模型，也能防止客户端绕过限制或暴露供应商细节。
2. 通知通常是短文本的结构化抽取，Lite 关思考已能覆盖常规场景。先校验再升级可以在不牺牲可靠性的前提下降低常规等待时间。
3. 429、5xx、网络抖动和空回答可能是短暂故障，可以有界重试；鉴权失败、请求参数错误和原始通知信息缺失不会因为重试自动修复。
4. 重试后新回答会从头开始，与旧片段拼接会重复或语义断裂。因此只在首个有效内容到达前允许重试。
5. 不是。JSON只保证语法结构，还需要验证必填字段、时间范围、状态枚举和与原始通知的证据一致性，最后仍由用户确认后入库。
6. 对比改造前后的首字 P50/P95、总耗时、JSON一次通过率、Pro升级率、用户修正率和规划接受率，不使用未实测的毫秒数宣称优化成果。

## 我必须理解的知识点

- 策略模式和后端依赖倒置。
- SSE 流式协议、首字时间和部分输出失败的处理。
- HTTP 4xx/5xx 的可重试语义。
- JSON、Schema校验和业务语义校验的区别。
- 大模型不是数据库事实源，任务状态和规划冲突应由 SQLite 与确定性代码计算。
- 超时、重试、降级和熔断分别解决什么问题。

# Android Kotlin 重复类启动修复

## 这个功能我做了什么

我定位了 Android Debug 包无法构建的 Kotlin 重复类问题。AndroidX Activity 带入了 `kotlin-stdlib:1.8.22`，Lifecycle 的 Coroutines 依赖链带入了旧的 `kotlin-stdlib-jdk7/jdk8:1.6.21`。我用 Kotlin BOM 把相关组件对齐到 `1.8.22`，并完成了重复类检查、APK 构建和单元测试。

## 核心技术点

- Gradle 传递依赖与版本冲突解析。
- `dependencyInsight` 定位某个 artifact 的完整引入链。
- Kotlin 1.8 标准库合并后的 `stdlib` 与 `stdlib-jdk7/jdk8` 兼容关系。
- Gradle Platform/BOM 统一同一技术栈组件版本。
- `checkDebugDuplicateClasses` 和 `assembleDebug` 的分层验证。

## 面试官可能问什么

1. 项目全是 Java，为什么还会有 Kotlin 依赖冲突？
2. 为什么新 `kotlin-stdlib` 会与旧 `stdlib-jdk7/jdk8` 产生重复类？
3. 为什么使用 BOM，而不是直接 exclude 旧包？
4. 怎样证明修复的是根因，不是偶然编译通过？

## 参考回答

1. AndroidX 内部有 Kotlin 实现，Java 项目引用 AndroidX 时仍会通过传递依赖引入 Kotlin 运行库。
2. Kotlin 1.8 已把 JDK 7/8 扩展实现合并到主 `stdlib`，而 1.6.21 的拆分包仍包含这些 class，两者同时打包就会重复。
3. BOM 在依赖解析时对齐整组 Kotlin 组件，语义是“使用兼容版本集”。直接 exclude 可能隐藏其他版本漂移，也可能误删某个库真正需要的运行依赖。
4. 先用同一个 `checkDebugDuplicateClasses` 稳定复现，再用 `dependencyInsight` 验证 `1.6.21 -> 1.8.22`，最后运行重复类检查、完整 Debug APK 构建和单元测试。

## 我必须理解的知识点

- 直接依赖、传递依赖和最终 Runtime Classpath 的区别。
- Gradle 版本冲突解析与 BOM 约束如何影响选中版本。
- Duplicate class 属于打包期 classpath 冲突，不是 Java 源码重复定义。
- 修复依赖问题要同时验证依赖树和最终构建产物。

# 比赛账号注册与 JWT 鉴权

## 这个功能我做了什么

我为原本公开的 AI 后端增加了比赛账号体系。用户通过邀请码注册，密码只以 Argon2 哈希写入服务端独立 SQLite，成功后获得 7 天 JWT。所有 AI 路由统一验证 Bearer Token。Android 增加登录注册入口、会话持久化和请求头注入，Token 过期或被拒绝时会清除本地会话并返回登录页。学习任务、聊天和个人资料仍只保存在手机 SQLite，后端不做云同步。

## 核心技术点

- Argon2 是专门用于密码存储的慢哈希；数据库不保存可还原的明文密码。
- JWT 使用 `sub` 标识用户，`iat`、`exp`、`iss` 限制签发时间、有效期和签发方，服务端只接受固定 HS256 算法。
- FastAPI `Depends` 在 include_router 时统一施加鉴权，健康检查和注册登录接口作为明确白名单。
- SQLite 使用唯一用户名约束、`BEGIN IMMEDIATE` 和 WAL，保证并发注册时重复用户名与人数上限不会只依赖应用层判断。
- Android 网络接口保持异步签名，Repository 负责持久化会话，Service 负责 HTTP，UI 只渲染 AppResult。
- 动态广播使用 `RECEIVER_NOT_EXPORTED`，避免其他应用伪造“登录过期”事件。
- Token 只存于应用私有 SharedPreferences，Manifest 关闭系统备份，密码不落地。

## 面试官可能问什么

1. 为什么 20 人比赛仍需要鉴权？
2. 为什么密码不能直接加密后保存？
3. JWT 已经自包含，为什么每次请求仍查询用户表？
4. 为什么比赛版使用 SQLite，而不是 PostgreSQL？
5. JWT 能解决 HTTP 明文传输问题吗？
6. 为什么不允许同一安装实例自由切换账号？

## 参考回答

1. 鉴权不仅区分用户，更重要的是保护共享的大模型 AppKey 和调用额度。没有鉴权时，任何拿到服务器 IP 的人都能消耗额度。
2. 密码验证不需要还原原文，应使用带盐的慢哈希。即使数据库泄露，Argon2 也会显著提高离线猜密码的成本。
3. JWT 验证签名只能证明 Token 是服务端签发的。继续查询用户表可以发现账号已删除或被停用，避免有效期内的旧 Token 无法控制。
4. 当前只有约 20 个账号，注册和登录写入很少，单容器单 worker 下 SQLite 成本最低且足够可靠。若未来多实例部署或账号规模扩大，再迁移 PostgreSQL。
5. 不能。JWT 解决身份可信和防篡改，不负责传输机密性；通过公网 HTTP 时密码和 Token 仍可能被窃听，必须配合 HTTPS。
6. 当前本地任务表没有 userId。如果账号 B 登录后继续使用账号 A 的数据库，会产生隐私串号。比赛版明确一安装一账号，未来要切换必须增加本地隔离或清库确认。

## 我必须理解的知识点

- 密码哈希、普通哈希、加密三者的用途不同。
- JWT 的 Header、Payload、Signature 结构，以及签名不等于加密。
- 401 表示未认证或凭据失效，403 表示身份有效但禁止访问。
- SQLite 唯一约束和事务才是并发一致性的最终保障，先查再插本身存在竞态。
- Android SharedPreferences `apply()` 与 `commit()` 的线程和阻塞差异。
- 身份账号与业务数据隔离是两件事；只增加登录页不会自动让本地数据支持多账号。

# Android Release HTTPS 加密传输

## 这个功能我做了什么

我把 Android 的开发网络和正式网络彻底分开。Debug 继续访问本机、模拟器和局域网 HTTP；Release 只接受通过 Gradle 注入的单个 HTTPS 服务器 IP，移除了全部开发回退地址。主 Manifest 和 Network Security Config 从系统层禁止 Release 明文流量，服务器文档则明确了 IP SAN 证书、TLS 启动和证书信任要求。

## 核心技术点

- Gradle buildType 为 Debug 和 Release 生成不同 BuildConfig 常量。
- Gradle Provider 读取 `XIAOV_BACKEND_URL`，构建期拒绝 HTTP 生产地址。
- Android Network Security Config 控制 cleartext、系统 CA 和用户 CA 信任范围。
- Source Set 资源优先级让 Debug 覆盖主 Manifest 和同名 XML，Release 继续使用严格配置。
- HTTPS 同时提供机密性、完整性和服务器身份校验；JWT 本身只有签名，没有传输加密。
- 使用 IP 访问 HTTPS 时，证书 SAN 必须包含该 IP，不能只依赖 Common Name。

## 面试官可能问什么

1. 为什么不能直接把 Manifest 的 HTTP 全局关掉？
2. 为什么 Release 还要清除 127.0.0.1 和模拟器地址？
3. URL 已经是 HTTPS，为什么还要 Network Security Config？
4. 自签名证书为什么不能直接在 Android 上使用？
5. 使用服务器 IP 和使用域名的证书有什么区别？

## 参考回答

1. 当前本地开发依赖 adb reverse、模拟器网关和局域网服务。全局关闭会使 Debug 无法联调，因此用 buildType 隔离，而不是降低 Release 安全性。
2. 真机的 127.0.0.1 指向手机自身，10.0.2.2 是模拟器特殊地址；保留它们既增加超时，也可能把正式数据交给设备上意外监听的服务。
3. HTTPS URL 是配置约定，Network Security Config 是平台强制策略。即使未来有人误改 URL，Release 的系统网络栈仍会拒绝明文连接。
4. HTTPS 不只需要加密，还必须验证服务端身份。自签名证书不在系统信任链中，需要将私有 CA 公钥安全地加入 Release trust anchor 后重新构建，不能使用“信任所有证书”。
5. 两者都依赖 SAN 匹配。使用 IP 时 SAN 必须是 IP 类型并等于连接 IP；普通只包含域名 SAN 的证书不能用于裸 IP。

## 我必须理解的知识点

- HTTP 明文可能被窃听和篡改，登录密码与 Bearer Token 都会受影响。
- TLS 证书链、SAN、主机名/IP 校验和私钥分别承担什么职责。
- Debug 配置不能通过 Manifest 合并意外进入 Release。
- BuildConfig 只决定目标地址，Network Security Config 才是 Android 运行时的强制边界。
- 证书私钥只能存在服务器安全目录；APK 只能包含公开 CA 或证书公钥信息。

# 比赛版 AI 请求限流

## 这个功能我做了什么

我在 JWT 鉴权之后增加了统一 AI 请求限流。每个账号每分钟最多调用 8 次，同时最多保留 2 个 AI 请求，整个 Python 进程最多处理 8 个 AI 请求。超限请求在进入业务接口前返回 429 和 Retry-After，不再消耗 vivo 模型额度。限流租约会覆盖完整 SSE 生命周期，并在成功、失败或取消后释放。

## 核心技术点

- 使用 `time.monotonic()` 计算滑动窗口，不受系统时间校准影响。
- `deque` 保存每用户最近请求时间，按时间顺序从队首清理过期记录。
- `threading.Lock` 让“检查并递增”成为一个原子临界区，避免并发请求同时穿透上限。
- 用户频率、用户并发和全局并发解决三类不同问题，不能只设置一个数字。
- FastAPI yield dependency 相当于请求作用域租约，finally 保证异常路径也释放容量。
- 429 表示客户端请求速率或当前容量超限，Retry-After 告诉客户端何时适合重试。

## 面试官可能问什么

1. 为什么每用户并发不是 1？
2. 为什么选择滑动窗口而不是固定窗口？
3. 为什么要同时限制每用户次数和全局并发？
4. SSE 流式请求什么时候释放并发名额？
5. 这个限流器能否支持两个 Uvicorn worker？
6. 为什么容量满时返回 429，而不是无限排队？

## 参考回答

1. 当前任务操作语句会并行请求普通回答和操作意图解析，这是现有产品流程的合法双请求。设为 1 会让其中一个稳定失败，因此比赛版设为 2。
2. 固定窗口在分钟边界可能允许上一分钟末尾和下一分钟开头连续放过两倍请求。滑动窗口始终检查最近 60 秒，更符合“每分钟 8 次”的真实语义。
3. 次数限制防止单个账号持续刷额度，用户并发防止连点占满连接，全局并发保护服务器和上游 AppKey。三者关注的资源维度不同。
4. 依赖获取租约后执行 yield，FastAPI 在整个响应结束后进入 finally。对 SSE 来说是流关闭、完成或异常断开时释放，而不是返回 StreamingResponse 对象时立即释放。
5. 不能形成全局一致限制。每个 worker 都有独立内存和锁，两个 worker 实际可能放行 16 个全局请求。多进程时要改为 Redis、共享网关或只运行一个 worker。
6. 无界排队会增加内存占用，并让用户等到客户端超时。比赛版容量较小，快速返回 429 能让客户端明确提示并稍后重试；需要排队时也必须是有长度和超时的队列。

## 我必须理解的知识点

- 频率限制和并发限制的区别：一个统计时间窗口，一个统计正在执行的数量。
- 临界区必须覆盖检查与更新，否则会出现 check-then-act 竞态。
- `time.time()` 与 `time.monotonic()` 的用途不同。
- 任何 acquire 都必须与 finally release 配对，避免异常后永久占用名额。
- 进程内锁只能协调同一个进程，不能协调多 worker 或多服务器。

# vivo 实时短语音 ASR 接入

## 这个功能我做了什么

我把原来错误的 HTTP+Base64 ASR 占位实现替换成 vivo `/asr/v2` 实时 WebSocket 协议。Android 选择合规 PCM/WAV 后上传到自己的后端，后端校验音频、提取 PCM、用 WSS 按 40ms 分帧发送，并把最终转写继续交给任务字段抽取。AppKey 始终留在服务端，真实官方音频已经完成端到端验收。

## 核心技术点

- 16kHz × 16bit × 单声道 × 40ms = 1280 字节，所以每个二进制帧固定 1280 字节。
- WAV 是带 RIFF 容器头的 PCM；上游要求发送裸 PCM，不能把整个 WAV 文件原样当 PCM 发送。
- WebSocket 全双工：发送音频的同时必须接收 started、中间结果、最终结果和错误，避免接收队列积压。
- `reformation=0` 表示追加，`reformation=1` 表示修正；`is_last=true` 表示当前短语音最终结果。
- Android→后端使用 HTTPS，后端→vivo 使用 WSS；JWT 和 AppKey 都不能替代 TLS。
- 请求体流式累计并在 2MB 前停止，协议层再限制 PCM 最长 60 秒，形成体积和业务时长两层防护。
- vivo `user_id` 由本地账号标识哈希生成，稳定但不直接暴露数据库主键。

## 面试官可能问什么

1. 为什么不让 Android 直接连接 vivo WebSocket？
2. 为什么一个 40ms PCM 帧是 1280 字节？
3. WAV 文件为什么要去掉文件头？
4. 为什么发送和接收要并发？
5. WSS 与 HTTPS 有什么关系，为什么两段都要加密？
6. 当前实现算真正的手机实时语音输入吗？
7. 20 个用户同时发 60 秒语音会怎样？

## 参考回答

1. 直接连接会把 AppKey 放进 APK，密钥可以被反编译；放后端还能统一鉴权、限流、错误映射和供应商切换。
2. 每秒 16000 个采样，每个采样 16bit 即 2 字节，单声道 40ms 是 `16000×2×1×0.04=1280` 字节。
3. WAV 前面有 RIFF、采样率、声道等元数据，上游 binary payload 要的是连续采样值。把头部当声音会产生噪声或参数错误。
4. vivo 会在音频发送期间返回中间结果和错误。如果只发送完再读取，响应可能堆满客户端队列并产生背压，严重时双方互相等待。
5. HTTPS 是 HTTP over TLS，WSS 是 WebSocket over TLS。Android 到自有后端和自有后端到 vivo 是两条独立连接，任何一段明文都会暴露对应链路的数据。
6. 还不算。当前 UI 是选文件，后端再按实时速率发送给 vivo；真正实时还需要手机 AudioRecord 边采集边上传，并处理权限、断线和中间字幕。
7. 单进程全局 AI 并发上限是 8，因此最多 8 条同时占用上游连接，其余快速返回 429。长音频会占用租约更久，压测后可增加 ASR 独立并发上限或有界队列，但比赛阶段不应无界排队。

## 我必须理解的知识点

- PCM 的采样率、位深、声道数和字节率换算。
- WAV 容器与裸 PCM 的区别。
- WebSocket 握手、文本帧、二进制帧和全双工通信。
- asyncio Task 的取消、异常传播和 finally 清理。
- HTTP 413、415、422、502、503 的不同语义。
- WSS/HTTPS、Bearer Token 和密钥托管分别解决什么安全问题。
- 文件上传后实时回放与麦克风端到端实时流的产品体验差异。

# Android 真机提醒可靠性修复

## 这个功能我做了什么

我修复了 AlarmManager 提醒在真机后台可能不弹、重启后丢失、权限缺失只提示不引导的问题。提醒触发广播现在用 goAsync 等待异步数据库流程，Alarm 被消费后记录 fired；SQLite 中未来 pending 提醒会在开机、APK 更新、精确闹钟权限恢复和应用启动时重新注册。通知改用高优先级新渠道，并补齐通知权限和精确闹钟设置跳转。

## 核心技术点

- AlarmManager 是易失的系统调度状态，SQLite 才是可恢复的提醒事实源。
- `setExactAndAllowWhileIdle` 允许在 Doze 中执行精确 RTC_WAKEUP 提醒，但 Android 12+ 需要 exact alarm 特殊权限。
- BroadcastReceiver.onReceive 默认运行在主线程且生命周期很短；异步工作必须 `goAsync()`，完成后必须 `PendingResult.finish()`。
- Android 13+ POST_NOTIFICATIONS 是危险权限，只能由 UI 通过 ActivityResultLauncher 请求。
- PendingIntent 的身份主要由组件、action、data、类别和 requestCode 决定，extras 不参与身份比较；本项目用 Reminder.id 派生 requestCode。
- 通知渠道创建后 importance 由用户控制，应用不能强制升级旧渠道，因此可靠提醒使用新的高优先级渠道 ID。
- 恢复操作必须幂等：同一个 PendingIntent 再次 setExact 是更新，不应产生多条相同 Alarm。

## 面试官可能问什么

1. 为什么设备重启后需要重新设置 AlarmManager？
2. ReminderReceiver 为什么不能直接异步查询后什么都不管？
3. 为什么不用主线程同步查 SQLite，代码会更简单？
4. 为什么恢复时只处理未来 pending 提醒？
5. 为什么新建通知渠道而不是提高旧渠道的重要级别？
6. `setExactAndAllowWhileIdle` 是否能保证所有 vivo/小米设备百分之百准时？
7. 用户强行停止应用后为什么提醒不会触发？

## 参考回答

1. 系统重启会清除 AlarmManager 中尚未触发的注册，但应用 SQLite 仍存在，所以监听 BOOT_COMPLETED 后从持久化数据重建。
2. onReceive 返回后系统认为广播处理结束，后台进程优先级会下降，异步回调可能来不及执行。goAsync 返回 PendingResult，让系统知道处理尚未结束，最终必须 finish。
3. BroadcastReceiver 默认在主线程，SQLite 读写可能阻塞界面或触发 ANR，也违反项目统一线程模型。正确方式是异步 Repository 配合 goAsync。
4. fired/canceled 已经完成或撤销，过去时间重新注册可能立即触发陈旧通知。只恢复未来 pending 才符合当前业务事实。
5. Android 通知渠道首次创建后，应用不能覆盖用户选择或提高 importance。更换渠道 ID 才能为新提醒建立默认 HIGH 级别，但用户仍有最终控制权。
6. 不能承诺百分之百。标准 Android 层已处理 Doze、精确权限和开机恢复，但部分厂商还有自启动、电池优化策略，需要真机授权和验收，应用不能绕过用户或系统限制。
7. 强行停止会把应用置于 stopped 状态，系统有意阻止其接收大多数广播和 Alarm。用户重新打开应用后 stopped 状态解除，本实现会从 SQLite 恢复仍在未来的提醒。

## 我必须理解的知识点

- AlarmManager、Doze、RTC_WAKEUP 和 exact alarm 权限。
- BroadcastReceiver 的主线程模型、goAsync 和十秒级处理窗口。
- PendingIntent 身份匹配与幂等更新。
- Android 13 通知运行时权限和 Android 8 通知渠道。
- BOOT_COMPLETED、MY_PACKAGE_REPLACED、精确闹钟权限变化广播。
- 系统标准后台限制与厂商自启动/省电策略的边界。
- 主数据库状态与可重建系统副作用之间的一致性设计。

# 后端 Docker 生产部署配置

## 这个功能我做了什么

我把 FastAPI 后端改造成可发布的 linux/amd64 非 root 镜像，并准备了腾讯云生产 Compose。Android 只访问 Nginx 443，FastAPI 8000 只在 Docker 网络中可见；账号 SQLite 使用命名卷持久化。因为没有域名，我按 Let’s Encrypt shortlived IP 证书设计了 HTTP Challenge、HTTPS 切换和自动续期流程，同时让生产环境缺少 JWT、邀请码或 vivo 凭据时直接拒绝启动。

## 核心技术点

- Buildx 跨架构构建：ARM64 Mac 构建 linux/amd64 镜像，服务器只 pull，不承担构建峰值内存。
- 构建上下文允许列表：只把 app 和生产 requirements 发送给 BuildKit，防止 `.env`、数据库和证书误入镜像层。
- 最小权限容器：非 root UID、只读根文件系统、drop capabilities、no-new-privileges、PID/内存上限。
- 单 worker：SQLite 写入和内存限流只在一个进程内保持一致，不能为了“并发”盲目增加 worker。
- 数据卷：容器是可替换计算单元，auth.db 必须存在独立命名卷；删除容器不等于删除数据，删除 volume 才会丢数据。
- 反向代理：Nginx 终止 TLS、限制上传大小、关闭 SSE 缓冲并设置长请求超时，再代理到内部 backend:8000。
- 两阶段 TLS：证书不存在时使用 Bootstrap Nginx 服务 ACME Challenge；证书签发后再启动引用证书路径的正式 Nginx。
- IP 证书有效期短，续期任务必须高频、自动执行，并在成功后 reload Web 服务器。
- 生产配置 fail-fast：容器启动阶段验证密钥，不让健康接口掩盖配置缺失。

## 面试官可能问什么

1. 为什么不直接在腾讯云 2GB 服务器上 docker build？
2. ARM64 Mac 如何构建 x86_64 服务器镜像？
3. 为什么 FastAPI 8000 不映射到宿主机？
4. 为什么当前只能运行一个 Uvicorn worker？
5. 为什么 SQLite 要挂载 volume？
6. 为什么申请证书要先启动一个 HTTP-only Nginx？
7. Docker 镜像构建成功是否代表生产部署成功？
8. 如何证明 AppKey 和 JWT_SECRET 没有进入镜像？

## 参考回答

1. 服务器无 Swap 且内存有限，pip 安装和跨层压缩会制造构建峰值。本地构建后推仓库能让服务器只负责下载和运行，也让版本发布更可重复。
2. 使用 Buildx 和 `--platform linux/amd64`。BuildKit 通过跨架构构建能力生成目标清单，不能把 Mac 默认构建出的 arm64 镜像直接交给 amd64 服务器。
3. 8000 是明文应用端口，公开后可以绕过 Nginx 的 TLS、上传限制和统一入口。Compose 只 expose 给内部网络，公网安全组也不开放 8000。
4. 当前限流计数保存在进程内，SQLite 写入也按单实例设计。多个 worker 会各有一份限流状态并放大上限；需要多 worker 前应把限流迁移 Redis、账号库迁移到服务型数据库。
5. 镜像层和容器可写层都不适合持久数据。升级时容器会被替换，命名卷独立于容器生命周期，才能保留账号数据库。
6. 正式 Nginx 配置引用尚未签发的证书文件，直接启动会失败。Bootstrap 只在 80 提供 Challenge 文件，签发后再切换 443。
7. 不代表。还要验证运行时环境变量、健康检查、卷权限、HTTPS 链、Android 信任、续期、日志和回滚。本轮已完成 AMD64 实际构建、非 root 运行、生产 fail-fast 与健康接口验证，服务器上仍要继续验收持久卷和完整 TLS 链。
8. Docker 构建上下文由 `.dockerignore` 允许列表限制，Dockerfile 不 COPY `.env`，生产密钥通过服务器 `backend.env` 运行时注入。还可在发布前检查 history、导出文件系统和使用 secret scanner。

## 我必须理解的知识点

- 镜像、容器、仓库、Compose 和 volume 的生命周期差异。
- OCI 平台标识 linux/arm64 与 linux/amd64。
- Docker layer 缓存以及删除文件不等于从历史层删除秘密。
- 容器网络中的 expose 与宿主机 ports 映射。
- TLS 终止、ACME HTTP-01/Webroot 和证书自动续期。
- Uvicorn worker、SQLite、进程内限流之间的关系。
- build-time 配置与 runtime secret 注入的安全边界。
