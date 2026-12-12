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

## 账号与网络

开发服务器通过 `vite.config.ts` 把同源 `/api` 转发给 `HUSTOMORROW_API_PROXY` 指定的 API 根地址，默认 `http://127.0.0.1:8000`。生产把 `dist/` 作为静态站点提供，反向代理在同一域名保留 `/api/v1` 前缀并转发。后端验证管理员权限。

「开发登录」使用后端配置的邮箱白名单和开发登录密钥。「访问令牌」使用后端签发的管理员令牌。部署及令牌签发命令见[项目部署说明](../../README.md)。

## 维护与验证

- 校园组织可先存草稿，发布后在 App 的「组织」查看。学院选项来自当前启用的学院，加上「启明学院」和「校级组织」。
- 处理赛事反馈时先查看原文。报名截止日期、精度和原文证据一起更新。保存时同时校验反馈和赛事版本，如有并发修改需重新加载。
- 用户监测的「邮箱注册」使用 `email_registered_users`，按经 Supabase 邮箱验证的用户去重。`registered_users` 包含设置了邮箱的账号，每日新增曲线包含游客。

从本目录执行 `npm ci` 安装锁定依赖，`npm run dev` 启动开发服务器，`npm run build` 检查 TypeScript 并产出 `dist/`。后端接口见 [API 契约](../backend/API_CONTRACT.md)。
