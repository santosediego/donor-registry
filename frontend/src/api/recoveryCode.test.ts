import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { describe, expect, it } from 'vitest'
import { ALPHABET, CODE_LENGTH, isRecoveryCode } from './recoveryCode'

describe('recovery code format', () => {
  it('has the alphabet and the length of the backend', () => {
    // The tests run from frontend/
    const java = readFileSync(
      resolve(process.cwd(), '../backend/src/main/java/com/santosediego/donorregistry/auth/services/RecoveryCode.java'),
      'utf8',
    )

    const alphabet = /String ALPHABET = "([^"]+)"/.exec(java)?.[1]
    const length = /int LENGTH = (\d+)/.exec(java)?.[1]

    expect([alphabet, Number(length)]).toEqual([ALPHABET, CODE_LENGTH])
  })

  it('accepts four groups of four', () => {
    expect(isRecoveryCode('ABCD-EFGH-JKMN-PQRS')).toBe(true)
  })

  it.each([
    'ABCDEFGHJKMNPQRS',
    'ABCD-EFGH-JKMN',
    'ABCD-EFGH-JKMN-PQRS-TVWX',
    'ABCD-EFGH-JKMN-PQRU',
    'abcd-efgh-jkmn-pqrs',
    'ABCD-EFGH-JKMN-PQRS ',
    '',
    undefined,
    1234,
  ])('refuses %j', (value) => {
    expect(isRecoveryCode(value)).toBe(false)
  })
})
