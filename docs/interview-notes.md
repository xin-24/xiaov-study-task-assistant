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
