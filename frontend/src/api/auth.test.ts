import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { capturedResponse, type Captured } from '../test/responses'
import { login } from './login'
import { logout } from './logout'
import { recoverPassword } from './recoverPassword'
import { checkSession } from './session'

const PASSWORD = 'uma senha só de teste'
const TYPED = 'abcd efgh jkmn pqrs'

function respondWith(response: Response | Error) {
  const fetchMock =
    response instanceof Error ? vi.fn().mockRejectedValue(response) : vi.fn().mockResolvedValue(response)
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

afterEach(() => vi.unstubAllGlobals())

describe('login', () => {
  it('sends the two values to /api/auth/login', async () => {
    const fetchMock = respondWith(capturedResponse('loginOk'))

    await login('maria.teste', PASSWORD)

    expect(fetchMock).toHaveBeenCalledWith(
      '/api/auth/login',
      expect.objectContaining({
        method: 'POST',
        body: JSON.stringify({ username: 'maria.teste', password: PASSWORD }),
      }),
    )
  })

  it.each<[Captured, object]>([
    ['loginOk', { kind: 'loggedIn' }],
    ['loginWrong', { kind: 'wrongCredentials' }],
    ['loginBlocked', { kind: 'locked', retryAfterSeconds: 60 }],
    ['loginProxyLimit', { kind: 'proxyLimit' }],
    ['serverBusy', { kind: 'busy' }],
    ['appDown', { kind: 'unreachable' }],
    ['htmlPage', { kind: 'unreachable' }],
  ])('classifies the captured answer %s', async (name, expected) => {
    respondWith(capturedResponse(name))

    const result = await login('maria.teste', PASSWORD)

    expect(result).toEqual(expected)
  })

  it('says the server was not reached when there is no answer', async () => {
    respondWith(new TypeError('Failed to fetch'))

    const result = await login('maria.teste', PASSWORD)

    expect(result).toEqual({ kind: 'unreachable' })
  })
})

describe('logout', () => {
  it.each<[Captured, boolean]>([
    ['logoutOk', true],
    ['appDown', false],
    ['htmlPage', false],
  ])('says whether the session ended with %s', async (name, expected) => {
    respondWith(capturedResponse(name))

    const left = await logout()

    expect(left).toBe(expected)
  })

  it('does not claim the session ended without an answer', async () => {
    respondWith(new TypeError('Failed to fetch'))

    const left = await logout()

    expect(left).toBe(false)
  })
})

describe('session check', () => {
  it.each<[Captured, string]>([
    ['sessionActive', 'active'],
    ['sessionNone', 'none'],
    ['appDown', 'unknown'],
    ['htmlPage', 'unknown'],
    ['loginProxyLimit', 'unknown'],
    // A 200 of another route is not the settings
    ['statusDone', 'unknown'],
  ])('reads the captured answer %s as %s', async (name, expected) => {
    const fetchMock = respondWith(capturedResponse(name))

    const state = await checkSession()

    expect(state).toBe(expected)
    expect(fetchMock).toHaveBeenCalledWith('/api/settings', expect.anything())
  })

  it('decides nothing without an answer', async () => {
    respondWith(new TypeError('Failed to fetch'))

    const state = await checkSession()

    expect(state).toBe('unknown')
  })
})

describe('recoverPassword', () => {
  it('sends the code as it was typed', async () => {
    const fetchMock = respondWith(capturedResponse('recoveryOk'))

    await recoverPassword(TYPED, PASSWORD)

    expect(fetchMock).toHaveBeenCalledWith(
      '/api/auth/recovery',
      expect.objectContaining({ body: JSON.stringify({ recoveryCode: TYPED, newPassword: PASSWORD }) }),
    )
  })

  it.each<[Captured, object]>([
    ['recoveryOk', { kind: 'changed', recoveryCode: 'WXYZ-ABCD-EFGH-JKMN' }],
    ['recoveryRules', { kind: 'invalidPassword', message: 'A senha deve ter pelo menos 15 caracteres.' }],
    ['recoveryWrong', { kind: 'wrongCode' }],
    ['recoveryBlocked', { kind: 'locked', retryAfterSeconds: 60 }],
    ['recoveryProxyLimit', { kind: 'proxyLimit' }],
    ['serverBusy', { kind: 'busy' }],
    ['appDown', { kind: 'unknown' }],
    // A 200 without the code: the password changed
    ['htmlPage', { kind: 'changedUnreadable' }],
    ['loginOk', { kind: 'unknown' }],
    // A 400 without a list of fields
    ['adminNullCharacter', { kind: 'invalid' }],
  ])('classifies the captured answer %s', async (name, expected) => {
    respondWith(capturedResponse(name))

    const result = await recoverPassword(TYPED, PASSWORD)

    expect(result).toEqual(expected)
  })

  it('cannot tell what happened without an answer', async () => {
    respondWith(new TypeError('Failed to fetch'))

    const result = await recoverPassword(TYPED, PASSWORD)

    expect(result).toEqual({ kind: 'unknown' })
  })

  it('sends nothing when the browser is offline', async () => {
    const fetchMock = respondWith(capturedResponse('recoveryOk'))
    vi.stubGlobal('navigator', { onLine: false })

    const result = await recoverPassword(TYPED, PASSWORD)

    expect(result).toEqual({ kind: 'notSent' })
    expect(fetchMock).not.toHaveBeenCalled()
  })

  it('has the field name of the backend', () => {
    // The tests run from frontend/
    const handler = readFileSync(
      resolve(
        process.cwd(),
        '../backend/src/main/java/com/santosediego/donorregistry/resources/exceptions/ResourceExceptionHandler.java',
      ),
      'utf8',
    )

    expect(handler).toContain('err.addError("newPassword", message)')
  })
})
