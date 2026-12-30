// @vitest-environment jsdom
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { App } from '../../App'
import { capturedResponse, type Captured } from '../../test/responses'
import responses from '../../test/responses.json'

const FIELD = 'Código de configuração'
const TITLE = 'Informe o código de configuração'
const ACCOUNT_TITLE = 'Bem-vindo. Vamos configurar o sistema.'

let verify: ReturnType<typeof vi.fn<() => Promise<Response>>>
let status: Captured

beforeEach(() => {
  status = 'statusNew'
  verify = vi.fn<() => Promise<Response>>()
  vi.stubGlobal('fetch', (url: string) => {
    if (url === '/api/setup/status') {
      return Promise.resolve(capturedResponse(status))
    }
    // Nobody logged in
    return url === '/api/settings' ? Promise.resolve(capturedResponse('sessionNone')) : verify()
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

function answer(name: Captured) {
  verify.mockImplementation(() => Promise.resolve(capturedResponse(name)))
}

function open(path = '/setup') {
  render(
    <MemoryRouter initialEntries={[path]}>
      <App />
    </MemoryRouter>,
  )
}

const field = () => screen.getByLabelText<HTMLInputElement>(FIELD)
const button = () => screen.getByRole<HTMLButtonElement>('button', { name: 'Continuar' })

/** Types the code and clicks "Continuar", which takes the focus away from the field. */
async function send(code: string) {
  const user = userEvent.setup()
  await screen.findByRole('heading', { name: TITLE })
  await user.clear(field())
  if (code) {
    await user.type(field(), code)
  }
  await user.click(button())
}

describe('routes', () => {
  it('takes a new installation from / to the code screen', async () => {
    open('/')

    expect(await screen.findByRole('heading', { name: TITLE })).toBeTruthy()
  })

  it('shows the login on / once there is an administrator', async () => {
    status = 'statusDone'

    open('/')

    expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeTruthy()
  })

  it('leaves /setup once there is an administrator', async () => {
    status = 'statusDone'

    open('/setup')

    expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeTruthy()
    expect(screen.queryByLabelText(FIELD)).toBeNull()
  })

  it('shows a page not found for any other address', () => {
    open('/donors')

    expect(screen.getByRole('heading', { name: 'Página não encontrada' })).toBeTruthy()
  })

  it('says the server is down when the status has no answer', async () => {
    status = 'appDown'

    open('/setup')

    expect(await screen.findByRole('heading', { name: 'Servidor fora do ar' })).toBeTruthy()
  })
})

describe('setup code screen', () => {
  it.each([
    ['', 'O código tem 8 caracteres'],
    ['ABCD-EFG', 'O código tem 8 caracteres'],
    ['ABCD-EFG0', 'O código não usa 0, O, 1, I, L'],
    ['ABCD-EFGO', 'O código não usa 0, O, 1, I, L'],
  ])('does not send %j to the server', async (code, message) => {
    open()

    await send(code)

    expect(screen.getByRole('alert').textContent).toContain(message)
    expect(document.activeElement).toBe(field())
    expect(verify).not.toHaveBeenCalled()
  })

  it.each<[Captured, string]>([
    ['wrongFour', 'Restam 4 tentativas.'],
    ['wrongOne', 'Resta 1 tentativa.'],
  ])('shows the attempts left of %s and returns to the field', async (name, left) => {
    answer(name)
    open()

    await send('ABCD-EFGH')

    const alert = await screen.findByRole('alert')
    expect(alert.textContent).toBe(`Código incorreto. Confira o código e tente de novo. ${left}`)
    expect(field().getAttribute('aria-describedby')).toBe(alert.id)
    expect(document.activeElement).toBe(field())
    expect(field().value).toBe('ABCD-EFGH')
  })

  it('sends with Enter, and only once while the answer does not come', async () => {
    verify.mockReturnValue(new Promise(() => {}))
    const user = userEvent.setup()
    open()
    await screen.findByRole('heading', { name: TITLE })

    await user.type(field(), 'ABCD-EFGH{Enter}{Enter}')

    expect(verify).toHaveBeenCalledTimes(1)
    expect(button().disabled).toBe(true)
    expect(button().getAttribute('aria-busy')).toBe('true')
  })

  it('shows the text of the proxy limit and keeps the field enabled', async () => {
    answer('proxyLimit')
    open()

    await send('ABCD-EFGH')

    expect((await screen.findByRole('alert')).textContent).toBe('Muitos pedidos seguidos. Espere alguns segundos.')
    expect(field().disabled).toBe(false)
    expect(button().disabled).toBe(false)
    expect(document.activeElement).toBe(field())
  })

  it('says the system is already configured on a 404', async () => {
    answer('closed')
    open()

    await send('ABCD-EFGH')

    expect(await screen.findByRole('heading', { name: 'O sistema já foi configurado' })).toBeTruthy()
    expect(screen.getByRole('link', { name: 'Ir para o início' }).getAttribute('href')).toBe('/')
  })

  it.each<[Captured, string]>([
    ['appDown', 'Servidor fora do ar.'],
    ['htmlPage', 'Resposta inesperada.'],
  ])('keeps the form on %s', async (name, title) => {
    answer(name)
    open()

    await send('ABCD-EFGH')

    expect((await screen.findByRole('alert')).textContent).toContain(title)
    expect(field().disabled).toBe(false)
    expect(document.activeElement).toBe(field())
  })

  it('shows the account step on a 204', async () => {
    answer('accepted')
    open()

    await send('abcdefgh')

    expect(await screen.findByRole('heading', { name: ACCOUNT_TITLE })).toBeTruthy()
    expect(screen.getByText('Código de configuração confirmado')).toBeTruthy()
  })

  it('starts the help with only the Docker block open', async () => {
    open()
    await screen.findByRole('heading', { name: TITLE })

    const openBlocks = [...document.querySelectorAll('details[open] summary')].map((summary) => summary.textContent)

    expect(openBlocks).toEqual(['Instalei com Docker'])
  })

  it('keeps the code out of storage, cookies and console', async () => {
    answer('accepted')
    const consoles = (['log', 'info', 'warn', 'error', 'debug'] as const).map((level) => vi.spyOn(console, level))
    open()

    await send('ABCD-EFGH')
    await screen.findByRole('heading', { name: ACCOUNT_TITLE })

    expect(JSON.stringify({ ...sessionStorage })).toBe('{}')
    expect(JSON.stringify({ ...localStorage })).toBe('{}')
    expect(document.cookie).toBe('')
    expect(consoles.flatMap((spy) => spy.mock.calls)).toEqual([])
  })
})

describe('lock after too many wrong codes', () => {
  // The clock is fake: nothing here waits
  const pass = (seconds: number) => act(() => vi.advanceTimersByTimeAsync(seconds * 1000))

  async function lock() {
    vi.useFakeTimers()
    answer('blocked')
    open()
    await pass(0)
    fireEvent.change(field(), { target: { value: 'ABCD-EFGH' } })
    fireEvent.click(button())
    await pass(0)
  }

  it('disables the field and the button and shows the minutes of Retry-After', async () => {
    await lock()

    expect(screen.getByRole('alert').textContent).toContain('Tente de novo em 5 minutos.')
    expect(field().disabled).toBe(true)
    expect(button().disabled).toBe(true)
  })

  it('shows the time of a longer lock, which doubles each time', async () => {
    const { body } = responses.blocked
    vi.useFakeTimers()
    verify.mockResolvedValue(new Response(body, { status: 429, headers: { 'Retry-After': '1200' } }))
    open()
    await pass(0)

    fireEvent.change(field(), { target: { value: 'ABCD-EFGH' } })
    fireEvent.click(button())
    await pass(0)

    expect(screen.getByRole('alert').textContent).toContain('Tente de novo em 20 minutos.')
  })

  it('counts down, with "1 minuto" at the end', async () => {
    await lock()

    await pass(240)

    expect(screen.getByRole('alert').textContent).toContain('Tente de novo em 1 minuto.')
    expect(field().disabled).toBe(true)
  })

  it('enables the field again when the time is over, without sending anything', async () => {
    await lock()

    await pass(300)

    expect(screen.queryByRole('alert')).toBeNull()
    expect(field().disabled).toBe(false)
    expect(button().disabled).toBe(false)
    expect(verify).toHaveBeenCalledTimes(1)
  })
})
