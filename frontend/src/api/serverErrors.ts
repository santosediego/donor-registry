// The "error" field of the two 429 answers of the system. It is the only server text the front relies on:
// the two cannot be told apart by the status, and a lock may also have 2 seconds left, like the proxy.
// The screen never shows these texts. serverErrors.test.ts compares them with the sources.

// Lock after wrong codes: ResourceExceptionHandler.tooManyAttempts (backend)
export const CODE_LOCK_ERROR = 'Muitas tentativas'

// Limit per address: location @too_many_requests of deploy/nginx/locations.conf
export const PROXY_LIMIT_ERROR = 'Muitas requisições'
