import { useEffect, useRef, useState, type SubmitEvent } from 'react'
import { MAX_PASSWORD_BYTES, passwordBytes, restoreBackup, type RestoreResult } from '../../api/restoreBackup'
import { Button } from '../../components/Button'
import { Notice } from '../../components/Notice'
import { PasswordField } from '../../components/PasswordField'
import type { LoginNotice } from '../../components/PendingOutcome'
import { SERVER_PROBLEMS } from '../../components/serverProblems'
import { isBackupPasswordTooLong, MAX_BACKUP_BYTES } from './backupFile'
import { FileField } from './FileField'
import type { Turn } from './useTurn'

export type RestoreFormProps = {
  setupCode: string
  turn: Turn
  /** The setup code held in memory stopped being accepted */
  onRejected: (attemptsLeft: number) => void
  /** There is an administrator now: the login screen takes over */
  onLogin: (notice: LoginNotice | null) => void
}

const NO_FILE = 'Escolha o arquivo de backup.'
const BIG_FILE = 'O arquivo passa de 16 MB, o limite de um backup. Escolha o arquivo gerado pelo sistema.'
const NO_PASSWORD = 'Informe a senha do backup.'
const LONG_PASSWORD = 'A senha é longa demais. Confira o que foi digitado.'

type Errors = { file?: string; password?: string }

export function RestoreForm({ setupCode, turn, onLogin }: RestoreFormProps) {
  const [file, setFile] = useState<File>()
  const [password, setPassword] = useState('')
  const [visible, setVisible] = useState(false)
  const [errors, setErrors] = useState<Errors>({})
  const [problem, setProblem] = useState<string>()
  // A new object for each request of focus: it is moved after the fields are enabled again
  const [focus, setFocus] = useState<{ on: 'file' | 'password' }>()
  const fileInput = useRef<HTMLInputElement>(null)
  const passwordInput = useRef<HTMLInputElement>(null)
  // False once the person left the screen: a late answer must not pull them back
  const onScreen = useRef(true)

  useEffect(() => {
    onScreen.current = true
    return () => {
      onScreen.current = false
    }
  }, [])

  useEffect(() => {
    if (focus) {
      ;(focus.on === 'file' ? fileInput : passwordInput).current?.focus()
    }
  }, [focus])

  function show(result: RestoreResult) {
    switch (result.kind) {
      case 'restored':
        onLogin('backupRestored')
        return
      default:
        setProblem(`${SERVER_PROBLEMS.invalid.title}. ${SERVER_PROBLEMS.invalid.text}`)
        setFocus({ on: 'password' })
    }
  }

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!turn.free()) {
      return
    }
    setVisible(false)
    setProblem(undefined)
    // Only what the server does not need to be asked about
    const found: Errors = {
      file: !file ? NO_FILE : file.size > MAX_BACKUP_BYTES ? BIG_FILE : undefined,
      password: !password ? NO_PASSWORD : passwordBytes(password) > MAX_PASSWORD_BYTES ? LONG_PASSWORD : undefined,
    }
    setErrors(found)
    if (!file || found.file || found.password) {
      setFocus({ on: found.file ? 'file' : 'password' })
      return
    }
    turn.start('restore')
    const result = await restoreBackup({ setupCode, password, file })
    if (!onScreen.current) {
      return
    }
    turn.end()
    show(result)
  }

  const busy = turn.sending === 'restore'
  const disabled = turn.locked || turn.sending !== undefined
  return (
    <>
      {problem && <Notice>{problem}</Notice>}
      <form onSubmit={(event) => void submit(event)} noValidate>
        <FileField
          id="backup-file"
          label="Arquivo de backup"
          fileName={file?.name}
          error={errors.file}
          disabled={disabled}
          ref={fileInput}
          onChoose={(chosen) => {
            setFile(chosen)
            setErrors((current) => ({ ...current, file: undefined }))
          }}
        />
        <PasswordField
          id="backup-password"
          label="Senha do backup"
          hint="A senha escolhida quando o backup foi criado."
          error={errors.password}
          ref={passwordInput}
          value={password}
          // The browser counts UTF-16 units and cuts a long paste without a word: the limit of the export
          // is kept below, which refuses the change whole. This one only stops something absurd
          maxLength={MAX_PASSWORD_BYTES}
          onChange={(event) => {
            const typed = event.target.value
            if (isBackupPasswordTooLong(typed)) {
              setErrors((current) => ({ ...current, password: LONG_PASSWORD }))
              return
            }
            setPassword(typed)
            setErrors((current) => ({ ...current, password: undefined }))
          }}
          autoComplete="off"
          className="plain"
          disabled={disabled}
          visible={visible}
          onToggle={() => setVisible(!visible)}
          toggleLabel="Mostrar senha do backup"
        />
        <Button variant="secondary" busy={busy} disabled={disabled}>
          {busy ? 'Restaurando…' : 'Restaurar backup'}
        </Button>
        <p className="visually-hidden" role="status">
          {busy ? 'Restaurando…' : ''}
        </p>
      </form>
    </>
  )
}
