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

# Android Release 临时 HTTP 公网接入

## 这个功能我做了什么

我把 Android Release 的唯一服务器地址改为 `http://124.220.76.94:18080`，并同步调整 Gradle 协议校验、Manifest 和 Network Security Config，使用户真机可以直接访问腾讯云 Docker 后端。Release 仍不携带本机、模拟器或局域网回退地址。

## 核心技术点

- Docker 宿主机端口 18080 映射到容器 8000，APK 必须访问前者。
- Android 9+ 的 cleartext 策略同时受 Manifest 和 Network Security Config 影响。
- BuildConfig 为 Release 注入唯一公网 URL，避免正式数据回退到开发服务。
- JWT 只防止 Token 被伪造，不会加密 HTTP 中的密码、Token 或业务内容。
- 改用高位端口属于服务暴露方式变化，不等于加密或身份校验。

## 面试官可能问什么

1. 为什么只修改 Android 的服务器 URL 还不够？
2. `usesCleartextTraffic` 和 Network Security Config 有什么关系？
3. 把 8000 换成 18080 是否可以提高安全性？
4. 有 JWT 鉴权后为什么仍然需要 HTTPS？
5. 如何将当前临时 HTTP 方案迁回 HTTPS？

## 参考回答

1. Android Release 原本在 Gradle 配置期拒绝 HTTP，平台网络安全策略也会在运行时拒绝明文，因此 URL、构建校验和 Android 网络策略必须一致。
2. Manifest 属性是应用级总开关，Network Security Config 可提供更细的明文和信任锚策略。当两者都存在时，必须检查最终合并 Manifest 和打包资源，不能只看某一个源文件。
3. 不能。高位端口可能减少一些只扫常见端口的噪声，但全端口扫描仍能发现服务，数据也仍是明文。
4. JWT 的签名用于检测 Token 篡改，但 JWT Payload 通常只是编码而非加密。HTTP 链路上的人仍可直接窃取有效 Token 并重放。
5. 由 Nginx 或其他入口在 443 终止 TLS，证书 SAN 匹配公网 IP 或域名；然后把 Release URL 改回 HTTPS，并恢复构建期 HTTPS 校验和平台级明文禁止。

## 我必须理解的知识点

- Android Manifest Merger、Build Variant 与 Network Security Config。
- Docker 宿主机端口与容器端口的映射。
- HTTP 与 HTTPS 在机密性、完整性和服务器身份校验上的差异。
- JWT 签名、Base64URL 编码和 TLS 传输加密的职责边界。
- 安全组、应用端口、反向代理和 TLS 终止的网络分层。

# Android直接语音输入与ASR识别

## 这个功能我做了什么

我在原有“选择PCM/WAV文件识别”的基础上增加了真机直接录音。用户授权麦克风后可以开始录音，点击停止或达到60秒上限时，客户端生成符合后端协议的16kHz、16bit、单声道WAV，并自动进入已有的vivo ASR转写、AI字段抽取和识别确认流程。离开页面会取消未完成录音，原有文件入口仍然保留。

## 核心技术点

- ActivityResultLauncher 在 UI 层请求 RECORD_AUDIO 危险权限。
- VoiceRecorder 接口隔离麦克风系统能力，PcmVoiceRecorder 是 Android AudioRecord 实现。
- AppExecutors.networkIO 承担阻塞式音频采集和文件 IO，主线程只接收 AppResult 状态并更新控件。
- AudioRecord 采集 16kHz、PCM 16bit、单声道数据，RIFF/WAV 头使用小端序写入。
- AppResult.LOADING、STREAMING、SUCCESS、ERROR/EMPTY 表达准备、录音中、完成和失败状态。
- 状态锁协调录音线程、停止线程和页面销毁取消请求，避免快速离页后麦克风仍启动。

## 面试官可能问什么

1. 为什么使用 AudioRecord，而不是 MediaRecorder？
2. 为什么权限请求不能放进 VoiceRecorder？
3. WAV 文件为什么需要在录音结束后回写头部？
4. 如何保证录音和文件写入不阻塞主线程？
5. 用户刚开始录音就退出页面，怎样避免后台继续占用麦克风？
6. 现在的方案与真正的流式 ASR 有什么区别？

## 参考回答

1. 后端明确要求16kHz、16bit、单声道PCM。AudioRecord能直接得到目标PCM，MediaRecorder通常输出AAC等压缩格式，还需要转码。
2. RECORD_AUDIO是危险权限，系统权限弹窗必须由Activity等UI层通过ActivityResultLauncher发起。Service只能检查并报告权限状态，不能持有页面引用。
3. WAV头包含PCM数据长度和RIFF块长度，开始录音时长度未知，因此先预留44字节，结束后根据实际采集字节数回写。
4. VoiceRecorder把AudioRecord.read和RandomAccessFile写入放进AppExecutors.networkIO；状态回调通过mainThread返回，View只在主线程修改。
5. 在录音任务提交后台线程前先占用录音状态。页面销毁的cancelRecording即使早于麦克风初始化，也会留下取消标志，录音任务看到后不会启动采集。
6. 当前是客户端整段录制WAV后一次上传，ASR结果在停止后返回；流式ASR会持续发送音频帧并接收中间文本，延迟更低但连接、重连和增量结果合并更复杂。

## 我必须理解的知识点

- Android运行时权限与ActivityResult API。
- AudioRecord状态、缓冲区读取和麦克风资源释放。
- PCM采样率、位深、声道数、字节率和WAV文件结构。
- 线程安全中的状态占用、停止标志、取消标志和竞态条件。
- ASR负责语音转文字，LLM字段抽取负责把转写文本变成任务卡，两者职责不同。
- 批量音频上传和实时流式ASR在协议、延迟及失败恢复上的差异。

# 小V语音提问ASR输入

## 这个功能我做了什么

我把直接语音输入扩展到小V聊天页。用户点击语音后录制 WAV，停止时调用后端纯 ASR 接口，转写文本只回填输入框，不自动发送；用户确认后再进入原有小V流式问答。通知输入页继续复用同一录音状态管理，但保留 ASR 后的任务字段抽取流程。

## 核心技术点

- AsrService 使用异步 AppCallback 签名，RemoteAsrService 通过 AppExecutors.networkIO 上传音频并在主线程回调。
- VoiceRecordingSession 是页面级状态协调器，统一 active、recording、stopping、cancel 和晚到回调处理。
- 后端 `/ai/audio/transcribe` 与 `/ai/notice/recognize-audio` 复用同一套有界读取、格式校验和 vivo ASR，仅在 ASR 后处理阶段分流。
- ContentUriBodyWriter 复用 ContentResolver 文件读取和 MIME 推断，调用方保证在后台线程执行。
- 小V UI 将聊天流式状态与语音状态合并计算，录音/转写期间禁止发送和清空，录音中只保留“停止”动作。
- 转写后不自动发送，降低 ASR 误识别直接触发 AI 回答或任务操作的风险。

## 面试官可能问什么

1. 为什么小V语音不能直接复用通知语音识别接口？
2. 为什么转写成功后不自动发送？
3. 两个页面如何复用录音而不复制状态机？
4. ContentResolver 读取 Uri 为什么不能放主线程？
5. 页面销毁后录音回调晚到会发生什么？
6. 纯 ASR 接口是否仍受鉴权与限流保护？

## 参考回答

1. 通知接口在 ASR 后会继续调用大模型抽取标题、课程和截止时间，返回结构化 RecognitionResult；小V只需要自然语言文本，所以拆出纯转写端点，并复用底层音频校验和 VivoAsrService。
2. ASR 可能识别错关键词。自动发送会立即产生聊天请求，甚至让任务操作意图进入二次解析；先回填输入框让用户确认，更符合可控交互和最小副作用原则。
3. 两个 ViewModel 各自持有 VoiceRecordingSession，但底层 VoiceRecorder 由 ServiceLocator 提供。Session 负责状态转换和晚到回调，页面只消费 AppResult。
4. ContentResolver 可能发生文件 IO 或跨进程调用，耗时不可控。本实现只在 networkIO 的 HTTP 上传任务中解析 MIME 和读取内容，主线程只更新 LiveData 与控件。
5. Fragment 销毁时取消仍在进行的录音并移除 LiveData 观察者。录音晚到结果由 Session 丢弃；如果已经进入纯 ASR，回调只会写入不再被页面观察的 LiveData，不会更新已销毁 View，后续还可增加网络请求取消句柄。
6. 会。端点自身依赖 require_authenticated_user，路由注册时还附加 enforce_ai_request_limit，因此需要 Bearer Token，并受用户级和全局并发限制。

## 我必须理解的知识点

- ASR 转写与 LLM 结构化抽取是两个独立阶段。
- ActivityResult 权限请求的 UI 层边界。
- AppResult 状态流与录音状态机。
- Content Uri、MIME 类型和后台流式文件读取。
- FastAPI 路由依赖、响应模型、鉴权与限流。
- 批量转写、流式 ASR 和发送前确认之间的体验与风险权衡。

