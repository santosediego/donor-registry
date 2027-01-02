/** The largest backup the server makes and restores: app.backup.max-file-size, 16MB. */
export const MAX_BACKUP_BYTES = 16 * 1024 * 1024

/** The longest password the export accepts for a backup (PasswordPolicy), in characters after NFC. */
export const BACKUP_PASSWORD_MAX_LENGTH = 128

/** Counted as the server counts when the backup is made: code points of the NFC form. */
export function isBackupPasswordTooLong(password: string): boolean {
  return [...password.normalize('NFC')].length > BACKUP_PASSWORD_MAX_LENGTH
}
