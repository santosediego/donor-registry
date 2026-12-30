import { afterEach, describe, expect, it, vi } from 'vitest'
import { capturedResponse, type Captured } from '../test/responses'
import { verifySetupCode } from './verifySetupCode'

function respondWith(response: Response) {
  const fetchMock = vi.fn().mockResolvedValue(response)
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

describe('verifySetupCode', () => {
  afterEach(() => vi.unstubAllGlobals())

  it('sends the code to /api/setup/code/verify', async () => {
    const fetchMock = respondWith(capturedResponse('accepted'))

    await verifySetupCode('ABCD-EFGH')

    expect(fetchMock).toHaveBeenCalledWith(
      '/api/setup/code/verify',
      expect.objectContaining({ method: 'POST', body: '{"setupCode":"ABCD-EFGH"}' }),
    )
  })

  it.each<[Captured, object]>([
    ['accepted', { kind: 'accepted' }],
    ['wrongFour', { kind: 'wrongCode', attemptsLeft: 4 }],
    ['wrongOne', { kind: 'wrongCode', attemptsLeft: 1 }],
    ['blocked', { kind: 'locked', retryAfterSeconds: 300 }],
    ['proxyLimit', { kind: 'proxyLimit' }],
    ['closed', { kind: 'closed' }],
    ['appDown', { kind: 'unavailable' }],
    ['htmlPage', { kind: 'invalid' }],
  ])('classifies the captured answer %s', async (name, expected) => {
    respondWith(capturedResponse(name))

    const result = await verifySetupCode('ABCD-EFGH')

    expect(result).toEqual(expected)
  })

  it.each<[string, number, string, Record<string, string>]>([
    ['403 without attemptsLeft', 403, '{}', {}],
    ['403 that is not JSON', 403, '<html></html>', {}],
    ['429 of an unknown origin', 429, '{"error":"Outro"}', { 'Retry-After': '60' }],
    ['lock without Retry-After', 429, '{"error":"Muitas tentativas"}', {}],
    ['400', 400, '{}', {}],
  ])('treats a %s as an unexpected answer', async (_, status, body, headers) => {
    respondWith(new Response(body, { status, headers }))

    const result = await verifySetupCode('ABCD-EFGH')

    expect(result).toEqual({ kind: 'invalid' })
  })

  it('reports the server as unavailable when there is no answer', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))

    const result = await verifySetupCode('ABCD-EFGH')

    expect(result).toEqual({ kind: 'unavailable' })
  })
})