# Android Debug模拟器公网后端连接修复

## 这个功能我做了什么

我排查并修复了模拟器无法连接比赛公网后端的问题。公网服务和模拟器网络都正常，真正原因是 Android Studio 安装的 Debug APK 没有使用 `XIAOV_BACKEND_URL`，仍只访问本机、模拟器宿主机和旧局域网地址。我让 Debug 主地址与 Release 复用同一公网配置，并把本地地址保留为失败回退。

## 核心技术点

- Android buildType 会生成不同的 BuildConfig，同一个 applicationId 不代表 Debug 与 Release 使用相同服务器。
- `10.0.2.2` 代表 Android 官方模拟器看到的宿主机，不是公网服务器，也不是模拟器自身。
- dumpsys 的 `DEBUGGABLE` flag 可以确认当前安装包变体，Logcat 可以确认应用实际请求的 URL。
- BackendUrlProvider 集中控制候选 URL 与优先级，业务 Service 不散落环境判断。
- TCP 可达、HTTP 健康检查和业务接口响应是三层不同的连通性证据。

## 面试官可能问什么

1. 为什么 `gradle.properties` 已配置公网地址，Debug APK 仍然不用它？
2. `127.0.0.1` 和 `10.0.2.2` 在模拟器里分别指向哪里？
3. 如何证明问题不在云服务器或安全组？
4. 为什么公网地址要排在本地回退之前？
5. 如何避免以后再次出现 Debug/Release 地址漂移？

## 参考回答

1. Gradle 属性只是输入，必须显式写进对应 buildType 的 buildConfigField。原配置只在 Release 使用 productionBackendUrl，Debug 三个字段全部是固定开发地址。
2. 模拟器里的 `127.0.0.1` 是模拟器自己，只有执行 adb reverse 后才可转到宿主机；`10.0.2.2` 是 Android Emulator 提供的宿主机别名。公网服务器必须使用公网 IP 和暴露端口。
3. 宿主机健康接口返回 200，登录接口返回预期 401；模拟器对公网 IP 的 18080 端口 TCP 连接成功。与此同时 Logcat 明确显示 App 从未请求公网，只在三个开发地址上 ConnectException，因此根因是客户端变体配置。
4. 比赛时公网服务是预期主链路，先尝试本地地址只会制造失败日志和等待；公网不可用时再回退本机，仍保留开发便利性。
5. 让 Debug 与 Release 的主地址都从同一 Gradle 属性生成，并增加构建产物检查；进一步可以把环境选择定义成明确的 build flavor 或 Debug 配置项。

## 我必须理解的知识点

- Gradle buildType、BuildConfig 与构建变体。
- Android Emulator 的回环地址、`10.0.2.2` 和 adb reverse。
- 客户端 URL 候选顺序与失败回退。
- TCP、HTTP 与业务鉴权层的故障定位方法。
- Logcat、dumpsys package 和生成源码检查。

# 主框架底部导航视觉优化

## 这个功能我做了什么

我在不替换现有自定义导航、不修改 Fragment 切换逻辑的前提下，把主框架底栏改成 64dp 的悬浮圆角卡片。四个 TextView id 和 `fragmentContainer` 全部保留，选中项增加浅蓝紫背景，未选中项保持灰色，并继续沿用 MainActivity 对文字、字体和图标 tint 的状态更新。

## 核心技术点

- LinearLayout 的 `layout_weight=1` 保证四个导航项等宽。
- 64dp 容器减去 padding 和 item margin 后，导航项仍保留约 52dp 点击高度。
- StateListDrawable 监听 `state_selected` 和 `state_pressed`，无需 Java 手动切背景。
- MainActivity 的 `TextView.setSelected` 同时驱动 XML 背景 selector，文字色和图标 tint 仍由现有代码控制。
- Fragment 容器使用 `0dp + layout_weight=1` 占据底栏之外的剩余区域，不发生内容覆盖。

## 面试官可能问什么

1. 为什么没有直接换成 BottomNavigationView？
2. XML 怎么知道当前哪个导航项被选中？
3. 如何保证底栏不会遮住 Fragment 内容？
4. 为什么导航项高度不能只按视觉文字大小设置？
5. selector 中 selected 和 pressed 状态的顺序为什么重要？

## 参考回答

1. 当前四栏导航和 Fragment 事务已经稳定，需求也明确要求优先保留。继续使用 TextView 可以只做视觉升级，避免引入菜单映射、监听器和状态恢复改造。
2. MainActivity 原本就会对每个 TextView 调用 `setSelected`。背景引用的 selector 监听 `state_selected`，因此选中背景会自动随状态切换。
3. 根布局是纵向 LinearLayout，Fragment 使用权重占剩余空间，底栏作为普通末尾子 View 参与测量，不是覆盖在内容上的悬浮层；视觉悬浮感由外边距、圆角和 elevation 实现。
4. 触控可用性取决于整个 View 的点击区域。文字和图标可以较小，但可点击区域应至少约 48dp，降低误触和点不中的问题。
5. selector 从上到下匹配。selected 放在 pressed 之前，可以让已选中项按下时保持稳定的选中外观；未选中项按下时才使用临时反馈背景。

## 我必须理解的知识点

- Android View 的 selected、pressed、enabled 等 drawable state。
- selector 的自上而下匹配规则。
- LinearLayout 权重测量与点击区域计算。
- elevation、shape outline、圆角与阴影的关系。
- 用 XML 状态资源复用既有 Java 状态机，避免重复逻辑。

# 首页今日学习行动台视觉优化

## 这个功能我做了什么

我把原来连续堆叠的首页改造成“今日学习行动台”。顶部 Hero 直接呈现问候、日期、今日提示和通知输入入口；风险建议、必须开始、临期、逾期、关怀和周统计按行动优先级重新组织。页面使用 MaterialCardView 与 MaterialButton，但保留所有 id 和 HomeFragment 的原绑定类型，没有修改业务逻辑。

## 核心技术点

- MaterialCardView 的 cardBackgroundColor、cardCornerRadius、stroke 与 elevation 构成统一卡片层级。
- MaterialButton 继承 Button，能够兼容 HomeFragment 现有 Button 字段与点击监听。
- Java 字段声明为 LinearLayout 的显隐容器不能直接替换成 MaterialCardView，因此使用外层兼容容器加内层视觉卡片。
- 动态列表的 id 和 LinearLayout 类型保持不变，HomeFragment 的 removeAllViews/addView 流程继续有效。
- LinearLayout 权重让四个统计卡等宽，语义色只用于区分状态，不改变计数数据来源。

## 面试官可能问什么

1. 为什么有些区域不直接把根节点改成 MaterialCardView？
2. MaterialButton 能否赋值给 android.widget.Button 字段？
3. 为什么首页先展示行动入口和风险，而不是统计？
4. 如何在不改 Java 的情况下保证动态列表继续工作？
5. MaterialCardView 的 stroke 和 elevation 应该如何取舍？

## 参考回答

1. HomeFragment 把 `homeAdviceCard` 和 `homeCareCard` 声明为 LinearLayout。findViewById 返回 MaterialCardView 后赋值会触发 ClassCastException，所以保留带 id 的 LinearLayout 外层，并把 MaterialCardView 放在内部。
2. 可以。MaterialButton 继承 AppCompatButton，而 AppCompatButton 最终继承 android.widget.Button，因此现有字段和 OnClickListener 不需要修改。
3. 首页是高频决策页面，用户首先需要知道下一步做什么。统计属于回顾信息，放在行动与风险之后可以降低首屏认知负担。
4. 保留 `homeMustStartList`、`homeDueSoonList`、`homeOverdueList` 的 LinearLayout 类型和 id。Java 仍然对这些容器清空并添加动态 View，外部换成 MaterialCardView 不影响内部操作。
5. 普通分区卡使用浅描边和零 elevation，减少连续卡片的厚重感；需要吸引注意的风险卡使用轻 elevation 与状态色描边。层级应该服务信息优先级，而不是所有卡片都加重阴影。

## 我必须理解的知识点

- Android View 继承关系与 findViewById 泛型赋值的运行时类型约束。
- MaterialCardView、MaterialButton 的主题属性和基础用法。
- 动态 View 容器与静态 XML 外壳之间的职责边界。
- 首页信息架构中的行动优先级、风险提示和统计回顾。
- 保留接口契约进行渐进式 UI 重构的方法。

# 任务列表与学习行动卡视觉优化

## 这个功能我做了什么

我把任务页改成清晰的“页面头部—状态筛选—任务列表”结构，并把原本信息和按钮全部平铺的任务卡重组为核心信息、子任务进度、弱化详情、主操作和危险操作五层。所有任务能力仍然存在，Adapter 只为新 id 和语义化样式做最小适配。

## 核心技术点

