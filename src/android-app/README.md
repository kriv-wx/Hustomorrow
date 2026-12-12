# Android 学生端

学生端用 Kotlin、Jetpack Compose 和 MVVM 实现。入口为 `app/src/main/java/com/hustomorrow/app/MainActivity.kt`。底部导航包含赛事、导师、发现、组织和我的。

| 目录或文件 | 职责 |
| --- | --- |
| `ui/` | 赛事、导师、组织、发现、个人页和队伍看板等 Compose 页面 |
| `ui/navigation/` | `AppRoot.kt` 接入登录与导航，处理赛事详情、组队入口及通知跳转 |
| `ui/viewmodel/` | ViewModel 加载数据、管理筛选和请求状态，向页面提供状态与交互方法 |
| `data/` | `ApiClient.kt` 配置 Retrofit/OkHttp，`ApiService.kt` 声明接口，`AppRepository.kt` 组织业务请求，`SupabaseAuthClient.kt` 执行邮箱验证码流程 |
| `reminder/SignupReminders.kt` | 安排报名截止前和赛后的本地提醒，接收系统广播并打开对应内容 |
| `app/src/main/res/` | 主题、应用图标、资源图片和通知图标 |

## 会话与网络

Gradle 将 API 基址注入 `BuildConfig`。模拟器默认连接 `http://10.0.2.2:8000/api/v1/`。真机与远程部署通过 `-PapiBaseUrl` 指定地址，保留末尾斜杠。App 用 Supabase access token 向业务后端换取本项目令牌，后续业务请求携带项目 Bearer token。

游客会话能浏览和订阅。在组队广场点击「发布」「我的」和队伍或简历名片时，App 引导完成邮箱认证。队伍看板支持独立建立队伍，队长可填写比赛结束日期。赛后提醒计划使用北京时间次日 09:00，系统通知的展示受设备通知权限和调度策略影响。点击提醒后进入看板，由队长决定是否解散。

## 构建与验证

使用 JDK 17、Android SDK 35 和仓库的 Gradle Wrapper。从本目录运行以下命令，Windows 使用 `.\gradlew.bat`，macOS/Linux 使用 `./gradlew`。

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

Android Studio 可直接运行 `app`。验证时用游客和邮箱认证账号分别进入组队广场，并在队长账号中设置或清除比赛结束日期。完整 API 地址和邮箱认证构建参数见[项目部署说明](../../README.md#3-构建-android-app)，字段和权限见 [API 契约](../backend/API_CONTRACT.md)。
