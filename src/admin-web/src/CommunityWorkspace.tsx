import {
  DeleteOutlined,
  FileTextOutlined,
  ReloadOutlined,
  SearchOutlined,
  TeamOutlined,
} from '@ant-design/icons'
import {
  Alert,
  Button,
  Descriptions,
  Drawer,
  Empty,
  Input,
  Modal,
  Segmented,
  Select,
  Space,
  Table,
  Tag,
  message,
} from 'antd'
import type { TableColumnsType } from 'antd'
import { useDeferredValue, useEffect, useRef, useState } from 'react'
import {
  ApiError,
  deleteAdminResume,
  deleteAdminTeam,
  errorMessage,
  listAdminResumes,
  listAdminTeams,
} from './api'
import type {
  CommunityPage,
  CommunityUser,
  PlayerResume,
  PlayerResumeStatus,
  TeamRecruitment,
  TeamRecruitmentStatus,
} from './api'

const pageSize = 20
const dateTime = new Intl.DateTimeFormat('zh-CN', {
  timeZone: 'Asia/Shanghai',
  dateStyle: 'medium',
  timeStyle: 'short',
})

type Kind = 'teams' | 'resumes'
type CommunityItem = TeamRecruitment | PlayerResume
type TeamStatusFilter = TeamRecruitmentStatus | 'all'
type ResumeStatusFilter = PlayerResumeStatus | 'all'

const contactLabels = { qq: 'QQ', wechat: '微信', other: '其他' } as const
const teamStatusLabels: Record<TeamRecruitmentStatus, string> = {
  draft: '草稿',
  open: '招募中',
  full: '已招满',
  closed: '已关闭',
}
const resumeStatusLabels: Record<PlayerResumeStatus, string> = {
  draft: '草稿',
  open: '开放中',
  closed: '已关闭',
}

function isTeam(item: CommunityItem): item is TeamRecruitment {
  return 'team_name' in item
}

function ownerName(owner: CommunityUser) {
  return owner.nickname || `用户 #${owner.id}`
}

function formatDate(value: string) {
  return dateTime.format(new Date(value))
}

function statusView(item: CommunityItem) {
  if (isTeam(item)) {
    const expired = item.is_expired && item.status === 'open'
    return {
      label: expired ? '已截止' : teamStatusLabels[item.status],
      className: expired ? 'status-closed' : `status-${item.status}`,
    }
  }
  return {
    label: resumeStatusLabels[item.status],
    className: `status-${item.status}`,
  }
}

function DetailText({ children }: { children: string | null | undefined }) {
  return <div className="community-detail-text">{children || '未填写'}</div>
}