- RecyclerView item 使用 MaterialCardView 统一圆角、stroke、elevation 与 ripple。
- MaterialButton 兼容原 Button 字段，按钮显示条件和 OnClickListener 不需要改业务层。
- ViewHolder id 必须与 XML 类型一致；子任务容器和澄清文本改名后同步调整 findViewById。
- RecyclerView 复用时，每个可选区块都在 bind 阶段显式设置 VISIBLE/GONE，避免上一条数据状态残留。
- 动态 CheckBox 的文字大小、颜色和 padding 使用资源转换为 px，避免裸像素在不同密度下失真。
- 状态背景与文字颜色使用 warning、primary、success、neutral 语义资源，而不是 Adapter 内硬编码色值。

## 面试官可能问什么

1. 为什么任务卡不把所有复杂信息直接删除？
2. XML id 改名后如何避免 Adapter 运行时崩溃？
3. 为什么主操作和删除操作要分成两行？
4. RecyclerView 为什么必须在 onBindViewHolder 中重复设置显隐？
5. 为什么这次没有顺便改成 ListAdapter + DiffUtil？
6. MaterialButton 的高度和视觉背景高度为什么可能不同？

## 参考回答

1. 材料、置信度、澄清和证据仍有业务价值，需求也要求保留。通过浅色信息区和较小文字降低权重，比删除数据更安全。
2. 先核对 TaskViewHolder 的字段类型，再让 XML 提供对应类型的新 id，并同步修改 findViewById。构建能检查资源存在性，类型兼容还需要代码审查与运行验证。
3. 主操作是用户当前最可能执行的动作，需要大点击区域；取消和删除频率低且风险高，放到次要行能降低视觉竞争和误触。
4. ViewHolder 会复用。如果某个区块只在有数据时设为 VISIBLE，却没有在无数据时设为 GONE，上一条任务的内容可能残留到下一条。
5. DiffUtil 会改变列表更新机制，属于性能与数据刷新策略调整。视觉迁移阶段保持 notifyDataSetChanged，可以缩小回归范围，后续再单独引入和测试。
6. MaterialButton 样式可能包含视觉 inset。当前以 View 的 40/48dp 高度保证触控区域，不依赖库未公开的 inset 属性；真正视觉高度由 Material 样式内部处理。

## 我必须理解的知识点

- RecyclerView ViewHolder 复用与完整绑定原则。
- MaterialCardView 和 MaterialButton 的主题与属性边界。
- Android dp、sp、px 转换及动态 View 样式资源化。
- View id、Java 字段类型和运行时类型转换关系。
- 信息层级、主次操作与危险操作的交互设计。
- 视觉重构和数据刷新机制重构应分阶段实施。

# Android 全页面渐进式 Material UI 整改

## 这个功能我做了什么

我按用户主流程依次完成通知输入、识别确认、小V问答、登录和个人中心的 Material 化，并在最后统一收口首页动态任务行、任务筛选、聊天气泡、系统栏、自动填充与无障碍触控问题。整个过程保留原 id、Fragment 切换、ViewModel 与 Repository 调用，没有改数据层或任务状态机。

## 核心技术点

- MaterialButton、TextInputEditText 与 MaterialCheckBox 都是原生 Button、EditText、CheckBox 的兼容子类，可在不改字段类型的情况下渐进替换。
- Java 字段声明为 LinearLayout 时不能直接把 XML 根节点改为 MaterialCardView，需要保留类型契约或同步做最小字段改造。
- 动态 View 应优先 inflate 独立 XML，而不是在 Java 中重复 new View、写裸 dp/sp 和 GradientDrawable。
- RecyclerView 根卡只有真实点击行为时才应该 clickable；ripple 不是装饰，而是对可执行动作的承诺。
- 聊天气泡宽度应同时考虑屏幕比例和大屏上限，避免手机过宽、平板无限拉长。
- 48dp 要落实到实际可点击子 View 的边界，不能只看外层容器高度。
- targetSdk 较高时要检查系统栏 Insets、Autofill、兼容 drawable API 和 RTL/大字体表现。

## 面试官可能问什么

1. 如何在不大改 Java 的情况下把旧 XML 页面升级到 Material Components？
2. 为什么首页动态任务行要从 Java 迁移到 XML？
3. 为什么删除任务卡根节点的 ripple，而不是保留“更好看”的反馈？
4. 聊天气泡为什么用屏宽比例再叠加最大宽度？
5. 如何判断 48dp 触控目标是否真的满足？
6. 为什么 UI 改造要按页面流程拆阶段，并在每阶段构建？

## 参考回答

1. 先核对 Java 字段类型和 findViewById id，再选择兼容子类替换；不能兼容的容器保持外层原类型，Material 视觉放到内层。这样能把回归范围限制在布局和样式。
2. Java 动态样式容易出现裸像素、裸色值和页面间不一致。独立 XML 能复用全局资源、接受 lint 检查，也便于 Preview、主题和大字体调整。
3. ripple 会向用户表达“点击这里会发生动作”。任务卡只有内部按钮有监听，整卡可点却无响应会降低信任，因此应移除，直到真正有详情页再恢复。
4. 只写固定 dp 在不同手机上比例不稳定，只写百分比又会让平板文本行过长。取 `min(屏宽 × 76%, 520dp)` 可以同时控制手机可读性和大屏行长。
5. 要看注册 OnClickListener 的那个 View 自身测量尺寸。外层 48dp、内层只有 40dp 时，如果监听在内层，实际目标仍只有 40dp。
6. 每阶段保留稳定业务契约并执行构建，可以快速定位资源链接、类型兼容和 id 丢失问题；最后再做跨页面 lint 与一致性收尾，排错成本更低。

## 我必须理解的知识点

- Android View 继承关系、findViewById 泛型与运行时类型安全。
- Material Components 主题、组件样式和资源链接约束。
- 动态布局 inflate、RecyclerView 交互语义与 ripple 状态。
- dp/sp/px、响应式宽度、触控目标和大字体适配。
- WindowInsets、Autofill、AppCompat drawable API 与 lint 的作用边界。
- 渐进式 UI 重构中的业务契约保护和分阶段验证策略。

# Android 15 Edge-to-edge 与大字体适配

## 这个功能我做了什么

我补齐了主页面和登录页的系统栏、刘海与软键盘安全区，并把任务页、任务卡和首页统计中容易被窄屏或大字体挤压的横向布局改为稳定的纵向或 2×2 结构。所有业务 id 和点击流程保持不变。

## 核心技术点

- `WindowCompat.setDecorFitsSystemWindows(window, false)` 显式启用 edge-to-edge。
- `WindowInsetsCompat.Type.systemBars() | displayCutout() | ime()` 获取各方向最大安全区。
- 保存初始 padding，再叠加 Insets，防止多次分发导致 padding 累加。
- `adjustResize` 配合 IME Insets 保证输入框和底部操作不被键盘覆盖。
- 48dp 应用于真正带点击监听的取消、删除按钮，而不只是外层容器。
- 大字体适配优先改变信息排列，不通过缩小字号或截断关键时间解决。

## 面试官可能问什么

1. targetSdk 35 为什么不能只依赖 fitsSystemWindows？
2. 为什么 Insets 要记录初始 padding？
3. systemBars、displayCutout 和 ime 为什么要同时处理？
4. 大字体下按钮放不下，为什么不直接缩小字号？
5. WindowInsetsUtil 会不会造成 Activity 内存泄漏？

## 参考回答

1. Android 15 对高 target 应用强制 edge-to-edge，旧属性的消费位置和不同系统版本表现不够统一；显式监听 Insets 更可控。
2. Insets 可能因旋转、键盘、导航模式变化反复分发。如果在当前 padding 上继续相加，间距会越来越大，因此必须基于初始值重算。
3. systemBars 解决状态栏和导航栏，displayCutout 覆盖横屏刘海等额外区域，ime 解决软键盘；只处理其中一个仍可能遮挡。
4. 缩小字号会破坏无障碍和层级。把横向按钮改为纵向全宽，可以保留可读性、完整文案和足够触控面积。
5. 不会。工具类没有静态保存 Activity 或 View，只在调用时把监听器设置到根 View；View 生命周期随 Activity 结束。

## 我必须理解的知识点

- Decor fits system windows 与 edge-to-edge 的关系。
- WindowInsetsCompat 类型、分发和幂等 padding 计算。
- IME resize、输入焦点与底部操作区域。
- 字体缩放、窄屏响应式布局和触控目标。
- 静态工具类的 Context/View 引用安全边界。

# 个人中心信息降噪

## 这个功能我做了什么

我从“我的”页面移除了面向开发者的项目版本、Demo 说明和系统能力长文本，并同步取消 Fragment 的 View 绑定、LiveData 观察与加载调用。

## 核心技术点

- 删除 XML View 后必须同步清理 findViewById，否则会出现空指针。
- 使用 observeForever 时必须成对移除 Observer；本次直接删除整条观察链。
- UI 移除不必扩大为 ViewModel 重构，保持变更边界可降低回归风险。

