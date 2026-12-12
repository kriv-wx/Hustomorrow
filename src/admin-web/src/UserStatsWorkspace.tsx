import { LineChartOutlined, ReloadOutlined, TeamOutlined, UserAddOutlined, UserOutlined } from '@ant-design/icons'
import { Alert, Button, Empty, Spin } from 'antd'
import { useEffect, useState } from 'react'
import { errorMessage, loadUserStats } from './api'
import type { UserStats } from './api'

const dayLabel = new Intl.DateTimeFormat('zh-CN', { month: 'numeric', day: 'numeric' })

export default function UserStatsWorkspace({ token }: { token: string }) {
  const [stats, setStats] = useState<UserStats | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [revision, setRevision] = useState(0)

  useEffect(() => {
    const request = new AbortController()
    setLoading(true)
    setError(null)
    loadUserStats(token, 14, request.signal)
      .then((value) => { if (!request.signal.aborted) setStats(value) })
      .catch((issue: unknown) => { if (!request.signal.aborted) setError(errorMessage(issue)) })
      .finally(() => { if (!request.signal.aborted) setLoading(false) })
    return () => request.abort()
  }, [revision, token])

  const metrics = [
    { label: '全部账号', value: stats?.total_users, icon: <TeamOutlined />, tone: 'gold' },
    { label: '邮箱认证用户', value: stats?.email_registered_users, icon: <UserOutlined />, tone: 'amber' },
    { label: '有邮箱的账号', value: stats?.registered_users, icon: <UserOutlined />, tone: 'gold' },
    { label: '游客账号', value: stats?.guest_users, icon: <UserAddOutlined />, tone: 'ochre' },
    { label: '近 30 天活跃', value: stats?.active_users_30d, icon: <LineChartOutlined />, tone: 'gold' },
    { label: '近 7 天新增', value: stats?.new_last_7_days, icon: <UserAddOutlined />, tone: 'amber' },
  ]
  const maximum = Math.max(1, ...(stats?.daily_signups.map((point) => point.count) ?? [0]))

  return (
    <>
      <div className="page-heading">
        <div>
          <h1>用户监测</h1>
          <p>邮箱认证用户按已通过验证的账号去重统计。新增账号趋势包含游客。</p>
        </div>
        <Button icon={<ReloadOutlined />} onClick={() => setRevision((value) => value + 1)} loading={loading}>
          刷新数据
        </Button>
      </div>
      {error && (
        <Alert
          className="workspace-error"
          type="error"
          showIcon
          title={error}
          action={<Button size="small" onClick={() => setRevision((value) => value + 1)}>重试</Button>}
        />
      )}
      {loading && !stats ? <div className="session-loading"><Spin size="large" description="正在读取用户统计" /></div> : (
        <>
          <section className="stats-grid" aria-label="用户统计">
            {metrics.map((metric) => (
              <article className="stat-card" key={metric.label}>
                <span className={`metric-icon metric-${metric.tone}`} aria-hidden="true">{metric.icon}</span>
                <div>
                  <span>{metric.label}</span>
                  <strong>{metric.value ?? '—'}</strong>
                </div>
              </article>
            ))}
          </section>
          <section className="club-panel stats-panel" aria-labelledby="signup-trend">
            <div className="club-panel-heading">
              <div className="list-title">
                <h2 id="signup-trend">近 14 天新增账号</h2>
                <span className="list-count">今日新增 {stats?.new_today ?? 0}</span>
              </div>
            </div>
            {stats?.daily_signups.length ? (
              <div className="signup-chart" role="img" aria-label="近 14 天每日注册数量柱状图">
                {stats.daily_signups.map((point) => (
                  <div className="signup-column" key={point.date}>
                    <span className="signup-value">{point.count}</span>
                    <div className="signup-track">
                      <div
                        className="signup-bar"
                        style={{ height: `${Math.max(point.count ? 8 : 2, (point.count / maximum) * 100)}%` }}
                      />
                    </div>
                    <span className="signup-label">{dayLabel.format(new Date(`${point.date}T00:00:00+08:00`))}</span>
                  </div>
                ))}
              </div>
            ) : <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="暂无注册趋势数据" />}
          </section>
        </>
      )}
    </>
  )
}
