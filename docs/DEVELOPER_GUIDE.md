# 团队联调指南

克隆、安装和启动步骤见[项目部署说明](../README.md#本地部署)。

## 分支与接口

`main` 用于合并后的版本。开发时切到团队约定的分支，功能通过 Pull Request 合并。接口改动同步更新 [API 契约](../src/backend/API_CONTRACT.md)，数据库改动通过 Alembic 迁移交付。提交前查看暂存文件，避免上传真实 `.env`、App 签名文件和数据库备份。

## 共享后端

局域网联调时，在后端电脑的 `src/backend/.env` 将 `API_BIND_ADDRESS` 设为电脑的局域网 IP，重新运行 Compose 启动命令，并在防火墙放行局域网访问 `8000`。采用宿主机 Python 调试时，可以通过 Uvicorn 的 `--host` 指定监听地址。真机在构建时传入 `-PapiBaseUrl=http://<后端电脑局域网IP>:8000/api/v1/`。Web 管理端在启动 Vite 前设置 `HUSTOMORROW_API_PROXY` 为后端根地址，例如 `http://192.168.1.20:8000`。跨网段使用团队的 HTTPS 后端入口。

每位开发者通过本机 Docker 卷保存测试数据。联调时先确认 Web 和 App 实际连接同一个后端。可以用游客在 App 提交一条赛事纠错，然后在 Web「反馈管理」核对工单是否出现。