## 面试官可能问什么

1. 为什么不能只把项目信息卡设置为 GONE？
2. 删除 XML 后 Java 层需要同步检查哪些内容？
3. 为什么暂时保留 MineViewModel 的系统信息方法？

## 参考回答

1. 永久不展示的功能使用 GONE 仍会保留无用布局、绑定和数据加载；完整移除更清晰。
2. 需要检查字段、findViewById、Observer 注册与注销、数据加载调用和仅供该 View 使用的字符串资源。
3. 当前目标是 UI 信息降噪。ViewModel 方法可能仍有未来调试用途，单独重构应在确认无其他调用后另做，避免扩大本次回归面。

## 我必须理解的知识点

- XML id 与 Fragment View 绑定契约。
- LiveData observeForever 的生命周期管理。
- UI 删除与业务层重构的边界控制。

# Android 核心界面体验专项优化

## 这个功能我做了什么

我将任务卡改为“核心摘要 + 可折叠详情 + 更多操作”，将底栏迁移到 Material `BottomNavigationView`，为任务和小V页增加轻量骨架屏与可行动空状态，并在个人中心接入真实学习统计、提醒权限状态、JSON 导出和学习数据清除。

## 核心技术点

- RecyclerView 折叠状态由 `Set<Long>` 按 taskId 保存，避免 ViewHolder 复用导致展开错乱。
- `AutoTransition` 只作用于当前卡片，不改任务数据；低频危险操作通过 `PopupMenu` 承载。
- BottomNavigationView 的 menu item id 直接复用旧 `navHome/navTask/navAskV/navMine`，保留导航契约和状态恢复。
- 骨架屏使用原生 `ObjectAnimator` 脉冲 alpha，在 Fragment 离屏时取消，不引入 shimmer 依赖。
- 学习统计是纯计算类，Repository 只负责异步取数，因此可直接单测完成率和连续天数边界。
- 导出拆为 `diskIO` 数据库快照和 `networkIO` ContentResolver 写入；清除使用 SQLite 事务，事务成功后才从后台撤销 Alarm。
- 外部提醒取消失败时仍返回 `SUCCESS(ClearLearningDataResult)`，与“数据已经删除”的真实状态一致。

## 面试官可能问什么

1. RecyclerView 卡片的展开状态为什么不存在 ViewHolder 里？
2. 为什么从自定义 TextView 底栏迁移到 BottomNavigationView？
3. 为什么骨架屏不使用第三方 shimmer？
4. 连续学习天数怎样定义和测试？
5. 导出和清除为什么不能直接在 Fragment 做？
6. 清除数据后 Alarm 取消失败，为什么不返回 ERROR？

## 参考回答

1. ViewHolder 会被复用，它不是稳定的任务身份。用 taskId 维护展开集合，每次 bind 根据 id 恢复，滚动后不会串状态。
2. 官方控件内置菜单语义、可访问性、选中管理与 Material 样式。复用原 id 后，Fragment 映射和外部跳转无需改变。
3. Demo 只需要表达“内容结构正在加载”。原生 alpha 呼吸动画足够，包体更小、生命周期也容易控制。
4. 当天有完成任务或有效专注会话就记为活跃；若今天未活跃则允许从昨天起算，逐日向前检查。单测固定时区和时间戳，避免时区波动。
5. Fragment 只负责文档 URI 和用户确认；数据库读写、文件 IO 和 Alarm 撤销属于 Repository 业务编排，必须离开主线程且可统一报告失败。
6. SQLite 事务已成功，UI 必须刷新为空数据。把 Alarm 撤销失败编码在复合结果中另行提示，不能用 ERROR 伪装数据库回滚。

## 我必须理解的知识点

- RecyclerView 复用、稳定身份和 UI 状态恢复。
- BottomNavigationView 的 menu id、selected/reselected 回调和无障碍语义。
- Animator 生命周期、Fragment 离屏清理和加载态渐进增强。
- Calendar 日边界、时区与可重复单元测试。
- SQLite 事务安全模板、ContentResolver 文档 IO 和 Executor 线程分工。
- 数据库 + 系统服务两段式操作的复合结果语义。

# 任务操作助手提示词增强

## 这个功能我做了什么

我在不改变现有 vivo `<APIs>` 协议和 Android 执行流程的前提下，重写了任务操作助手的系统提示词。新提示词会区分状态变更、普通问答、否定/假设表达、模糊指代和复合操作，并用 Few-shot 固化关键边界。

## 核心技术点

- 工具调用作为“待确认操作提案”，模型永远不直接写数据库。
- 在没有对话历史和任务快照时，对代词和序数指代采用保守拒绝，避免幻觉任务。
- `target_task` 只允许从当前原文抽取，禁止代词、空值和自行扩写。
- 复合指令不做部分执行，而是请用户拆分确认，尤其防止静默执行删除。
- Few-shot 主要约束语义边界，不只是约束 XML 格式。

## 面试官可能问什么

1. 为什么不让模型直接解析“它”或“最后一个”？
2. Few-shot 在这里主要解决格式问题还是语义问题？
3. 为什么“删除英语作业然后新建一个”不能只执行删除？
4. 提示词能否彻底解决多任务匹配问题？
5. 为什么工具调用后仍要 Android 二次确认？

## 参考回答

1. 指代消解必须有可信上下文。当前解析接口只有单轮消息，强行解析只能依靠猜测，对状态变更和删除这类操作不安全。
2. 原生结构化输出可以解决语法稳定性，但“难不难”和“做完了”的区分仍是语义问题。因此 Few-shot 主要用来固化决策边界。
3. 这是一个复合意图，而当前只支持操作已有任务。静默忽略“新建”会改变用户语义，而且会先执行破坏性删除，因此必须先澄清。
4. 不能。提示词看不到 SQLite 中的真实候选任务。彻底解决需要传入稳定任务 ID 和候选列表，匹配多条时由 UI 让用户选择。
5. 模型输出是概率性的操作提案，不是授权。客户端展示真实任务后再确认，可以在真正写数据库前阻断误判。

## 我必须理解的知识点

- 结构化输出稳定性与语义决策准确性的区别。
- 否定、假设、疑问、引用和状态变更意图的分类。
- 指代消解对对话上下文和真实任务快照的依赖。
- 破坏性操作不做部分执行、必须二次确认的原因。
- 提示词能力边界与稳定任务 ID 消歧架构。

# 任务操作解析协议收口

## 这个功能我做了什么

我让任务操作提示词和解析器使用同一套严格协议：工具调用只有 `<APIs>` 信封，确认文案由服务端确定性生成，信封外有任何自然语言则整体拒绝。同时移除了已无生成方使用的 legacy JSON fallback，并注明单轮解析是当前的有意保守设计。

## 核心技术点

- 提示词约束必须与解析器验证逻辑一致，不能只依赖模型遵守。
- `re.fullmatch` 要求整个输出都是工具信封，避免用 `re.search` 时静默丢弃前后文本。
- 用户可见确认文案保持确定性，不使用模型自由生成文本驱动高风险操作。
- 兼容路径只应在明确迁移窗口中存在；无生成方使用后应移除。
- 指代消解不能只加几条提示词，它需要请求同时携带可信的对话上下文和任务快照。

## 面试官可能问什么

1. 为什么不让模型在 Function Call 后面同时输出一句确认话术？
2. `re.search` 和 `re.fullmatch` 在这个场景的安全语义有什么不同？
3. 为什么移除 legacy JSON fallback？
4. 硬编码确认文案是否一定是坏设计？
5. 为什么当前不支持“把它完成”？

## 参考回答

1. 结构化调用和自然语言如果同时输出，两者可能在操作、目标和完成状态上互相矛盾。本项目让模型只提出结构化操作，由确定性代码生成确认语义。
2. `search` 只要在文本任意位置找到信封就会接受，前后文本会被静默丢弃；`fullmatch` 要求整个输出都符合协议，偏离时安全失败。
3. 当前提示词只生成 `<APIs>`，旧 JSON 路径已经没有正常调用方。保留宽松 JSON 抽取会增加普通回答被误判为操作的可能。
4. 高风险确认文案需要稳定、可测试和可本地化，确定性生成比模型自由文本更合适。当前先集中为服务端常量，后续应随稳定任务 ID 改造一起迁入 Android `strings.xml`。
5. 当前操作解析只收到一条用户消息，没有历史对话和真实任务列表。没有可信上下文时解析“它”只能依靠猜测，因此保守拒绝。

## 我必须理解的知识点

- 提示词协议与代码约束的一致性。
- 完整匹配、宽松搜索与 fail-closed 解析策略。
- 确定性 UI 文案和模型自由文本的责任边界。
- 协议兼容窗口、旧格式下线和回归测试。
- 单轮意图识别与多轮指代消解所需上下文的差异。

# 后端 Docker AMD64 部署包打包

## 这个功能我做了什么

