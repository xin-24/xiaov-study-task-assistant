# 小V后端生产部署

目标环境：腾讯云 Ubuntu 22.04、Docker 26+、Docker Compose 2.27+，服务器公网 IP
`124.220.76.94`。公网只开放 22、80、443；FastAPI 的 8000 端口不映射到宿主机。

## 1. 本地构建并推送 AMD64 镜像

先在腾讯云 TCR、Docker Hub 或其他镜像仓库创建私有仓库并登录。镜像中只包含后端代码与依赖，
不会包含 `.env`、SQLite 数据库或证书。

```bash
cd /Users/xin/Desktop/项目/vivo/code
docker login <镜像仓库域名>
./deploy/scripts/build-and-push-backend.sh <镜像仓库地址>/xiaov-backend:1.0.0
```

脚本固定使用 `linux/amd64`，适配当前 x86_64 腾讯云服务器。

## 2. 把部署配置放到服务器

部署配置仍需上传到服务器；后端镜像本身由服务器从镜像仓库拉取。可以提交代码后在服务器
`git clone`，也可以从 Mac 复制：

```bash
scp -r /Users/xin/Desktop/项目/vivo/code/deploy ubuntu@124.220.76.94:/home/ubuntu/
```

然后登录服务器：

```bash
ssh ubuntu@124.220.76.94
cd /home/ubuntu/deploy
cp .env.example .env
cp backend.env.example backend.env
chmod 600 .env backend.env
```

编辑 `.env`，填写刚才推送的完整镜像地址：

```text
BACKEND_IMAGE=<镜像仓库地址>/xiaov-backend:1.0.0
```

编辑 `backend.env`，至少填写：

```text
VIVO_APP_ID=真实AppID
VIVO_APP_KEY=真实AppKey
JWT_SECRET=至少32字符的随机密钥
REGISTRATION_INVITE_CODE=比赛邀请码
```

可以在服务器生成随机 JWT 密钥：

```bash
openssl rand -hex 32
```

把输出粘贴到 `JWT_SECRET=` 后面。不要把 `.env`、`backend.env`、AppKey、JWT 密钥、邀请码
或证书私钥提交到 GitHub，也不要通过聊天发送。

如果使用私有镜像仓库，服务器也需要执行一次交互式登录：

```bash
docker login <镜像仓库域名>
```

## 3. 启动后端和 HTTP 证书验证入口

```bash
./scripts/start-bootstrap.sh
docker compose --env-file .env -f compose.prod.yml ps
```

预期 backend 为 `healthy`，nginx-bootstrap 为 `running`。Bootstrap Nginx 只响应
`/.well-known/acme-challenge/`，其他 HTTP 请求返回 404，不会通过明文暴露登录或 AI API。

## 4. 申请公网可信 IP 证书

Let’s Encrypt 的 IP 证书使用 shortlived 配置，有效期约 6 天，因此必须配置自动续期。
先使用 Staging 验证流程，不会得到受 Android 信任的证书：

```bash
./scripts/request-ip-certificate.sh 124.220.76.94 你的证书通知邮箱 staging
```

Staging 成功后申请正式证书：

```bash
./scripts/request-ip-certificate.sh 124.220.76.94 你的证书通知邮箱 production
```

正式证书成功后启用 HTTPS：

```bash
./scripts/activate-https.sh
```

验证：

```bash
curl https://124.220.76.94/api/v1/health
docker compose --env-file .env -f compose.prod.yml ps
```

健康接口应返回 `status=ok`，backend 与 nginx 均应处于运行状态。

## 5. 配置 IP 证书自动续期

执行 `crontab -e`，加入以下一行，并把路径改成服务器上的真实部署路径：

```cron
17 */6 * * * /home/ubuntu/deploy/scripts/renew-ip-certificate.sh >> /home/ubuntu/deploy/certbot-renew.log 2>&1
```

脚本每 6 小时让 Certbot 判断是否需要续期，并在完成后 reload Nginx。IP 证书有效期很短，
不能省略此步骤。

## 6. 更新和回滚后端

推送新版本镜像后，修改服务器 `deploy/.env` 中的镜像标签，再执行：

```bash
docker compose --env-file .env -f compose.prod.yml pull backend
docker compose --env-file .env -f compose.prod.yml up -d backend
docker compose --env-file .env -f compose.prod.yml ps
```

需要回滚时，把 `BACKEND_IMAGE` 改回上一个已验证标签并重复以上命令。不要在比赛部署中使用
会变化的 `latest` 标签。

## 7. 数据与运行边界

- `auth.db` 位于 Docker 命名卷 `xiaov-task_backend_data`，重新创建容器不会丢失。
- 只运行一个 Uvicorn worker，确保 SQLite 写入和进程内限流口径一致。
- Nginx 接收 80/443，后端 8000 只在 Docker 网络中可见。
- 容器根文件系统只读，数据库卷和 `/tmp` 是仅有的可写区域。
- Android Release 当前为比赛临时 HTTP 地址 `http://124.220.76.94:18080`。如切换到本文的 HTTPS Compose 方案，必须同步把 Android 地址改回 `https://124.220.76.94`并恢复 Release 禁止明文策略。
- 服务器“强行删除 Docker volume”会删除比赛账号，升级时只能替换容器或镜像，不能删除卷。
