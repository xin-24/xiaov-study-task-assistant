# 小V学习任务官后端

Python 后端服务，当前阶段先提供可运行的 FastAPI 项目骨架，后续用于承接 Android 端的通知解析、任务抽取、小V问答、提醒同步等接口。

## 本次初始化内容

```text
backend/
├── .venv/                  # 本地虚拟环境，不提交 Git
├── app/
│   ├── main.py             # FastAPI 应用入口
│   ├── api/health.py       # 健康检查接口
│   └── core/config.py      # 配置读取
├── tests/
│   └── test_health.py      # 健康检查测试
├── .env.example
├── .gitignore
├── requirements.txt
└── README.md
```

## 本地启动

```bash
cd backend
source .venv/bin/activate
pip install -r requirements-dev.txt
uvicorn app.main:app --reload --host 0.0.0.0 --port 8000
```

访问：

```text
GET http://127.0.0.1:8000/api/v1/health
```

预期返回：

```json
{
  "status": "ok",
  "service": "小V学习任务官后端",
  "environment": "local"
}
```

## 比赛账号注册与鉴权

后端只保存比赛账号，学习任务、聊天和个人资料仍保存在 Android 本地 SQLite。首次启动前在
`backend/.env` 配置：

```text
AUTH_DATABASE_PATH=data/auth.db
JWT_SECRET=至少32个字符的随机密钥
JWT_ISSUER=xiaov-task-backend
JWT_EXPIRE_MINUTES=10080
REGISTRATION_INVITE_CODE=线下发给参赛用户的邀请码
MAX_REGISTERED_USERS=30
AI_RATE_LIMIT_PER_MINUTE=8
AI_MAX_CONCURRENT_PER_USER=2
AI_MAX_CONCURRENT_GLOBAL=8
```

注册成功会直接返回有效期为 7 天的 JWT：

```bash
curl http://127.0.0.1:8000/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"student01","password":"password123","invite_code":"你的邀请码"}'
```

已有账号通过 `/api/v1/auth/login` 登录。除 `/health` 和 `/auth/*` 外，所有 AI 接口都必须携带：

```text
Authorization: Bearer <access_token>
```

账号数据库默认位于 `backend/data/auth.db`，已被 Git 忽略；未来 Docker 部署时必须把该文件所在目录挂载为持久化卷。

所有 AI 接口同时应用比赛版内存限流：每个用户每分钟最多 8 次、每个用户最多 2 个进行中的请求、单个后端进程全局最多 8 个请求。超限返回 `429 Too Many Requests` 和 `Retry-After`。任务操作语句会同时发起问答和意图解析，因此用户并发上限不能低于 2。

限流状态只存在当前 Python 进程，服务重启后清空。该设计用于约 20 人、单容器、单 Uvicorn worker 的比赛部署；如果启动多个 worker，每个 worker 都会拥有独立计数，届时应改用 Redis 等共享限流存储。

## 比赛临时 HTTP 服务器

Android 已按构建类型隔离请求地址：Debug 保留本机、模拟器和局域网地址；Release 只使用一个公网服务器地址，不再尝试开发回退地址。当前比赛临时地址为：

```bash
cd Android
./gradlew assembleRelease
```

生成的 Release 使用 `http://124.220.76.94:18080`。如需临时覆盖，可传入
`-PXIAOV_BACKEND_URL=http://其他地址:端口`。服务器将宿主机 18080 映射到容器 8000，腾讯云安全组只需公开固定的 18080。

> 风险说明：HTTP 不提供传输加密或服务器身份校验，更换高位端口也不能防止窃听和篡改。该方案只用于当前比赛临时演示；切换到 HTTPS 时，恢复 Release 禁止明文的 Network Security Config，并按 [`deploy/README.md`](../deploy/README.md) 配置 IP 证书。

## vivo 大模型配置

复制环境变量模板：

```bash
cd backend
cp .env.example .env
```

然后手动填写：

```text
VIVO_APP_ID=你的AppID
VIVO_APP_KEY=你的AppKey
VIVO_AI_FAST_MODEL=Doubao-Seed-2.0-lite
VIVO_AI_REASONING_MODEL=Doubao-Seed-2.0-pro
VIVO_AI_FALLBACK_MODEL=qwen3.5-plus
VIVO_AI_FALLBACK_ENABLED=false
```

模型由后端统一路由：通知抽取、任务意图和普通对话使用 Lite 并关闭思考；
规划类对话与通知结构修复使用 Pro 并开启思考。Qwen 仅作可选灾备，默认不开启。
Android 客户端不再传入模型名称。
后端会按 vivo 部署示例为每次模型请求生成 UUID `request_id`，并通过
`Authorization: Bearer AppKey` 调用接口。任务变更意图按竞赛文档的 Function Calling
`<APIs>...</APIs>` 格式封装工具定义和解析模型输出，实际 SQLite 操作仍需 Android 用户二次确认。

当前后端接口：

```text
POST http://127.0.0.1:8000/api/v1/ai/chat
POST http://127.0.0.1:8000/api/v1/ai/chat/stream
POST http://127.0.0.1:8000/api/v1/ai/task/parse-action
POST http://127.0.0.1:8000/api/v1/ai/task/parse-action/stream
```

