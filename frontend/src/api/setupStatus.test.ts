import { afterEach, describe, expect, it, vi } from 'vitest'
import { fetchSetupStatus } from './setupStatus'

function respondWith(body: string, status = 200) {
  const fetchMock = vi.fn().mockResolvedValue(new Response(body, { status }))
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

describe('fetchSetupStatus', () => {
  afterEach(() => vi.unstubAllGlobals())

  it('returns the status read from /api/setup/status', async () => {
    const fetchMock = respondWith('{"setupRequired":true,"canRestore":false}')

    const result = await fetchSetupStatus()

    expect(result).toEqual({ kind: 'ok', status: { setupRequired: true, canRestore: false } })
    expect(fetchMock).toHaveBeenCalledWith('/api/setup/status', expect.anything())
  })

  it('reports the server as unavailable when there is no answer', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))

    const result = await fetchSetupStatus()

    expect(result).toEqual({ kind: 'unavailable' })
  })

  it.each([500, 502, 503, 504])('reports the server as unavailable on a %i', async (status) => {
    respondWith('<html>Bad Gateway</html>', status)

    const result = await fetchSetupStatus()

    expect(result).toEqual({ kind: 'unavailable' })
  })

  it('rejects an answer that is not JSON', async () => {
    respondWith('<!doctype html><title>Proxy</title>')

    const result = await fetchSetupStatus()

    expect(result).toEqual({ kind: 'invalid' })
  })

  it.each(['null', '[]', '{}', '{"setupRequired":"true","canRestore":false}', '{"setupRequired":true}'])(
    'rejects JSON of an unexpected shape: %s',
    async (body) => {
      respondWith(body)

      const result = await fetchSetupStatus()

      expect(result).toEqual({ kind: 'invalid' })
    },
  )

  it('rejects an error status even with a valid body', async () => {
    respondWith('{"setupRequired":true,"canRestore":false}', 404)

    const result = await fetchSetupStatus()

    expect(result).toEqual({ kind: 'invalid' })
  })
})
