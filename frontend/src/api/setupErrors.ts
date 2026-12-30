import { field, type ApiAnswer } from './request'
import { CODE_LOCK_ERROR, PROXY_LIMIT_ERROR, SERVER_BUSY_ERROR } from './serverErrors'

/** What the /setup routes answer when they do not do what was asked. */
export type SetupError =
  // There is an administrator already (or no code is loaded)
  | { kind: 'closed' }
  | { kind: 'wrongCode'; attemptsLeft: number }
  // Too many wrong codes: nothing is checked until this time has passed
  | { kind: 'locked'; retryAfterSeconds: number }
  // Too many requests from this address (nginx): a matter of seconds, and not a wrong code
  | { kind: 'proxyLimit' }
  // No slot to check a password: nothing was saved
  | { kind: 'busy' }
  // No answer at all
  | { kind: 'noAnswer' }
  // A 5xx: with the app stopped, the proxy answers 502
  | { kind: 'serverError' }
  // An answer that is not what the API promises
  | { kind: 'invalid' }

export function classifySetupError(answer: ApiAnswer | null): SetupError {
  if (answer === null) {
    return { kind: 'noAnswer' }
  }
  const { status, headers, body } = answer
  if (status === 404) {
    return { kind: 'closed' }
  }
  if (status === 503 && field(body, 'error') === SERVER_BUSY_ERROR) {
    return { kind: 'busy' }
  }
  if (status >= 500) {
    return { kind: 'serverError' }
  }
  if (status === 403) {
    const attemptsLeft = field(body, 'attemptsLeft')
    return isPositiveInteger(attemptsLeft) ? { kind: 'wrongCode', attemptsLeft } : { kind: 'invalid' }
  }
  if (status === 429) {
    const error = field(body, 'error')
    if (error === PROXY_LIMIT_ERROR) {
      return { kind: 'proxyLimit' }
    }
    const retryAfterSeconds = Number(headers.get('Retry-After'))
    return error === CODE_LOCK_ERROR && isPositiveInteger(retryAfterSeconds)
      ? { kind: 'locked', retryAfterSeconds }
      : { kind: 'invalid' }
  }
  return { kind: 'invalid' }
}

function isPositiveInteger(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value > 0
}
