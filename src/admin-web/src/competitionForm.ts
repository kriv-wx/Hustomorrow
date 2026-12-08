import type { AdminCompetition, CompetitionPatch } from './api'

export type DeadlineEdit = 'unchanged' | 'unknown' | 'date' | 'datetime'

export interface CorrectionValues {
  title: string
  summary: string
  category: string
  tags: string[]
  target_colleges: string[]
  attachment_url: string
  deadlineEdit: DeadlineEdit
  date?: string
  dateTime?: string
  evidence: string
}

export function correctionValues(event: AdminCompetition): CorrectionValues {
  return {
    title: event.title,
    summary: event.summary,
    category: event.category,
    tags: event.tags,
    target_colleges: event.target_colleges,
    attachment_url: event.attachment_url ?? '',
    deadlineEdit: 'unchanged',
    date: event.deadline?.slice(0, 10),
    dateTime: event.deadline?.slice(0, 16),
    evidence: event.deadline_evidence ?? '',
  }
}

export function competitionPatch(event: AdminCompetition, values: CorrectionValues): CompetitionPatch | undefined {
  const changes: CompetitionPatch = { expected_updated_at: event.updated_at }
  for (const field of ['title', 'summary', 'category'] as const) {
    if (values[field] !== event[field]) changes[field] = values[field].trim()
  }
  for (const field of ['tags', 'target_colleges'] as const) {
    const current = values[field]
    const previous = event[field]
    if (current.length !== previous.length || current.some((value, index) => value !== previous[index])) {
      changes[field] = [...new Set(current.map((value) => value.trim()).filter(Boolean))]
    }
  }
  if (values.attachment_url !== (event.attachment_url ?? '')) changes.attachment_url = values.attachment_url.trim() || null

  const mode = values.deadlineEdit
  if (mode === 'unknown') {
    Object.assign(changes, { deadline: null, deadline_precision: null, deadline_evidence: null })
  } else if (mode === 'date' || mode === 'datetime') {
    const time = mode === 'date' ? `${values.date}T23:59` : values.dateTime
    Object.assign(changes, { deadline: `${time}:00+08:00`, deadline_precision: mode, deadline_evidence: values.evidence.trim() })
  }
  return Object.keys(changes).length > 1 ? changes : undefined
}
