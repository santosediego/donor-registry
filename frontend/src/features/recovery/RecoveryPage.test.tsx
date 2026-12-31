// @vitest-environment jsdom
import { act, cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Link, MemoryRouter, useNavigate } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { App } from '../../App'
import { capturedResponse, type Captured } from '../../test/responses'

const CODE_TITLE = 'Guarde seu novo código de recuperação'
// Artificial: the one of the captured 200
const NEW_CODE = 'WXYZ-ABCD-EFGH-JKMN'
const TYPED = 'abcd efgh jkmn pqrs'
const PASSWORD = 'uma senha nova só de teste'
const RESET = 'Senha redefinida. Entre com a nova senha.'
const UNKNOWN_TITLE = 'Não foi possível confirmar se a senha foi trocada'

/** What the fake server answers on each route; undefined is a network failure. */
let routes: Record<string, Captured | undefined>
let sent: string[]
/** Set to hold the answer of the recovery until it is called */
let hold: Promise<void> | undefined

beforeEach(() => {
  routes = {
    '/api/setup/status': 'statusDone',
    '/api/settings': 'sessionNone',
    '/api/auth/login': 'loginOk',
    '/api/auth/recovery': 'recoveryOk',
    '/api/donors?page=0&size=10': 'donorsPage',
  }
  sent = []
  hold = undefined
  vi.stubGlobal('fetch', async (url: string, init?: RequestInit) => {
    const name = routes[url]
    if (url === '/api/auth/recovery') {
      sent.push(String(init?.body))
      await hold
    }
    if (!name) {
      throw new TypeError('Failed to fetch')
    }
    return capturedResponse(name)
  })
})

afterEach(() => {
  cleanup()
  vi.useRealTimers()
  vi.unstubAllGlobals()
  vi.restoreAllMocks()
  sessionStorage.clear()
  localStorage.clear()
})

/** Ways around that the screens do not offer: the back button and typed addresses. */
function Around() {
  const navigate = useNavigate()
  return (
    <>
      <button onClick={() => void navigate(-1)}>voltar do navegador</button>
      <Link to="/">ir ao início</Link>
      <Link to="/login">ir ao login</Link>
      <Link to="/setup">ir ao setup</Link>
    </>
  )
}

function open(...entries: string[]) {
  render(
    <MemoryRouter initialEntries={entries.length ? entries : ['/recuperar-senha']}>
      <Around />
      <App />
    </MemoryRouter>,
  )
}

const heading = (name: string) => screen.findByRole('heading', { name })
const code = () => screen.getByLabelText<HTMLInputElement>('Código de recuperação')
const password = () => screen.getByLabelText<HTMLInputElement>('Nova senha')
const repeat = () => screen.getByLabelText<HTMLInputElement>('Repetir nova senha')
const send = () => screen.getByRole<HTMLButtonElement>('button', { name: 'Redefinir senha' })
const proceed = () => screen.getByRole<HTMLButtonElement>('button', { name: 'Continuar' })
const kept = () => screen.getByRole('checkbox', { name: 'Anotei o código em um lugar seguro' })
const errorOf = (input: HTMLInputElement) =>
  input.getAttribute('aria-invalid') ? document.getElementById(`${input.id}-message`)!.textContent : null

async function fill(typed = TYPED, secret = PASSWORD, again = secret) {
  const user = userEvent.setup()
  await heading('Recuperar senha')
  if (typed) {
    await user.type(code(), typed)
  }
  await user.type(password(), secret)
  await user.type(repeat(), again)
  await user.click(send())
  return user
}

async function reachCode(...entries: string[]) {
  open(...entries)
  const user = await fill()
  await heading(CODE_TITLE)
  return user
}

describe('routes of the recovery', () => {
  it.each(['sessionNone', 'sessionActive'] as const)('shows the form with %s', async (session) => {
    routes['/api/settings'] = session

    open()

    expect(await heading('Recuperar senha')).toBeTruthy()
  })

  it('sends a new installation to the setup', async () => {
    routes['/api/setup/status'] = 'statusNew'

    open()

    expect(await heading('Informe o código de configuração')).toBeTruthy()
  })

  it('is reached from the login and goes back to it', async () => {
    const user = userEvent.setup()
    open('/login')

    await user.click(await screen.findByRole('link', { name: 'Esqueci minha senha' }))
    await heading('Recuperar senha')
    await user.click(screen.getByRole('link', { name: 'Voltar para o login' }))

    expect(await heading('Entrar')).toBeTruthy()
  })
})

