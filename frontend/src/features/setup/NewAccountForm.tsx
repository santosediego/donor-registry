import { useRef, useState, type SubmitEvent } from 'react'
import { PASSWORD_MIN_LENGTH, USERNAME_MAX_LENGTH, USERNAME_MIN_LENGTH } from '../../api/accountRules'
import { createAdministrator, type CreateResult, type FieldErrors } from '../../api/createAdministrator'
import { Button } from '../../components/Button'
import { LockNotice } from '../../components/LockNotice'
import { Notice } from '../../components/Notice'
import { PasswordField } from '../../components/PasswordField'
import { SERVER_PROBLEMS } from '../../components/serverProblems'
import { TextField } from '../../components/TextField'
import type { Outcome } from './SetupCodeContext'
import type { Turn } from './useTurn'

export type NewAccountFormProps = {
  setupCode: string
  /** The setup code held in memory stopped being accepted */
  onRejected: (attemptsLeft: number) => void
  onClosed: () => void
  onOutcome: (outcome: Outcome) => void
  turn: Turn
  /** False when the screen shows the notice of the lock by itself */
  lockNotice: boolean
}

type Errors = FieldErrors & { repeat?: string }

export function NewAccountForm({ setupCode, onRejected, onClosed, onOutcome, turn, lockNotice }: NewAccountFormProps) {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [repeat, setRepeat] = useState('')
  const [visible, setVisible] = useState(false)
  const [errors, setErrors] = useState<Errors>({})
  const [problem, setProblem] = useState<keyof typeof SERVER_PROBLEMS>()
  const usernameInput = useRef<HTMLInputElement>(null)
  const passwordInput = useRef<HTMLInputElement>(null)
  const repeatInput = useRef<HTMLInputElement>(null)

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
        turn.lock(result.retryAfterSeconds)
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
    if (!turn.free()) {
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
    turn.start('create')
    setErrors({})
    const result = await createAdministrator({ setupCode, username, password })
    turn.end()
    show(result)
  }

  const busy = turn.sending === 'create'
  // Locked, or the other card is sending
  const disabled = turn.locked || turn.sending === 'restore'
  const common = { disabled, readOnly: busy, className: 'plain' }
  return (
    <>
      {lockNotice && turn.locked && <LockNotice minutes={turn.minutes} />}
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
        <Button busy={busy} disabled={disabled}>
          Criar usuário
        </Button>
      </form>
    </>
  )
}
