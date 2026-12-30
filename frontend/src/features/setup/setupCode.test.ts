import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { describe, expect, it } from 'vitest'
import { ALPHABET, CODE_LENGTH, findCodeProblem } from './setupCode'

describe('setup code format', () => {
  it('has the alphabet and the length of the backend', () => {
    // The tests run from frontend/
    const java = readFileSync(
      resolve(process.cwd(), '../backend/src/main/java/com/santosediego/donorregistry/auth/services/SetupCode.java'),
      'utf8',
    )

    const alphabet = /String ALPHABET = "([^"]+)"/.exec(java)?.[1]
    const length = /int LENGTH = (\d+)/.exec(java)?.[1]

    expect([alphabet, Number(length)]).toEqual([ALPHABET, CODE_LENGTH])
  })

  it.each(['ABCD-EFGH', 'ABCDEFGH', 'abcd-efgh', 'abcdefgh', ' ABCD EFGH ', 'ABCD\u00a0EFGH'])(
    'accepts %j',
    (typed) => {
      expect(findCodeProblem(typed)).toBeNull()
    },
  )

  it.each(['', '    ', 'ABCD-EFG', 'ABCD-EFGHJ', `ABCD${' '.repeat(60)}EFGH`])('finds a wrong length in %j', (typed) => {
    expect(findCodeProblem(typed)).toBe('length')
  })

  it.each(['ABCD-EFG0', 'ABCD-EFGO', 'ABCD-EFG1', 'ABCD-EFGI', 'ABCD-EFGL', 'ABCD_EFGH', 'ABCD-EFGſ', 'ABC0'])(
    'finds a character that no code has in %j',
    (typed) => {
      expect(findCodeProblem(typed)).toBe('character')
    },
  )
})
