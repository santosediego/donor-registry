import { useEffect, useRef, useState, type SubmitEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { login, type LoginResult } from '../../api/login'
import { checkSession } from '../../api/session'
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

const NOTICES = {
  proxyLimit: `${SERVER_PROBLEMS.proxyLimit.title}. ${SERVER_PROBLEMS.proxyLimit.text}`,
  busy: `${SERVER_PROBLEMS.busy.title}. ${SERVER_PROBLEMS.busy.text}`,
  // Trying again is safe: a login that did not arrive leaves nothing behind
  unreachable: 'Não foi possível falar com o servidor. Tente de novo.',
  // The login was accepted and the very next request came without a session
  notKept:
    'A senha está correta, mas o navegador não guardou o acesso. Isso acontece quando o sistema é aberto por um ' +
    'endereço http:// que não é o do próprio computador, ou quando os cookies estão bloqueados.',
}

type Errors = { username?: string; password?: string }

export function LoginForm() {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [visible, setVisible] = useState(false)
  const [errors, setErrors] = useState<Errors>({})
  const [wrong, setWrong] = useState(false)
  const [notice, setNotice] = useState<keyof typeof NOTICES>()
  const [busy, setBusy] = useState(false)
  const { locked, minutes, lock } = useLockout()
  const usernameInput = useRef<HTMLInputElement>(null)
  const passwordInput = useRef<HTMLInputElement>(null)
  // A second Enter can arrive before the screen disables the button
  const sending = useRef(false)
  // False once the person left the screen: a late answer must not pull them back
  const onScreen = useRef(true)
  const navigate = useNavigate()
  const { loginNotice } = usePendingOutcome()

  useEffect(() => {
    onScreen.current = true
    return () => {
      onScreen.current = false
    }
  }, [])

  async function show(result: LoginResult) {
    switch (result.kind) {
      case 'loggedIn': {
        setPassword('')
        // A browser may refuse the cookie (Secure, without HTTPS) and the server cannot tell
        const session = await checkSession()
        if (!onScreen.current) {
          return
        }
        if (session === 'none') {
          setNotice('notKept')
          return
        }
        void navigate('/', { replace: true })
        return
      }
      case 'wrongCredentials':
        setPassword('')
        setWrong(true)
        break
      case 'locked':
        lock(result.retryAfterSeconds)
        return
      default:
        setNotice(result.kind)
    }
    // The button lost the focus when it was disabled
    passwordInput.current?.focus()
  }

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    if (sending.current || locked) {
      return
    }
    setVisible(false)
    setWrong(false)
    setNotice(undefined)
    // Only that both are filled: what is a valid username or password is for the server to answer
    if (!username || !password) {
      setErrors({
        username: username ? undefined : 'Informe o usuário.',
        password: password ? undefined : 'Informe a senha.',
      })
      ;(username ? passwordInput : usernameInput).current?.focus()
      return
    }
    sending.current = true
    setBusy(true)
    setErrors({})
    await show(await login(username, password))
    sending.current = false
    setBusy(false)
  }

  const common = { disabled: locked, readOnly: busy, className: 'plain' }
  return (
    <Card narrow>
      <StepTitle className="title">Entrar</StepTitle>
      {loginNotice === 'passwordReset' && <Notice success>Senha redefinida. Entre com a nova senha.</Notice>}
      {loginNotice === 'sessionExpired' && <Notice>Sua sessão expirou. Entre de novo.</Notice>}
      {loginNotice === 'backupRestored' && (
        <Notice success>Backup restaurado. Entre com o usuário e a senha da instalação anterior.</Notice>
      )}
      {loginNotice === 'backupProbablyRestored' && (
        <Notice>Parece que a restauração terminou. Entre com o usuário e a senha da instalação anterior.</Notice>
      )}
      {locked && <LockNotice minutes={minutes} frees="o acesso" />}
      {notice && <Notice>{NOTICES[notice]}</Notice>}
      <form onSubmit={(event) => void submit(event)} noValidate>
        <TextField
          {...common}
          id="username"
          label="Usuário"
          error={errors.username}
          ref={usernameInput}
          value={username}
          onChange={(event) => setUsername(event.target.value)}
          autoComplete="username"
          autoCapitalize="none"
          autoCorrect="off"
          spellCheck={false}
        />
        <PasswordField
          {...common}
          id="password"
          label="Senha"
          error={errors.password}
          ref={passwordInput}
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          autoComplete="current-password"
          visible={visible}
          onToggle={() => setVisible(!visible)}
        />
        {wrong && (
          <p className="error" role="alert">
            Usuário ou senha incorretos.
          </p>
        )}
        <Button busy={busy} disabled={locked}>
          Entrar
        </Button>
      </form>
      <p className="card-link">
        <Link to="/recuperar-senha">Esqueci minha senha</Link>
      </p>
    </Card>
  )
}
