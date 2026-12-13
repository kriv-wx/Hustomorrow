# Web 管理端

管理端使用 React、TypeScript、Ant Design 和 Vite。应用入口为 `src/main.tsx`，`src/App.tsx` 组织管理界面和登录状态。

| 模块 | 职责 |
| --- | --- |
| `ClubWorkspace.tsx`、`ClubEditor.tsx` | 录入、发布和维护校园组织。所属学院使用 API 的 `club_colleges` 选项 |
| `FeedbackWorkspace.tsx` | 核对赛事来源，处理反馈并更新赛事 |
| `ExperienceReviewWorkspace.tsx`、`AnnouncementWorkspace.tsx` | 审核学生经验，管理校园公告 |
| `CommunityWorkspace.tsx` | 巡查和管理招募帖、队友简历 |
| `UserStatsWorkspace.tsx` | 展示邮箱注册人数、用户量与每日新增 |
| `CollegeWorkspace.tsx` | 管理学院的名称、顺序和启用状态 |
| `api.ts` | 封装 `/api/v1` 请求、管理员 Bearer token 和 API 错误 |

## 本地启动

先按[本地部署](../../README.md#本地部署)启动后端并确认 API 就绪。使用 Node.js 24，在当前目录运行下面的命令。

```powershell
npm.cmd ci
npm.cmd run dev -- --host 127.0.0.1 --port 5173 --strictPort
```

打开 [Web 管理端](http://127.0.0.1:5173)，在「开发登录」使用后端 `.env` 中的 `ADMIN_EMAILS` 和 `DEV_LOGIN_SECRET`。macOS/Linux 使用 `npm`。

## 网络与部署

Vite 通过 `vite.config.ts` 将同源 `/api` 转发到 `http://127.0.0.1:8000`。连接共享 API 时，在启动 Vite 前设置 `HUSTOMORROW_API_PROXY` 为后端根地址，如 `https://api.example.com`。Vite 会保留请求的 `/api/v1/` 路径。

执行 `npm run build` 检查 TypeScript 并生成 `dist/`。生产部署将 `dist/` 作为静态站点提供，反向代理在同一域名转发 `/api/v1/`。管理端通过「访问令牌」登录，令牌由后端签发。 [服务器部署和令牌签发](../../README.md#服务器部署)

## 维护与验证

- 校园组织可先存草稿，发布后在 App 的「组织」查看。学院选项来自当前启用的学院，加上「启明学院」和「校级组织」。
- 处理赛事反馈时先查看原文。报名截止日期、精度和原文证据一起更新。保存时同时校验反馈和赛事版本，如有并发修改需重新加载。
- 用户监测的「邮箱注册」使用 `email_registered_users`，按经 Supabase 邮箱验证的用户去重。`registered_users` 包含设置了邮箱的账号，每日新增曲线包含游客。

后端接口见 [API 契约](../backend/API_CONTRACT.md)。
