// Answers captured with the isolated test stack (status, Retry-After and body; never a request).
// One value is not the real one: the recovery code and the id of "adminCreated" were replaced by an
// obviously artificial code, in the right format, and by 1. The same in "recoveryOk" (the 200 of the
// recovery): its code is WXYZ-ABCD-EFGH-JKMN. No Set-Cookie value was kept.
// The "restore..." answers are real too (the fractions of second of the timestamps were zeroed).
// The "donors..." answers hold only fictitious donors (invented names, CPFs from the check digit algorithm).
import responses from './responses.json'

export type Captured = keyof typeof responses

export function capturedResponse(name: Captured): Response {
  const { status, body, ...rest }: { status: number; body: string; retryAfter?: string } = responses[name]
  const headers: HeadersInit = rest.retryAfter ? { 'Retry-After': rest.retryAfter } : {}
  return new Response(status === 204 ? null : body, { status, headers })
}
