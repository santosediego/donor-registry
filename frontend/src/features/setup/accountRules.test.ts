import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { describe, expect, it } from 'vitest'
import { PASSWORD_MAX_LENGTH, PASSWORD_MIN_LENGTH, USERNAME_MAX_LENGTH, USERNAME_MIN_LENGTH } from './accountRules'

// The tests run from frontend/
const services = '../backend/src/main/java/com/santosediego/donorregistry/auth/services/'
const read = (file: string) => readFileSync(resolve(process.cwd(), services + file), 'utf8')
const constant = (java: string, name: string) => Number(new RegExp(`int ${name} = (\\d+)`).exec(java)?.[1])

describe('account rules shown in the hints', () => {
  it('has the username lengths of the backend', () => {
    const java = read('validation/UsernamePolicy.java')

    const lengths = [constant(java, 'MIN_LENGTH'), constant(java, 'MAX_LENGTH')]

    expect(lengths).toEqual([USERNAME_MIN_LENGTH, USERNAME_MAX_LENGTH])
  })

  it('has the password lengths of the backend', () => {
    const policy = read('validation/PasswordPolicy.java')
    // PasswordPolicy.MAX_LENGTH is the one of the hasher
    const hasher = read('PasswordHasher.java')

    const lengths = [constant(policy, 'MIN_LENGTH'), constant(hasher, 'MAX_LENGTH')]

    expect(policy).toContain('MAX_LENGTH = PasswordHasher.MAX_LENGTH;')
    expect(lengths).toEqual([PASSWORD_MIN_LENGTH, PASSWORD_MAX_LENGTH])
  })
})
