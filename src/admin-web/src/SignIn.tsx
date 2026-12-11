import { SafetyOutlined } from '@ant-design/icons'
import { Alert, Button, Form, Input, Segmented } from 'antd'
import { useRef, useState } from 'react'
import { errorMessage, signIn, verifyAccessToken } from './api'
import type { Session } from './api'
import { Brand } from './Brand'

interface Props {
  connectionError: string | null
  onSignIn: (session: Session) => void
}

export function SignIn({ connectionError, onSignIn }: Props) {
  const [mode, setMode] = useState<'account' | 'token'>('account')
  const [busy, setBusy] = useState(false)
  const pending = useRef(false)
  const [error, setError] = useState<string | null>(null)

  async function authenticate(run: () => Promise<Session>) {
    if (pending.current) return
    pending.current = true
    setBusy(true)
    setError(null)
    try {
      onSignIn(await run())
    } catch (issue) {
      setError(errorMessage(issue))
    } finally {
      pending.current = false
      setBusy(false)
    }
  }

  return (
    <main className="signin">
      <aside className="signin-brand">
        <Brand />
        <div className="signin-grid" aria-hidden="true" />
        <div className="signin-intro">
          <h1>校园管理工作台</h1>
          <p>管理校园组织资料，处理学生提交的赛事反馈。</p>
        </div>
      </aside>
      <section className="signin-content" aria-labelledby="signin-heading">
        <div className="signin-card">
          <span className="signin-symbol" aria-hidden="true"><SafetyOutlined /></span>
          <h2 id="signin-heading">管理员登录</h2>
          <Segmented<'account' | 'token'>
            block
            value={mode}
            disabled={busy}
            onChange={(value) => { setError(null); setMode(value) }}
            options={[{ label: '开发登录', value: 'account' }, { label: '访问令牌', value: 'token' }]}
          />
          {(error || connectionError) && <Alert className="signin-error" type="error" showIcon title={error || connectionError} />}
          {mode === 'account' ? (
            <Form<{ email: string; secret: string }>
              key="account"
              layout="vertical"
              size="large"
              disabled={busy}
              onFinish={({ email, secret }) => { void authenticate(() => signIn(email.trim(), secret)) }}
              requiredMark={false}
            >
              <Form.Item label="管理员邮箱" name="email" rules={[{ required: true, type: 'email', message: '请输入有效的管理员邮箱。' }]}>
                <Input autoComplete="username" inputMode="email" placeholder="请输入管理员邮箱" />
              </Form.Item>
              <Form.Item label="开发登录密钥" name="secret" rules={[{ required: true, message: '请输入后端配置的开发登录密钥。' }]}>
                <Input.Password autoComplete="current-password" placeholder="请输入开发登录密钥" />
              </Form.Item>
              <Button type="primary" htmlType="submit" block loading={busy}>登录管理端</Button>
            </Form>
          ) : (
            <Form<{ token: string }>
              key="token"
              layout="vertical"
              size="large"
              disabled={busy}
              onFinish={({ token }) => { void authenticate(() => verifyAccessToken(token.trim().replace(/^Bearer\s+/i, ''))) }}
              requiredMark={false}
            >
              <Form.Item label="管理员访问令牌" name="token" rules={[{ required: true, whitespace: true, message: '请输入管理员访问令牌。' }]}>
                <Input.Password autoComplete="off" placeholder="粘贴 access_token" />
              </Form.Item>
              <Button type="primary" htmlType="submit" block loading={busy}>使用令牌登录</Button>
            </Form>
          )}
        </div>
      </section>
    </main>
  )
}
