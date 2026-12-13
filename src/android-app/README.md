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

Gradle 将 API 地址和 Supabase 公开配置注入 `BuildConfig`。邮箱认证通过 Supabase 完成，然后 App 将 access token 交给业务后端换取 Hustomorrow 会话。

| 场景 | API 地址 |
| --- | --- |
| 本机 Android Studio 模拟器 | 默认 `http://10.0.2.2:8000/api/v1/`，连接宿主机的 FastAPI |
| 局域网真机 | `http://<后端电脑局域网 IP>:8000/api/v1/`，后端需通过局域网监听 |
| 分发 APK | `https://<后端域名>/api/v1/`，手机可访问的固定 HTTPS 地址 |

游客会话能浏览和订阅。在组队广场点击「发布」「我的」和队伍或简历名片时，App 引导完成邮箱认证。队伍看板支持独立建立队伍，队长可填写比赛结束日期。赛后提醒计划使用北京时间次日 09:00，系统通知的展示受设备通知权限和调度策略影响。点击提醒后进入看板，由队长决定是否解散。

## 构建与验证

先启动[本地后端](../../README.md#本地部署)。在 Android Studio 打开本目录，使用 JDK 17、Android SDK 35 和仓库的 Gradle Wrapper，选择 `app` 在模拟器上运行。也可以在 Windows 用以下命令构建和运行可用的单元测试任务，macOS/Linux 将 `.\gradlew.bat` 换成 `./gradlew`。

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

发布时可直接在本目录的 [gradle.properties](gradle.properties) 设置 `apiBaseUrl`，邮箱登录另填 `supabaseUrl` 和 `supabasePublishableKey`。同步 Gradle 后生成签名 Release APK。远端 API 要保留 `/api/v1/`，配置变更后需重新打包。 [发布配置与签名步骤](../../README.md#发布体验-apk)

联调时分别确认游客可浏览、邮箱用户可组队，以及队长可设置或清除比赛结束日期。字段和权限见 [API 契约](../backend/API_CONTRACT.md)。
