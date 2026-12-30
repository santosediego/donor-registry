import { useRef, useState, type SubmitEvent } from 'react'
import { createAdministrator, type CreateResult, type FieldErrors } from '../../api/createAdministrator'
import { Button } from '../../components/Button'
import { Notice } from '../../components/Notice'
import { PasswordField } from '../../components/PasswordField'
import { TextField } from '../../components/TextField'
import { PASSWORD_MIN_LENGTH, USERNAME_MAX_LENGTH, USERNAME_MIN_LENGTH } from './accountRules'
import { LockNotice } from './LockNotice'
import { SERVER_PROBLEMS } from './serverProblems'
import type { Outcome } from './SetupCodeContext'
import { useLockout } from './useLockout'

export type NewAccountFormProps = {
  setupCode: string
  /** The setup code held in memory stopped being accepted */
  onRejected: (attemptsLeft: number) => void
  onClosed: () => void
  onOutcome: (outcome: Outcome) => void
}

type Errors = FieldErrors & { repeat?: string }

export function NewAccountForm({ setupCode, onRejected, onClosed, onOutcome }: NewAccountFormProps) {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [repeat, setRepeat] = useState('')
  const [visible, setVisible] = useState(false)
  const [errors, setErrors] = useState<Errors>({})
  const [problem, setProblem] = useState<keyof typeof SERVER_PROBLEMS>()
  const [busy, setBusy] = useState(false)
  const { locked, minutes, lock } = useLockout()
  const usernameInput = useRef<HTMLInputElement>(null)
  const passwordInput = useRef<HTMLInputElement>(null)
  const repeatInput = useRef<HTMLInputElement>(null)
  // A second Enter can arrive before the screen disables the button
  const sending = useRef(false)

  function show(result: CreateResult) {
    switch (result.kind) {
      case 'created':
        onOutcome({ kind: 'code', recoveryCode: result.recoveryCode })
        return
      case 'createdUnreadable':
      case 'unknown':
        onOutcome({ kind: result.kind })
        return
      case 'closed':
        onClosed()
        return
      case 'wrongCode':
        onRejected(result.attemptsLeft)
        return
      case 'locked':
        lock(result.retryAfterSeconds)
        return
      case 'invalidFields':
        setErrors(result.errors)
        ;(result.errors.username ? usernameInput : passwordInput).current?.focus()
        return
      default:
        setProblem(result.kind === 'notSent' ? 'unavailable' : result.kind)
        // The button lost the focus when it was disabled
        usernameInput.current?.focus()
    }
  }

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    if (sending.current || locked) {
      return
    }
    setVisible(false)
    setProblem(undefined)
    // The only thing the server cannot know. Its rules are not repeated here
    if (password !== repeat) {
      setErrors({ repeat: 'As senhas não são iguais.' })
      repeatInput.current?.focus()
      return
    }
    sending.current = true
    setBusy(true)
    setErrors({})
    const result = await createAdministrator({ setupCode, username, password })
    sending.current = false
    setBusy(false)
    show(result)
  }

  const common = { disabled: locked, readOnly: busy, className: 'plain' }
  return (
    <>
      {locked && <LockNotice minutes={minutes} />}
      {problem && (
        <Notice>
          <strong>{SERVER_PROBLEMS[problem].title}.</strong> {SERVER_PROBLEMS[problem].text}
        </Notice>
      )}
      <form onSubmit={(event) => void submit(event)} noValidate>
        <TextField
          {...common}
          id="username"
          label="Usuário"
          hint={`${USERNAME_MIN_LENGTH} a ${USERNAME_MAX_LENGTH} caracteres: letras sem acento, números, ponto, hífen e sublinhado.`}
          error={errors.username}
          ref={usernameInput}
          value={username}
          onChange={(event) => setUsername(event.target.value)}
          autoComplete="username"
          autoCapitalize="none"
          autoCorrect="off"
          spellCheck={false}
        />
        {/* No maxLength: HTML counts UTF-16 units and the server counts code points */}
        <PasswordField
          {...common}
          id="password"
          label="Senha"
          hint={`Mínimo de ${PASSWORD_MIN_LENGTH} caracteres.`}
          error={errors.password}
          ref={passwordInput}
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          autoComplete="new-password"
          visible={visible}
          onToggle={() => setVisible(!visible)}
        />
        <PasswordField
          {...common}
          id="password-repeat"
          label="Repetir senha"
          error={errors.repeat}
          ref={repeatInput}
          value={repeat}
          onChange={(event) => setRepeat(event.target.value)}
          autoComplete="new-password"
          visible={visible}
        />
        <Button busy={busy} disabled={locked}>
          Criar usuário
        </Button>
        <p className="hint">Na próxima tela você recebe um código de recuperação. Ele aparece uma vez só.</p>
      </form>
    </>
  )
}
