import { Alert, Form, Input, Select } from 'antd'
import type { FormInstance } from 'antd'
import type { AdminCompetition } from './api'
import type { DeadlineEdit } from './competitionForm'

const fieldLabels: Record<string, string> = {
  title: '赛事标题', summary: '摘要', category: '赛事类别', tags: '标签',
  target_colleges: '适用学院', attachment_url: '附件链接', deadline: '报名截止时间',
  visibility_status: '发布状态', event_type: '公告类型',
}

export function CompetitionCorrection({ event, form }: { event: AdminCompetition; form: FormInstance }) {
  const mode = Form.useWatch(['competition', 'deadlineEdit'], form) as DeadlineEdit | undefined
  const knownDeadline = mode === 'date' || mode === 'datetime'
  const currentDeadline = event.deadline ? event.deadline.slice(0, event.deadline_precision === 'date' ? 10 : 16).replace('T', ' ') : '待确认'

  return (
    <div className="competition-correction">
      <Alert
        type="info"
        showIcon
        title={`当前报名截止时间：${currentDeadline}${event.deadline_precision === 'datetime' ? '（北京时间）' : ''}`}
        description={event.manual_fields.length ? `已人工修正：${event.manual_fields.map((field) => fieldLabels[field] ?? field).join('、')}` : '已填写的人工截止时间会保留。'}
      />
      <Form.Item label="修正报名截止时间" name={['competition', 'deadlineEdit']}
        extra={mode === 'unknown' || (!event.deadline && event.manual_fields.includes('deadline'))
          ? '同一官方公告更新并给出可核验的新截止时间后，将自动恢复采用采集结果。' : undefined}
      >
        <Select options={[
          { value: 'unchanged', label: '保留当前截止时间' },
          { value: 'unknown', label: '设为待确认' },
          { value: 'date', label: '指定截止日期' },
          { value: 'datetime', label: '指定截止日期和时间' },
        ]} />
      </Form.Item>
      {knownDeadline && (
        <>
          <Form.Item key={mode} label={mode === 'date' ? '报名截止日期' : '报名截止时间（北京时间）'}
            name={['competition', mode === 'date' ? 'date' : 'dateTime']} rules={[{ required: true, message: '请选择报名截止时间。' }]}
            extra={mode === 'date' ? '公告仅给出日期时，按北京时间当天 23:59 计算。' : undefined}
          >
            <Input type={mode === 'date' ? 'date' : 'datetime-local'} />
          </Form.Item>
          <Form.Item label="截止时间依据" name={['competition', 'evidence']}
            rules={[{ required: true, whitespace: true, message: '请填写官方公告中的报名截止时间依据。' }, { max: 400 }]}
          >
            <Input.TextArea rows={2} maxLength={400} placeholder="填写官方公告中注明报名截止时间的原文" />
          </Form.Item>
        </>
      )}
      <Form.Item label="赛事标题" name={['competition', 'title']} rules={[{ required: true, whitespace: true }, { max: 200 }]}>
        <Input />
      </Form.Item>
      <Form.Item label="摘要" name={['competition', 'summary']} rules={[{ max: 100 }]}>
        <Input.TextArea rows={3} showCount />
      </Form.Item>
      <div className="editor-grid">
        <Form.Item label="赛事类别" name={['competition', 'category']} rules={[{ required: true, whitespace: true }, { max: 120 }]}>
          <Input />
        </Form.Item>
        <Form.Item label="标签" name={['competition', 'tags']}>
          <Select mode="tags" placeholder="输入后按 Enter" />
        </Form.Item>
      </div>
      <Form.Item label="适用学院" name={['competition', 'target_colleges']}>
        <Select mode="tags" placeholder="留空表示面向所有学院" />
      </Form.Item>
      <Form.Item label="附件链接" name={['competition', 'attachment_url']} rules={[{ max: 2000 }]}>
        <Input placeholder="留空可移除附件链接" />
      </Form.Item>
    </div>
  )
}
