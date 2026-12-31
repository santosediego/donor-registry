// @vitest-environment jsdom
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, useNavigate } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { App } from '../../App'
import { capturedResponse, type Captured } from '../../test/responses'

const PASSWORD = 'uma senha só de teste'
const SIGNED_IN = 'Doadores'

/** What the fake server answers on each route; undefined is a network failure. */
let routes: Record<string, Captured | undefined>
let calls: string[]

beforeEach(() => {
  routes = {
    '/api/setup/status': 'statusDone',
    '/api/settings': 'sessionNone',
    '/api/auth/login': 'loginOk',
    '/api/auth/logout': 'logoutOk',
    '/api/donors?page=0&size=10': 'donorsPage',
  }
  calls = []
  vi.stubGlobal('fetch', (url: string) => {
    calls.push(url)
    const name = routes[url]
    // As the real server: once logged in there is a session, and none after leaving
    if (name === 'loginOk' && routes['/api/settings'] === 'sessionNone') {
      routes['/api/settings'] = 'sessionActive'
    }
    if (name === 'logoutOk') {
      routes['/api/settings'] = 'sessionNone'
    }
    return name ? Promise.resolve(capturedResponse(name)) : Promise.reject(new TypeError('Failed to fetch'))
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

function Back() {
  const navigate = useNavigate()
  return <button onClick={() => void navigate(-1)}>voltar do navegador</button>
}

function open(path = '/login') {
  render(
    <MemoryRouter initialEntries={[path]}>
      <Back />
      <App />
    </MemoryRouter>,
  )
}

const heading = (name: string) => screen.findByRole('heading', { name })
const username = () => screen.getByLabelText<HTMLInputElement>('Usuário')
const password = () => screen.getByLabelText<HTMLInputElement>('Senha')
const enter = () => screen.getByRole<HTMLButtonElement>('button', { name: 'Entrar' })
const logins = () => calls.filter((url) => url === '/api/auth/login').length

async function fill(name = 'maria.teste', secret = PASSWORD) {
  const user = userEvent.setup()
  await heading('Entrar')
  if (name) {
    await user.type(username(), name)
  }
  if (secret) {
    await user.type(password(), secret)
  }
  await user.click(enter())
  return user
}

describe('routes with an account', () => {
  it.each([
    ['/', 'sessionNone', 'Entrar'],
    ['/', 'sessionActive', SIGNED_IN],
    ['/login', 'sessionNone', 'Entrar'],
    ['/login', 'sessionActive', SIGNED_IN],
    ['/setup', 'sessionNone', 'Entrar'],
    ['/setup', 'sessionActive', SIGNED_IN],
  ] as const)('takes %s with %s to "%s"', async (path, session, title) => {
    routes['/api/settings'] = session

    open(path)

    expect(await heading(title)).toBeTruthy()
  })

  it('takes /login of a new installation to the setup, without asking about a session', async () => {
    routes['/api/setup/status'] = 'statusNew'

    open('/login')

    expect(await heading('Informe o código de configuração')).toBeTruthy()
    expect(calls).not.toContain('/api/settings')
  })

  it.each(['/', '/login'])('does not decide about the session on %s when the check fails', async (path) => {
    routes['/api/settings'] = undefined

    open(path)

    expect(await heading('Não consegui verificar')).toBeTruthy()
    expect(screen.queryByLabelText('Senha')).toBeNull()
    expect(screen.queryByText(SIGNED_IN)).toBeNull()
  })

  it('asks again with "Tentar de novo"', async () => {
    routes['/api/settings'] = 'appDown'
    open('/')
    await heading('Não consegui verificar')
    routes['/api/settings'] = 'sessionActive'

    await userEvent.click(screen.getByRole('button', { name: 'Tentar de novo' }))

    expect(await heading(SIGNED_IN)).toBeTruthy()
  })
})

describe('login screen', () => {
  it('starts with both fields empty, ready for a password manager', async () => {
    open()
    await heading('Entrar')

    expect([username().value, username().autocomplete, username().placeholder]).toEqual(['', 'username', ''])
    expect([password().value, password().autocomplete, password().type]).toEqual(['', 'current-password', 'password'])
    expect(document.body.textContent).not.toContain('administrador')
  })

  it.each([
    ['both', '', '', 'Usuário'],
    ['the username', '', PASSWORD, 'Usuário'],
    ['the password', 'maria.teste', '', 'Senha'],
  ])('sends nothing without %s, and goes to the field', async (_, name, secret, focused) => {
    open()

    await fill(name, secret)

    expect(logins()).toBe(0)
    expect(document.activeElement).toBe(screen.getByLabelText(focused))
  })

  it('goes to the signed in screen after the 204', async () => {
    open()

    await fill()

    expect(await heading(SIGNED_IN)).toBeTruthy()
  })

  it('keeps the username and drops the password after a 401', async () => {
    routes['/api/auth/login'] = 'loginWrong'
    open()

    await fill()

    expect((await screen.findByRole('alert')).textContent).toBe('Usuário ou senha incorretos.')
    expect([username().value, password().value]).toEqual(['maria.teste', ''])
    expect(document.activeElement).toBe(password())
    expect(screen.queryByText(SIGNED_IN)).toBeNull()
  })

  it('locks for the minutes of the server and unlocks by itself', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true })
    routes['/api/auth/login'] = 'loginBlocked'
    open()

    await fill()
    const alert = await screen.findByRole('alert')

    expect(alert.textContent).toContain('Tente de novo em 1 minuto.')
    expect([username().disabled, password().disabled, enter().disabled]).toEqual([true, true, true])

    await act(() => vi.advanceTimersByTimeAsync(61_000))

    expect([username().disabled, password().disabled, enter().disabled]).toEqual([false, false, false])
    expect(screen.queryByRole('alert')).toBeNull()
  })

  it.each([
    ['loginProxyLimit', 'Muitos pedidos seguidos. Espere alguns segundos.'],
    ['serverBusy', 'O servidor está ocupado verificando senhas. Tente de novo em alguns segundos.'],
    ['appDown', 'Não foi possível falar com o servidor. Tente de novo.'],
    [undefined, 'Não foi possível falar com o servidor. Tente de novo.'],
  ] as const)('says what happened with %s, without locking', async (answer, text) => {
    routes['/api/auth/login'] = answer
    open()

    await fill()

    expect((await screen.findByRole('alert')).textContent).toBe(text)
    expect([username().disabled, enter().disabled]).toEqual([false, false])
  })

  it('says the browser did not keep the access when the session is not there right after the 204', async () => {
    // The fake server only turns the session on from "sessionNone"
    open()
    await heading('Entrar')
    vi.stubGlobal('fetch', (url: string) =>
      Promise.resolve(capturedResponse(url === '/api/auth/login' ? 'loginOk' : 'sessionNone')),
    )

    await fill()

    expect((await screen.findByRole('alert')).textContent).toContain('o navegador não guardou o acesso')
    expect(screen.getByRole('heading', { name: 'Entrar' })).toBeTruthy()
    expect(password().value).toBe('')
  })

  it('does not say so to whoever never logged in', async () => {
    open('/')

    await heading('Entrar')

    expect(screen.queryByRole('alert')).toBeNull()
  })

  it('shows the password on demand and hides it again when sending', async () => {
    routes['/api/auth/login'] = 'appDown'
    open()
    await heading('Entrar')
    const user = userEvent.setup()
    await user.type(username(), 'maria.teste')
    await user.type(password(), PASSWORD)

    await user.click(screen.getByRole('button', { name: 'Mostrar senha' }))
    const shown = password().type
    await user.click(enter())
    await screen.findByRole('alert')

    expect([shown, password().type]).toEqual(['text', 'password'])
  })

  it('sends once, whatever the number of submits', async () => {
    open()
    await heading('Entrar')
    const user = userEvent.setup()
    await user.type(username(), 'maria.teste')
    await user.type(password(), PASSWORD)
    const form = password().closest('form')!

    act(() => {
      fireEvent.submit(form)
      fireEvent.submit(form)
    })
    await heading(SIGNED_IN)

    expect(logins()).toBe(1)
  })

  it('keeps the password out of storage, cookies, address, title and console', async () => {
    const consoles = (['log', 'info', 'warn', 'error', 'debug'] as const).map((level) => vi.spyOn(console, level))
    routes['/api/auth/login'] = 'loginWrong'
    open()
    const user = await fill()
    await screen.findByRole('alert')
    routes['/api/auth/login'] = 'loginOk'
    await user.type(password(), PASSWORD)
    await user.click(enter())
    await heading(SIGNED_IN)

    const seen = JSON.stringify([
      { ...sessionStorage },
      { ...localStorage },
      document.cookie,
      window.location.href,
      document.title,
      consoles.flatMap((spy) => spy.mock.calls),
    ])

    expect(seen).not.toContain(PASSWORD)
  })
})

describe('signed in bar', () => {
  it('leaves with "Sair", and going back does not show it again', async () => {
    open('/')
    routes['/api/settings'] = 'sessionNone'
    const user = await fill()
    await heading(SIGNED_IN)

    await user.click(screen.getByRole('button', { name: 'Sair' }))
    await heading('Entrar')
    expect(calls).toContain('/api/auth/logout')

    await user.click(screen.getByRole('button', { name: 'voltar do navegador' }))

    expect(await heading('Entrar')).toBeTruthy()
    expect(screen.queryByText(SIGNED_IN)).toBeNull()
  })

  it.each([['appDown'], [undefined]] as const)('does not pretend to have left with %s', async (answer) => {
    routes['/api/settings'] = 'sessionActive'
    routes['/api/auth/logout'] = answer
    open('/')
    await heading(SIGNED_IN)

    await userEvent.click(screen.getByRole('button', { name: 'Sair' }))

    expect((await screen.findByRole('alert')).textContent).toBe('Não foi possível confirmar a saída. Tente de novo.')
    expect(screen.getByRole('heading', { name: SIGNED_IN })).toBeTruthy()
  })
})
