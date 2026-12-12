export type ClubStatus = 'draft' | 'published' | 'hidden'

export interface ClubFields {
  slug: string
  name: string
  category: string
  college: string
  summary: string
  description: string | null
  official_url: string
  logo_url: string | null
  sort_order: number
  status: ClubStatus
}

export interface Club extends ClubFields {
  id: number
}

export interface Options {
  colleges: string[]
  club_categories: string[]
  club_colleges: string[]
  feedback_reasons: { code: string; label: string }[]
}

export interface CollegeOption {
  id: number
  name: string
  sort_order: number
  active: boolean
  created_at: string
  updated_at: string
}

export interface SignupPoint {
  date: string
  count: number
}

export interface UserStats {
  total_users: number
  registered_users: number
  email_registered_users: number
  guest_users: number
  active_users_30d: number
  new_today: number
  new_last_7_days: number
  daily_signups: SignupPoint[]
}

export type FeedbackStatus = 'open' | 'in_review' | 'resolved' | 'closed'

export interface Feedback {
  id: number
  competition_id: number
  user_id: number
  reason: string
  detail: string | null
  status: FeedbackStatus
  resolution: string | null
  created_at: string
  updated_at: string
  competition: { title: string; source_url: string } | null
  reporter: { nickname: string | null } | null
}

export interface FeedbackPage {
  items: Feedback[]
  total: number
}

export type TeamRecruitmentStatus = 'draft' | 'open' | 'full' | 'closed'
export type PlayerResumeStatus = 'draft' | 'open' | 'closed'

export interface CommunityUser {
  id: number
  nickname: string | null
  college: string | null
  student_id: string | null
}

export interface TeamRole {
  key: string
  name: string
  required_count: number
  accepted_count: number
  is_full: boolean
}

export interface TeamRecruitment {
  id: number
  competition_id: number
  competition_title: string
  competition_category: string
  team_name: string
  owner: CommunityUser
  contact_type: 'qq' | 'wechat' | 'other'
  contact_value: string
  team_size: number
  expected_recruits: number
  existing_members: number
  recruitment_deadline: string
  accepted_count: number
  occupied_count: number
  pending_count: number
  is_full: boolean
  is_expired: boolean
  status: TeamRecruitmentStatus
  self_intro: string
  roles: TeamRole[]
  missing_roles: string[]
  commitment_hours: number | null
  collaboration_mode: string | null
  created_at: string
  updated_at: string
}

export interface PlayerResume {
  id: number
  competition_id: number
  competition_title: string
  competition_category: string
  owner: CommunityUser
  personal_info: string
  contact_type: 'qq' | 'wechat' | 'other'
  contact_value: string
  self_intro: string
  available_time: string
  skills: string[]
  status: PlayerResumeStatus
  created_at: string
  updated_at: string
}

export interface CommunityPage<T> {
  items: T[]
  page: number
  page_size: number
  total: number
  has_next: boolean
}

export type ExperienceStatus = 'draft' | 'pending' | 'published' | 'rejected'

export interface ExperiencePost {
  id: number
  title: string
  content: string
  author: CommunityUser
  status: ExperienceStatus
  review_note: string | null
  like_count: number
  liked: boolean
  is_owner: boolean
  created_at: string
  updated_at: string
}

export interface Announcement {
  id: number
  title: string
  content: string
  published: boolean
  created_at: string
  updated_at: string
}

export interface CompetitionFields {
  title: string
  summary: string
  category: string
  tags: string[]
  target_colleges: string[]
  attachment_url: string | null
  deadline: string | null
  deadline_precision: 'date' | 'datetime' | null
  deadline_evidence: string | null
}

export interface AdminCompetition extends CompetitionFields {
  updated_at: string
  manual_fields: string[]
}

export type CompetitionPatch = Partial<CompetitionFields> & { expected_updated_at: string }

export interface FeedbackUpdate {
  expected_updated_at: string
  status?: FeedbackStatus
  resolution?: string
  competition_patch?: CompetitionPatch
}