我将当前 FastAPI 后端构建为 `linux/amd64` 的 `xiaov-backend:20260702` 镜像，在 ARM64 Mac 上完成生产模式运行验证，再导出为可直接上传腾讯云并执行 `docker load` 的 tar 包。

## 核心技术点

- Buildx 使用 `--platform linux/amd64` 解决 ARM64 开发机与 x86_64 服务器的架构差异。
- Dockerfile 以固定 digest 的 Python slim 镜像为基础，减少基础镜像漂移。
- 镜像默认使用 UID/GID 10001 非 root 用户，不把运行权限默认扩大为 root。
- `docker save/load` 传输完整镜像和标签，SHA-256 用于发现传输损坏或文件不一致。
- 镜像是代码快照，命名卷是持久数据；更换容器时不应删除账号数据卷。

## 面试官可能问什么

1. 为什么 Mac 上不直接执行默认 `docker build`？
2. 为什么选择在本地构建，而不是在 2GB 服务器上构建？
3. `docker save` 和复制项目源码到服务器有什么区别？
4. 为什么替换容器不会丢账号？
5. 如何确认导出的镜像适配服务器？

## 参考回答

1. 当前 Mac 是 ARM64，腾讯云是 AMD64。默认构建可能产生 `linux/arm64` 镜像，在 x86_64 服务器上无法原生运行，因此要明确指定目标平台。
2. 服务器只有约 2GB 内存且没有 Swap，依赖安装和 layer 压缩会产生额外峰值。本地构建后上传，服务器只做加载和运行，更稳定。
3. `docker save` 包含已安装的 Python 依赖、代码、启动命令和 OCI 镜像元数据，服务器 `docker load` 后可直接运行；复制源码还需服务器重新构建环境。
4. 账号 SQLite 数据挂载在独立命名卷 `xiaov-backend-data`，容器只是可替换的运行实例。只要新容器继续挂载同一卷，替换容器不会删除数据。
5. 同时检查镜像元数据中的 `Architecture=amd64`，以生产环境变量启动容器，验证健康接口和非 root 运行，最后对导出文件计算 SHA-256。

## 我必须理解的知识点

- OCI 镜像的 OS/架构元数据与跨架构构建。
- Dockerfile layer、BuildKit 缓存、镜像标签和 digest。
- `docker save/load` 与镜像仓库 `push/pull` 的差异。
- 容器可写层与命名卷的生命周期。
- 非 root 容器、健康检查和可重复发布。

# 小V自然语言学习执行计划 FC

## 这个功能我做了什么

我在现有 vivo Function Calling 和 Android 二次确认基础上增加了 `plan_task_execution`。用户可以用一句自然语言为已有任务设置开始时间、专注时长、提醒和 AI 拆解步骤。模型输出不会直接执行，Android 先展示完整计划确认卡，确认后才由 Repository 使用 SQLite 事务和 AlarmManager 完成真实落地。

## 核心技术点

- vivo `<APIs>` 工具定义、单调用严格解析与参数白名单。
- 客户端信任时间、Asia/Shanghai 时区转换和相对时间消歧。
- 模型语义理解与确定性计算责任分离：模型不做毫秒大整数运算。
- Repository 在 `diskIO` 上使用安全事务更新任务、子任务和新提醒记录。
- 已完成子任务保留，未完成步骤替换，避免重规划丢失真实进度。
- 计划时段与其他活跃任务的区间重叠检测。
- 数据库与系统提醒两段式一致性：数据库失败才返回 `ERROR`，Alarm 失败返回带标志的 `SUCCESS`。
- 旧计划提醒先删除数据库映射，事务成功后再于后台取消 Alarm，旧 Alarm 即使残留也无法查到数据并展示通知。

## 面试官可能问什么

1. 为什么不让大模型直接输出 Unix 毫秒？
2. 为什么后端校验过参数后，Android Repository 还要再校验？
3. 重新规划为什么不直接删除所有子任务？
4. 为什么确认后发现时间冲突会返回 `ERROR`？
5. 数据已经写入，但 Alarm 设置失败时为什么不返回 `ERROR`？
6. 重新规划时怎样避免旧 Alarm 继续弹通知？
7. 这个 FC 和普通的意图分类有什么不同？

## 参考回答

1. 相对时间转成毫秒需要做13位大整数运算，模型可能生成类型正确但数值错误的参数。我让它输出 `yyyy-MM-dd HH:mm`，后端按明确时区转换，更容易检查和演示。
2. 后端输出依然是不可信网络输入，而且任务截止时间、状态和其他计划只存在本地 SQLite。真正写入边界必须使用最新本地数据再校验。
3. 已完成子任务是用户真实学习进度，AI 重规划不应覆盖它。所以保留 `DONE`，只替换尚未完成的步骤。
4. 冲突在事务前检测，检测失败时数据库完全没有变更，因此请求确实未完成，返回 `ERROR` 符合状态事实。
5. Alarm 调度发生在数据库事务之后。此时计划、子任务和提醒记录都已落库，整体返回 `ERROR` 会让 UI 误以为什么都没保存。所以返回 `SUCCESS(PlanTaskResult)` 并单独提示提醒失败。
6. 事务中删除旧计划提醒的 SQLite 记录，提交后再取消对应 Alarm。即使系统取消失败，旧 Alarm 触发时 Receiver 也找不到记录，不会展示过期通知。
7. 意图分类只会给出标签。这个 FC 同时生成有类型、有范围、可二次确认的业务参数，并连接真实的事务、冲突检测和系统提醒执行链。

## 我必须理解的知识点

- Function Calling 只是操作提案，不是数据库授权。
- LLM 适合语义理解，确定性时间计算和业务校验应由代码完成。
- Unix 时间戳、本地时间、时区和相对时间的区别。
- SQLite 事务原子性与外部系统服务不可纳入同一事务的原因。
- 数据库成功与 Alarm 失败同时存在时的复合结果语义。
- AlarmManager 调用线程、`Reminder.id` PendingIntent 身份和 Receiver 异步查库。
- 重新规划对已完成进度的非破坏性更新策略。
- 时间区间重叠判断：`max(start) < min(end)`。

# 小V聊天新建学习任务 FC

## 这个功能我做了什么

我让用户可以通过一句聊天指令生成结构化学习任务，在确认标题、课程、截止时间、预计用时、子任务和提醒后，复用原有学习卡保存与 Alarm 流程落地。

## 核心技术点

- 多字段 Function Calling schema 与 fail-closed 参数解析。
- Asia/Shanghai 截止时间的确定性转换。
- 纯计算 Factory 与 ViewModel/Repository 责任分离。
- 复用事务保存、外部 ID 回写、权限引导和 Alarm 调度。
- 用户确认是模型操作提案到真实写入之间的授权边界。

## 面试官可能问什么

1. 为什么不为聊天新建单独写 Repository？
2. Factory 为什么保持同步？
3. 任务保存成功但提醒失败时 UI 如何处理？
4. 为什么后端和 Android 都要校验截止时间？

## 参考回答

1. 两个入口的差异只在如何得到学习卡，保存事务和系统提醒规则相同。复用 `saveLearningCard()` 可以避免两套一致性实现漂移。
2. Factory 只做对象构建、范围校验和时间减法，没有 IO、网络或系统调用，执行时间可忽略，因此应保持同步。
3. Repository 返回 `SUCCESS(SaveCardResult)`，UI 继续表示任务已新建，再根据 `reminderScheduled/needPermission` 展示附加警告或权限引导。
4. 后端防止模型无效输出，Android 使用真正执行时的设备时间再次检查，可以防止网络延迟或被篡改响应绕过业务边界。

## 我必须理解的知识点

- 同一用例的多入口应在 Repository 业务边界汇合。
- 纯计算组件不应为了“架构感”强行异步化。
- 结构化参数校验与最终数据授权是两个不同层次。
- 数据库与系统提醒两段式复合结果语义。

# 小V聊天启动专注会话 FC

## 这个功能我做了什么

我增加了 `start_focus_session`，使用户可以说“现在专注高数作业25分钟”。模型只生成任务目标和时长，确认后由现有 FocusRepository 持久化会话，并导航到任务页恢复真实倒计时。

## 核心技术点

- `start_task` 与 `start_focus_session` 的意图边界。
- FocusRepository 异步事务、全局单活跃会话约束和状态迁移。
- SQLite 时间戳作为真实计时依据，Handler 只做视图 tick。
- Fragment 切换后通过 Repository 异步恢复会话。

## 面试官可能问什么

1. 为什么不在小V Fragment 中直接启动 Handler 倒计时？
2. 如何避免用户同时启动两个专注会话？
3. `start_task` 和 `start_focus_session` 有什么区别？
4. 为什么启动成功后要导航到任务页？

## 参考回答

