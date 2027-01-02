import { afterEach, describe, expect, it, vi } from 'vitest'
import { capturedResponse, type Captured } from '../test/responses'
import { buildRestoreBody, passwordBytes, RESTORE_TIMEOUT_MS, restoreBackup } from './restoreBackup'

const FILE = new Blob([new Uint8Array([0x44, 0x52, 0x00, 0xff])])
const REQUEST = { setupCode: 'ABCD-EFGH', password: 'senha do backup de teste', file: FILE }

const bytes = async (blob: Blob) => [...new Uint8Array(await blob.arrayBuffer())]
const utf8 = (text: string) => [...new TextEncoder().encode(text)]

function respondWith(response: Response) {
  const fetchMock = vi.fn<(url: string, options: RequestInit) => Promise<Response>>().mockResolvedValue(response)
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

describe('buildRestoreBody', () => {
  it('puts the size in two bytes, big-endian, then the password and the file', async () => {
    const password = 'a'.repeat(258)

    const body = await bytes(buildRestoreBody(password, FILE))

    expect(body.slice(0, 2)).toEqual([1, 2])
    expect(body.slice(2, 260)).toEqual(utf8(password))
    expect(body.slice(260)).toEqual([0x44, 0x52, 0x00, 0xff])
  })

  it('counts the bytes in UTF-8 of accents and emoji, not the characters', async () => {
    const password = 'ção 🔑'

    const body = await bytes(buildRestoreBody(password, FILE))

    expect(passwordBytes(password)).toBe(10)
    expect(body.slice(0, 2)).toEqual([0, 10])
    expect(body.slice(2, 12)).toEqual(utf8(password))
    expect(body).toHaveLength(2 + 10 + 4)
  })

  it('takes a password of 1024 bytes', async () => {
    const body = await bytes(buildRestoreBody('é'.repeat(512), FILE))

    expect(body.slice(0, 2)).toEqual([4, 0])
    expect(body).toHaveLength(2 + 1024 + 4)
  })
})

describe('restoreBackup', () => {
  it('sends raw bytes to /api/setup/restore with the setup code only in its header', async () => {
    const fetchMock = respondWith(capturedResponse('restoreOk'))

    await restoreBackup(REQUEST)

    const [url, options] = fetchMock.mock.calls[0]
    expect(url).toBe('/api/setup/restore')
    expect(options.method).toBe('POST')
    expect(options.headers).toEqual({
      Accept: 'application/json',
      'Content-Type': 'application/octet-stream',
      'X-Setup-Code': 'ABCDEFGH',
    })
    expect(await bytes(options.body as Blob)).toEqual(await bytes(buildRestoreBody(REQUEST.password, FILE)))
    expect(await (options.body as Blob).text()).not.toMatch(/ABCD-?EFGH/)
  })

  it('takes out of the code the spaces a header cannot carry', async () => {
    const fetchMock = respondWith(capturedResponse('restoreOk'))

    await restoreBackup({ ...REQUEST, setupCode: 'abcd\u3000efgh' })

    expect(fetchMock.mock.calls[0][1].headers).toMatchObject({ 'X-Setup-Code': 'abcdefgh' })
  })

  it.each<[Captured, object]>([
    ['restoreOk', { kind: 'restored' }],
    ['restoreWrongPassword', { kind: 'wrongPassword' }],
    ['restoreNotABackup', { kind: 'notABackup' }],
    // A 400 the front does not know reads as the password one
    ['restoreBadFrame', { kind: 'wrongPassword' }],
    ['restoreWrongCode', { kind: 'wrongCode', attemptsLeft: 4 }],
    ['restoreClosed', { kind: 'closed' }],
    ['restoreHasDonors', { kind: 'hasDonors' }],
    ['restoreTooLarge', { kind: 'tooLarge' }],
    ['restoreTooLargeProxy', { kind: 'tooLarge' }],
    ['restoreNewerVersion', { kind: 'newerVersion' }],
    ['restoreInvalidData', { kind: 'invalidData' }],
    ['restoreLocked', { kind: 'locked', retryAfterSeconds: 300 }],
    ['restoreBusy', { kind: 'busy' }],
    ['appDown', { kind: 'noAnswer' }],
    ['htmlPage', { kind: 'unexpected' }],
  ])('classifies the answer %s', async (name, expected) => {
    respondWith(capturedResponse(name))

    const result = await restoreBackup(REQUEST)

    expect(result).toEqual(expected)
  })

  // Seen only in the code: 256 MB of content are too much to capture
  it('classifies the 422 of a backup with too much data', async () => {
    respondWith(new Response('{"error":"Backup grande demais"}', { status: 422 }))

    const result = await restoreBackup(REQUEST)

    expect(result).toEqual({ kind: 'tooMuchData' })
  })

  it('says there was no answer when the network fails', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))

    const result = await restoreBackup(REQUEST)

    expect(result).toEqual({ kind: 'noAnswer' })
  })

  it('waits longer than the 60 s of the proxy before giving up', async () => {
    vi.useFakeTimers()
    let aborted = false
    vi.stubGlobal('fetch', (_url: string, options: RequestInit) => {
      return new Promise((_resolve, reject) => {
        options.signal?.addEventListener('abort', () => {
          aborted = true
          reject(new DOMException('aborted', 'AbortError'))
        })
      })
    })
    const result = restoreBackup(REQUEST)

    await vi.advanceTimersByTimeAsync(RESTORE_TIMEOUT_MS - 1)
    const before = aborted
    await vi.advanceTimersByTimeAsync(1)

    expect(RESTORE_TIMEOUT_MS).toBeGreaterThan(60_000)
    expect(before).toBe(false)
    expect(await result).toEqual({ kind: 'noAnswer' })
  })

  it('sends nothing when the browser is offline', async () => {
    const fetchMock = respondWith(capturedResponse('restoreOk'))
    vi.stubGlobal('navigator', { onLine: false })

    const result = await restoreBackup(REQUEST)

    expect(result).toEqual({ kind: 'notSent' })
    expect(fetchMock).not.toHaveBeenCalled()
  })
})
