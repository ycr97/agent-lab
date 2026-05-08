import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError, requestJson } from './client'

describe('requestJson', () => {
  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('returns parsed json for ok responses', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify({ ok: true }), { status: 200 })))

    await expect(requestJson('/api/test')).resolves.toEqual({ ok: true })
  })

  it('throws normalized ApiError for error payloads', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(
      JSON.stringify({ code: 'INVALID_REQUEST', message: 'bad request', timestamp: '2026-05-05T00:00:00Z' }),
      { status: 400, headers: { 'Content-Type': 'application/json' } }
    )))

    await expect(requestJson('/api/test')).rejects.toMatchObject({
      name: 'ApiError',
      code: 'INVALID_REQUEST',
      message: 'bad request',
      status: 400
    } satisfies Partial<ApiError>)
  })
})
