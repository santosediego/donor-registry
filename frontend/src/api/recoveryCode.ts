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

// What a person may type: the same reading as RecoveryCode.parse of the backend. Only to spare an attempt
// with a text that cannot be a code: the front must never refuse what the server would accept, and it sends
// the text as it was typed (the server is who normalizes it).
export const MAX_TYPED_LENGTH = 64

// Character.isWhitespace or isSpaceChar of Java, and the hyphen. Not "\s", which takes other characters
// \x1c to \x1f are control characters that Java counts as space
// eslint-disable-next-line no-control-regex
const SEPARATOR = /^[-\p{Z}\t-\r\x1c-\x1f]$/u

export function isTypedRecoveryCode(text: string): boolean {
  if (text.length > MAX_TYPED_LENGTH) {
    return false
  }
  let length = 0
  for (const typed of text) {
    if (SEPARATOR.test(typed)) {
      continue
    }
    // ASCII before changing the case: other characters become ASCII in upper case
    if (!/^[0-9A-Za-z]$/.test(typed)) {
      return false
    }
    const symbol = typed.toUpperCase().replace('O', '0').replace(/[IL]/, '1')
    if (!ALPHABET.includes(symbol)) {
      return false
    }
    length++
  }
  return length === CODE_LENGTH
}
