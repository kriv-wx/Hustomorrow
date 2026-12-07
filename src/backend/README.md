# 后端运行说明

后端使用 FastAPI、SQLAlchemy、PostgreSQL 和 Redis。当前阶段提供公共数据库连接、
配置、健康检查和本地开发容器。

## 首次启动

在仓库根目录打开 PowerShell：

```powershell
Copy-Item src/backend/.env.example src/backend/.env
py -3.14 -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r src/backend/requirements.txt
```

样例中的数据库密码只用于本地开发。部署前应修改 `.env` 中的密码和
`JWT_SECRET`。

启动 PostgreSQL 和 Redis：

```powershell
docker compose -f src/backend/docker-compose.yml up -d
docker compose -f src/backend/docker-compose.yml ps
.\.venv\Scripts\alembic.exe -c src/backend/alembic.ini upgrade head
```

启动 FastAPI：

```powershell
Set-Location src/backend
..\..\.venv\Scripts\python.exe -m uvicorn app.main:app --reload --host 0.0.0.0 --port 8000
```

验证地址：

- Swagger：<http://localhost:8000/docs>
- 存活检查：<http://localhost:8000/api/v1/health>
- 依赖检查：<http://localhost:8000/api/v1/health/ready>

Android 模拟器访问宿主机时使用 `http://10.0.2.2:8000/api/v1/`。真机需要在同一
局域网中使用后端电脑的 IPv4 地址。

## 配置与安全

- `.env` 仅保存在本地，不提交到 Git。
- `.env.example` 只保存字段名和安全的占位值。
- PostgreSQL 与 Redis 端口只用于本地开发，不应直接暴露到公网。
