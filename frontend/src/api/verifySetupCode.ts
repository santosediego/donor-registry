import { callApi } from './request'
import { classifySetupError, type SetupError } from './setupErrors'

export type VerifyResult =
  | { kind: 'accepted' }
  | Exclude<SetupError, { kind: 'noAnswer' | 'serverError' | 'busy' }>
  | { kind: 'unavailable' }

/** Never rejects. The server message is left out on purpose: the screen writes its own texts. */
export async function verifySetupCode(setupCode: string): Promise<VerifyResult> {
  const answer = await callApi('/setup/code/verify', { method: 'POST', json: { setupCode } })
  if (answer?.status === 204) {
    return { kind: 'accepted' }
  }
  const error = classifySetupError(answer)
  // This route checks no password, so a busy server is just one more that cannot answer
  return error.kind === 'noAnswer' || error.kind === 'serverError' || error.kind === 'busy'
    ? { kind: 'unavailable' }
    : error
}
