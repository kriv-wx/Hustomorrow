# Hustomorrow Android 学生端

在 Android Studio 中打开本目录，使用 JDK 17 或 Android Studio 内置 JDK 同步 Gradle。使用 Kotlin 和 Jetpack Compose 实现 [学生端功能](../../product/README.md)，接口以 [FastAPI 契约](../backend/API_CONTRACT.md) 为准。

- 游客进入后选择学院和初始订阅。同一设备可以恢复原账号、订阅、团队关注和导师关注。
- 登录和再次进入时展示品牌开屏。中央首页聚合已订阅赛事、已关注团队和已关注导师。
- 底部栏为「赛事、导师、首页、团队、我的」，赛事使用奖杯图标；赛事和导师页直接从搜索栏开始。
- 赛事订阅统一使用书签样式动画；主要列表和订阅列表支持滚动后返回顶端。
- 赛事、导师、团队列表统一使用顶部搜索栏，筛选条件收进右侧筛选按钮；筛选启用时按钮变色。
- 赛事页支持关键词、赛事类型、学院、分类、截止状态及排序。
- 赛事详情展示北京时间、摘要、标签和适用学院，支持订阅、打开来源及附件、提交纠错。
- 导师按姓名、研究方向和学院查找并支持关注。创新团队与社团按分类浏览，详情支持关注和打开公开资料。
- 「我的」支持编辑昵称、学号、学院和订阅，以及退出当前会话。

## MVVM 结构

- **View**（`ui/`）用 Compose 渲染状态，将点击、搜索和提交交给对应 ViewModel。`ui/navigation/` 管理页面和标签切换。
- **ViewModel**（`ui/viewmodel/`）按账号与设置、赛事、导师、社团管理加载、筛选和操作状态。页面按生命周期收集只读 `StateFlow`。
- **Model**（`data/`）通过 Repository 和 Retrofit 请求 FastAPI。`SessionStore` 保存设备标识和会话令牌。`HustomorrowApp` 为 ViewModel 提供同一个 Repository，以便共享会话和令牌刷新。

App 从后端读取已发布赛事、导师、社团及筛选选项。登录、学院和个人资料、订阅、纠错反馈也通过 API 写回。赛事截止时间随 API 返回，`deadline=null` 时页面显示「截止时间待确认」。

## 运行

1. 按 [开发者指南](../../docs/DEVELOPER_GUIDE.md) 启动后端和数据库。
2. 在 Android Studio 选择 Gradle 模块 `app` 和 Android 模拟器，点击 Run。
3. 模拟器使用 `http://10.0.2.2:8000/api/v1/` 访问电脑。后端只返回已发布的赛事及团队，种子中包含 12 个已发布的创新团队。

也可在本目录用 PowerShell 构建。

```powershell
.\gradlew.bat :app:assembleDebug
```

APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。真机可在构建时指定设备能够访问的后端 HTTPS 地址。

```powershell
.\gradlew.bat :app:assembleDebug "-PapiBaseUrl=https://你的后端域名/api/v1/"
```