function CommunityDetail({
  item,
  onClose,
  onDelete,
}: {
  item: CommunityItem
  onClose: () => void
  onDelete: () => void
}) {
  const status = statusView(item)
  const commonItems = [
    {
      key: 'competition',
      label: '关联赛事',
      children: `${item.competition_title} · ${item.competition_category}`,
    },
    {
      key: 'owner',
      label: isTeam(item) ? '发布队伍' : '发布者',
      children: [
        ownerName(item.owner),
        item.owner.college,
        item.owner.student_id && `学号 ${item.owner.student_id}`,
      ].filter(Boolean).join(' · '),
    },
    {
      key: 'contact',
      label: '联系方式',
      children: `${contactLabels[item.contact_type]}：${item.contact_value}`,
    },
    {
      key: 'status',
      label: '当前状态',
      children: <span className={`status-pill ${status.className}`}>{status.label}</span>,
    },
    {
      key: 'created',
      label: '发布时间',
      children: formatDate(item.created_at),
    },
    {
      key: 'updated',
      label: '最后更新',
      children: formatDate(item.updated_at),
    },
  ]

  return (
    <Drawer
      open
      title={isTeam(item) ? `组队详情 · ${item.team_name}` : `简历详情 #${item.id}`}
      size="min(100vw, 680px)"
      onClose={onClose}
      footer={(
        <Space className="editor-actions">
          <Button onClick={onClose}>关闭</Button>
          <Button danger icon={<DeleteOutlined />} onClick={onDelete}>删除</Button>
        </Space>
      )}
    >
      <Descriptions className="community-details" column={1} items={commonItems} />
      {isTeam(item) ? (
        <>
          <section className="community-detail-section">
            <h3>队伍介绍</h3>
            <DetailText>{item.self_intro}</DetailText>
          </section>
          <section className="community-detail-section">
            <h3>招募进度</h3>
            <div className="community-progress-summary">
              <strong>{item.occupied_count} / {item.team_size}</strong>
              <span>已有 {item.existing_members} 人，待审 {item.pending_count} 份申请</span>
            </div>
            <div className="community-role-list">
              {item.roles.map((role) => (
                <div className="community-role-row" key={role.key}>
                  <span>{role.name}</span>
                  <div className="community-role-track" aria-label={`${role.name}已招募 ${role.accepted_count} 人，共需 ${role.required_count} 人`}>
                    <div
                      className="community-role-fill"
                      style={{ width: `${Math.min(100, (role.accepted_count / role.required_count) * 100)}%` }}
                    />
                  </div>
                  <strong>{role.accepted_count} / {role.required_count}</strong>
                </div>
              ))}
            </div>
          </section>
          <Descriptions
            className="community-details community-secondary-details"
            column={1}
            items={[
              { key: 'deadline', label: '招募截止', children: formatDate(item.recruitment_deadline) },
              { key: 'commitment', label: '每周投入', children: item.commitment_hours ? `${item.commitment_hours} 小时` : '未确定' },
              { key: 'collaboration', label: '协作方式', children: item.collaboration_mode || '未确定' },
            ]}
          />
        </>
      ) : (
        <>
          <section className="community-detail-section">
            <h3>个人信息与经历</h3>
            <DetailText>{item.personal_info}</DetailText>
          </section>
          <section className="community-detail-section">
            <h3>自我介绍</h3>
            <DetailText>{item.self_intro}</DetailText>
          </section>
          <Descriptions
            className="community-details community-secondary-details"
            column={1}
            items={[
              { key: 'time', label: '可投入时间', children: item.available_time },
              {
                key: 'skills',
                label: '技能',
                children: item.skills.length
                  ? <Space size={[6, 6]} wrap>{item.skills.map((skill) => <Tag key={skill}>{skill}</Tag>)}</Space>
                  : '未填写',
              },
            ]}
          />
        </>
      )}
    </Drawer>
  )
}