`parse-action` 是小V的单回合回答/FC入口：请求同时携带 `recent_messages`、
`task_candidates` 和 `operation_id`；任务候选包含稳定 `task_id`、计划时段、
实际专注分钟以及已完成/未完成子任务。普通问答返回 `reply`，明确操作则返回
待客户端确认的 FC。`plan_study_day` 和 `replan_study_day` 使用 Pro 规划路由。
同一用户的相同 `operation_id` 会合并为一次模型请求并短期复用成功结果。
默认快速模型、推理模型和整轮请求的超时预算分别为 25、45、50 秒；
未配置独立灾备模型时不会重复请求同一模型。

`parse-action/stream` 使用 SSE 返回FC分析进度，事件顺序为：

```text
progress -> heartbeat/progress... -> result | error -> [DONE]
```

上游模型内容使用流式传输，但后端会先完整缓冲、解析 `<APIs>`、
校验任务ID和字段，只在得到完整 `TaskActionResponse` 后才发送 `result`。
任何半截FC JSON都不会下发或执行。

调用示例：

```bash
curl http://127.0.0.1:8000/api/v1/ai/chat \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <access_token>" \
  -d '{
    "messages": [
      {
        "role": "system",
        "content": "You are a helpful assistant."
      },
      {
        "role": "user",
        "content": "请帮我总结今天的学习任务"
      }
    ],
    "stream": true
  }'
```

说明：`stream: true` 会按 vivo 接口发起流式请求，但后端会先把流式内容聚合成普通 JSON 返回，方便 Android 初期接入。

可使用手工脚本分别检查 Lite 和 Pro 的真实流式调用：

```bash
cd backend
.venv/bin/python tests/manual_vivo_stream_check.py fast
.venv/bin/python tests/manual_vivo_stream_check.py reasoning
```

核心AI能力的真实模型评测集位于 `evals/ai_core_cases.json`。它不会在普通单元测试中调用远程模型；配置好vivo密钥后手工运行：

```bash
cd backend
PYTHONPATH=. .venv/bin/python evals/evaluate_ai_core.py
```

快速冒烟可加 `--limit 2`。评测使用数据集内固定的可信时间，输出包含DDL状态准确率、DDL具体值准确率、缺失召回率、响应类型、稳定任务ID、复杂提案字段准确率和错误提案率；评测会消耗真实模型额度。

流式接口示例：

```bash
curl -N http://127.0.0.1:8000/api/v1/ai/chat/stream \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <access_token>" \
  -d '{
    "messages": [
      {
        "role": "system",
        "content": "You are a helpful assistant."
      },
      {
        "role": "user",
        "content": "请帮我总结今天的学习任务"
      }
    ],
    "stream": true
  }'
```

## vivo 实时短语音 ASR

后端已按 vivo `/asr/v2` WebSocket 协议接入短语音识别。Android 先通过
HTTPS 把音频文件上传到本项目后端，后端去掉 WAV 容器头，再通过
`wss://api-ai.vivo.com.cn/asr/v2` 加密连接发送 started 报文和 PCM 数据。
每帧为 1280 字节（40ms），最后依次发送 `--end--` 和 `--close--`。

在 `backend/.env` 中保留以下配置：

```text
VIVO_APP_KEY=你的AppKey
VIVO_ASR_WS_URL=wss://api-ai.vivo.com.cn/asr/v2
VIVO_ASR_ENGINE_ID=shortasrinput
VIVO_ASR_TIMEOUT_SECONDS=75
VIVO_ASR_END_VAD_TIME_MS=2000
```

ASR 按当前登录账号生成稳定、不可逆的 32 位 `user_id`，AppKey 只保存在后端，
不会进入 APK。服务器或 Docker 容器必须允许出站访问
`api-ai.vivo.com.cn:443`。

上传接口分为两类：

```text
# 通知语音：ASR 后继续抽取任务字段
POST /api/v1/ai/notice/recognize-audio

# 小V语音提问：只返回转写文本，不做任务字段抽取
POST /api/v1/ai/audio/transcribe

Authorization: Bearer <access_token>
Content-Type: audio/wav（也支持 audio/pcm）
```

音频必须是 16kHz、16bit、单声道、未压缩 PCM，单次最长 60 秒，上传体积上限
2MB。MP3、M4A、AAC、Opus 等压缩格式会返回 415，不会伪装成 WAV 发送给上游。
如需转换已有文件，可使用：

```bash
ffmpeg -i input.m4a -ac 1 -ar 16000 -sample_fmt s16 output.wav
```

当前 Android 已支持通过 `AudioRecord` 直接录制 16kHz 单声道 WAV。输入通知页会把
最终转写继续交给任务字段抽取；小V页只把转写文本回填输入框，由用户确认后发送。
两者都是停止录音后整段上传，并非边说边显示中间字幕；如需实时字幕，还要扩展客户端
与后端的流式音频会话和增量文本合并。

## Docker 生产部署

- 后端镜像使用 Python 3.12 slim、非 root UID 10001，并固定一个 Uvicorn worker。
- `deploy/compose.prod.yml` 不发布后端 8000，只发布 Nginx 80/443。
- `auth.db` 保存在 Docker 命名卷中，容器更新不会删除账号。
- `.env`、`backend.env`、数据库和证书私钥都被排除在 Git 与镜像之外。
- `APP_ENV=production` 时缺少 JWT、邀请码或 vivo 凭据会直接拒绝启动。
- 本地 ARM64 Mac 通过 Buildx 构建 `linux/amd64` 镜像，再推送到镜像仓库供服务器下载。

完整命令见 [`deploy/README.md`](../deploy/README.md)。
