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
VIVO_AI_MODEL=Volc-DeepSeek-V3.2
```

当前后端接口：

```text
POST http://127.0.0.1:8000/api/v1/ai/chat
POST http://127.0.0.1:8000/api/v1/ai/chat/stream
```

调用示例：

```bash
curl http://127.0.0.1:8000/api/v1/ai/chat \
  -H "Content-Type: application/json" \
  -d '{
    "messages": [
      {
        "role": "system",
        "content": "You are a helpful assistant."
      },
      {
        "role": "user",
        "content": "hello"
      }
    ],
    "model": "Volc-DeepSeek-V3.2",
    "stream": true
  }'
```

说明：`stream: true` 会按 vivo 接口发起流式请求，但后端会先把流式内容聚合成普通 JSON 返回，方便 Android 初期接入。

流式接口示例：

```bash
curl -N http://127.0.0.1:8000/api/v1/ai/chat/stream \
  -H "Content-Type: application/json" \
  -d '{
    "messages": [
      {
        "role": "system",
        "content": "You are a helpful assistant."
      },
      {
        "role": "user",
        "content": "hello"
      }
    ],
    "model": "Volc-DeepSeek-V3.2",
    "stream": true
  }'
```

## 下一步建议

1. 定义 Android 端需要的 API 契约：通知识别、保存行动卡、小V问答。
2. 增加统一响应结构，保持与 Android `AppResult` 类似的成功/失败/空结果语义。
3. 接入数据库层，优先使用 SQLite 或 PostgreSQL，按 Demo 成本决定。
