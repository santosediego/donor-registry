import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { describe, expect, it } from 'vitest'
import {
  CODE_LOCK_ERROR,
  HUGE_BACKUP_ERROR,
  INVALID_BACKUP_ERROR,
  NEWER_BACKUP_ERROR,
  NOT_A_BACKUP_MESSAGE,
  PROXY_LIMIT_ERROR,
  SERVER_BUSY_ERROR,
} from './serverErrors'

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

  it.each([
    ['notABackup', NOT_A_BACKUP_MESSAGE],
    ['tooNew', NEWER_BACKUP_ERROR],
    ['invalidContent', INVALID_BACKUP_ERROR],
    ['tooLarge', HUGE_BACKUP_ERROR],
    // The restoration is not limited by nginx: its 429 of a busy server must keep reading as "wait a little"
    ['busy', PROXY_LIMIT_ERROR],
  ])('matches the answer of the method %s of the backup handler', (name, text) => {
    const handler = read(
      'backend/src/main/java/com/santosediego/donorregistry/backup/resources/BackupExceptionHandler.java',
    )

    const start = handler.search(new RegExp(`> ${name}\\(`))
    const end = handler.indexOf('@ExceptionHandler', start)
    const method = handler.slice(start, end === -1 ? undefined : end)

    expect(start).toBeGreaterThan(-1)
    // The Java source breaks long texts in the middle of nothing: each one is a single literal
    expect(method).toContain(`"${text}"`)
  })
})
