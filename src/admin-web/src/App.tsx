import {
  AppstoreOutlined,
  BankOutlined,
  FileTextOutlined,
  LineChartOutlined,
  LogoutOutlined,
  MessageOutlined,
  ReadOutlined,
  SoundOutlined,
  TeamOutlined,
  UserOutlined,
} from '@ant-design/icons'
import { Avatar, Button, Spin } from 'antd'
import { lazy, Suspense, useEffect, useState } from 'react'
import { ApiError, errorMessage, signOut, verifyAccessToken } from './api'
import type { Session } from './api'
import { Brand } from './Brand'
import { SignIn } from './SignIn'

const storageKey = 'hustomorrow.admin.access-token'
const ClubWorkspace = lazy(() => import('./ClubWorkspace'))
const FeedbackWorkspace = lazy(() => import('./FeedbackWorkspace'))
const UserStatsWorkspace = lazy(() => import('./UserStatsWorkspace'))
const CollegeWorkspace = lazy(() => import('./CollegeWorkspace'))
const CommunityWorkspace = lazy(() => import('./CommunityWorkspace'))
const ExperienceReviewWorkspace = lazy(() => import('./ExperienceReviewWorkspace'))
const AnnouncementWorkspace = lazy(() => import('./AnnouncementWorkspace'))
const sections = [
  { id: 'clubs', label: '组织管理', icon: <TeamOutlined /> },
  { id: 'community', label: '组队与简历', icon: <FileTextOutlined /> },
  { id: 'experiences', label: '经验审核', icon: <ReadOutlined /> },
  { id: 'announcements', label: '公告管理', icon: <SoundOutlined /> },
  { id: 'feedback', label: '反馈管理', icon: <MessageOutlined /> },
  { id: 'users', label: '用户监测', icon: <LineChartOutlined /> },
  { id: 'colleges', label: '学院配置', icon: <BankOutlined /> },
] as const

function currentSection() {
  return sections.find((section) => `#${section.id}` === window.location.hash) ?? sections[0]
}

function Navigation({ active }: { active: ReturnType<typeof currentSection>['id'] }) {
  return (
    <nav className="workspace-nav" aria-label="管理菜单">
      {sections.map(({ id, label, icon }) => (
        <a key={id} href={`#${id}`} aria-current={id === active ? 'page' : undefined}>{icon} {label}</a>
      ))}
    </nav>
  )
}

function storedToken() {
  try {
    return sessionStorage.getItem(storageKey)
  } catch {
    return null
  }
}

function storeToken(token: string | null) {
  try {
    if (token) sessionStorage.setItem(storageKey, token)
    else sessionStorage.removeItem(storageKey)
  } catch {
    // Browser storage is optional for an active session.
  }
}

export function App() {
  const [section, setSection] = useState(currentSection)
  const [initialToken] = useState(storedToken)
  const [restoring, setRestoring] = useState(Boolean(initialToken))
  const [session, setSession] = useState<Session | null>(null)
  const [connectionError, setConnectionError] = useState<string | null>(null)

  useEffect(() => {
    function navigate() { setSection(currentSection()) }
    window.addEventListener('hashchange', navigate)
    return () => window.removeEventListener('hashchange', navigate)
  }, [])

  useEffect(() => {
    if (!initialToken) return
    const controller = new AbortController()
    verifyAccessToken(initialToken, controller.signal)
      .then((current) => { if (!controller.signal.aborted) setSession(current) })
      .catch((error: unknown) => {
        if (controller.signal.aborted) return
        if (error instanceof ApiError && (error.status === 401 || error.status === 403)) storeToken(null)
        setConnectionError(errorMessage(error))
      })
      .finally(() => { if (!controller.signal.aborted) setRestoring(false) })
    return () => controller.abort()
  }, [initialToken])

  if (restoring) return <div className="session-loading"><Spin size="large" description="正在验证管理员会话" /></div>

  if (!session) {
    return (
      <SignIn
        connectionError={connectionError}
        onSignIn={(next) => {
          storeToken(next.token)
          setConnectionError(null)
          setSession(next)
        }}
      />
    )
  }

  const operator = session.user.nickname || session.user.email || '管理员'
  const Workspace = section.id === 'feedback'
    ? FeedbackWorkspace
    : section.id === 'community'
      ? CommunityWorkspace
    : section.id === 'experiences'
      ? ExperienceReviewWorkspace
    : section.id === 'announcements'
      ? AnnouncementWorkspace
    : section.id === 'users'
      ? UserStatsWorkspace
      : section.id === 'colleges'
        ? CollegeWorkspace
        : ClubWorkspace

  return (
    <div className="workspace">
      <aside className="sidebar">
        <Brand />
        <Navigation active={section.id} />
      </aside>
      <div className="workspace-main">
        <header className="topbar">
          <div className="mobile-brand"><Brand /></div>
          <div className="breadcrumb"><AppstoreOutlined /><span>管理工作台</span><span className="crumb-divider">/</span><strong>{section.label}</strong></div>
          <div className="operator">
            <Avatar size={32} icon={<UserOutlined />} />
            <span className="operator-name" title={operator}>{operator}</span>
            <Button type="text" icon={<LogoutOutlined />} onClick={() => {
              storeToken(null)
              setSession(null)
              void signOut(session.token).catch(() => undefined)
            }}>退出</Button>
          </div>
        </header>
        <div className="mobile-navigation"><Navigation active={section.id} /></div>
        <main className="workspace-content">
          <Suspense fallback={<Spin size="large" description={`正在打开${section.label}`} />}>
            <Workspace token={session.token} />
          </Suspense>
        </main>
      </div>
    </div>
  )
}
