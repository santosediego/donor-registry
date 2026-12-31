import { classifyLimit, type LimitError } from './limitErrors'
import { callApi } from './request'

/**
 * The server verifies one password hash and may wait 3 s for a slot. Measured in the test stack:
 * 0.3 s at most, alone or with 4 at once. 15 s leaves room for a much slower machine.
 */
export const LOGIN_TIMEOUT_MS = 15_000

export type LoginResult =
  | { kind: 'loggedIn' }
  // Which of the two was wrong is not known, on purpose
  | { kind: 'wrongCredentials' }
  // No answer, or not one the API promises. A login that did not arrive leaves nothing behind
  | { kind: 'unreachable' }
  | LimitError

/** Never rejects. */
export async function login(username: string, password: string): Promise<LoginResult> {
  const answer = await callApi('/auth/login', {
    method: 'POST',
    json: { username, password },
    timeoutMs: LOGIN_TIMEOUT_MS,
  })
  if (answer?.status === 204) {
    return { kind: 'loggedIn' }
  }
  if (answer?.status === 401) {
    return { kind: 'wrongCredentials' }
  }
  return (answer && classifyLimit(answer)) ?? { kind: 'unreachable' }
}
