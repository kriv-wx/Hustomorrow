import {
  CheckCircleOutlined,
  DeleteOutlined,
  EditOutlined,
  FileTextOutlined,
  LinkOutlined,
  PlusOutlined,
  ReloadOutlined,
  SearchOutlined,
  TeamOutlined,
} from '@ant-design/icons'
import { Alert, Button, Empty, Input, Modal, Select, Spin, Table, message } from 'antd'
import type { TableColumnsType } from 'antd'
import { lazy, Suspense, useEffect, useRef, useState } from 'react'
import { ApiError, deleteClub, errorMessage, listClubs, loadOptions } from './api'
import type { Club, ClubStatus, Options } from './api'
const ClubEditor = lazy(() => import('./ClubEditor'))

const statusLabels: Record<ClubStatus, string> = {
  draft: '草稿',
  published: '已发布',
  hidden: '已隐藏',
}

type Filter = ClubStatus | 'all'
type EditorState = { club: Club | null }

export default function ClubWorkspace({ token }: { token: string }) {
  const [messageApi, messageHolder] = message.useMessage()
  const [clubs, setClubs] = useState<Club[]>([])
  const [options, setOptions] = useState<Options | null>(null)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [revision, setRevision] = useState(0)
  const [query, setQuery] = useState('')
  const [filter, setFilter] = useState<Filter>('all')
  const [editor, setEditor] = useState<EditorState | null>(null)
  const [deleteTarget, setDeleteTarget] = useState<Club | null>(null)
  const [deleting, setDeleting] = useState(false)
  const [deleteError, setDeleteError] = useState<string | null>(null)
  const pendingDelete = useRef(false)

  useEffect(() => {
    const request = new AbortController()
    Promise.all([listClubs(token, request.signal), loadOptions(request.signal)])
      .then(([items, available]) => {
        if (request.signal.aborted) return
        setClubs(items)
        setOptions(available)
      })
      .catch((error: unknown) => {
        if (!request.signal.aborted) setLoadError(errorMessage(error))
      })
      .finally(() => {
        if (!request.signal.aborted) setLoading(false)
      })
    return () => request.abort()
  }, [token, revision])

  function reload() {
    setLoadError(null)
    setLoading(true)
    setRevision((value) => value + 1)
  }

  function saved(record: Club, created: boolean) {
    setClubs((items) => [...items.filter((item) => item.id !== record.id), record]
      .sort((a, b) => a.sort_order - b.sort_order || a.id - b.id))
    setEditor(null)
    setQuery('')
    setFilter('all')
    void messageApi.success(created ? '社团草稿已保存' : '社团信息已更新')
    reload()
  }

  async function confirmDelete() {
    if (!deleteTarget || pendingDelete.current) return
    const id = deleteTarget.id
    pendingDelete.current = true
    setDeleting(true)
    setDeleteError(null)
    try {
      await deleteClub(token, id)
      void messageApi.success('社团已删除')
    } catch (error) {
      if (error instanceof ApiError && error.status === 404 && error.code === 'NOT_FOUND') {
        void messageApi.info('该社团已不存在，列表已刷新')
      } else {
        setDeleteError(errorMessage(error))
        return
      }
    } finally {
      pendingDelete.current = false
      setDeleting(false)
    }
    setClubs((items) => items.filter((club) => club.id !== id))
    setDeleteTarget(null)
    reload()
  }

  const counts = clubs.reduce((totals, club) => {
    totals[club.status] += 1
    return totals
  }, { draft: 0, published: 0, hidden: 0 })
  const keyword = query.trim().toLocaleLowerCase()
  const filtered = clubs.filter((club) =>
    (filter === 'all' || club.status === filter)
    && [club.name, club.slug, club.college].some((value) => value.toLocaleLowerCase().includes(keyword)),
  )

  const metrics = [
    { key: 'all', label: '全部社团', value: clubs.length, icon: <TeamOutlined />, tone: 'gold' },
    { key: 'draft', label: '草稿', value: counts.draft, icon: <FileTextOutlined />, tone: 'amber' },
    { key: 'published', label: '已发布', value: counts.published, icon: <CheckCircleOutlined />, tone: 'ochre' },
  ] as const

  const columns: TableColumnsType<Club> = [
    {
      title: '社团名称',
      dataIndex: 'name',
      width: '32%',
      render: (name: string, club) => (
        <div className="club-cell">
          <span className="club-initial" aria-hidden="true">{Array.from(name)[0] || '?'}</span>
          <div className="club-cell-copy">
            <strong>{name}</strong>
            <code>{club.slug}</code>
          </div>
        </div>
      ),
    },
    { title: '类别', dataIndex: 'category', width: '14%' },
    { title: '所属学院', dataIndex: 'college', width: '21%' },
    {
      title: '发布状态',
      dataIndex: 'status',
      width: '13%',
      render: (status: ClubStatus) => <span className={`status-pill status-${status}`}>{statusLabels[status] ?? status}</span>,
    },
    {
      title: '操作',
      key: 'actions',
      width: '20%',
      render: (_: unknown, club) => (
        <div className="table-actions">
          <Button type="link" size="small" icon={<EditOutlined />} onClick={() => setEditor({ club })} disabled={!options}>
            编辑
          </Button>
          <Button
            danger
            type="link"
            size="small"
            icon={<DeleteOutlined aria-hidden="true" />}
            aria-label={`删除${club.name}`}
            onClick={() => { setDeleteError(null); setDeleteTarget(club) }}
          >
            删除
          </Button>
          {club.official_url.startsWith('https://') && (
            <Button
              type="text"
              size="small"
              href={club.official_url}
              target="_blank"
              rel="noreferrer"
              aria-label={`打开${club.name}的官网`}
              title="打开官网"
              icon={<LinkOutlined />}
            />
          )}
        </div>
      ),
    },
  ]

  return (
    <>
      {messageHolder}
      <div className="page-heading">
        <div>
          <h1>社团管理</h1>
          <p>录入校园社团资料，管理草稿和发布状态。</p>
        </div>
        <Button type="primary" size="large" icon={<PlusOutlined />} disabled={!options} onClick={() => setEditor({ club: null })}>
          新建社团
        </Button>
      </div>

      {loadError && (
        <Alert
          className="workspace-error"
          showIcon
          type="error"
          title={loadError}
          action={<Button size="small" onClick={reload}>重新加载</Button>}
        />
      )}
      <section className="metric-grid" aria-label="按发布状态筛选">
        {metrics.map((metric) => (
          <button
            type="button"
            key={metric.key}
            className={`metric-card${filter === metric.key ? ' metric-selected' : ''}`}
            aria-pressed={filter === metric.key}
            onClick={() => setFilter(metric.key)}
          >
            <span className={`metric-icon metric-${metric.tone}`} aria-hidden="true">{metric.icon}</span>
            <span className="metric-copy">
              <span>{metric.label}</span>
              <strong>{options ? metric.value : '—'}</strong>
            </span>
          </button>
        ))}
      </section>

      <section className="club-panel" aria-labelledby="list-heading">
        <div className="club-panel-heading">
          <div className="list-title">
            <h2 id="list-heading">社团列表</h2>
            {options && <span className="list-count">{filtered.length} 条</span>}
          </div>
          <div className="list-tools">
            <Input
              aria-label="搜索社团"
              placeholder="搜索名称、标识或学院"
              prefix={<SearchOutlined />}
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              allowClear
            />
            <Select<Filter>
              aria-label="筛选发布状态"
              value={filter}
              onChange={setFilter}
              options={[
                { value: 'all', label: '全部状态' },
                { value: 'draft', label: '草稿' },
                { value: 'published', label: '已发布' },
                { value: 'hidden', label: '已隐藏' },
              ]}
            />
            <Button icon={<ReloadOutlined />} onClick={reload} loading={loading} aria-label="刷新列表" title="刷新列表" />
          </div>
        </div>
        <Table
          rowKey="id"
          columns={columns}
          dataSource={filtered}
          loading={loading}
          scroll={{ x: 770 }}
          pagination={{ pageSize: 10, hideOnSinglePage: true, showSizeChanger: false }}
          locale={{
            emptyText: loading ? '正在加载社团…' : loadError ? '暂时无法读取社团' : options && (
              <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={clubs.length ? '未找到符合条件的社团' : '还没有社团记录'} />
            ),
          }}
        />
      </section>
      {editor && options && (
        <Suspense fallback={<Spin fullscreen description="正在打开社团表单" />}>
          <ClubEditor
            key={editor.club?.id ?? 'create'}
            club={editor.club}
            options={options}
            token={token}
            onClose={() => setEditor(null)}
            onSaved={saved}
          />
        </Suspense>
      )}
      <Modal
        title="删除社团？"
        open={deleteTarget !== null}
        okText="确认删除"
        cancelText="取消"
        confirmLoading={deleting}
        okButtonProps={{ danger: true }}
        cancelButtonProps={{ disabled: deleting }}
        closable={!deleting}
        keyboard={!deleting}
        mask={{ closable: false }}
        onOk={() => { void confirmDelete() }}
        onCancel={() => { if (!pendingDelete.current) setDeleteTarget(null) }}
      >
        <p>确认删除「{deleteTarget?.name}」？这会永久移除该条记录。</p>
        {deleteError && <Alert className="delete-error" type="error" showIcon title={deleteError} />}
      </Modal>
    </>
  )
}
