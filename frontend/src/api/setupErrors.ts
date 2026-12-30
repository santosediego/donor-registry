import { classifyLimit, type LimitError } from './limitErrors'
import { field, type ApiAnswer } from './request'

/** What the /setup routes answer when they do not do what was asked. */
export type SetupError =
  // There is an administrator already (or no code is loaded)
  | { kind: 'closed' }
  | { kind: 'wrongCode'; attemptsLeft: number }
  // Lock, limit of nginx or no slot
  | LimitError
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
  const { status, body } = answer
  if (status === 404) {
    return { kind: 'closed' }
  }
  const limit = classifyLimit(answer)
  if (limit) {
    return limit
  }
  if (status >= 500) {
    return { kind: 'serverError' }
  }
  if (status === 403) {
    const attemptsLeft = field(body, 'attemptsLeft')
    return isPositiveInteger(attemptsLeft) ? { kind: 'wrongCode', attemptsLeft } : { kind: 'invalid' }
  }
  return { kind: 'invalid' }
}

function isPositiveInteger(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value > 0
}
