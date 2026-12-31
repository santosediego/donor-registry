import { field, type ApiAnswer } from './request'
import { CODE_LOCK_ERROR, PROXY_LIMIT_ERROR, SERVER_BUSY_ERROR } from './serverErrors'

/** The answers that mean "not now": nothing was checked nor saved. The same on every password route. */
export type LimitError =
  // Too many wrong attempts: nothing is checked until this time has passed
  | { kind: 'locked'; retryAfterSeconds: number }
  // Too many requests from this address (nginx): a matter of seconds, and not a wrong attempt
  | { kind: 'proxyLimit' }
  // No slot to hash a password
  | { kind: 'busy' }

/** Undefined when the answer is none of them, a 429 or a 503 of something else included. */
export function classifyLimit({ status, headers, body }: ApiAnswer): LimitError | undefined {
  const error = field(body, 'error')
  if (status === 503 && error === SERVER_BUSY_ERROR) {
    return { kind: 'busy' }
  }
  if (status !== 429) {
    return undefined
  }
  if (error === PROXY_LIMIT_ERROR) {
    return { kind: 'proxyLimit' }
  }
  const retryAfterSeconds = Number(headers.get('Retry-After'))
  return error === CODE_LOCK_ERROR && Number.isInteger(retryAfterSeconds) && retryAfterSeconds > 0
    ? { kind: 'locked', retryAfterSeconds }
    : undefined
}
