import { useEffect, useRef, useState, type SubmitEvent } from 'react'
import { MAX_PASSWORD_BYTES, passwordBytes, restoreBackup, type RestoreResult } from '../../api/restoreBackup'
import { fetchSetupStatus } from '../../api/setupStatus'
import { Button } from '../../components/Button'
import { Notice } from '../../components/Notice'
import { PasswordField } from '../../components/PasswordField'
import type { LoginNotice } from '../../components/PendingOutcome'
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

// An upload still on the way after this long looks stuck: say that it may take minutes
const SLOW_SEND_AFTER_MS = 10_000
const SLOW_SEND = 'Enviando o arquivo. Numa conexão lenta isso pode levar alguns minutos.'

// The restoration may have happened: none of these says it failed
const DOUBT = {
  stillOpen:
    'Não foi possível saber se o servidor terminou, e nada foi confirmado. Espere um pouco e tente de novo. ' +
    'Se o arquivo mudou de lugar, escolha-o outra vez.',
  noStatus:
    'Não foi possível falar com o servidor para saber se a restauração terminou. Aguarde um instante e tente de novo.',
}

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
  hasDonors: 'Este sistema já tem doadores, então não dá para restaurar um backup aqui.',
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
  // A request whose answer never told what happened
  const [doubtful, setDoubtful] = useState(false)
  const [slow, setSlow] = useState(false)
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

  function show(result: Exclude<RestoreResult, { kind: 'noAnswer' | 'unexpected' }>) {
    // These three say nothing about an earlier request that got no answer: the doubt stays
    if (result.kind !== 'busy' && result.kind !== 'notSent' && result.kind !== 'locked') {
      setDoubtful(false)
    }
    switch (result.kind) {
      case 'restored':
        onLogin('backupRestored')
        return
      case 'closed':
        // After a doubt, the administrator is most likely the one the lost request brought
        onLogin(doubtful ? 'backupProbablyRestored' : null)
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
    }
  }

  /** The answer was lost or made no sense: only the server knows whether the backup is in. */
  async function askServer() {
    const status = await fetchSetupStatus()
    if (!onScreen.current) {
      return
    }
    if (status.kind === 'ok' && !status.status.setupRequired) {
      onLogin('backupProbablyRestored')
      return
    }
    turn.end()
    setDoubtful(true)
    setProblem(status.kind === 'ok' ? DOUBT.stillOpen : DOUBT.noStatus)
    setFocus({ on: 'password' })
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
    const slowTimer = window.setTimeout(() => setSlow(true), SLOW_SEND_AFTER_MS)
    const result = await restoreBackup({ setupCode, password, file })
    window.clearTimeout(slowTimer)
    setSlow(false)
    if (!onScreen.current) {
      return
    }
    if (result.kind === 'noAnswer' || result.kind === 'unexpected') {
      // Still "sending" while asking: no second restoration before the server says how things are
      await askServer()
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
          {busy ? 'Restaurando…' : doubtful ? 'Tentar de novo' : 'Restaurar backup'}
        </Button>
        <p className="hint" aria-live="polite">
          {slow ? SLOW_SEND : ''}
        </p>
        <p className="visually-hidden" role="status">
          {busy ? 'Restaurando…' : ''}
        </p>
      </form>
    </>
  )
}
