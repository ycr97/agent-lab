import type {
  ApiErrorPayload,
  Conversation,
  ConversationDetail,
  DocumentDetail,
  DocumentItem,
  RuntimeSettings,
  RuntimeStatus
} from './types'

export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly timestamp?: string

  constructor(status: number, payload: ApiErrorPayload) {
    super(payload.message)
    this.name = 'ApiError'
    this.status = status
    this.code = payload.code
    this.timestamp = payload.timestamp
  }
}

export async function requestJson<T>(url: string, init?: RequestInit): Promise<T> {
  const response = await fetch(url, init)
  if (!response.ok) {
    throw await parseError(response)
  }
  if (response.status === 204) {
    return undefined as T
  }
  return response.json() as Promise<T>
}

async function parseError(response: Response): Promise<ApiError> {
  try {
    const payload = await response.json() as ApiErrorPayload
    return new ApiError(response.status, payload)
  } catch {
    return new ApiError(response.status, {
      code: 'REQUEST_FAILED',
      message: `Request failed: ${response.status}`,
      timestamp: new Date().toISOString()
    })
  }
}

export const documentsApi = {
  list: () => requestJson<DocumentItem[]>('/api/documents'),
  get: (id: string) => requestJson<DocumentDetail>(`/api/documents/${id}`),
  upload: (file: File) => {
    const formData = new FormData()
    formData.append('file', file)
    return requestJson<DocumentItem>('/api/documents', { method: 'POST', body: formData })
  },
  retry: (id: string) => requestJson<DocumentItem>(`/api/documents/${id}/retry`, { method: 'POST' }),
  delete: (id: string) => requestJson<void>(`/api/documents/${id}`, { method: 'DELETE' })
}

export const conversationsApi = {
  create: () => requestJson<Conversation>('/api/conversations', { method: 'POST' }),
  list: () => requestJson<Conversation[]>('/api/conversations'),
  get: (id: string) => requestJson<ConversationDetail>(`/api/conversations/${id}`),
  messages: (id: string) => requestJson<ConversationDetail['messages']>(`/api/conversations/${id}/messages`),
  answer: (id: string, message: string) => requestJson<{ content: string; citations: unknown[] }>(
    `/api/conversations/${id}/messages`,
    {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ message })
    }
  ),
  delete: (id: string) => requestJson<void>(`/api/conversations/${id}`, { method: 'DELETE' })
}

export const runtimeApi = {
  status: () => requestJson<RuntimeStatus>('/api/runtime/status'),
  settings: () => requestJson<RuntimeSettings>('/api/runtime/settings')
}
