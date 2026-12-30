import { afterEach, describe, expect, it, vi } from 'vitest'
import { capturedResponse, type Captured } from '../test/responses'
import { createAdministrator } from './createAdministrator'

const ACCOUNT = { setupCode: 'ABCD-EFGH', username: 'maria.teste', password: 'uma senha só de teste' }

function respondWith(response: Response) {
  const fetchMock = vi.fn().mockResolvedValue(response)
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

describe('createAdministrator', () => {
  afterEach(() => vi.unstubAllGlobals())

  it('sends the three values to /api/setup/admin', async () => {
    const fetchMock = respondWith(capturedResponse('adminCreated'))

    await createAdministrator(ACCOUNT)

    expect(fetchMock).toHaveBeenCalledWith(
      '/api/setup/admin',
      expect.objectContaining({ method: 'POST', body: JSON.stringify(ACCOUNT) }),
    )
  })

  it.each<[Captured, object]>([
    ['adminCreated', { kind: 'created', recoveryCode: 'ABCD-EFGH-JKMN-PQRS' }],
    ['adminWrongCode', { kind: 'wrongCode', attemptsLeft: 4 }],
    ['adminLocked', { kind: 'locked', retryAfterSeconds: 300 }],
    ['adminProxyLimit', { kind: 'proxyLimit' }],
    ['adminClosed', { kind: 'closed' }],
    // A 400 without a list of fields
    ['adminNullCharacter', { kind: 'invalid' }],
    // With the app stopped the proxy answers 502, and it may also have stopped halfway
    ['appDown', { kind: 'unknown' }],
    ['htmlPage', { kind: 'unknown' }],
  ])('classifies the captured answer %s', async (name, expected) => {
    respondWith(capturedResponse(name))

    const result = await createAdministrator(ACCOUNT)

    expect(result).toEqual(expected)
  })

  it('places each message of the captured 400 in its field', async () => {
    respondWith(capturedResponse('adminInvalidFields'))

    const result = await createAdministrator(ACCOUNT)

    expect(result).toEqual({
      kind: 'invalidFields',
      errors: {
        username:
          'O nome de usuário deve ter entre 3 e 30 caracteres. ' +
          'O nome de usuário aceita apenas letras sem acento, números, ponto, hífen e sublinhado.',
        password: 'A senha deve ter pelo menos 15 caracteres.',
      },
    })
  })

  // Not captured: written from ResourceExceptionHandler.passwordHashBusy, a 503 is hard to provoke
  it('knows the busy server, which saved nothing', async () => {
    respondWith(new Response('{"status":503,"error":"Servidor ocupado"}', { status: 503 }))

    const result = await createAdministrator(ACCOUNT)

    expect(result).toEqual({ kind: 'busy' })
  })

  it.each<[string, number, string, string]>([
    ['500', 500, '{"error":"Erro interno"}', 'unknown'],
    ['503 of something else', 503, '<html></html>', 'unknown'],
    ['504', 504, '', 'unknown'],
    ['200 that is not the promised 201', 200, '{}', 'unknown'],
    ['201 without the code', 201, '{"id":1}', 'createdUnreadable'],
    ['201 with a code in another format', 201, '{"id":1,"recoveryCode":"abc"}', 'createdUnreadable'],
    ['201 that is not JSON', 201, '<html></html>', 'createdUnreadable'],
    ['400 without errors', 400, '{}', 'invalid'],
    ['400 about another field', 400, '{"errors":[{"fieldName":"setupCode","message":"x"}]}', 'invalid'],
    ['413', 413, '{}', 'invalid'],
  ])('treats a %s as %s', async (_, status, body, kind) => {
    respondWith(new Response(body, { status }))

    const result = await createAdministrator(ACCOUNT)

    expect(result).toEqual({ kind })
  })

  it.each([
    ['the connection fails', new TypeError('Failed to fetch')],
    ['the time runs out', new DOMException('signal timed out', 'TimeoutError')],
  ])('does not know the outcome when %s', async (_, error) => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(error))

    const result = await createAdministrator(ACCOUNT)

    expect(result).toEqual({ kind: 'unknown' })
  })

  it('sends nothing while the browser is offline', async () => {
    const fetchMock = respondWith(capturedResponse('adminCreated'))
    vi.stubGlobal('navigator', { onLine: false })

    const result = await createAdministrator(ACCOUNT)

    expect(result).toEqual({ kind: 'notSent' })
    expect(fetchMock).not.toHaveBeenCalled()
  })
})
