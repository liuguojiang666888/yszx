# 云枢智学 基础设施部署（MySQL + Redis + MinIO）

> 对应 `02.整体架构设计.md` §4.6：开发与生产同构（MySQL 8 + Redis 7 + MinIO）。
> 三个服务相互独立、无跨服务依赖；后端 `backend/` 与前端不在本编排内。

## 1. 前置检查（重要）

服务器上**已有 MySQL 与 MSSQL 的 Docker 容器**，部署前先确认端口不冲突：

```bash
docker ps --format 'table {{.Names}}\t{{.Image}}\t{{.Ports}}'
```

| 本编排端口 | 用途 | 冲突处理 |
|---|---|---|
| **3306** | MySQL | 若已有容器占用 3306：编辑 `../docker-compose.yml` 中 mysql 的 `- "3306:3306"` 改为 `- "3307:3306"`（左端为宿主机端口），后端连接串同步用 3307 |
| 6379 | Redis | 冲突时同理改左端口 |
| 9000 / 9001 | MinIO S3 API / 控制台 | 冲突时同理改左端口 |
| 1433 | （已有 MSSQL，本编排不使用） | 无需处理 |

> 已停止的容器不占端口（`docker ps` 只显示运行中）；仅当 `docker ps` 输出中出现上述端口时才需要改。

## 2. 部署

```bash
cd deploy
docker compose up -d          # 首次会拉取镜像并初始化数据卷
docker compose ps             # 等三个服务 STATUS 均为 healthy（首次约 30~60 秒）
```

凭据在本目录 `.env`（已生成可用值）；换环境时复制 `.env.example` 改真实值。

## 3. 部署验证

```bash
# MySQL：连通性 + UTC 时区 + utf8mb4_0900_ai_ci（03 §2 要求）
docker exec yszx-mysql mysqladmin ping -h127.0.0.1 -uroot -p"YszxMysql!Root2026x9" --silent
docker exec yszx-mysql mysql -uroot -p"YszxMysql!Root2026x9" \
  -e "SELECT @@default_time_zone, @@character_set_database, @@collation_database;"
# 期望：+00:00 / utf8mb4 / utf8mb4_0900_ai_ci

# 建表：执行设计阶段唯一产物（幂等，含 CREATE DATABASE IF NOT EXISTS yszx）
docker exec -i yszx-mysql mysql -uroot -p"YszxMysql!Root2026x9" --default-character-set=utf8mb4 \
  < ../scripts/sql/schema.sql

# Redis：认证 + 持久化
docker exec yszx-redis redis-cli --no-auth-warning -a "YszxRedis!2026p7" ping   # 期望 PONG
docker exec yszx-redis redis-cli --no-auth-warning -a "YszxRedis!2026p7" config get appendonly  # 期望 1

# MinIO：控制台 http://<服务器IP>:9001 （账号见 .env）
curl -fsS http://localhost:9000/minio/health/live && echo OK
```

## 4. 连接信息（供 backend 配置）

| 组件 | 地址 | 账号 | 说明 |
|---|---|---|---|
| MySQL | `192.168.126.130:3306`（若改端口则用新端口） | 库 `yszx`，用户 `yszx` / `.env` 中 `MYSQL_PASSWORD` | 应用连 yszx 账号，不用 root |
| Redis | `192.168.126.130:6379` | 密码见 `.env` `REDIS_PASSWORD` | 已开 AOF 持久化 |
| MinIO S3 | `http://192.168.126.130:9000` | `yszx_admin` / 见 `.env` | 后端 StorageService（02 D8），S3 兼容协议 |
| MinIO 控制台 | `http://192.168.126.130:9001` | 同上 | 管理 Bucket/图片 |

## 5. 常用操作

```bash
docker compose logs -f mysql        # 看日志（redis / minio 同理）
docker compose restart mysql        # 重启单个
docker compose stop                 # 停止（数据卷保留）
docker compose down                 # 停止并移除容器（数据卷保留，重新 up 数据不丢）
docker compose down -v              # ⚠ 连数据卷一起删除（清库，慎用）
```

**备份**（数据在命名卷 `yszx_mysql_data` / `yszx_redis_data` / `yszx_minio_data`）：

```bash
docker exec yszx-mysql mysqldump -uroot -p"<root密码>" yszx | gzip > yszx_$(date +%F).sql.gz
```

## 6. 安全提示

1. 本目录 `.env` 含全部密码——**不要提交到版本库、不要外发**；
2. 若在共享渠道出现过服务器登录密码，建议尽快轮换服务器账号密码；
3. 服务器防火墙/安全组建议仅对内网（192.168.126.0/24）开放 3306/6379/9000/9001，公网访问需走 VPN 或改绑 127.0.0.1 后由后端同机访问；
4. 生产环境务必修改 `.env` 中四个默认密码后再初始化（已初始化的 MySQL 改 root 密码需 `ALTER USER`，Redis 需同步改 compose 命令中的引用——两者都改后 `docker compose up -d --force-recreate`）。

---

## 后端变量（06.部署方案 §6，2026-12-25 新增）

`.env` 在三件套变量之外还需后端生产变量（模板见 `.env.example` 下半段）：

| 变量 | 说明 |
|---|---|
| `MYSQL_URL` | 容器网络地址 `mysql:3306`，**必须保留 `serverTimezone=UTC`**（时间口径依赖） |
| `REDIS_HOST` / `REDIS_PORT` | `redis` / `6379`（容器服务名） |
| `MINIO_ENDPOINT` | `http://minio:9000`（容器网络内互访；图片对外走 `/files` 相对路径） |
| `JWT_PORTAL_SECRET` / `JWT_ADMIN_SECRET` | 双端独立密钥（D7），各随机 64+ 位，**绝不可用 dev 默认值** |
| `AI_BASE_URL` / `AI_MODEL` / `AI_API_KEY` | AI 面试接入（D15），面试模块上线时填写，可留空 |
| `APP_DEFAULT_PASSWORD` | 内置 admin 初始/重置密码（04 Q9），必须强密码 |

> 密钥不落库（02 §2.4）：本文件权限建议 `chmod 600 .env`，且永不提交版本库。

## 应用部署（backend + nginx）

见 `docs/design/06.部署方案.md`。快速入口：

```bash
# 本机构建打包
bash deploy/scripts/package.sh
scp deploy/build/yszx-app-*.tar.gz rocky@192.168.126.130:~/yszx/deploy/

# 服务器端（首次前先补齐 .env 后端变量）
cd ~/yszx/deploy && bash server-setup.sh
```
