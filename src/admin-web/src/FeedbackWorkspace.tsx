import { EditOutlined, LinkOutlined, ReloadOutlined } from '@ant-design/icons'
import { Alert, Button, Descriptions, Drawer, Empty, Form, Input, Select, Space, Table, message } from 'antd'
import type { TableColumnsType } from 'antd'
import { useEffect, useRef, useState } from 'react'
import { ApiError, errorMessage, getAdminCompetition, listFeedback, loadOptions, updateFeedback } from './api'
import type { AdminCompetition, Feedback, FeedbackPage, FeedbackStatus, FeedbackUpdate, Options } from './api'
import { CompetitionCorrection } from './CompetitionCorrection'
import { competitionPatch, correctionValues } from './competitionForm'
import type { CorrectionValues } from './competitionForm'

const pageSize = 20
const statusLabels: Record<FeedbackStatus, string> = {
  open: '待处理',
  in_review: '处理中',
  resolved: '已解决',
  closed: '已关闭',
}
const statusTransitions: Record<FeedbackStatus, FeedbackStatus[]> = {
  open: ['in_review', 'resolved', 'closed'],
  in_review: ['open', 'resolved', 'closed'],
  resolved: ['closed'],
  closed: [],
}
const statusOptions = Object.entries(statusLabels).map(([value, label]) => ({ value, label }))
const dateTime = new Intl.DateTimeFormat('zh-CN', {
  timeZone: 'Asia/Shanghai', dateStyle: 'medium', timeStyle: 'short',
})

type StatusFilter = FeedbackStatus | 'all'
type FeedbackForm = { status: FeedbackStatus; resolution: string; competition?: CorrectionValues }

function eventTitle(item: Feedback) {
  return item.competition?.title ?? `赛事 #${item.competition_id}`
}

function reporterName(item: Feedback) {
  return item.reporter?.nickname || `用户 #${item.user_id}`
}

