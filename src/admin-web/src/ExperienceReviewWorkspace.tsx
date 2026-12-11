import { CheckOutlined, CloseOutlined, ReloadOutlined } from '@ant-design/icons'
import { Alert, Button, Empty, Input, Modal, Select, Space, Table, message } from 'antd'
import type { TableColumnsType } from 'antd'
import { useEffect, useState } from 'react'
import { errorMessage, listAdminExperiences, reviewExperience } from './api'
import type { ExperiencePost, ExperienceStatus } from './api'

const statusLabels: Record<ExperienceStatus, string> = {
  draft: '草稿',
  pending: '待审核',
  published: '已发布',
  rejected: '未通过',
}

const dateTime = new Intl.DateTimeFormat('zh-CN', {
  timeZone: 'Asia/Shanghai', dateStyle: 'medium', timeStyle: 'short',
})

export default function ExperienceReviewWorkspace({ token }: { token: string }) {
  const [messageApi, holder] = message.useMessage()
  const [status, setStatus] = useState<ExperienceStatus>('pending')
  const [items, setItems] = useState<ExperiencePost[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [revision, setRevision] = useState(0)
  const [selected, setSelected] = useState<ExperiencePost | null>(null)
  const [note, setNote] = useState('')
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    const request = new AbortController()
    setLoading(true)
    setError(null)
    listAdminExperiences(token, status, request.signal)
      .then((page) => { if (!request.signal.aborted) setItems(page.items) })
      .catch((issue: unknown) => { if (!request.signal.aborted) setError(errorMessage(issue)) })
      .finally(() => { if (!request.signal.aborted) setLoading(false) })
    return () => request.abort()
  }, [revision, status, token])

  async function review(next: 'published' | 'rejected') {
    if (!selected || saving) return
    setSaving(true)
    try {
      await reviewExperience(token, selected.id, next, note)
      void messageApi.success(next === 'published' ? '经验已通过审核' : '经验已退回')
      setSelected(null)
      setNote('')
      setRevision((value) => value + 1)
    } catch (issue) {
      void messageApi.error(errorMessage(issue))
    } finally {
      setSaving(false)
    }
  }

  const columns: TableColumnsType<ExperiencePost> = [
    {
      title: '经验标题',
      key: 'title',
      render: (_, item) => (
        <div className="community-title-cell">
          <strong>{item.title}</strong>
          <span>{item.content}</span>
        </div>
      ),
    },
    {
      title: '作者',
      key: 'author',
      width: 150,
      render: (_, item) => item.author.nickname || `用户 #${item.author.id}`,
    },
    {
      title: '状态',
      dataIndex: 'status',
      width: 100,
      render: (value: ExperienceStatus) => (
        <span className={`status-pill status-${value === 'pending' ? 'open' : value}`}>
          {statusLabels[value]}
        </span>
      ),
    },
    {
      title: '点赞',
      dataIndex: 'like_count',
      width: 75,
    },
    {
      title: '提交时间',
      key: 'created',
      width: 170,
      render: (_, item) => dateTime.format(new Date(item.created_at)),
    },
    {
      title: '操作',
      key: 'action',
      width: 95,
      render: (_, item) => <Button type="link" onClick={() => { setSelected(item); setNote(item.review_note || '') }}>查看审核</Button>,
    },
  ]

  return (
    <>
      {holder}
      <div className="page-heading">
        <div>
          <h1>经验审核</h1>
          <p>审核学生投稿的参赛经验。只有通过审核的内容才会出现在 App 中。</p>
        </div>
        <Button icon={<ReloadOutlined />} onClick={() => setRevision((value) => value + 1)} loading={loading}>刷新</Button>
      </div>
      {error && <Alert className="workspace-error" type="error" showIcon title={error} />}
      <section className="club-panel">
        <div className="club-panel-heading">
          <div className="list-title">
            <h2>经验内容</h2>
            <span className="list-count">{items.length} 条</span>
          </div>
          <div className="list-tools">
            <Select<ExperienceStatus>
              value={status}
              onChange={setStatus}
              options={Object.entries(statusLabels).map(([value, label]) => ({ value: value as ExperienceStatus, label }))}
            />
          </div>
        </div>
        <Table
          rowKey="id"
          columns={columns}
          dataSource={items}
          loading={loading}
          scroll={{ x: 900 }}
          pagination={{ pageSize: 12, hideOnSinglePage: true }}
          locale={{ emptyText: <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="当前状态下没有经验内容" /> }}
        />
      </section>
      <Modal
        open={selected !== null}
        title={selected?.title}
        width={720}
        onCancel={() => { if (!saving) setSelected(null) }}
        footer={selected?.status === 'pending' ? (
          <Space>
            <Button danger icon={<CloseOutlined />} loading={saving} onClick={() => { void review('rejected') }}>退回修改</Button>
            <Button type="primary" icon={<CheckOutlined />} loading={saving} onClick={() => { void review('published') }}>通过发布</Button>
          </Space>
        ) : <Button onClick={() => setSelected(null)}>关闭</Button>}
      >
        {selected && (
          <>
            <p className="muted">{selected.author.nickname || `用户 #${selected.author.id}`} · {dateTime.format(new Date(selected.created_at))}</p>
            <div className="feedback-detail-text" style={{ margin: '18px 0' }}>{selected.content}</div>
            <Input.TextArea
              value={note}
              onChange={(event) => setNote(event.target.value)}
              rows={3}
              maxLength={500}
              placeholder="审核意见（退回时建议填写）"
              disabled={saving || selected.status !== 'pending'}
            />
          </>
        )}
      </Modal>
    </>
  )
}
