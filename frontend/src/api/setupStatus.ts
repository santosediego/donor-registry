import { callApi } from './request'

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
  const answer = await callApi('/setup/status')
  if (answer === null || answer.status >= 500) {
    return { kind: 'unavailable' }
  }
  const { ok, body } = answer
  return ok && isSetupStatus(body)
    ? { kind: 'ok', status: { setupRequired: body.setupRequired, canRestore: body.canRestore } }
    : { kind: 'invalid' }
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