interface User {
  email: string | null
  nickname: string | null
  role: string
}

interface LoginResponse {
  access_token: string
  user: User
}

export interface Session {
  token: string
  user: User
}

export class ApiError extends Error {
  readonly status: number
  readonly code: string

  constructor(status: number, message: string, code = '') {
    super(message)
    this.status = status
    this.code = code
  }
}

function errorFromResponse(status: number, payload: unknown) {
  if (payload && typeof payload === 'object' && 'detail' in payload) {
    const detail = payload.detail
    if (detail && typeof detail === 'object' && 'message' in detail && typeof detail.message === 'string') {
      return new ApiError(status, detail.message, 'code' in detail ? String(detail.code) : '')
    }
    if (Array.isArray(detail) && status === 422) {
      return new ApiError(status, '提交的信息未通过校验，请检查各字段。')
    }
  }
  if (status === 401) return new ApiError(status, '登录已失效，请重新登录。')
  if (status === 403) return new ApiError(status, '此账号需要管理员权限。')
  if (status >= 500) return new ApiError(status, '后端暂时不可用，请确认 FastAPI 已启动后重试。')
  return new ApiError(status, `请求失败（HTTP ${status}）。`)
}

async function request<T>(path: string, options: RequestInit = {}, token?: string): Promise<T> {
  const headers = new Headers(options.headers)
  headers.set('Accept', 'application/json')
  if (options.body) headers.set('Content-Type', 'application/json')
  if (token) headers.set('Authorization', `Bearer ${token}`)

  let response: Response
  try {
    response = await fetch(`/api/v1${path}`, { ...options, headers })
  } catch (error) {
    if (options.signal?.aborted) throw error
    throw new ApiError(0, '无法连接后端，请确认 FastAPI 已启动后重试。')
  }

  if (response.status === 204) return undefined as T
  const payload: unknown = await response.json().catch(() => null)
  if (!response.ok) throw errorFromResponse(response.status, payload)
  if (payload === null) throw new ApiError(response.status, '后端返回的数据格式不正确。')
  return payload as T
}

function adminSession(token: string, user: User): Session {
  if (user.role !== 'admin') throw new ApiError(403, '此账号需要管理员权限。')
  return { token, user }
}

export async function signIn(email: string, secret: string) {
  const result = await request<LoginResponse>('/auth/dev-login', {
    method: 'POST',
    body: JSON.stringify({ email, secret }),
  })
  return adminSession(result.access_token, result.user)
}

export async function verifyAccessToken(token: string, signal?: AbortSignal) {
  return adminSession(token, await request<User>('/users/me', { signal }, token))
}

export function signOut(token: string) {
  return request<void>('/auth/logout', { method: 'POST' }, token)
}

export function loadOptions(signal: AbortSignal) {
  return request<Options>('/options', { signal })
}

export function loadUserStats(token: string, days: number, signal: AbortSignal) {
  return request<UserStats>(`/admin/users/stats?days=${days}`, { signal }, token)
}

export function listCollegeOptions(token: string, signal: AbortSignal) {
  return request<CollegeOption[]>('/admin/college-options', { signal }, token)
}

export function createCollegeOption(token: string, values: Pick<CollegeOption, 'name' | 'sort_order' | 'active'>) {
  return request<CollegeOption>('/admin/college-options', {
    method: 'POST',
    body: JSON.stringify(values),
  }, token)
}

export function updateCollegeOption(
  token: string,
  id: number,
  values: Partial<Pick<CollegeOption, 'name' | 'sort_order' | 'active'>>,
) {
  return request<CollegeOption>(`/admin/college-options/${id}`, {
    method: 'PATCH',
    body: JSON.stringify(values),
  }, token)
}

export function listClubs(token: string, signal: AbortSignal) {
  return request<Club[]>('/admin/clubs', { signal }, token)
}

export function createClub(token: string, values: ClubFields) {
  return request<Club>('/admin/clubs', { method: 'POST', body: JSON.stringify(values) }, token)
}