function FeedbackEditor({ item, reason, token, onClose, onSaved, onConflict }: {
  item: Feedback
  reason: string
  token: string
  onClose: () => void
  onSaved: () => void
  onConflict: () => void
}) {
  const [form] = Form.useForm<FeedbackForm>()
  const [saving, setSaving] = useState(false)
  const pending = useRef(false)
  const [saveError, setSaveError] = useState<string | null>(null)
  const [stale, setStale] = useState(false)
  const [correcting, setCorrecting] = useState(false)
  const [competition, setCompetition] = useState<AdminCompetition | null>(null)
  const [competitionError, setCompetitionError] = useState<string | null>(null)
  const [competitionRevision, setCompetitionRevision] = useState(0)
  const sourceUrl = item.competition?.source_url
  const savedResolution = item.resolution ?? ''

  useEffect(() => {
    if (!correcting) return
    const request = new AbortController()
    getAdminCompetition(token, item.competition_id, request.signal)
      .then((event) => {
        if (request.signal.aborted) return
        form.setFieldsValue({ competition: correctionValues(event) })
        setCompetition(event)
      })
      .catch((error: unknown) => {
        if (!request.signal.aborted) setCompetitionError(errorMessage(error))
      })
    return () => request.abort()
  }, [competitionRevision, correcting, form, item.competition_id, token])

  async function save(values: FeedbackForm) {
    if (pending.current || stale || (correcting && !competition)) return
    const changes: FeedbackUpdate = { expected_updated_at: item.updated_at }
    if (values.status !== item.status) changes.status = values.status
    if (values.resolution !== savedResolution) changes.resolution = values.resolution.trim()
    if (correcting && competition && values.competition) {
      const patch = competitionPatch(competition, values.competition)
      if (patch) changes.competition_patch = patch
    }
    if (Object.keys(changes).length === 1) {
      onClose()
      return
    }

    pending.current = true
    setSaving(true)
    setSaveError(null)
    try {
      await updateFeedback(token, item.id, changes)
      onSaved()
    } catch (error) {
      if (error instanceof ApiError && (error.status === 409 || error.status === 404)) {
        setStale(true)
        onConflict()
        setSaveError(error.code === 'COMPETITION_CHANGED'
          ? '赛事已有更新。本次修改尚未保存，请重新打开详情并核对最新赛事信息。'
          : '这条反馈已发生变化，请关闭详情并从列表重新打开。')
      } else {
        setSaveError(errorMessage(error))
      }
    } finally {
      pending.current = false
      setSaving(false)
    }
  }

  return (
    <Drawer
      open
      title={`反馈详情 #${item.id}`}
      size="min(100vw, 640px)"
      onClose={() => { if (!pending.current) onClose() }}
      closable={!saving}
      mask={{ closable: !saving }}
      keyboard={!saving}
      footer={(
        <Space className="editor-actions">
          <Button onClick={onClose} disabled={saving}>关闭</Button>
          <Button type="primary" onClick={() => form.submit()} loading={saving} disabled={stale || (correcting && !competition)}>
            {correcting ? '保存修正与处理' : '保存处理'}
          </Button>
        </Space>
      )}
    >
      <Descriptions className="feedback-details" column={1} items={[
        { key: 'event', label: '关联赛事', children: eventTitle(item) },
        { key: 'reporter', label: '提交人', children: reporterName(item) },
        { key: 'date', label: '提交时间', children: dateTime.format(new Date(item.created_at)) },
        { key: 'updated', label: '最后更新', children: dateTime.format(new Date(item.updated_at)) },
        { key: 'reason', label: '反馈类型', children: reason },
        { key: 'detail', label: '反馈说明', children: <div className="feedback-detail-text">{item.detail || '未填写'}</div> },
        ...(sourceUrl && /^https?:\/\//i.test(sourceUrl) ? [{
          key: 'source', label: '赛事来源', children: <a href={sourceUrl} target="_blank" rel="noreferrer"><LinkOutlined /> 查看原文</a>,
        }] : []),
      ]} />
      {saveError && <Alert className="editor-error" type="error" showIcon title={saveError} />}
      <Form<FeedbackForm>
        form={form}
        layout="vertical"
        initialValues={{ status: item.status, resolution: savedResolution }}
        onFinish={(values) => { void save(values) }}
        disabled={saving || stale}
      >
        <section className="feedback-correction" aria-labelledby="feedback-correction-heading">
          <div className="feedback-correction-heading">
            <h3 id="feedback-correction-heading">赛事资料</h3>
            {item.competition && (
              <Button icon={correcting ? undefined : <EditOutlined />} onClick={() => {
                setCompetition(null)
                setCompetitionError(null)
                setCorrecting(!correcting)
              }}>
                {correcting ? '取消修正' : '修正赛事信息'}
              </Button>
            )}
          </div>
          {correcting && competition && <CompetitionCorrection event={competition} form={form} />}
          {correcting && !competition && (competitionError ? (
            <Alert type="error" showIcon title={competitionError} action={<Button size="small" onClick={() => {
              setCompetitionError(null)
              setCompetitionRevision((value) => value + 1)
            }}>重试</Button>} />
          ) : <p role="status">正在读取赛事资料…</p>)}
        </section>
        <Form.Item label="处理状态" name="status">
          <Select options={[item.status, ...statusTransitions[item.status]].map((value) => ({ value, label: statusLabels[value] }))} />
        </Form.Item>
        <Form.Item label="处理备注" name="resolution" rules={[{ max: 1000, message: '处理备注最多 1000 字。' }]}>
          <Input.TextArea showCount maxLength={1000} rows={4} placeholder="记录核查情况或处理结果（选填）" />
        </Form.Item>
      </Form>
    </Drawer>
  )
}

