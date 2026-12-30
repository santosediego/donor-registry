// The "error" field of the two 429 answers and of the 503 of the system. It is the only server text the front
// relies on: the two 429 cannot be told apart by the status (a lock may also have 2 seconds left, like the
// proxy), and a 503 of anything else in the way says nothing about what the server did.
// The screen never shows these texts. serverErrors.test.ts compares them with the sources.

// Lock after wrong codes: ResourceExceptionHandler.tooManyAttempts (backend)
export const CODE_LOCK_ERROR = 'Muitas tentativas'

// Limit per address: location @too_many_requests of deploy/nginx/locations.conf
export const PROXY_LIMIT_ERROR = 'Muitas requisições'

// No slot to hash a password, so nothing was saved: ResourceExceptionHandler.passwordHashBusy (backend)
export const SERVER_BUSY_ERROR = 'Servidor ocupado'
