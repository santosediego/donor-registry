// The front is served on the same origin as the API, under /api: not an address, not an environment
// variable (and the Content-Security-Policy would block any other origin)
const API_PREFIX = '/api'

/** How long a request may take before the server counts as unavailable, unless the call says otherwise. */
export const TIMEOUT_MS = 10_000

export type ApiAnswer = {
  status: number
  ok: boolean
  headers: Headers
  /** The parsed JSON body, or undefined when there is none or it is not JSON */
  body: unknown
}

type Options = {
  method?: 'POST'
  json?: unknown
  /** A body of raw bytes, sent as application/octet-stream. A Blob is not read by JavaScript */
  binary?: Blob
  headers?: Record<string, string>
  timeoutMs?: number
  /** Lets the caller give the request up; it then resolves to null, as with no answer */
  signal?: AbortSignal
}

/**
 * Never rejects: null means that no answer arrived (network failure or time limit).
 * Every request of the front goes through here.
 */
export async function callApi(path: string, options: Options = {}): Promise<ApiAnswer | null> {
  const { method, json, binary, timeoutMs = TIMEOUT_MS, signal } = options
  const headers: Record<string, string> = { ...options.headers, Accept: 'application/json' }
  if (json !== undefined) {
    headers['Content-Type'] = 'application/json'
  } else if (binary) {
    headers['Content-Type'] = 'application/octet-stream'
  }
  // One signal for the time limit and for the caller, without AbortSignal.any (too recent for older phones)
  const controller = new AbortController()
  const abort = () => controller.abort()
  const timer = setTimeout(abort, timeoutMs)
  signal?.addEventListener('abort', abort)
  if (signal?.aborted) {
    abort()
  }
  try {
    const response = await fetch(API_PREFIX + path, {
      method,
      headers,
      body: json === undefined ? binary : JSON.stringify(json),
      signal: controller.signal,
    })
    // The time limit covers the body too
    return { status: response.status, ok: response.ok, headers: response.headers, body: await readBody(response) }
  } catch {
    return null
  } finally {
    clearTimeout(timer)
    signal?.removeEventListener('abort', abort)
  }
}

async function readBody(response: Response): Promise<unknown> {
  try {
    return await response.json()
  } catch {
    return undefined
  }
}

/** A field of a JSON object; undefined when the body is not one. */
export function field(body: unknown, name: string): unknown {
  return typeof body === 'object' && body !== null ? (body as Record<string, unknown>)[name] : undefined
}
