import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { describe, expect, it } from 'vitest'
import { ALPHABET, CODE_LENGTH, isRecoveryCode, isTypedRecoveryCode, MAX_TYPED_LENGTH } from './recoveryCode'

// The tests run from frontend/
const readJava = () =>
  readFileSync(
    resolve(process.cwd(), '../backend/src/main/java/com/santosediego/donorregistry/auth/services/RecoveryCode.java'),
    'utf8',
  )

describe('recovery code format', () => {
  it('has the alphabet and the length of the backend', () => {
    const java = readJava()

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

describe('typed recovery code', () => {
  it('reads the text as the backend does', () => {
    const java = readJava()

    const limit = /int MAX_TEXT_LENGTH = (\d+)/.exec(java)?.[1]

    expect(Number(limit)).toBe(MAX_TYPED_LENGTH)
    // The rules isTypedRecoveryCode copies: if one changes, it must change too
    expect(java).toContain("case 'O' -> '0';")
    expect(java).toContain("case 'I', 'L' -> '1';")
    expect(java).toContain("return c == '-' || Character.isWhitespace(c) || Character.isSpaceChar(c);")
    expect(java).toContain("return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');")
  })

  it.each([
    ['as shown', 'ABCD-EFGH-JKMN-PQRS'],
    ['with nothing between the groups', 'ABCDEFGHJKMNPQRS'],
    ['with spaces', ' ABCD EFGH JKMN PQRS '],
    ['with tabs and line breaks', 'ABCD\tEFGH\r\nJKMN\tPQRS'],
    ['with non-breaking spaces', 'ABCD\u00a0EFGH\u2007JKMN\u202fPQRS'],
    ['in lower case', 'abcd-efgh-jkmn-pqrs'],
    ['with O for 0', 'OoCD-EFGH-JKMN-PQRS'],
    ['with I and L for 1', 'IiLl-EFGH-JKMN-PQRS'],
    ['with exactly 64 characters', 'ABCD-EFGH-JKMN-PQRS'.padEnd(64, ' ')],
  ])('takes a code %s', (_, typed) => {
    expect(isTypedRecoveryCode(typed)).toBe(true)
  })

  it.each([
    ['empty', ''],
    ['one short', 'ABCD-EFGH-JKMN-PQR'],
    ['one long', 'ABCD-EFGH-JKMN-PQRST'],
    ['with a U', 'ABCD-EFGH-JKMN-PQRU'],
    ['with an accent', 'ABCD-EFGH-JKMN-PQRÁ'],
    ['with a symbol', 'ABCD-EFGH-JKMN-PQR*'],
    ['with an underscore', 'ABCD_EFGH_JKMN_PQRS'],
    ['with a long s, which is S in upper case', 'ABCD-EFGH-JKMN-PQRſ'],
    ['with a zero width mark, not a space in Java', 'ABCD\ufeffEFGH-JKMN-PQRS'],
    ['with 65 characters', 'ABCD-EFGH-JKMN-PQRS'.padEnd(65, ' ')],
  ])('refuses a code %s', (_, typed) => {
    expect(isTypedRecoveryCode(typed)).toBe(false)
  })
})
