import { callApi, field, type ApiAnswer } from './request'

/**
 * There is no "who am I" route and the session cookie is HttpOnly, so the front asks a protected route:
 * the settings, which are cheap and carry no donor. The body is only checked, never kept.
 * Asking renews the idle time of the session (not its 8 hours).
 */
export type SessionState =
  | 'active'
  | 'none'
  // No answer, or not one the API promises: nothing is decided from it
  | 'unknown'

/** The 401 of a PROTECTED route: no session, or it ended. The 401 of the login means a wrong password. */
export function isSessionExpired(answer: ApiAnswer | null): boolean {
  return answer?.status === 401
}

/** Never rejects. */
export async function checkSession(): Promise<SessionState> {
  const answer = await callApi('/settings')
  if (isSessionExpired(answer)) {
    return 'none'
  }
  return answer?.status === 200 && typeof field(answer.body, 'hasLogo') === 'boolean' ? 'active' : 'unknown'
}