export default function CommunityWorkspace({ token }: { token: string }) {
  const [messageApi, messageHolder] = message.useMessage()
  const [kind, setKind] = useState<Kind>('teams')
  const [page, setPage] = useState(1)
  const [query, setQuery] = useState('')
  const deferredQuery = useDeferredValue(query)
  const [teamStatus, setTeamStatus] = useState<TeamStatusFilter>('all')
  const [resumeStatus, setResumeStatus] = useState<ResumeStatusFilter>('all')
  const [teamResult, setTeamResult] = useState<CommunityPage<TeamRecruitment> | null>(null)
  const [resumeResult, setResumeResult] = useState<CommunityPage<PlayerResume> | null>(null)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [revision, setRevision] = useState(0)
  const [selected, setSelected] = useState<CommunityItem | null>(null)
  const [deleteTarget, setDeleteTarget] = useState<CommunityItem | null>(null)
  const [deleting, setDeleting] = useState(false)
  const [deleteError, setDeleteError] = useState<string | null>(null)
  const pendingDelete = useRef(false)

  useEffect(() => {
    const request = new AbortController()
    setLoading(true)
    setLoadError(null)
    const status = kind === 'teams'
      ? (teamStatus === 'all' ? undefined : teamStatus)
      : (resumeStatus === 'all' ? undefined : resumeStatus)
    const load = kind === 'teams'
      ? listAdminTeams(token, page, pageSize, deferredQuery, status as TeamRecruitmentStatus | undefined, request.signal)
      : listAdminResumes(token, page, pageSize, deferredQuery, status as PlayerResumeStatus | undefined, request.signal)
    load
      .then((data) => {
        if (request.signal.aborted) return
        const lastPage = Math.max(1, Math.ceil(data.total / pageSize))
        if (page > lastPage) {
          setPage(lastPage)
          return
        }
        if (kind === 'teams') setTeamResult(data as CommunityPage<TeamRecruitment>)
        else setResumeResult(data as CommunityPage<PlayerResume>)
      })
      .catch((error: unknown) => {
        if (!request.signal.aborted) setLoadError(errorMessage(error))
      })
      .finally(() => {
        if (!request.signal.aborted) setLoading(false)
      })
    return () => request.abort()
  }, [deferredQuery, kind, page, resumeStatus, revision, teamStatus, token])

  function changeKind(next: Kind) {
    setKind(next)
    setPage(1)
    setQuery('')
    setSelected(null)
  }

  function reload() {
    setRevision((value) => value + 1)
  }

  async function confirmDelete() {
    if (!deleteTarget || pendingDelete.current) return
    const target = deleteTarget
    pendingDelete.current = true
    setDeleting(true)
    setDeleteError(null)
    try {
      if (isTeam(target)) await deleteAdminTeam(token, target.id)
      else await deleteAdminResume(token, target.id)
      void messageApi.success(isTeam(target) ? '组队信息已删除' : '个人简历已删除')
    } catch (error) {
      if (error instanceof ApiError && error.status === 404) {
        void messageApi.info('该记录已不存在，列表将刷新')
      } else {
        setDeleteError(errorMessage(error))
        return
      }
    } finally {
      pendingDelete.current = false
      setDeleting(false)
    }
    setDeleteTarget(null)
    setSelected(null)
    reload()
  }

  const actions = (item: CommunityItem) => (
    <div className="table-actions">
      <Button type="link" size="small" onClick={() => setSelected(item)}>查看</Button>
      <Button
        danger
        type="link"
        size="small"
        icon={<DeleteOutlined aria-hidden="true" />}
        onClick={() => {
          setDeleteError(null)
          setDeleteTarget(item)
        }}
      >
        删除
      </Button>
    </div>
  )

  const teamColumns: TableColumnsType<TeamRecruitment> = [
    {
      title: '队伍与赛事',
      key: 'team',
      width: 280,
      render: (_, item) => (
        <div className="community-title-cell">
          <strong>{item.team_name}</strong>
          <span>{item.competition_title}</span>
        </div>
      ),
    },
    {
      title: '发起人',
      key: 'owner',
      width: 145,
      render: (_, item) => ownerName(item.owner),
    },
    {
      title: '进度',
      key: 'progress',
      width: 105,
      render: (_, item) => <strong>{item.occupied_count} / {item.team_size}</strong>,
    },
    {
      title: '截止时间',
      key: 'deadline',
      width: 165,
      render: (_, item) => formatDate(item.recruitment_deadline),
    },
    {
      title: '状态',
      key: 'status',
      width: 95,
      render: (_, item) => {
        const status = statusView(item)
        return <span className={`status-pill ${status.className}`}>{status.label}</span>
      },
    },
    {
      title: '操作',
      key: 'actions',
      width: 120,
      render: (_, item) => actions(item),
    },
  ]

  const resumeColumns: TableColumnsType<PlayerResume> = [
    {
      title: '发布者',
      key: 'owner',
      width: 170,
      render: (_, item) => (
        <div className="community-title-cell">
          <strong>{ownerName(item.owner)}</strong>
          <span>{item.owner.college || item.personal_info}</span>
        </div>
      ),
    },
    {
      title: '意向赛事',
      dataIndex: 'competition_title',
      width: 230,
    },
    {
      title: '联系方式',
      key: 'contact',
      width: 165,
      render: (_, item) => `${contactLabels[item.contact_type]}：${item.contact_value}`,
    },
    {
      title: '可投入时间',
      dataIndex: 'available_time',
      width: 165,
    },
    {
      title: '状态',
      key: 'status',
      width: 95,
      render: (_, item) => {
        const status = statusView(item)
        return <span className={`status-pill ${status.className}`}>{status.label}</span>
      },
    },
    {
      title: '操作',
      key: 'actions',
      width: 120,
      render: (_, item) => actions(item),
    },
  ]

  const result = kind === 'teams' ? teamResult : resumeResult
  const currentStatus = kind === 'teams' ? teamStatus : resumeStatus
  const deleteName = deleteTarget
    ? isTeam(deleteTarget) ? deleteTarget.team_name : `${ownerName(deleteTarget.owner)}的简历`
    : ''

  return (
    <>
      {messageHolder}
      <div className="page-heading">
        <div>
          <h1>组队与简历</h1>
          <p>查看学生发布的全部组队信息和个人简历，并处理不适宜内容。</p>
        </div>
        <div className="list-tools">
          <Segmented
            className="community-segmented"
            value={kind}
            onChange={(value) => changeKind(value as Kind)}
            options={[
              { value: 'teams', label: <span><TeamOutlined /> 全部组队</span> },
              { value: 'resumes', label: <span><FileTextOutlined /> 全部简历</span> },
            ]}
          />
          <Button icon={<ReloadOutlined />} onClick={reload} loading={loading}>
            刷新
          </Button>
        </div>
      </div>

      {loadError && (
        <Alert
          className="workspace-error"
          type="error"
          showIcon
          title={loadError}
          action={<Button size="small" onClick={reload}>重新加载</Button>}
        />
      )}

      <section className="club-panel" aria-labelledby="community-list-heading">
        <div className="club-panel-heading">
          <div className="list-title">
            <h2 id="community-list-heading">{kind === 'teams' ? '全部组队' : '全部简历'}</h2>
            {!loading && result && <span className="list-count">{result.total} 条</span>}
          </div>
          <div className="list-tools">
            <Input
              aria-label={kind === 'teams' ? '搜索组队' : '搜索简历'}
              placeholder={kind === 'teams' ? '搜索队伍、赛事、发起人或联系方式' : '搜索发布者、赛事、简介或联系方式'}
              prefix={<SearchOutlined />}
              value={query}
              onChange={(event) => {
                setQuery(event.target.value)
                setPage(1)
              }}
              allowClear
            />
            <Select
              aria-label="筛选状态"
              value={currentStatus}
              onChange={(value) => {
                if (kind === 'teams') setTeamStatus(value as TeamStatusFilter)
                else setResumeStatus(value as ResumeStatusFilter)
                setPage(1)
              }}
              options={kind === 'teams' ? [
                { value: 'all', label: '全部状态' },
                { value: 'draft', label: '草稿' },
                { value: 'open', label: '招募中' },
                { value: 'full', label: '已招满' },
                { value: 'closed', label: '已关闭' },
              ] : [
                { value: 'all', label: '全部状态' },
                { value: 'draft', label: '草稿' },
                { value: 'open', label: '开放中' },
                { value: 'closed', label: '已关闭' },
              ]}
            />
          </div>
        </div>
        {kind === 'teams' ? (
          <Table
            rowKey="id"
            columns={teamColumns}
            dataSource={teamResult?.items ?? []}
            loading={loading}
            scroll={{ x: 910 }}
            pagination={{
              current: page,
              pageSize,
              total: teamResult?.total ?? 0,
              hideOnSinglePage: true,
              showSizeChanger: false,
              disabled: loading,
              onChange: setPage,
            }}
            locale={{
              emptyText: loading ? '正在加载组队信息…' : (
                <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={teamResult?.total ? '没有符合条件的组队' : '还没有组队信息'} />
              ),
            }}
          />
        ) : (
          <Table
            rowKey="id"
            columns={resumeColumns}
            dataSource={resumeResult?.items ?? []}
            loading={loading}
            scroll={{ x: 945 }}
            pagination={{
              current: page,
              pageSize,
              total: resumeResult?.total ?? 0,
              hideOnSinglePage: true,
              showSizeChanger: false,
              disabled: loading,
              onChange: setPage,
            }}
            locale={{
              emptyText: loading ? '正在加载个人简历…' : (
                <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={resumeResult?.total ? '没有符合条件的简历' : '还没有个人简历'} />
              ),
            }}
          />
        )}
      </section>

      {selected && (
        <CommunityDetail
          item={selected}
          onClose={() => setSelected(null)}
          onDelete={() => {
            setDeleteError(null)
            setDeleteTarget(selected)
            setSelected(null)
          }}
        />
      )}

      <Modal
        title={deleteTarget && isTeam(deleteTarget) ? '删除组队信息？' : '删除个人简历？'}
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
        <p>确认删除「{deleteName}」？这会永久移除该记录，相关申请或邀请也会一并删除。</p>
        {deleteError && <Alert className="delete-error" type="error" showIcon title={deleteError} />}
      </Modal>
    </>
  )
}