export default function FeedbackWorkspace({ token }: { token: string }) {
  const [messageApi, messageHolder] = message.useMessage()
  const [filter, setFilter] = useState<StatusFilter>('all')
  const [page, setPage] = useState(1)
  const [revision, setRevision] = useState(0)
  const [result, setResult] = useState<FeedbackPage | null>(null)
  const [reasonOptions, setReasonOptions] = useState<Options['feedback_reasons']>([])
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [selected, setSelected] = useState<Feedback | null>(null)

  useEffect(() => {
    const request = new AbortController()
    loadOptions(request.signal)
      .then((options) => { if (!request.signal.aborted) setReasonOptions(options.feedback_reasons) })
      .catch(() => { /* The feedback list can still display the reason code. */ })
    return () => request.abort()
  }, [revision])

  useEffect(() => {
    const request = new AbortController()
    listFeedback(token, page, pageSize, filter === 'all' ? undefined : filter, request.signal)
      .then((data) => {
        if (request.signal.aborted) return
        const lastPage = Math.max(1, Math.ceil(data.total / pageSize))
        if (page > lastPage) {
          setPage(lastPage)
          return
        }
        setResult(data)
        setLoading(false)
      })
      .catch((error: unknown) => {
        if (request.signal.aborted) return
        setLoadError(errorMessage(error))
        setResult(null)
        setLoading(false)
      })
    return () => request.abort()
  }, [token, page, filter, revision])

  function startLoading() {
    setLoadError(null)
    setLoading(true)
  }

  function reload() {
    startLoading()
    setRevision((value) => value + 1)
  }

  function reasonLabel(code: string) {
    return reasonOptions.find((option) => option.code === code)?.label ?? code
  }

  const columns: TableColumnsType<Feedback> = [
    { title: '关联赛事', key: 'event', width: 255, render: (_, item) => <strong className="feedback-event">{eventTitle(item)}</strong> },
    { title: '反馈类型', dataIndex: 'reason', width: 124, render: reasonLabel },
    { title: '提交人', key: 'reporter', width: 125, render: (_, item) => reporterName(item) },
    { title: '提交时间', key: 'date', width: 160, render: (_, item) => dateTime.format(new Date(item.created_at)) },
    {
      title: '状态', dataIndex: 'status', width: 98,
      render: (status: FeedbackStatus) => <span className={`status-pill status-${status}`}>{statusLabels[status]}</span>,
    },
    {
      title: '操作', key: 'actions', width: 92,
      render: (_, item) => <Button type="link" size="small" disabled={loading} onClick={() => setSelected(item)}>查看详情</Button>,
    },
  ]

  return (
    <>
      {messageHolder}
      <div className="page-heading">
        <div>
          <h1>反馈管理</h1>
          <p>查看学生从 App 提交的赛事反馈，记录核查与处理结果。</p>
        </div>
      </div>
      {loadError && <Alert className="workspace-error" showIcon type="error" title={loadError} />}
      <section className="club-panel" aria-labelledby="feedback-list-heading">
        <div className="club-panel-heading">
          <div className="list-title">
            <h2 id="feedback-list-heading">赛事反馈</h2>
            {!loading && result && <span className="list-count">{result.total} 条</span>}
          </div>
          <div className="list-tools">
            <Select<StatusFilter>
              aria-label="筛选反馈状态"
              value={filter}
              onChange={(value) => {
                startLoading()
                setFilter(value)
                setPage(1)
              }}
              options={[{ value: 'all', label: '全部状态' }, ...statusOptions]}
            />
            <Button icon={<ReloadOutlined />} onClick={reload} loading={loading}>刷新</Button>
          </div>
        </div>
        <Table
          rowKey="id"
          columns={columns}
          dataSource={result?.items ?? []}
          loading={loading}
          scroll={{ x: 854 }}
          pagination={{
            current: page,
            pageSize,
            total: result?.total ?? 0,
            hideOnSinglePage: true,
            showSizeChanger: false,
            disabled: loading,
            onChange: (value) => {
              startLoading()
              setPage(value)
            },
          }}
          locale={{ emptyText: loading ? '正在加载反馈…' : loadError ? '暂时无法读取反馈' : (
            <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={filter === 'all' ? '还没有收到赛事反馈' : '这个状态下没有反馈'} />
          ) }}
        />
      </section>
      {selected && (
        <FeedbackEditor
          key={selected.id}
          token={token}
          item={selected}
          reason={reasonLabel(selected.reason)}
          onClose={() => setSelected(null)}
          onSaved={() => {
            setSelected(null)
            void messageApi.success('反馈处理已保存')
            reload()
          }}
          onConflict={reload}
        />
      )}
    </>
  )
}
