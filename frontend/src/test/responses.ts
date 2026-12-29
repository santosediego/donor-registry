// Answers captured with the isolated test stack (status, Retry-After and body; never a request).
import responses from './responses.json'

export type Captured = keyof typeof responses

export function capturedResponse(name: Captured): Response {
  const { status, body, ...rest }: { status: number; body: string; retryAfter?: string } = responses[name]
  const headers: HeadersInit = rest.retryAfter ? { 'Retry-After': rest.retryAfter } : {}
  return new Response(status === 204 ? null : body, { status, headers })
}