describe('recovery form', () => {
  it('says what the fields are for and keeps them empty', async () => {
    open()
    await heading('Recuperar senha')

    expect([code().value, code().autocomplete, code().getAttribute('translate')]).toEqual(['', 'off', 'no'])
    expect([password().autocomplete, repeat().autocomplete]).toEqual(['new-password', 'new-password'])
    expect(document.body.textContent).toContain('Os doadores e as configurações não são apagados.')
    expect(document.body.textContent).not.toContain('administrador')
  })

  it.each(['', 'abcd efgh jkmn', 'ABCD-EFGH-JKMN-PQRU'])(
    'sends nothing with the code %j, which cannot be one',
    async (typed) => {
      open()

      await fill(typed)

      expect(sent).toEqual([])
      expect(errorOf(code())).toBe(
        'Esse código não está no formato esperado. Ele tem 16 letras e números, em grupos de 4.',
      )
      expect(document.activeElement).toBe(code())
    },
  )

  it('sends nothing when the two passwords differ', async () => {
    open()

    await fill(TYPED, PASSWORD, `${PASSWORD}!`)

    expect(sent).toEqual([])
    expect(errorOf(repeat())).toBe('As senhas não são iguais.')
  })

  it('sends the code as it was typed', async () => {
    open()

    await fill()
    await heading(CODE_TITLE)

    expect(sent).toEqual([JSON.stringify({ recoveryCode: TYPED, newPassword: PASSWORD })])
  })

  it('puts the rule of the server under the new password', async () => {
    routes['/api/auth/recovery'] = 'recoveryRules'
    open()

    await fill()
    await screen.findByRole('alert')

    expect(errorOf(password())).toBe('A senha deve ter pelo menos 15 caracteres.')
    expect([errorOf(code()), errorOf(repeat())]).toEqual([null, null])
  })

  it('says the code is wrong without saying why', async () => {
    routes['/api/auth/recovery'] = 'recoveryWrong'
    open()

    await fill()
    await screen.findByRole('alert')

    expect(errorOf(code())).toBe(
      'Código de recuperação incorreto. Confira o que foi digitado ou veja "Perdeu o código?" abaixo.',
    )
    expect(document.activeElement).toBe(code())
  })

  it('locks for the minutes of the server and unlocks by itself', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true })
    routes['/api/auth/recovery'] = 'recoveryBlocked'
    open()

    await fill()
    const alert = await screen.findByRole('alert')

    expect(alert.textContent).toContain('Tente de novo em 1 minuto.')
    expect([code().disabled, password().disabled, repeat().disabled, send().disabled]).toEqual([true, true, true, true])

    await act(() => vi.advanceTimersByTimeAsync(61_000))

    expect([code().disabled, send().disabled]).toEqual([false, false])
  })

  it.each([
    ['recoveryProxyLimit', 'Muitos pedidos seguidos. Espere alguns segundos.'],
    ['serverBusy', 'O servidor está ocupado verificando senhas. Tente de novo em alguns segundos.'],
  ] as const)('says what happened with %s, without locking', async (answer, text) => {
    routes['/api/auth/recovery'] = answer
    open()

    await fill()

    expect((await screen.findByRole('alert')).textContent).toBe(text)
    expect([code().disabled, send().disabled]).toEqual([false, false])
  })

  it('says nothing was sent when the browser is offline', async () => {
    open()
    await heading('Recuperar senha')
    vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(false)

    await fill()

    expect((await screen.findByRole('alert')).textContent).toContain('nada foi enviado')
    expect(sent).toEqual([])
  })

  it('shows both passwords with one button and hides them when sending', async () => {
    routes['/api/auth/recovery'] = 'recoveryWrong'
    open()
    await heading('Recuperar senha')
    const user = userEvent.setup()
    await user.type(code(), TYPED)
    await user.type(password(), PASSWORD)
    await user.type(repeat(), PASSWORD)

    await user.click(screen.getByRole('button', { name: 'Mostrar senha' }))
    const shown = [password().type, repeat().type]
    await user.click(send())
    await screen.findByRole('alert')

    expect(shown).toEqual(['text', 'text'])
    expect([password().type, repeat().type]).toEqual(['password', 'password'])
  })
})

describe('when the result is not known', () => {
  it.each(['appDown', undefined] as const)('does not call it a failure with %s', async (answer) => {
    routes['/api/auth/recovery'] = answer
    open()

    await fill()

    expect(await heading(UNKNOWN_TITLE)).toBeTruthy()
    expect(document.body.textContent).toContain('O servidor pode ainda estar terminando o pedido.')
    expect(document.body.textContent).toContain('a troca pode ter sido feita')
    expect(document.body.textContent).not.toMatch(/falhou|tente de novo/i)
  })

  it('says the password changed when only the code could not be read', async () => {
    routes['/api/auth/recovery'] = 'htmlPage'
    open()

    await fill()

    expect(await heading('A senha foi trocada, mas não deu para ler o código novo')).toBeTruthy()
  })

  it('leaves for the login with its button, without the notice of success', async () => {
    routes['/api/auth/recovery'] = 'appDown'
    open()
    const user = await fill()
    await heading(UNKNOWN_TITLE)

    await user.click(screen.getByRole('button', { name: 'Ir para o login' }))

    expect(await heading('Entrar')).toBeTruthy()
    expect(screen.queryByText(RESET)).toBeNull()
  })
})

