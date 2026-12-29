import { TIMEOUT_MS } from './timeout'

export type SetupStatus = {
  setupRequired: boolean
  canRestore: boolean
}

export type SetupStatusResult =
  | { kind: 'ok'; status: SetupStatus }
  // No answer at all, or a 5xx: with the app stopped, the proxy answers 502
  | { kind: 'unavailable' }
  // An answer that is not what the API promises
  | { kind: 'invalid' }

/** Never rejects: every failure becomes a result the page knows how to show. */
export async function fetchSetupStatus(): Promise<SetupStatusResult> {
  let response: Response
  try {
    response = await fetch('/api/setup/status', {
      headers: { Accept: 'application/json' },
      signal: AbortSignal.timeout(TIMEOUT_MS),
    })
  } catch {
    return { kind: 'unavailable' }
  }
  if (response.status >= 500) {
    return { kind: 'unavailable' }
  }
  if (!response.ok) {
    return { kind: 'invalid' }
  }
  try {
    const body: unknown = await response.json()
    return isSetupStatus(body)
      ? { kind: 'ok', status: { setupRequired: body.setupRequired, canRestore: body.canRestore } }
      : { kind: 'invalid' }
  } catch {
    return { kind: 'invalid' }
  }
}

function isSetupStatus(body: unknown): body is SetupStatus {
  return (
    typeof body === 'object' &&
    body !== null &&
    'setupRequired' in body &&
    typeof body.setupRequired === 'boolean' &&
    'canRestore' in body &&
    typeof body.canRestore === 'boolean'
  )
}