1. Handler 只在进程和页面活着时可靠，不能表示真实经过时间。会话必须先保存开始时间和暂停时长，UI 根据时间戳每秒重算。
2. `startFocusSession` 在单线程 SQLite 事务内先查询全局活跃会话，已存在时返回 `FOCUS_ALREADY_ACTIVE`，不写入新记录。
3. `start_task` 只把任务状态变为 DOING；`start_focus_session` 还会创建持久化计时会话，有暂停、恢复、完成和实际用时。
4. 任务页已经拥有成熟的倒计时渲染和会话控制。导航后用异步恢复连接同一个持久化会话，可以避免复制计时 UI 和状态机。

## 我必须理解的知识点

- 持久化时间状态与前台 UI tick 的区别。
- 专注会话状态机和事务中的唯一性检查。
- ViewModel 多 Repository 编排与 Fragment 导航职责。
- 高风险模型操作的二次确认。

# 图片上传直接打开手机相册

## 这个功能我做了什么

我将通知图片上传入口从通用文档选择器改为照片专用入口：Android 13+ 使用系统 Photo Picker，Android 7–12 使用 `MediaStore` 相册选择，选图后复用原有上传和 OCR 分析链路。

## 核心技术点

- `ACTION_OPEN_DOCUMENT`、`MediaStore.ACTION_PICK_IMAGES` 与 `ACTION_PICK` 的用途差异。
- 按 Android API 版本选择照片入口。
- Content URI 的临时读取授权与可持久化授权。
- 使用最小权限原则避免申请整个相册读取权限。

## 面试官可能问什么

1. 为什么 `ACTION_OPEN_DOCUMENT` 会进入下载内容？
2. 为什么不直接申请相册读取权限？
3. Photo Picker 与 `ACTION_PICK` 如何兼容项目的 API 24？
4. 什么时候可以调用 `takePersistableUriPermission()`？

## 参考回答

1. `ACTION_OPEN_DOCUMENT` 请求的是系统文档提供方，“下载内容”是 DocumentsUI 的常见默认位置，它不是相册专用交互。
2. Photo Picker 只向应用授予用户选中照片的 URI 读权限，更符合最小权限原则，当前立即上传的场景不需要遍历整个相册。
3. API 33+ 调用 `MediaStore.ACTION_PICK_IMAGES`；API 24–32 使用 `ACTION_PICK` 并将 URI 指向 `MediaStore.Images.Media.EXTERNAL_CONTENT_URI`。
4. 只有返回 Intent 包含 `FLAG_GRANT_PERSISTABLE_URI_PERMISSION` 时才可持久化；Photo Picker 的即时上传只需返回的临时读权限。

## 我必须理解的知识点

- Android Storage Access Framework 和 MediaStore 的职责边界。
- ContentResolver 通过 URI 读取内容的授权机制。
- 运行时版本分支与 compileSdk/minSdk 的区别。
- Photo Picker 为什么能在不获取全量相册权限的情况下完成选图。

# 按住说话语音转写

## 这个功能我做了什么

我把原来“点一次开始、再点一次停止”的语音入口改成按住说话：按下开始、松开转写、上滑松开取消，并在通知录入和小V聊天两个入口共用同一套手势规则。

## 核心技术点

- `MotionEvent.ACTION_DOWN/MOVE/UP/CANCEL` 的连续手势处理。
- 按压起点与当前 `rawY` 差值的上滑取消判定。
- Handler 只负责主线程 UI 计时刷新，真实录音仍在 `networkIO` 中由 `AudioRecord` 完成。
- 启动期快速松手与迟到 `STREAMING` 回调的竞态处理。
- generation token 隔离已取消会话与新会话的异步回调。
- 危险权限只由 Fragment/MainActivity UI 层发起请求。
- 页面销毁时取消录音、移除计时回调和释放触摸状态。

## 面试官可能问什么

1. 为什么不用 `OnLongClickListener`？
2. 为什么用 `rawY` 而不只判断手指是否离开按钮？
3. 用户在录音还没真正启动时就松手，怎么处理？
4. 为什么取消录音后还需要 generation token？
5. 首次授权后为什么不自动开始录音？
6. Handler 每秒更新是不是在主线程做了耗时操作？

## 参考回答

1. `OnLongClickListener` 需要等待系统长按阈值，会丢失说话开头。按住说话要在 ACTION_DOWN 就开始，因此使用完整触摸序列。
2. 按钮边界容易因手指抖动误触，而从按压起点向上超过固定 dp 阈值的语义更稳定，同时允许用户滑回恢复识别。
3. 会话用 `active` 而不是 `recording` 判断是否可停止，因此 STARTING 阶段也会将停止请求传给底层。如果之后到达 `STREAMING`，停止期会忽略它，不把 UI 恢复成录音中。
4. 取消只能阻止当前 UI 使用结果，不能让已排队的异步回调凭空消失。每次开始都绑定一个 generation，只处理与当前 generation 一致的结果，可防止旧录音污染新转写。
5. 系统权限弹窗会中断原触摸手势，弹窗结束时用户通常已经松手。自动开始会产生用户无感知的录音，所以只提示“请重新按住”。
6. Handler 只计算经过秒数并更新文字/颜色，工作量远低于16ms。音频读取、文件写入和网络 ASR 都在后台 executor 中。

## 我必须理解的知识点

- Android 触摸事件分发、父 View 拦截与 `requestDisallowInterceptTouchEvent()`。
- `ACTION_CANCEL` 与 `ACTION_UP` 的语义差异。
- `AudioRecord.stop()`、文件结尾和 ASR 上传之间的异步状态转换。
- 临界区、迟到回调、幂等停止和 generation token。
- 生命周期销毁时移除 Handler callback 和取消录音的必要性。
- 麦克风危险权限与 UI 授权边界。

# DDL到点提醒与首页分钟自刷新

## 这个功能我做了什么

我把 DDL 到点提醒变成所有任务创建入口的必选保底，不再因已有提前提醒而缺失。同时让首页在停留期间对齐整分钟自动刷新，跨过 DDL 后无需用户切页即更新剩余时间和逾期状态。

## 核心技术点

- Alarm 记录链中的 `AT_DEADLINE` 最终保底。
- Handler 对齐系统分钟边界，不用固定周期累积误差。
- `onResume/onPause/onDestroyView` 生命周期内启停刷新。
- UI 只触发 ViewModel，SQLite 查询仍在 Repository `diskIO`。

## 面试官可能问什么

1. 既然有“提前两小时”，为什么还要 DDL 到点提醒？
2. 为什么首页不每秒刷新？
3. Handler 会不会泄漏 Fragment？

## 参考回答

1. 提前提醒是执行建议，DDL 提醒是最终状态核对，两者语义不同；用户可能忽略前者，但到点必须被明确告知。
2. 当前剩余时间文案是分钟精度，每秒查库只会浪费电量与IO；分钟边界刷新足够。
3. `onPause` 和 `onDestroyView` 都移除 Runnable，Runnable 也在执行前检查 `isAdded/isResumed`。

## 我必须理解的知识点

- AlarmManager 注册与本地 Reminder 记录的一致性。
- Android Fragment 视图生命周期与 Handler callback 清理。
- 展示时间精度、刷新频率与数据库成本的取舍。

# 单回合上下文FC、稳定ID消歧与工具结果回传

## 这个功能我做了什么

我把原来“Android关键词命中→额外调一次FC”改成单模型回合：每次都携带最近对话和真实任务快照，模型要么返回普通答复，要么提出FC。已有任务操作用稳定 taskId 执行，有多个候选时先让用户选择再确认。真实工具执行结果会再回传模型，生成聊天中的最终答复。

## 核心技术点

- 聊天历史、任务快照和已完成/未完成子任务上下文。
- `task_id` 作为执行键，标题仅用于展示和候选召回。
- `operation_id` 的重复确认防护和失败释放。
- 候选选择→稳定ID→二次确认→Repository执行。
- 工具结果回传模型的完整工具调用循环。
- 根据稳定ID、唯一匹配和歧义不同设置置信度，不再全部固定0.9。

## 面试官可能问什么

1. 为什么不能用任务标题 `contains()` 直接执行？
2. 为什么要合并普通聊天和FC解析请求？
3. 为什么工具执行后还要再调模型？
4. operationId 能解决什么？

## 参考回答

1. `contains()` 只是召回策略，不是实体身份。“高数作业1”和“高数作业2”都会命中，直接选第一个会改错数据，因此必须消歧并用ID执行。
2. 两次模型请求会增加延迟和费用，两个模型还可能对同一句话给出冲突结论。单回合让回答与操作提案来自同一个决策。
3. 模型提案不等于执行成功。只有 Repository 的真实结果回传后，模型才能用自然语言准确告知用户。
4. operationId 将一次模型提案与一次客户端执行绑定，可防止用户连点或回调重放导致重复创建。

## 我必须理解的知识点

- Function Calling 是受约束的操作提案，真正授权仍在客户端。
- 实体标识、模糊召回和候选消歧的区别。
- 幂等键、进程内去重与持久化去重的能力边界。
- 工具结果不能由模型猜测，必须来自本地 Repository。

# 整日学习计划与动态重排FC

