import { classifyLimit, type LimitError } from './limitErrors'
import { isRecoveryCode } from './recoveryCode'
import { callApi, field } from './request'

/**
 * The server verifies one hash and computes two, and may wait 3 s for a slot before each. Measured in the
 * test stack: 0.3 s at most, alone or with 4 at once. 30 s stays below the 60 s of the proxy. Giving up
 * early is costly here: the password may change anyway, and the new code is lost.
 */
export const RECOVERY_TIMEOUT_MS = 30_000

export type RecoveryResult =
  | { kind: 'changed'; recoveryCode: string }
  // Changed, but the new code did not arrive as promised: it cannot be shown again
  | { kind: 'changedUnreadable' }
  // The rules of the password, in the words of the server. The code was not used up
  | { kind: 'invalidPassword'; message: string }
  // Wrong, already used or no account: one answer for all
  | { kind: 'wrongCode' }
  // Nothing was sent: the browser knows it is offline
  | { kind: 'notSent' }
  // No way to know whether the password changed
  | { kind: 'unknown' }
  // Refused, in a way this front does not understand: nothing changed
  | { kind: 'invalid' }
  | LimitError

/** Never rejects. */
export async function recoverPassword(recoveryCode: string, newPassword: string): Promise<RecoveryResult> {
  // The only failure known to happen before the request (see createAdministrator)
  if (navigator.onLine === false) {
    return { kind: 'notSent' }
  }
  const answer = await callApi('/auth/recovery', {
    method: 'POST',
    json: { recoveryCode, newPassword },
    timeoutMs: RECOVERY_TIMEOUT_MS,
  })
  if (answer?.status === 200) {
    const next = field(answer.body, 'recoveryCode')
    return isRecoveryCode(next) ? { kind: 'changed', recoveryCode: next } : { kind: 'changedUnreadable' }
  }
  if (!answer || answer.status < 400) {
    return { kind: 'unknown' }
  }
  if (answer.status === 400) {
    const message = passwordMessage(answer.body)
    return message ? { kind: 'invalidPassword', message } : { kind: 'invalid' }
  }
  if (answer.status === 403) {
    return { kind: 'wrongCode' }
  }
  return classifyLimit(answer) ?? { kind: answer.status >= 500 ? 'unknown' : 'invalid' }
}

/** The messages of the field "newPassword"; empty when the body has none. */
function passwordMessage(body: unknown): string {
  const errors = field(body, 'errors')
  if (!Array.isArray(errors)) {
    return ''
  }
  return errors
    .filter((error) => field(error, 'fieldName') === 'newPassword')
    .map((error) => field(error, 'message'))
    .filter((message) => typeof message === 'string')
    .join(' ')
}
