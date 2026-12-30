// The format of the recovery code. The same as RecoveryCode.ALPHABET and RecoveryCode.LENGTH of the
// backend: recoveryCode.test.ts reads the Java file and fails if they differ.
export const ALPHABET = '0123456789ABCDEFGHJKMNPQRSTVWXYZ'
export const CODE_LENGTH = 16

const GROUP = `[${ALPHABET}]{4}`
const FORMATTED = new RegExp(`^${GROUP}(-${GROUP}){${CODE_LENGTH / 4 - 1}}$`)

/** True for a text the screen can show as it came: XXXX-XXXX-XXXX-XXXX. */
export function isRecoveryCode(value: unknown): value is string {
  return typeof value === 'string' && FORMATTED.test(value)
}
