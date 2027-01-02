import { callApi, field } from './request'
import { HUGE_BACKUP_ERROR, INVALID_BACKUP_ERROR, NEWER_BACKUP_ERROR, NOT_A_BACKUP_MESSAGE } from './serverErrors'
import { classifySetupError } from './setupErrors'

/** What the server accepts, in UTF-8 bytes (BackupRestoreService.MAX_PASSWORD_BYTES). */
export const MAX_PASSWORD_BYTES = 1024

/**
 * The server answers in less than 1 s (measured with 1,000 donors), but this limit covers the upload too
 * (3 MB at 400 kbit/s take about 60 s) and has to pass the 60 s the proxy waits before its 504.
 */
export const RESTORE_TIMEOUT_MS = 120_000

export type RestoreResult =
  | { kind: 'restored' }
  // The server cannot tell a wrong password from an altered file
  | { kind: 'wrongPassword' }
  | { kind: 'notABackup' }
  | { kind: 'newerVersion' }
  | { kind: 'invalidData' }
  | { kind: 'tooMuchData' }
  // The file or the request is over the size limit of the app or of the proxy
  | { kind: 'tooLarge' }
  | { kind: 'hasDonors' }
  // There is an administrator already
  | { kind: 'closed' }
  | { kind: 'wrongCode'; attemptsLeft: number }
  | { kind: 'locked'; retryAfterSeconds: number }
  // Another backup is being processed
  | { kind: 'busy' }
  // Nothing was sent: the browser knows it is offline
  | { kind: 'notSent' }
  // No answer or a 5xx: the restoration may have happened
  | { kind: 'noAnswer' }
  // An answer that is not what the API promises: the restoration may have happened
  | { kind: 'unexpected' }

export type Restoration = { setupCode: string; password: string; file: Blob }

export function passwordBytes(password: string): number {
  return new TextEncoder().encode(password).length
}

/**
 * Two bytes with the size of the password in UTF-8 (big-endian), the password and the file. The file goes
 * inside the Blob as it is: JavaScript does not read it. The password is sent as typed (the server makes
 * it NFC) and must not pass MAX_PASSWORD_BYTES.
 */
export function buildRestoreBody(password: string, file: Blob): Blob {
  const encoded = new TextEncoder().encode(password)
  const size = new Uint8Array(2)
  new DataView(size.buffer).setUint16(0, encoded.length, false)
  return new Blob([size, encoded, file])
}

/** Never rejects. The setup code goes only in its header, never in the body. */
export async function restoreBackup({ setupCode, password, file }: Restoration): Promise<RestoreResult> {
  if (navigator.onLine === false) {
    return { kind: 'notSent' }
  }
  const answer = await callApi('/setup/restore', {
    method: 'POST',
    // The server ignores spaces and hyphens, and a space that is not ASCII would make fetch refuse the header
    headers: { 'X-Setup-Code': setupCode.replace(/[-\s]/g, '') },
    binary: buildRestoreBody(password, file),
    timeoutMs: RESTORE_TIMEOUT_MS,
  })
  if (answer === null) {
    return { kind: 'noAnswer' }
  }
  const { status, body } = answer
  if (status === 200) {
    // A 200 without the counts came from something else: the status of the installation will say
    return typeof field(body, 'donors') === 'number' ? { kind: 'restored' } : { kind: 'unexpected' }
  }
  if (status === 400) {
    // Any other 400 reads as the password one: nothing was restored and the person can check and try again
    return { kind: field(body, 'message') === NOT_A_BACKUP_MESSAGE ? 'notABackup' : 'wrongPassword' }
  }
  if (status === 409) {
    return { kind: 'hasDonors' }
  }
  if (status === 413) {
    return { kind: 'tooLarge' }
  }
  if (status === 422) {
    switch (field(body, 'error')) {
      case NEWER_BACKUP_ERROR:
        return { kind: 'newerVersion' }
      case INVALID_BACKUP_ERROR:
        return { kind: 'invalidData' }
      case HUGE_BACKUP_ERROR:
        return { kind: 'tooMuchData' }
      default:
        return { kind: 'unexpected' }
    }
  }
  const error = classifySetupError(answer)
  switch (error.kind) {
    // The limit of nginx does not cover this route: this 429 is the app busy with another backup
    case 'proxyLimit':
    case 'busy':
      return { kind: 'busy' }
    case 'serverError':
    case 'noAnswer':
      return { kind: 'noAnswer' }
    case 'invalid':
      return { kind: 'unexpected' }
    default:
      return error
  }
}
