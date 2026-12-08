# Hustomorrow Android 学生端

Kotlin + Jetpack Compose 单 Activity 应用。游客零注册进入，覆盖：赛事订阅引导、我的赛事/发现、赛事详情与官网原文、纠错反馈、导师检索、创新团队详情、我的（设置）。

## 功能

| 模块 | 说明 |
|---|---|
| 游客登入 | 首次启动生成设备 UUID → `POST /auth/guest`，`is_new_user` 时进入引导页；同设备复用账号 |
| 引导页 | ①选学院 → ②勾选订阅赛事 → `PATCH /users/me` + `PUT /users/me/subscriptions` |
| 我的赛事 | `GET /competitions?subscribed=true`（deadline 排序、三态渲染） |
| 全部赛事 | 搜索标题/摘要 + 列表，点击进详情 |
| 赛事详情 | 分类/截止时间/标签/摘要、打开官网原文、提交纠错（`POST /competitions/{id}/feedback`） |
| 导师库 | 按姓名/研究方向搜索（`GET /mentors?q=`） |
| 创新团队 | 12 个已发布团队，App 内展示概览、介绍、类型和所属单位；外链仅作为资料原文入口 |
| 我的 | 查看学院、重新设置学院与订阅、重新登录 |
| 令牌 | 401 自动 `POST /auth/refresh` 刷新；失败重新游客登入 |

桌面图标和 App 内品牌标识来自 `product/687debee82a8f62145a16318d20b5940.png` 中的 Hustomorrow 树形 Logo，包含 Android 自适应图标和各密度传统图标。

## 构建

```powershell
cd src/android-app
# 首次需要 JDK 17 + Android SDK（compileSdk 35）；Gradle Wrapper 8.13
.\gradlew.bat :app:assembleDebug
# 产物：app\build\outputs\apk\debug\app-debug.apk
```

## 连接后端（API Base URL）

默认指向 Android 模拟器的宿主机 `http://10.0.2.2:8000/api/v1/`（后端在本机 8000 端口运行）。

**真机 / 联网使用**：改成后端隧道域名，两种方式任选：

1. 命令行覆盖：
   ```powershell
   .\gradlew.bat :app:assembleDebug -PapiBaseUrl=https://<隧道域名>/api/v1/
   ```
2. 或改 `app/build.gradle.kts` 里 `defaultConfig` 的 `apiBaseUrl` 默认值。

> 后端接口契约见 `../backend/API_CONTRACT.md`；演示运行手册见仓库根目录 `Hustomorrow-A-B-C一周开工与联调计划.md`。
