import { CODE_LOCK_ERROR, PROXY_LIMIT_ERROR } from './serverErrors'
import { TIMEOUT_MS } from './timeout'

export type VerifyResult =
  | { kind: 'accepted' }
  | { kind: 'wrongCode'; attemptsLeft: number }
  // Too many wrong codes: nothing is checked until this time has passed
  | { kind: 'locked'; retryAfterSeconds: number }
  // Too many requests from this address (nginx): a matter of seconds, and not a wrong code
  | { kind: 'proxyLimit' }
  // There is an administrator already (or no code is loaded)
  | { kind: 'closed' }
  | { kind: 'unavailable' }
  | { kind: 'invalid' }

/** Never rejects. The server message is left out on purpose: the screen writes its own texts. */
export async function verifySetupCode(setupCode: string): Promise<VerifyResult> {
  let response: Response
  try {
    response = await fetch('/api/setup/code/verify', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      body: JSON.stringify({ setupCode }),
      signal: AbortSignal.timeout(TIMEOUT_MS),
    })
  } catch {
    return { kind: 'unavailable' }
  }
  if (response.status === 204) {
    return { kind: 'accepted' }
  }
  if (response.status === 404) {
    return { kind: 'closed' }
  }
  if (response.status >= 500) {
    return { kind: 'unavailable' }
  }
  if (response.status === 403) {
    const attemptsLeft = (await readBody(response)).attemptsLeft
    return typeof attemptsLeft === 'number' && Number.isInteger(attemptsLeft) && attemptsLeft > 0
      ? { kind: 'wrongCode', attemptsLeft }
      : { kind: 'invalid' }
  }
  if (response.status === 429) {
    const { error } = await readBody(response)
    if (error === PROXY_LIMIT_ERROR) {
      return { kind: 'proxyLimit' }
    }
    const retryAfterSeconds = Number(response.headers.get('Retry-After'))
    return error === CODE_LOCK_ERROR && Number.isInteger(retryAfterSeconds) && retryAfterSeconds > 0
      ? { kind: 'locked', retryAfterSeconds }
      : { kind: 'invalid' }
  }
  return { kind: 'invalid' }
}

// Empty when the body is not a JSON object
async function readBody(response: Response): Promise<{ error?: unknown; attemptsLeft?: unknown }> {
  try {
    const body: unknown = await response.json()
    return typeof body === 'object' && body !== null ? body : {}
  } catch {
    return {}
  }
}
