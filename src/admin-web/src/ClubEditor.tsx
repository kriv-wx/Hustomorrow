import { Alert, AutoComplete, Button, Drawer, Form, Input, InputNumber, Select, Space } from 'antd'
import { useRef, useState } from 'react'
import { ApiError, createClub, errorMessage, updateClub } from './api'
import type { Club, ClubFields, Options } from './api'

interface Props {
  token: string
  club: Club | null
  options: Options
  onClose: () => void
  onSaved: (club: Club, created: boolean) => void
}

type FormValues = Omit<ClubFields, 'sort_order'> & { sort_order: number | null }

const required = { required: true, whitespace: true }

function httpsLink(_rule: unknown, value?: string) {
  if (!value?.trim()) return Promise.resolve()
  try {
    const link = new URL(value.trim())
    if (link.protocol === 'https:' && link.hostname && value.trim().startsWith('https://')) return Promise.resolve()
  } catch {
    // The field message also covers malformed URLs.
  }
  return Promise.reject(new Error('请输入以 https:// 开头的有效链接。'))
}

export default function ClubEditor({ token, club, options, onClose, onSaved }: Props) {
  const [form] = Form.useForm<FormValues>()
  const [saving, setSaving] = useState(false)
  const pending = useRef(false)
  const [error, setError] = useState<string | null>(null)
  const creating = club === null
  const colleges = [...new Set(['校级组织', ...options.colleges])]

  async function save(values: FormValues) {
    if (pending.current) return
    pending.current = true
    setSaving(true)
    setError(null)

    const fields: Omit<ClubFields, 'slug'> = {
      name: values.name.trim(),
      category: values.category,
      college: values.college.trim(),
      summary: values.summary.trim(),
      description: values.description?.trim() || null,
      official_url: values.official_url.trim(),
      logo_url: values.logo_url?.trim() || null,
      sort_order: values.sort_order ?? 0,
      status: creating ? 'draft' : values.status,
    }

    try {
      const record = club
        ? await updateClub(token, club.id, fields)
        : await createClub(token, { ...fields, slug: values.slug.trim() })
      onSaved(record, creating)
    } catch (issue) {
      if (issue instanceof ApiError && issue.code === 'SLUG_EXISTS') {
        form.setFields([{ name: 'slug', errors: ['这个标识已被使用，请换一个。'] }])
        form.scrollToField('slug', { focus: true })
      } else {
        setError(errorMessage(issue))
      }
    } finally {
      pending.current = false
      setSaving(false)
    }
  }

  return (
    <Drawer
      open
      title={creating ? '新建组织' : '编辑组织'}
      size="min(100vw, 640px)"
      onClose={() => { if (!pending.current) onClose() }}
      closable={!saving}
      mask={{ closable: !saving }}
      keyboard={!saving}
      footer={(
        <Space className="editor-actions">
          <Button onClick={onClose} disabled={saving}>取消</Button>
          <Button type="primary" onClick={() => form.submit()} loading={saving}>
            {creating ? '保存草稿' : '保存修改'}
          </Button>
        </Space>
      )}
    >
      {error && <Alert className="editor-error" type="error" showIcon title={error} />}
      <Form<FormValues>
        form={form}
        layout="vertical"
        initialValues={club ?? { sort_order: 0, status: 'draft' }}
        onFinish={(values) => { void save(values) }}
        disabled={saving}
        scrollToFirstError
      >
        <div className="editor-section">
          <h3>基本资料</h3>
          <div className="editor-grid">
            <Form.Item label="组织名称" name="name" rules={[{ ...required, message: '请输入组织名称。' }, { max: 50 }]}>
              <Input placeholder="例如 校园摄影协会" maxLength={50} />
            </Form.Item>
            <Form.Item
              label="唯一标识（slug）"
              name="slug"
              rules={[{ ...required, message: '请输入唯一标识。' }, { max: 80 }]}
              extra={creating ? '建议使用英文短名，保存后固定。' : undefined}
            >
              <Input placeholder="例如 campus-photography" maxLength={80} disabled={!creating || saving} />
            </Form.Item>
            <Form.Item label="组织类别" name="category" rules={[{ required: true, message: '请选择组织类别。' }]}>
              <Select placeholder="请选择类别" options={options.club_categories.map((value) => ({ value }))} />
            </Form.Item>
            <Form.Item label="所属学院" name="college" rules={[{ ...required, message: '请输入或选择所属学院。' }, { max: 100 }]}>
              <AutoComplete
                maxLength={100}
                placeholder="请选择学院或填写校级组织"
                options={colleges.map((value) => ({ value }))}
                filterOption={(input, option) => option?.value.includes(input) ?? false}
              />
            </Form.Item>
          </div>
          <Form.Item label="简介" name="summary" rules={[{ ...required, message: '请输入简介。' }, { max: 100 }]}>
            <Input.TextArea placeholder="一句话介绍组织的活动方向" maxLength={100} showCount autoSize={{ minRows: 2, maxRows: 4 }} />
          </Form.Item>
          <Form.Item label="详细介绍" name="description" rules={[{ max: 2000 }]}>
            <Input.TextArea placeholder="活动内容、招新方式等（选填）" maxLength={2000} showCount autoSize={{ minRows: 3, maxRows: 8 }} />
          </Form.Item>
        </div>

        <div className="editor-section editor-section-links">
          <h3>链接与展示</h3>
          <Form.Item
            label="官网链接"
            name="official_url"
            rules={[{ ...required, message: '请输入官网链接。' }, { max: 2000 }, { validator: httpsLink }]}
          >
            <Input placeholder="https://..." inputMode="url" maxLength={2000} />
          </Form.Item>
          <Form.Item label="标志图片链接" name="logo_url" rules={[{ max: 2000 }]}>
            <Input placeholder="图片链接（选填）" inputMode="url" maxLength={2000} />
          </Form.Item>
          <div className="editor-grid">
            <Form.Item label="排序" name="sort_order" extra="数字越小越靠前。">
              <InputNumber min={-2147483648} max={2147483647} precision={0} style={{ width: '100%' }} />
            </Form.Item>
            {!creating && (
              <Form.Item label="发布状态" name="status" rules={[{ required: true }]} extra="已发布的组织会在学生端显示。">
                <Select options={[
                  { label: '草稿', value: 'draft' },
                  { label: '已发布', value: 'published' },
                  { label: '已隐藏', value: 'hidden' },
                ]} />
              </Form.Item>
            )}
          </div>
        </div>
      </Form>
    </Drawer>
  )
}
