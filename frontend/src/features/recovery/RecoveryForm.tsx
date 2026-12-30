import { useRef, useState, type SubmitEvent } from 'react'
import { Link } from 'react-router'
import { PASSWORD_MIN_LENGTH } from '../../api/accountRules'
import { isTypedRecoveryCode } from '../../api/recoveryCode'
import { recoverPassword, type RecoveryResult } from '../../api/recoverPassword'
import { Button } from '../../components/Button'
import { Card } from '../../components/Card'
import { LockNotice } from '../../components/LockNotice'
import { Notice } from '../../components/Notice'
import { PasswordField } from '../../components/PasswordField'
import { usePendingOutcome } from '../../components/PendingOutcome'
import { SERVER_PROBLEMS } from '../../components/serverProblems'
import { StepTitle } from '../../components/StepTitle'
import { TextField } from '../../components/TextField'
import { useLockout } from '../../components/useLockout'

const FORMAT_MESSAGE = 'Esse código não está no formato esperado. Ele tem 16 letras e números, em grupos de 4.'
// The server answers the same for a wrong code, a used one and no account: no reason is given here
const WRONG_CODE = 'Código de recuperação incorreto. Confira o que foi digitado ou veja "Perdeu o código?" abaixo.'

const NOTICES = {
  proxyLimit: `${SERVER_PROBLEMS.proxyLimit.title}. ${SERVER_PROBLEMS.proxyLimit.text}`,
  busy: `${SERVER_PROBLEMS.busy.title}. ${SERVER_PROBLEMS.busy.text}`,
  invalid: `${SERVER_PROBLEMS.invalid.title}. ${SERVER_PROBLEMS.invalid.text}`,
  notSent: 'Sem conexão com a rede: nada foi enviado. Tente de novo quando a conexão voltar.',
}

type Errors = { code?: string; password?: string; repeat?: string }

export function RecoveryForm() {
  const [code, setCode] = useState('')
  const [password, setPassword] = useState('')
  const [repeat, setRepeat] = useState('')
  const [visible, setVisible] = useState(false)
  const [errors, setErrors] = useState<Errors>({})
  const [notice, setNotice] = useState<keyof typeof NOTICES>()
  const [busy, setBusy] = useState(false)
  const { locked, minutes, lock } = useLockout()
  const { setPending } = usePendingOutcome()
  const codeInput = useRef<HTMLInputElement>(null)
  const passwordInput = useRef<HTMLInputElement>(null)
  const repeatInput = useRef<HTMLInputElement>(null)
  // A second Enter can arrive before the screen disables the button
  const sending = useRef(false)

  function forget() {
    setCode('')
    setPassword('')
    setRepeat('')
  }

  // What happened only once goes above the routes: it is not lost if this form has left the screen
  function show(result: RecoveryResult) {
    switch (result.kind) {
      case 'changed':
        forget()
        setPending({ screen: '/recuperar-senha', kind: 'code', recoveryCode: result.recoveryCode })
        return
      case 'changedUnreadable':
      case 'unknown':
        forget()
        setPending({ screen: '/recuperar-senha', kind: result.kind === 'unknown' ? 'unknown' : 'unreadable' })
        return
      case 'wrongCode':
        setErrors({ code: WRONG_CODE })
        codeInput.current?.focus()
        return
      case 'invalidPassword':
        setErrors({ password: result.message })
        passwordInput.current?.focus()
        return
      case 'locked':
        lock(result.retryAfterSeconds)
        return
      default:
        setNotice(result.kind)
        // The button lost the focus when it was disabled
        codeInput.current?.focus()
    }
  }

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    if (sending.current || locked) {
      return
    }
    setVisible(false)
    setNotice(undefined)
    // A wrong format would spend an attempt. The password rules are the server's
    if (!isTypedRecoveryCode(code)) {
      setErrors({ code: FORMAT_MESSAGE })
      codeInput.current?.focus()
      return
    }
    if (password !== repeat) {
      setErrors({ repeat: 'As senhas não são iguais.' })
      repeatInput.current?.focus()
      return
    }
    sending.current = true
    setBusy(true)
    setErrors({})
    const result = await recoverPassword(code, password)
    sending.current = false
    setBusy(false)
    show(result)
  }

  const common = { disabled: locked, readOnly: busy }
  return (
    <Card
      narrow
      after={
        <p className="aside">
          <strong>Perdeu o código?</strong> Sem ele não dá para trocar a senha por aqui. Quem administra o servidor pode
          redefinir o acesso. Os doadores e as configurações não são apagados.
        </p>
      }
    >
      <StepTitle className="title">Recuperar senha</StepTitle>
      <p className="lead">Digite o código de recuperação que você guardou e escolha uma senha nova.</p>
      {locked && <LockNotice minutes={minutes} frees="o acesso" />}
      {notice && <Notice>{NOTICES[notice]}</Notice>}
      <form onSubmit={(event) => void submit(event)} noValidate>
        <TextField
          {...common}
          id="recovery-code"
          label="Código de recuperação"
          hint="Pode digitar com hífens, com espaços ou tudo junto, em maiúsculas ou minúsculas."
          error={errors.code}
          ref={codeInput}
          className="recovery-input"
          value={code}
          onChange={(event) => setCode(event.target.value)}
          autoComplete="off"
          autoCapitalize="characters"
          autoCorrect="off"
          spellCheck={false}
          translate="no"
        />
        {/* No maxLength: HTML counts UTF-16 units and the server counts code points */}
        <PasswordField
          {...common}
          className="plain"
          id="new-password"
          label="Nova senha"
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
          className="plain"
          id="new-password-repeat"
          label="Repetir nova senha"
          error={errors.repeat}
          ref={repeatInput}
          value={repeat}
          onChange={(event) => setRepeat(event.target.value)}
          autoComplete="new-password"
          visible={visible}
        />
        <Button busy={busy} disabled={locked}>
          Redefinir senha
        </Button>
      </form>
      <p className="card-link">
        <Link to="/login">
          <svg className="icon" width="16" height="16" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M19 12H5m6-6-6 6 6 6" />
          </svg>
          Voltar para o login
        </Link>
      </p>
    </Card>
  )
}
