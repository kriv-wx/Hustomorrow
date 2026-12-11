import { DeleteOutlined, EditOutlined, PlusOutlined, ReloadOutlined } from '@ant-design/icons'
import { Alert, Button, Form, Input, Modal, Switch, Table, message } from 'antd'
import type { TableColumnsType } from 'antd'
import { useEffect, useState } from 'react'
import {
  createAnnouncement,
  deleteAnnouncement,
  errorMessage,
  listAdminAnnouncements,
  updateAnnouncement,
} from './api'
import type { Announcement } from './api'

type FormValues = Pick<Announcement, 'title' | 'content' | 'published'>

export default function AnnouncementWorkspace({ token }: { token: string }) {
  const [items, setItems] = useState<Announcement[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [revision, setRevision] = useState(0)
  const [editor, setEditor] = useState<Announcement | 'create' | null>(null)
  const [saving, setSaving] = useState(false)
  const [deleteTarget, setDeleteTarget] = useState<Announcement | null>(null)
  const [form] = Form.useForm<FormValues>()
  const [messageApi, holder] = message.useMessage()

  useEffect(() => {
    const request = new AbortController()
    setLoading(true)
    setError(null)
    listAdminAnnouncements(token, request.signal)
      .then((rows) => { if (!request.signal.aborted) setItems(rows) })
      .catch((issue: unknown) => { if (!request.signal.aborted) setError(errorMessage(issue)) })
      .finally(() => { if (!request.signal.aborted) setLoading(false) })
    return () => request.abort()
  }, [revision, token])

  function openEditor(value: Announcement | 'create') {
    setEditor(value)
    if (value === 'create') form.setFieldsValue({ title: '', content: '', published: true })
    else form.setFieldsValue({ title: value.title, content: value.content, published: value.published })
  }

  async function save() {
    const values = await form.validateFields()
    setSaving(true)
    try {
      if (editor === 'create') await createAnnouncement(token, values)
      else if (editor) await updateAnnouncement(token, editor.id, values)
      void messageApi.success('公告已保存')
      setEditor(null)
      setRevision((value) => value + 1)
    } catch (issue) {
      void messageApi.error(errorMessage(issue))
    } finally {
      setSaving(false)
    }
  }

  async function remove() {
    if (!deleteTarget) return
    try {
      await deleteAnnouncement(token, deleteTarget.id)
      void messageApi.success('公告已删除')
      setDeleteTarget(null)
      setRevision((value) => value + 1)
    } catch (issue) {
      void messageApi.error(errorMessage(issue))
    }
  }

  const columns: TableColumnsType<Announcement> = [
    { title: '公告标题', dataIndex: 'title' },
    { title: '内容摘要', dataIndex: 'content', ellipsis: true },
    {
      title: '状态',
      dataIndex: 'published',
      width: 100,
      render: (published: boolean) => (
        <span className={`status-pill status-${published ? 'published' : 'draft'}`}>
          {published ? '已发布' : '草稿'}
        </span>
      ),
    },
    {
      title: '操作',
      width: 160,
      render: (_, item) => (
        <div className="table-actions">
          <Button type="link" icon={<EditOutlined />} onClick={() => openEditor(item)}>编辑</Button>
          <Button danger type="link" icon={<DeleteOutlined />} onClick={() => setDeleteTarget(item)}>删除</Button>
        </div>
      ),
    },
  ]

  return (
    <>
      {holder}
      <div className="page-heading">
        <div>
          <h1>公告管理</h1>
          <p>发布产品说明、活动通知和使用指南。新安装用户会看到未读公告提示。</p>
        </div>
        <div className="list-tools">
          <Button icon={<ReloadOutlined />} onClick={() => setRevision((value) => value + 1)} loading={loading} />
          <Button type="primary" icon={<PlusOutlined />} onClick={() => openEditor('create')}>新建公告</Button>
        </div>
      </div>
      {error && <Alert className="workspace-error" type="error" showIcon title={error} />}
      <section className="club-panel">
        <Table rowKey="id" columns={columns} dataSource={items} loading={loading} pagination={false} />
      </section>
      <Modal
        open={editor !== null}
        title={editor === 'create' ? '新建公告' : '编辑公告'}
        okText="保存"
        cancelText="取消"
        confirmLoading={saving}
        onOk={() => { void save() }}
        onCancel={() => { if (!saving) setEditor(null) }}
      >
        <Form form={form} layout="vertical">
          <Form.Item name="title" label="标题" rules={[{ required: true }, { max: 120 }]}>
            <Input />
          </Form.Item>
          <Form.Item name="content" label="正文" rules={[{ required: true }, { max: 8000 }]}>
            <Input.TextArea rows={9} showCount maxLength={8000} />
          </Form.Item>
          <Form.Item name="published" label="立即发布" valuePropName="checked">
            <Switch />
          </Form.Item>
        </Form>
      </Modal>
      <Modal
        open={deleteTarget !== null}
        title="删除公告？"
        okText="确认删除"
        cancelText="取消"
        okButtonProps={{ danger: true }}
        onOk={() => { void remove() }}
        onCancel={() => setDeleteTarget(null)}
      >
        <p>确认删除「{deleteTarget?.title}」？</p>
      </Modal>
    </>
  )
}
