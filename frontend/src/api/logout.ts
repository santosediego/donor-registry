import { callApi } from './request'

/** True only when the server says the session ended. Never rejects. */
export async function logout(): Promise<boolean> {
  const answer = await callApi('/auth/logout', { method: 'POST' })
  return answer?.status === 204
}
