// @vitest-environment jsdom
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { App } from '../../App'
import { capturedResponse, type Captured } from '../../test/responses'

const TITLE = 'Bem-vindo. Vamos configurar o sistema.'
const PASSWORD = 'uma senha só de teste'

let admin: ReturnType<typeof vi.fn<(body: string) => Promise<Response>>>

beforeEach(() => {
  admin = vi.fn<(body: string) => Promise<Response>>()
  vi.stubGlobal('fetch', (url: string, options: RequestInit) => {
    if (url === '/api/setup/status') {
      return Promise.resolve(capturedResponse('statusNew'))
    }
    return url === '/api/setup/code/verify'
      ? Promise.resolve(capturedResponse('accepted'))
      : admin(options.body as string)
  })
})

afterEach(() => {
  cleanup()
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

function answer(name: Captured) {
  admin.mockImplementation(() => Promise.resolve(capturedResponse(name)))
}

const username = () => screen.getByLabelText<HTMLInputElement>('Usuário')
const password = () => screen.getByLabelText<HTMLInputElement>('Senha')
const repeat = () => screen.getByLabelText<HTMLInputElement>('Repetir senha')
const create = () => screen.getByRole<HTMLButtonElement>('button', { name: 'Criar usuário' })
const reveal = () => screen.getByRole<HTMLButtonElement>('button', { name: /(Mostrar|Ocultar) senha/ })

/** Opens /setup and gets past the setup code. */
async function reach() {
  render(
    <MemoryRouter initialEntries={['/setup']}>
      <App />
    </MemoryRouter>,
  )
  const user = userEvent.setup()
  await user.type(await screen.findByLabelText('Código de configuração'), 'ABCD-EFGH{Enter}')
  await screen.findByRole('heading', { name: TITLE })
  return user
}

async function send(typed: { repeated?: string } = {}) {
  const user = await reach()
  await user.type(username(), 'maria.teste')
  await user.type(password(), PASSWORD)
  await user.type(repeat(), typed.repeated ?? PASSWORD)
  await user.click(create())
  return user
}

describe('account step', () => {
  it('starts empty, with the focus on the title and the hints of the real rules', async () => {
    await reach()

    expect(document.activeElement).toBe(screen.getByRole('heading', { name: TITLE }))
    expect([username().value, password().value, repeat().value]).toEqual(['', '', ''])
    expect(screen.getByText('Mínimo de 15 caracteres.')).toBeTruthy()
    expect(screen.getByText(/^3 a 30 caracteres:/)).toBeTruthy()
    expect(password().hasAttribute('maxlength')).toBe(false)
    expect(password().autocomplete).toBe('new-password')
    expect(username().autocomplete).toBe('username')
  })

  it('does not send different passwords', async () => {
    await send({ repeated: `${PASSWORD}!` })

    expect(screen.getByRole('alert').textContent).toBe('As senhas não são iguais.')
    expect(repeat().getAttribute('aria-describedby')).toBe(screen.getByRole('alert').id)
    expect(document.activeElement).toBe(repeat())
    expect(admin).not.toHaveBeenCalled()
  })

  it('sends the setup code, the username and the password once', async () => {
    admin.mockReturnValue(new Promise(() => {}))

    const user = await send()
    await user.type(repeat(), '{Enter}')

    expect(admin).toHaveBeenCalledTimes(1)
    expect(JSON.parse(admin.mock.calls[0]![0])).toEqual({
      setupCode: 'ABCD-EFGH',
      username: 'maria.teste',
      password: PASSWORD,
    })
    expect(create().disabled).toBe(true)
  })

  it('shows each message of the server under its field and goes to the first one', async () => {
    answer('adminInvalidFields')

    await send()

    const describedBy = (input: HTMLElement) =>
      document.getElementById(input.getAttribute('aria-describedby')!)!.textContent
    expect(describedBy(username())).toContain('O nome de usuário deve ter entre 3 e 30 caracteres.')
    expect(describedBy(password())).toBe('A senha deve ter pelo menos 15 caracteres.')
    expect(username().getAttribute('aria-invalid')).toBe('true')
    expect(password().getAttribute('aria-invalid')).toBe('true')
    expect(repeat().getAttribute('aria-invalid')).toBeNull()
    expect(document.activeElement).toBe(username())
  })

  it('goes back to the code step on a 403, with the attempts left', async () => {
    answer('adminWrongCode')

    await send()

    expect((await screen.findByRole('alert')).textContent).toBe(
      'O código de configuração não foi aceito. Digite-o de novo. Restam 4 tentativas.',
    )
    expect(screen.getByLabelText<HTMLInputElement>('Código de configuração').value).toBe('')
    expect(document.activeElement).toBe(screen.getByRole('heading', { name: 'Informe o código de configuração' }))
  })

  it('disables the form for the minutes of the lock', async () => {
    answer('adminLocked')

    await send()

    expect((await screen.findByRole('alert')).textContent).toContain('Tente de novo em 5 minutos.')
    expect([username(), password(), repeat(), create(), reveal()].map((element) => element.disabled)).toEqual([
      true,
      true,
      true,
      true,
      true,
    ])
  })

  it('enables the form again when the lock is over', async () => {
    await reach()
    vi.useFakeTimers()
    answer('adminLocked')

    fireEvent.click(create())
    // The answer first: the countdown only starts once the lock is on the screen
    await act(() => vi.advanceTimersByTimeAsync(0))
    const locked = create().disabled
    await act(() => vi.advanceTimersByTimeAsync(300_000))

    expect(locked).toBe(true)
    expect(create().disabled).toBe(false)
    expect(screen.queryByRole('alert')).toBeNull()
  })

  it.each<[string, Response, string]>([
    ['the limit of the proxy', capturedResponse('adminProxyLimit'), 'Muitos pedidos seguidos. Espere alguns segundos.'],
    [
      'a busy server',
      // Not captured: written from ResourceExceptionHandler.passwordHashBusy
      new Response('{"error":"Servidor ocupado"}', { status: 503 }),
      'O servidor está ocupado verificando senhas. Tente de novo em alguns segundos.',
    ],
  ])('keeps the form enabled on %s', async (_, response, text) => {
    admin.mockResolvedValue(response)

    await send()

    expect((await screen.findByRole('alert')).textContent).toBe(text)
    expect(create().disabled).toBe(false)
    expect(password().value).toBe(PASSWORD)
  })

  it('says the system is already configured on a 404', async () => {
    answer('adminClosed')

    await send()

    expect(await screen.findByRole('heading', { name: 'O sistema já foi configurado' })).toBeTruthy()
  })

  it.each<[string, () => Promise<Response>]>([
    ['a 502', () => Promise.resolve(capturedResponse('appDown'))],
    ['a lost connection', () => Promise.reject(new TypeError('Failed to fetch'))],
    ['the time limit', () => Promise.reject(new DOMException('signal timed out', 'TimeoutError'))],
  ])('does not call %s a failure', async (_, outcome) => {
    admin.mockImplementation(outcome)

    await send()

    expect(
      await screen.findByRole('heading', { name: 'Não foi possível confirmar se o usuário foi criado' }),
    ).toBeTruthy()
    expect(document.body.textContent).toContain('reset-admin')
    expect(document.body.textContent).not.toMatch(/falhou/i)
    expect(screen.queryByLabelText('Senha')).toBeNull()
    expect(screen.getByRole('button', { name: 'Recarregar a página' })).toBeTruthy()
  })

  it('says the account exists when the code of a 201 cannot be read', async () => {
    admin.mockResolvedValue(new Response('{"id":1}', { status: 201 }))

    await send()

    expect(
      await screen.findByRole('heading', {
        name: 'O usuário foi criado, mas não foi possível ler o código de recuperação',
      }),
    ).toBeTruthy()
  })

  it('says the server is out of reach while the browser is offline, without sending', async () => {
    const user = await reach()
    vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(false)

    await user.click(create())

    expect((await screen.findByRole('alert')).textContent).toContain('Servidor fora do ar.')
    expect(admin).not.toHaveBeenCalled()
    vi.restoreAllMocks()
  })
})

describe('show password button', () => {
  const types = () => [password().type, repeat().type]

  it('shows and hides both password fields, without sending the form', async () => {
    const user = await reach()
    const before = [types(), reveal().getAttribute('aria-pressed'), reveal().getAttribute('aria-label')]

    await user.click(reveal())
    const shown = [types(), reveal().getAttribute('aria-pressed'), reveal().getAttribute('aria-label')]
    await user.click(reveal())

    expect(before).toEqual([['password', 'password'], 'false', 'Mostrar senha'])
    expect(shown).toEqual([['text', 'text'], 'true', 'Ocultar senha'])
    expect(types()).toEqual(['password', 'password'])
    expect(admin).not.toHaveBeenCalled()
    expect(reveal().type).toBe('button')
  })

  it('works with the keyboard', async () => {
    const user = await reach()

    reveal().focus()
    await user.keyboard(' ')

    expect(types()).toEqual(['text', 'text'])
  })

  it('hides the passwords again when the form is sent', async () => {
    admin.mockReturnValue(new Promise(() => {}))
    const user = await reach()
    await user.click(reveal())

    await user.click(create())

    expect(types()).toEqual(['password', 'password'])
    expect(reveal().getAttribute('aria-pressed')).toBe('false')
  })
})
