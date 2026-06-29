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
pip install -r requirements.txt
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

## 仅使用服务器 IP 的 HTTPS

Android 已按构建类型隔离网络策略：Debug 允许本机、模拟器和局域网 HTTP；Release 仅接受 HTTPS，且不再尝试任何开发地址。服务器 IP 确定后，用 Gradle 参数生成正式包：

```bash
cd Android
./gradlew assembleRelease -PXIAOV_BACKEND_URL=https://203.0.113.10:8443
```

请把示例 IP 换成真实服务器 IP。未传参数时会使用不可路由的 `https://192.0.2.1:8443`，用于让误构建的 Release 包安全失败，不能作为真实地址。

服务器证书必须满足以下条件：

1. 证书 `subjectAltName` 中包含真实服务器 IP，例如 `IP:203.0.113.10`；只填写 Common Name 不够。
2. 证书链被 Android 系统信任。当前 Release Network Security Config 只信任系统 CA。
3. 私钥只放服务器，禁止提交 Git、复制进 APK 或写入 Docker 镜像。

直接由 Uvicorn 提供 TLS 时可使用：

```bash
cd backend
.venv/bin/uvicorn app.main:app \
  --host 0.0.0.0 \
  --port 8443 \
  --ssl-certfile /secure/xiaov-server-fullchain.pem \
  --ssl-keyfile /secure/xiaov-server-key.pem
```

后续使用 Nginx、Caddy 或云负载均衡终止 TLS 时，Android 配置不需要改变，只要外部地址仍是相同的 `https://IP:端口`。

如果最终只能使用私有 CA 或自签名证书，需要先取得 CA 公钥证书，再把它作为 Release 专用 trust anchor 加入 APK 后重新构建；不要通过关闭证书校验或信任所有证书来绕过。项目当前没有服务器 IP 和证书，因此没有伪造或内置临时生产证书。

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
```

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

## 下一步建议

1. 定义 Android 端需要的 API 契约：通知识别、保存行动卡、小V问答。
2. 增加统一响应结构，保持与 Android `AppResult` 类似的成功/失败/空结果语义。
3. 接入数据库层，优先使用 SQLite 或 PostgreSQL，按 Demo 成本决定。