## 这个功能我做了什么

我新增了 `plan_study_day` 和 `replan_study_day`。用户可以一句话说明可用时间、任务偏好和专注时长，模型基于真实任务快照生成多任务时间轴。如果某任务超时，重排会保留已完成步骤，只调整剩余内容。

## 核心技术点

- PLANNING 用例路由到 Pro 模型。
- 后端对时间窗、DDL、状态、重叠和已有计划冲突做 fail-closed 校验。
- Android Repository 不信任模型输出，落库前再校验一次。
- 多任务更新在同一 SQLite 事务中原子执行。
- 已完成子任务保留，只替换 pending 子任务。
- 事务成功后再于后台取消旧 Alarm 并串行注册新 Alarm。

## 面试官可能问什么

1. 为什么不循环调用已有的单任务规划方法？
2. 模型已经生成了计划，为什么客户端还要校验？
3. 重排时怎样保证不丢失已完成进度？
4. Alarm 注册一半失败时为什么仍返回 SUCCESS？

## 参考回答

1. 循环调用会形成多个独立事务，第三个任务失败时前两个已改动，用户会得到半套计划。整日计划必须在一个事务内原子写入。
2. 模型可能输出过期时间、超过DDL或冲突时段。后端校验用于早拒绝，客户端校验使用最新本地数据作为最终安全边界。
3. 先读取现有子任务，保留 `DONE` 标题和排序，仅删除非 `DONE` 记录，再插入新的未完成步骤。
4. SQLite 计划已经成功是不可否认的事实。Alarm 是第二阶段外部能力，失败只能作为警告放在复合结果中，否则UI会误以为数据没有保存。

## 我必须理解的知识点

- 原子性只覆盖 SQLite 事务，不能把 AlarmManager 纳入数据库事务。
- 两阶段操作的真实状态表达与部分失败。
- 区间冲突判定：`max(startA,startB) < min(endA,endB)`。
- 动态重排的核心是保留真实进度，而不是全量覆盖模型输出。

# 缺失DDL禁止AI编造

## 这个功能我做了什么

我把通知识别从“Schema要求必须给DDL”改为“没有日期证据就明确缺失”。即使模型返回了一个看似合理的日期，后端也会丢弃它，Android要求用户补全后才能保存。

## 核心技术点

- 关键事实的证据优先级：原文证据高于模型生成字段。
- `explicit/time_defaulted/missing/user_confirmed` 状态建模。
- 后端可空字段与Android哨兵值的兼容处理。
- UI表单通过确定性校验控制保存入口。

## 面试官可能问什么

1. 为什么不让大模型根据上下文猜一个DDL？
2. 为什么模型返回了日期，后端还要覆盖它？
3. 有日期但没有具体时间应该怎样处理？

## 参考回答

1. DDL是会触发提醒和任务状态变化的关键事实，错误猜测比缺失更危险。缺失可以请用户补充，错误日期可能直接导致漏交。
2. 结构合法不等于语义可信。后端只把原通知文本作为日期证据源，模型输出仅是候选抽取结果。
3. 日期本身有证据时可以按产品规则默认23:59，但必须标记为 `time_defaulted` 并在确认页明确展示。

## 我必须理解的知识点

- 大模型结构化输出仍需要语义校验。
- nullable、缺失状态和默认值不是同一个概念。
- Human-in-the-loop的价值是处理系统无法可靠确定的事实。

# 小V单回合响应类型协议

## 这个功能我做了什么

我把小V的一轮结果明确拆成普通回答、可执行提案、澄清追问和非法提案。以前工具格式错误可能被客户端显示成“我已理解”，现在会成为可重试失败，不会进入任务操作。

## 核心技术点

- 业务响应状态与网络成功状态分离。
- Function Calling解析采用fail-closed策略。
- 非法提案不调用任务Repository。
- 失败聊天消息保留原问题，支持原地重试。

## 面试官可能问什么

1. HTTP 200为什么还需要 `invalid_proposal`？
2. 为什么不能把格式错误当成普通回答？
3. `clarification`和`reply`有什么区别？

## 参考回答

1. HTTP 200只表示请求完成，不能证明模型产生了合法业务结果。非法FC需要显式业务状态。
2. 模型已经表达了操作意图但参数不完整时，降级成普通回答会隐藏失败，用户可能误以为系统已经理解甚至执行。
3. `reply`回答问题，`clarification`只索取生成安全提案所缺的最少信息，两者都不会改动本地数据。

## 我必须理解的知识点

- 协议层成功、业务层成功和副作用成功是三种不同事实。
- Fail closed比猜测性降级更适合会修改数据的AI功能。

# AI字段证据与任务匹配依据

## 这个功能我做了什么

我把固定的“高置信度”标签改成了可验证的字段来源，并为FC目标增加稳定ID、唯一标题和多候选等匹配依据。操作确认不再依赖模型自报的概率。

## 核心技术点

- 证据来源建模替代未校准概率。
- DDL规则换算与AI语义推断分层。
- 稳定ID优先、标题匹配降级、多候选交还用户。
- UI展示事实依据，协议校验决定可执行性。

## 面试官可能问什么

1. 为什么0.95置信度不可信？
2. `rule_derived`和`ai_inferred`有什么区别？
3. 为什么已有taskId还要在客户端重新匹配？

## 参考回答

1. 单次模型自报分数没有经过标注集校准，不能解释为95%正确率。证据来源则可以由代码直接验证。
2. `rule_derived`是从原文日期按确定性规则换算；`ai_inferred`是模型做了语义归纳，需要用户更认真确认。
3. 后端提案使用的是请求时快照，确认时本地数据可能已变化。客户端用稳定ID重新读取当前任务，避免执行过期对象。

## 我必须理解的知识点

- 置信度校准与模型自评不是一回事。
- 可解释性应尽量来自可追溯证据，不是生成一段听起来合理的理由。

# AI提案任务版本与状态前置校验

## 这个功能我做了什么

我给AI提案增加了乐观版本条件。模型生成方案时记录任务 `updatedAt`，确认执行时Repository重新读取当前任务；如果期间状态或内容已变化，旧方案会被拒绝。

## 核心技术点

- 稳定ID解决对象身份，`updatedAt`解决快照陈旧。
- Repository事务前置条件和任务状态机。
- 后端早校验与客户端最终校验双保险。
- 纯 `TaskMutationPolicy` 可独立单元测试。

## 面试官可能问什么

1. 已经使用taskId，为什么还需要updatedAt？
2. 为什么状态校验必须放在Repository？
3. 版本冲突为什么不自动覆盖？

## 参考回答

1. taskId只能证明是同一个对象，不能证明对象仍是模型看到的版本。例如提案生成后任务可能已经完成。
2. ViewModel检查后到落库前仍可能变化。Repository读取当前数据库并紧接着写入，才是副作用的最终安全边界。
3. AI提案改变用户任务和提醒，自动覆盖会破坏用户刚完成的操作。重新生成方案才能基于最新事实决策。

## 我必须理解的知识点

- TOCTOU问题、乐观并发控制和状态机前置条件。
- 稳定标识、对象版本与幂等键解决的是不同问题。

# FC operationId持久化幂等

## 这个功能我做了什么

我把原来只在ViewModel内存里防重复的operationId持久化到SQLite，并让幂等记录和任务副作用在同一个事务中提交。应用重启或请求重试后仍不会重复创建或修改任务。

## 核心技术点

- SQLite唯一主键实现幂等键。
- 业务数据与幂等结果原子提交。
- 重复请求返回首次结果，而不是再次执行。
- 数据库事实与Alarm外部副作用的两阶段边界。

## 面试官可能问什么

1. 为什么ConcurrentHashMap不能保证幂等？
2. 为什么幂等记录必须和业务写入同一事务？
3. 数据库成功后应用崩溃，Alarm还没注册怎么办？

## 参考回答

1. 内存集合在进程退出后丢失，也不能覆盖跨请求重放。SQLite唯一operationId可以跨进程保存。
2. 分开提交会留下部分状态。只有同一事务才能保证任务修改和“已执行”记录同时存在或同时回滚。
3. 数据库任务和pending提醒是事实源，启动恢复流程可以补注册。Alarm属于外部系统，不能纳入SQLite事务。

## 我必须理解的知识点

- 幂等、去重、乐观锁分别解决重放、重复输入和并发陈旧问题。
- Exactly-once通常由幂等执行和可恢复副作用组合实现，而不是依赖网络只发送一次。

# 多时间块学习规划与工作量解释

## 这个功能我做了什么

我把整日规划从“每个任务只能有一个起止时间”升级为独立计划块。同一任务可以被拆成多轮专注，系统会用预计总时长减去真实专注时长计算剩余工作量，并展示本次覆盖了多少。

## 核心技术点

- `study_plan_block` 一对多数据建模。
- 多区间重叠校验和未参与任务冲突检测。
- 按任务聚合分配分钟数，限制不超过剩余工作量。
- 多任务、多时间块和提醒在一个SQLite事务中更新。
- 解释使用确定性原因码与覆盖率，不让模型自由编造理由。

