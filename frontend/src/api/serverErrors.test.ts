import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { describe, expect, it } from 'vitest'
import { CODE_LOCK_ERROR, PROXY_LIMIT_ERROR, SERVER_BUSY_ERROR } from './serverErrors'

// The tests run from frontend/
const read = (path: string) => readFileSync(resolve(process.cwd(), '..', path), 'utf8')

describe('server error texts', () => {
  it('matches the lock of the backend', () => {
    const handler = read(
      'backend/src/main/java/com/santosediego/donorregistry/resources/exceptions/ResourceExceptionHandler.java',
    )

    const method = handler.slice(handler.indexOf('private ResponseEntity<StandardError> tooManyAttempts'))

    expect(method).toContain(`"${CODE_LOCK_ERROR}"`)
  })

  it('matches the busy server of the backend', () => {
    const handler = read(
      'backend/src/main/java/com/santosediego/donorregistry/resources/exceptions/ResourceExceptionHandler.java',
    )

    const start = handler.indexOf('public ResponseEntity<StandardError> passwordHashBusy')
    const method = handler.slice(start, handler.indexOf('@ExceptionHandler', start))

    expect(method).toContain(`"${SERVER_BUSY_ERROR}"`)
  })

  it('matches the limit per address of nginx', () => {
    const locations = read('deploy/nginx/locations.conf')

    const location = locations.slice(locations.indexOf('location @too_many_requests'))

    expect(location).toContain(`"error":"${PROXY_LIMIT_ERROR}"`)
  })
})