export function updateClub(token: string, id: number, values: Omit<ClubFields, 'slug'>) {
  return request<Club>(`/admin/clubs/${id}`, { method: 'PATCH', body: JSON.stringify(values) }, token)
}

export function deleteClub(token: string, id: number) {
  return request<void>(`/admin/clubs/${id}`, { method: 'DELETE' }, token)
}

export function listFeedback(token: string, page: number, pageSize: number, status: FeedbackStatus | undefined, signal: AbortSignal) {
  const params = new URLSearchParams({ page: String(page), page_size: String(pageSize) })
  if (status) params.set('status', status)
  return request<FeedbackPage>(`/admin/feedback?${params}`, { signal }, token)
}

export function listAdminTeams(
  token: string,
  page: number,
  pageSize: number,
  query: string,
  status: TeamRecruitmentStatus | undefined,
  signal: AbortSignal,
) {
  const params = new URLSearchParams({ page: String(page), page_size: String(pageSize) })
  if (query.trim()) params.set('query', query.trim())
  if (status) params.set('status', status)
  return request<CommunityPage<TeamRecruitment>>(`/admin/team-recruitments?${params}`, { signal }, token)
}

export function deleteAdminTeam(token: string, id: number) {
  return request<void>(`/admin/team-recruitments/${id}`, { method: 'DELETE' }, token)
}

export function listAdminResumes(
  token: string,
  page: number,
  pageSize: number,
  query: string,
  status: PlayerResumeStatus | undefined,
  signal: AbortSignal,
) {
  const params = new URLSearchParams({ page: String(page), page_size: String(pageSize) })
  if (query.trim()) params.set('query', query.trim())
  if (status) params.set('status', status)
  return request<CommunityPage<PlayerResume>>(`/admin/player-resumes?${params}`, { signal }, token)
}

export function deleteAdminResume(token: string, id: number) {
  return request<void>(`/admin/player-resumes/${id}`, { method: 'DELETE' }, token)
}

export function listAdminExperiences(
  token: string,
  status: ExperienceStatus | undefined,
  signal: AbortSignal,
) {
  const params = new URLSearchParams({ page: '1', page_size: '50' })
  if (status) params.set('status', status)
  return request<CommunityPage<ExperiencePost>>(`/admin/experiences?${params}`, { signal }, token)
}

export function reviewExperience(
  token: string,
  id: number,
  status: 'published' | 'rejected',
  reviewNote: string,
) {
  return request<ExperiencePost>(`/admin/experiences/${id}/review`, {
    method: 'PATCH',
    body: JSON.stringify({ status, review_note: reviewNote }),
  }, token)
}

export function listAdminAnnouncements(token: string, signal: AbortSignal) {
  return request<Announcement[]>('/admin/announcements', { signal }, token)
}

export function createAnnouncement(
  token: string,
  values: Pick<Announcement, 'title' | 'content' | 'published'>,
) {
  return request<Announcement>('/admin/announcements', {
    method: 'POST',
    body: JSON.stringify(values),
  }, token)
}

export function updateAnnouncement(
  token: string,
  id: number,
  values: Partial<Pick<Announcement, 'title' | 'content' | 'published'>>,
) {
  return request<Announcement>(`/admin/announcements/${id}`, {
    method: 'PATCH',
    body: JSON.stringify(values),
  }, token)
}

export function deleteAnnouncement(token: string, id: number) {
  return request<void>(`/admin/announcements/${id}`, { method: 'DELETE' }, token)
}

export function getAdminCompetition(token: string, id: number, signal: AbortSignal) {
  return request<AdminCompetition>(`/admin/competitions/${id}`, { signal }, token)
}

export function updateFeedback(token: string, id: number, changes: FeedbackUpdate) {
  return request<Feedback>(`/admin/feedback/${id}`, { method: 'PATCH', body: JSON.stringify(changes) }, token)
}

export function errorMessage(error: unknown) {
  return error instanceof ApiError ? error.message : '操作未完成，请稍后重试。'
}
