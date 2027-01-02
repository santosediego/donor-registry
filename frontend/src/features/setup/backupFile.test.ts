import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { describe, expect, it } from 'vitest'
import { BACKUP_PASSWORD_MAX_LENGTH, isBackupPasswordTooLong, MAX_BACKUP_BYTES } from './backupFile'

// The tests run from frontend/
const read = (path: string) => readFileSync(resolve(process.cwd(), '..', 'backend/src/main', path), 'utf8')

describe('limits of the restoration', () => {
  it('takes the file limit of the backend', () => {
    const properties = read('resources/application.properties')

    const megabytes = Number(/^app\.backup\.max-file-size=(\d+)MB$/m.exec(properties)?.[1])

    expect(MAX_BACKUP_BYTES).toBe(megabytes * 1024 * 1024)
  })

  it('takes the longest password of the export from the backend', () => {
    const hasher = read('java/com/santosediego/donorregistry/auth/services/PasswordHasher.java')

    const length = Number(/int MAX_LENGTH = (\d+);/.exec(hasher)?.[1])

    expect(BACKUP_PASSWORD_MAX_LENGTH).toBe(length)
  })

  it.each([
    ['128 letters', 'a'.repeat(128), false],
    ['129 letters', 'a'.repeat(129), true],
    // 256 UTF-16 units and 512 bytes, still 128 characters
    ['128 emoji', '🔑'.repeat(128), false],
    // "é" typed as "e" plus an accent is one character once in NFC
    ['128 accented letters in two parts', 'e\u0301'.repeat(128), false],
  ])('measures %s', (_name, password, expected) => {
    const result = isBackupPasswordTooLong(password)

    expect(result).toBe(expected)
  })
})
