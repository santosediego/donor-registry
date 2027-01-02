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

// Written here from the kind of the answer, never copied from the server. Where each one is shown:
// under the field that is at fault, or in a notice when neither is
const FILE_ERRORS = {
  notABackup: 'Este arquivo não é um backup do Registro de Doadores. Escolha o arquivo terminado em .drbak.',
  tooLarge: 'O arquivo é grande demais para o servidor. Escolha o arquivo gerado pelo sistema.',
}

const PASSWORD_ERRORS = {
  wrongPassword:
    'A senha do backup está incorreta ou o arquivo foi alterado. Confira a senha; se estiver certa, use outra ' +
    'cópia do arquivo.',
}

// Sending the same again would change nothing
const REFUSALS = {
  hasDonors: 'Este sistema já tem doadores; não dá para restaurar um backup aqui. Use uma instalação nova.',
  newerVersion: 'Este backup foi criado por uma versão mais nova do sistema. Atualize o sistema e tente de novo.',
  invalidData:
    'O backup tem dados que o sistema não aceita, e nada foi restaurado. Gere um novo backup ou fale com quem ' +
    'cuida do sistema.',
  tooMuchData: 'Os dados do backup passam do limite da restauração. Fale com quem cuida do sistema.',
}

// The same file and password may work in a moment
const LATER = {
  busy: 'O servidor está ocupado. Espere alguns segundos e tente de novo.',
  notSent: 'Você está sem conexão, e nada foi enviado. Conecte-se e tente de novo.',
}

export function RestoreForm({ setupCode, turn, onRejected, onLogin }: RestoreFormProps) {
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
      case 'closed':
        onLogin(null)
        return
      case 'wrongCode':
        onRejected(result.attemptsLeft)
        return
      case 'locked':
        turn.lock(result.retryAfterSeconds)
        return
      case 'notABackup':
      case 'tooLarge':
        setErrors({ file: FILE_ERRORS[result.kind] })
        setFocus({ on: 'file' })
        return
      case 'wrongPassword':
        setErrors({ password: PASSWORD_ERRORS[result.kind] })
        setFocus({ on: 'password' })
        return
      case 'hasDonors':
      case 'newerVersion':
      case 'invalidData':
      case 'tooMuchData':
        setPassword('')
        setProblem(REFUSALS[result.kind])
        setFocus({ on: 'file' })
        return
      case 'busy':
      case 'notSent':
        setProblem(LATER[result.kind])
        setFocus({ on: 'password' })
        return
      default:
        setProblem(`${SERVER_PROBLEMS.unavailable.title}. ${SERVER_PROBLEMS.unavailable.text}`)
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
