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
