import { isRecoveryCode } from './recoveryCode'
import { callApi, field } from './request'
import { classifySetupError, type SetupError } from './setupErrors'

/**
 * The server computes two password hashes and may wait 3 s for a slot before each. Measured in the
 * test stack: 0.2 s alone, 0.4 s with 4 at once. 30 s leaves room for a much slower machine and stays
 * below the 60 s of the proxy. Giving up early is costly here: the account may be created anyway.
 */
export const CREATE_TIMEOUT_MS = 30_000

export type FieldErrors = { username?: string; password?: string }

export type CreateResult =
  | { kind: 'created'; recoveryCode: string }
  // Created, but the code did not arrive as promised: it cannot be shown again
  | { kind: 'createdUnreadable' }
  // The rules of username and password, in the words of the server
  | { kind: 'invalidFields'; errors: FieldErrors }
  // Nothing was sent: the browser knows it is offline
  | { kind: 'notSent' }
  // No way to know whether the account was created
  | { kind: 'unknown' }
  | Exclude<SetupError, { kind: 'noAnswer' | 'serverError' }>

export type NewAccount = { setupCode: string; username: string; password: string }

/** Never rejects. */
export async function createAdministrator(account: NewAccount): Promise<CreateResult> {
  // The only failure known to happen before the request: a fetch gives the same error for a refused
  // connection and for one that dropped after the server received everything
  if (navigator.onLine === false) {
    return { kind: 'notSent' }
  }
  const answer = await callApi('/setup/admin', { method: 'POST', json: account, timeoutMs: CREATE_TIMEOUT_MS })
  if (answer?.status === 201) {
    const recoveryCode = field(answer.body, 'recoveryCode')
    return isRecoveryCode(recoveryCode) ? { kind: 'created', recoveryCode } : { kind: 'createdUnreadable' }
  }
  if (answer && answer.status < 400) {
    return { kind: 'unknown' }
  }
  if (answer?.status === 400) {
    const errors = readFieldErrors(answer.body)
    return errors ? { kind: 'invalidFields', errors } : { kind: 'invalid' }
  }
  const error = classifySetupError(answer)
  return error.kind === 'noAnswer' || error.kind === 'serverError' ? { kind: 'unknown' } : error
}

/** The messages of each field; undefined when the body has none this screen can place. */
function readFieldErrors(body: unknown): FieldErrors | undefined {
  const list = field(body, 'errors')
  if (!Array.isArray(list)) {
    return undefined
  }
  const messages = (name: 'username' | 'password') =>
    list
      .filter((error) => field(error, 'fieldName') === name)
      .map((error) => field(error, 'message'))
      .filter((message) => typeof message === 'string')
      .join(' ')
  const errors: FieldErrors = {
    username: messages('username') || undefined,
    password: messages('password') || undefined,
  }
  return errors.username || errors.password ? errors : undefined
}
