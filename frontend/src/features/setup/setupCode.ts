// The format of the setup code. The same as SetupCode.ALPHABET and SetupCode.LENGTH of the backend:
// setupCode.test.ts reads the Java file and fails if they differ.
export const ALPHABET = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789'
export const CODE_LENGTH = 8

// The backend does not even look at a longer text
const MAX_TEXT_LENGTH = 64

export type CodeProblem = 'length' | 'character'

/**
 * Null when the server would take the text as a code. Every other text counts there as a wrong
 * attempt, so it is not sent. Hyphens, spaces and case do not matter.
 */
export function findCodeProblem(typed: string): CodeProblem | null {
  const characters = typed.replace(/[-\s]/g, '')
  // Only ASCII letters and digits before changing the case: some other characters turn into them
  const allowed = (c: string) => /^[A-Za-z0-9]$/.test(c) && ALPHABET.includes(c.toUpperCase())
  if (![...characters].every(allowed)) {
    return 'character'
  }
  return characters.length === CODE_LENGTH && typed.length <= MAX_TEXT_LENGTH ? null : 'length'
}