## 面试官可能问什么

1. 为什么不能继续把时间放在learning_card表？
2. 同一任务多个块如何避免重复覆盖子任务和提醒？
3. 工作量为什么使用FocusSession而不是任务完成数量？

## 参考回答

1. 单任务字段只能表达一个区间，无法描述交错安排和番茄钟轮次。一对多计划块才符合真实排程关系。
2. 事务中先按taskId去重初始化一次，再逐块插入计划和提醒；子任务合并去重，旧未来块统一删除。
3. FocusSession记录真实行动时长，任务数无法反映一个任务实际做了多久。剩余工作量必须建立在真实进度上。

## 我必须理解的知识点

- 一对多数据模型、区间调度和聚合校验。
- 计划覆盖率不等于任务完成率，计划只是未来资源分配。

# AI提案可调整与识别结果可编辑

## 这个功能我做了什么

我把AI结果从“接受/取消”升级成可调整提案：用户可以补充约束后重新生成，也可以在保存前编辑识别出的子任务和材料。拒绝提案会明确记录为未执行。

## 核心技术点

- Human-in-the-loop可编辑确认。
- 提案拒绝、operationId释放与聊天记录一致性。
- 多行结构化输入的规范化和数量边界。
- AI负责建议，Repository仍是副作用最终入口。

## 面试官可能问什么

1. 为什么有确认框还不够？
2. 用户点击调整后为什么不直接修改原TaskAction？
3. 取消提案为什么要写一条助手消息？

## 参考回答

1. 二选一确认只能拦截错误，不能帮助用户修正方案。可调整交互让用户把隐含约束反馈给模型，才能形成闭环。
2. 原提案包含旧快照版本和operationId，原地修改会绕过后端校验。重新请求会生成完整的新提案和新的前置条件。
3. 对话是用户理解系统状态的依据。记录“未执行”可以避免用户之后误以为某项操作已经落库。

## 我必须理解的知识点

- 人机协同不是增加一个确认按钮，而是提供检查、修改、拒绝和重新提案能力。
- 对话状态与数据库副作用必须表达同一个事实。

# AI核心评测集与提示词注入边界

## 这个功能我做了什么

我为通知理解和任务提案建立了固定评测集与真实模型评测脚本，并收紧了输入信任边界：任务提案和普通聊天都由服务端独占system角色，任务数据被明确视作不可信文本，个人上下文只保留回答所需字段。

## 核心技术点

- 离线标注集、确定性测试与真实模型评测分层。
- 缺失DDL召回率和错误提案率等风险导向指标。
- 角色过滤与提示词注入防护。
- 数据最小化和旧协议向后兼容。

## 面试官可能问什么

1. 为什么不能只看模型整体准确率？
2. 为什么客户端传来的system消息必须丢弃？
3. 单元测试都通过，为什么还要跑真实模型评测？

## 参考回答

1. 不同错误成本不同。漏掉DDL可以让用户补充，凭空生成DDL或错误执行任务的风险更高，所以要单独观察缺失召回率和错误提案率。
2. 服务端system提示是最高权限策略，允许客户端注入同角色消息等于把策略控制权交给不可信输入。历史只保留user和assistant角色。
3. 单元测试验证协议和确定性规则，无法测量模型在自然语言变体上的表现。真实模型评测用于版本比较和上线门槛，两者互补。

## 我必须理解的知识点

- 评测指标要围绕业务风险，而不是只追求一个平均分。
- Prompt injection本质是权限边界问题，不能只靠一句“忽略恶意指令”。
- 线上模型、提示词和数据分布都会变化，需要持续回归评测。

# FC复杂工具Few-shot补强

## 这个功能我做了什么

我为单任务执行计划、聊天建任务和多任务整日规划补充了完整Few-shot，让模型看到复杂工具的正确字段组合、稳定taskId和时间格式，并明确示例日期不能覆盖真实当前时间。

## 核心技术点

- Function Calling的Schema约束与Few-shot示范协同。
- 稳定taskId绑定已有任务，避免仅靠标题猜测。
- 绝对时间示例与运行时可信时间隔离。
- Prompt结构回归测试。

## 面试官可能问什么

1. 已经有JSON Schema，为什么还需要Few-shot？
2. 为什么不为每个工具都增加很多示例？
3. 固定日期示例有什么风险？

## 参考回答

1. Schema能描述字段是否合法，但不能充分示范何时选哪个工具、字段之间如何组合。复杂工具加入一个完整示例能显著减少漏字段和错选工具。
2. 示例过多会增加Token成本，还可能让模型机械匹配。应优先覆盖字段多、业务价值高、评测中容易失败的工具。
3. 模型可能照抄示例中的过期日期，所以Prompt明确规定示例只展示格式，运行时只能使用服务端注入的可信当前时间。

## 我必须理解的知识点

- Few-shot不是越多越好，要由错误类型和评测结果驱动。
- Prompt测试只能证明关键约束存在，真实效果仍需要固定数据集做模型回归。

# DDL多日期与改期语义解析

## 这个功能我做了什么

我把DDL规则从“取原文第一组日期时间”升级成候选枚举与语义选择。系统会识别截止、提交、改期和原定等上下文，选择真正承担截止语义的日期时间，同时保证结果仍然只能来自原通知。

## 核心技术点

- 日期/时间候选枚举与区间位置记录。
- 子句级截止语义识别。
- 基于距离和否定线索的确定性评分。
- 时间段词与时刻局部绑定。
- 模型证据逐字回源校验。

## 面试官可能问什么

1. 为什么不能直接使用模型返回的deadline？
2. 为什么不能只用正则取第一个日期？
3. “上午答疑，晚上8点提交”如何避免组合错误？

## 参考回答

1. DDL会触发提醒和状态变化，必须有原文证据。模型只负责语义提示，最终时间由原文候选确定。
2. 通知常包含发布日期、上课时间、原定时间和新截止时间，第一个日期不等于DDL。
3. 先选择包含“提交”的截止子句，时间段词只绑定同一时刻；若该子句没有日期，再向前寻找最近日期，因此会得到同日晚上8点。

## 我必须理解的知识点

- 信息抽取需要同时处理实体识别和实体关系，识别出日期不等于识别出DDL。
- 可追溯证据、确定性后处理和模型语义能力应分层组合。

# AI核心评测具体值与复杂提案覆盖

## 这个功能我做了什么

我把AI评测从“分类结果看起来正确”升级成“最终业务字段正确”。通知评测会比较具体DDL，任务评测会比较计划时间、时长、提醒和多任务ID，并使用固定时钟保证结果可复现。

## 核心技术点

- 固定评测时钟和时区。
- 具体字段级准确率而非只有意图分类准确率。
- 复杂结构的标准化比较。
- 确定性规则测试与真实模型基准分层。

## 面试官可能问什么

1. 为什么DDL状态准确率不够？
2. 为什么评测时间必须固定？
3. 为什么真实模型评测不放进普通CI？

## 参考回答

1. `explicit`只说明识别到某个时间，选错发布日期或原定日期仍会导致错误提醒。必须比较最终时间戳。
2. “明天、今晚、下周五”依赖当前时间。固定时钟才能让同一用例每次得到相同预期结果。
3. 真实模型调用有费用、延迟和随机性；CI验证数据集结构、解析规则和比较器，发布前再运行真实模型基准并比较历史结果。

## 我必须理解的知识点

- 指标必须对应业务错误成本，分类正确不代表业务结果正确。
- 可复现评测需要固定输入、固定时间、固定模型版本和明确的比较规则。

# 识别确认页合法性与用户修正证据

## 这个功能我做了什么

我给识别确认增加了UI与Repository双层校验，阻止空标题、过去DDL、非法提醒和越界计划落库；用户修改AI字段后，证据来源会切换成“用户确认”，不再继续冒充原文识别结果。

## 核心技术点

- 表单即时校验与Repository最终校验分层。
- 纯业务校验器便于单元测试。
- 用户编辑后的数据血缘更新。
- 幂等重放先于当前输入校验。

## 面试官可能问什么

1. 为什么UI已经校验，Repository还要再校验？
2. 为什么幂等查询要放在合法性校验之前？
3. 用户修改DDL后为什么要更新证据来源？

## 参考回答

1. UI不是唯一调用入口，聊天FC或未来系统通知也可能直接调用Repository。最终数据边界必须在Repository。
2. operationId命中说明副作用已经成功发生，重试应返回首次结果；不能因为当前时间变化把历史成功改判成失败。
3. 修改后的值已经不再是AI从原文抽取的值。继续显示“原文明确”会误导用户，也破坏后续错误分析的数据血缘。

## 我必须理解的知识点

- 输入校验应分为交互反馈层和最终一致性层。
- 幂等重放验证的是历史事实，首次请求校验验证的是当前输入，两者顺序不能颠倒。
