import { PlusOutlined, ReloadOutlined } from '@ant-design/icons'
import { Alert, Button, Form, Input, InputNumber, Modal, Switch, Table, message } from 'antd'
import type { TableColumnsType } from 'antd'
import { useEffect, useState } from 'react'
import { createCollegeOption, errorMessage, listCollegeOptions, updateCollegeOption } from './api'
import type { CollegeOption } from './api'

type FormValues = Pick<CollegeOption, 'name' | 'sort_order' | 'active'>

export default function CollegeWorkspace({ token }: { token: string }) {
  const [items, setItems] = useState<CollegeOption[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [revision, setRevision] = useState(0)
  const [editor, setEditor] = useState<CollegeOption | 'create' | null>(null)
  const [saving, setSaving] = useState(false)
  const [form] = Form.useForm<FormValues>()
  const [messageApi, holder] = message.useMessage()

  useEffect(() => {
    const request = new AbortController()
    setLoading(true)
    setError(null)
    listCollegeOptions(token, request.signal)
      .then((value) => { if (!request.signal.aborted) setItems(value) })
      .catch((issue: unknown) => { if (!request.signal.aborted) setError(errorMessage(issue)) })
      .finally(() => { if (!request.signal.aborted) setLoading(false) })
    return () => request.abort()
  }, [revision, token])

  function openEditor(value: CollegeOption | 'create') {
    setEditor(value)
    if (value === 'create') form.setFieldsValue({ name: '', sort_order: items.length * 10, active: true })
    else form.setFieldsValue({ name: value.name, sort_order: value.sort_order, active: value.active })
  }

  async function save() {
    const values = await form.validateFields()
    setSaving(true)
    setError(null)
    try {
      if (editor === 'create') await createCollegeOption(token, values)
      else if (editor) await updateCollegeOption(token, editor.id, values)
      setEditor(null)
      setRevision((value) => value + 1)
      void messageApi.success('学院选项已保存，App 下次读取选项时生效')
    } catch (issue) {
      setError(errorMessage(issue))
    } finally {
      setSaving(false)
    }
  }

  async function toggle(option: CollegeOption, active: boolean) {
    setItems((current) => current.map((item) => item.id === option.id ? { ...item, active } : item))
    try {
      const updated = await updateCollegeOption(token, option.id, { active })
      setItems((current) => current.map((item) => item.id === updated.id ? updated : item))
    } catch (issue) {
      setItems((current) => current.map((item) => item.id === option.id ? option : item))
      void messageApi.error(errorMessage(issue))
    }
  }

  const columns: TableColumnsType<CollegeOption> = [
    { title: '学院名称', dataIndex: 'name' },
    { title: '排序', dataIndex: 'sort_order', width: 100 },
    {
      title: 'App 可选',
      dataIndex: 'active',
      width: 110,
      render: (active: boolean, item) => <Switch checked={active} onChange={(next) => void toggle(item, next)} />,
    },
    {
      title: '操作',
      width: 100,
      render: (_, item) => <Button type="link" onClick={() => openEditor(item)}>编辑</Button>,
    },
  ]

  return (
    <>
      {holder}
      <div className="page-heading">
        <div>
          <h1>学院配置</h1>
          <p>这里保存的启用学院会通过公开选项接口提供给 App 注册和资料页面。</p>
        </div>
        <div className="list-tools">
          <Button icon={<ReloadOutlined />} onClick={() => setRevision((value) => value + 1)} loading={loading} />
          <Button type="primary" icon={<PlusOutlined />} onClick={() => openEditor('create')}>新增学院</Button>
        </div>
      </div>
      {error && <Alert className="workspace-error" type="error" showIcon title={error} />}
      <section className="club-panel">
        <Table
          rowKey="id"
          columns={columns}
          dataSource={items}
          loading={loading}
          pagination={false}
          locale={{ emptyText: '还没有学院选项' }}
        />
      </section>
      <Modal
        title={editor === 'create' ? '新增学院' : '编辑学院'}
        open={editor !== null}
        onOk={() => { void save() }}
        okText="保存"
        cancelText="取消"
        confirmLoading={saving}
        onCancel={() => { if (!saving) setEditor(null) }}
      >
        <Form form={form} layout="vertical" requiredMark={false}>
          <Form.Item name="name" label="学院名称" rules={[{ required: true, message: '请输入学院名称' }, { max: 100 }]}>
            <Input placeholder="例如：光电与集成学院" />
          </Form.Item>
          <Form.Item name="sort_order" label="排序值" rules={[{ required: true, message: '请输入排序值' }]}>
            <InputNumber className="full-width" />
          </Form.Item>
          <Form.Item name="active" label="在 App 中显示" valuePropName="checked">
            <Switch />
          </Form.Item>
        </Form>
      </Modal>
    </>
  )
}