describe('the new recovery code', () => {
  it('is shown with the focus on the title, and without the form', async () => {
    await reachCode()

    expect(screen.getByText(NEW_CODE).className).toBe('recovery-code')
    expect(screen.queryByLabelText('Nova senha')).toBeNull()
    expect(document.activeElement).toBe(screen.getByRole('heading', { name: CODE_TITLE }))
  })

  it.each(['voltar do navegador', 'ir ao início', 'ir ao login', 'ir ao setup'])(
    'is still on the screen after "%s"',
    async (way) => {
      const user = await reachCode('/login', '/recuperar-senha')

      await user.click(screen.getByText(way))
      // Time for the other screen to ask the server and, if it could, replace the code
      await act(() => new Promise((resolve) => setTimeout(resolve, 50)))

      expect(screen.getByText(NEW_CODE)).toBeTruthy()
    },
  )

  it('is not lost when the person leaves while the answer is on its way', async () => {
    let answer = () => {}
    hold = new Promise((resolve) => {
      answer = () => resolve()
    })
    open()
    const user = await fill()
    await user.click(screen.getByRole('link', { name: 'Voltar para o login' }))
    await heading('Entrar')

    await act(async () => answer())

    expect(await screen.findByText(NEW_CODE)).toBeTruthy()
  })

  it('only continues with the box checked, then says so on the login', async () => {
    const user = await reachCode()
    const before = proceed().disabled

    await user.click(kept())
    await user.click(proceed())

    expect(before).toBe(true)
    expect(await heading('Entrar')).toBeTruthy()
    expect(screen.getByRole('status').textContent).toBe(RESET)
    expect(document.body.textContent).not.toContain(NEW_CODE)
  })

  it('drops the notice after leaving the login, also by coming back to it', async () => {
    const user = await reachCode()
    await user.click(kept())
    await user.click(proceed())
    await screen.findByText(RESET)

    await user.click(screen.getByRole('link', { name: 'Esqueci minha senha' }))
    await heading('Recuperar senha')
    await user.click(screen.getByText('voltar do navegador'))

    await heading('Entrar')
    expect(screen.queryByText(RESET)).toBeNull()
  })

  it('drops the notice after logging in', async () => {
    const user = await reachCode()
    await user.click(kept())
    await user.click(proceed())
    await screen.findByText(RESET)
    routes['/api/settings'] = 'sessionNone'
    await user.type(screen.getByLabelText('Usuário'), 'maria.teste')
    await user.type(screen.getByLabelText('Senha'), PASSWORD)
    routes['/api/settings'] = 'sessionActive'

    await user.click(screen.getByRole('button', { name: 'Entrar' }))
    await heading('Doadores')
    routes['/api/settings'] = 'sessionNone'
    await user.click(screen.getByText('ir ao login'))

    await heading('Entrar')
    expect(screen.queryByText(RESET)).toBeNull()
  })

  it.each(['/login', '/login?redefinida=1', '/login#redefinida'])(
    'does not take the notice from the address %s, nor keeps it after a reload',
    async (address) => {
      // Also in the address of the window, which the router of the tests does not move
      window.history.replaceState(null, '', address)

      open(address)

      await heading('Entrar')

      expect(screen.queryByText(RESET)).toBeNull()
      window.history.replaceState(null, '', '/')
    },
  )

  it('keeps the password and both codes out of storage, cookies, address, title and console', async () => {
    const consoles = (['log', 'info', 'warn', 'error', 'debug'] as const).map((level) => vi.spyOn(console, level))
    const places = () =>
      JSON.stringify([
        { ...sessionStorage },
        { ...localStorage },
        document.cookie,
        window.location.href,
        window.history.state,
        document.title,
        consoles.flatMap((spy) => spy.mock.calls),
      ])

    const user = await reachCode()
    const onTheCode = places()
    await user.click(kept())
    await user.click(proceed())
    await screen.findByText(RESET)

    for (const seen of [onTheCode, places()]) {
      expect(seen).not.toContain(PASSWORD)
      expect(seen).not.toContain(TYPED)
      expect(seen).not.toContain(NEW_CODE)
    }
  })
})
