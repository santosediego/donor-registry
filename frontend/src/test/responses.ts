// Answers captured with the isolated test stack (status, Retry-After and body; never a request).
// One value is not the real one: the recovery code and the id of "adminCreated" were replaced by an
// obviously artificial code, in the right format, and by 1.
import responses from './responses.json'

export type Captured = keyof typeof responses

export function capturedResponse(name: Captured): Response {
  const { status, body, ...rest }: { status: number; body: string; retryAfter?: string } = responses[name]
  const headers: HeadersInit = rest.retryAfter ? { 'Retry-After': rest.retryAfter } : {}
  return new Response(status === 204 ? null : body, { status, headers })
}
