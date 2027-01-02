// @vitest-environment jsdom
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { App } from '../../App'
import { capturedResponse, type Captured } from '../../test/responses'

const TITLE = 'Bem-vindo. Vamos configurar o sistema.'
const PASSWORD = 'senha do backup só de teste'
const FILE_NAME = 'copia-de-teste.drbak'
const RESTORED = 'Backup restaurado. Entre com o usuário e a senha da instalação anterior.'

type Call = (options: RequestInit) => Promise<Response>

let restore: ReturnType<typeof vi.fn<Call>>
let status: ReturnType<typeof vi.fn<Call>>

const captured = (name: Captured) => () => Promise.resolve(capturedResponse(name))
const answer = (name: Captured) => restore.mockImplementation(captured(name))

/** Restores as the server does: from then on the status says there is an administrator. */
const restores = () =>
  restore.mockImplementation(() => {
    status.mockImplementation(configured)
    return captured('restoreOk')()
  })

// The status of an installation that already has its administrator
const configured = () => Promise.resolve(new Response('{"setupRequired":false,"canRestore":false}'))

beforeEach(() => {
  restore = vi.fn<Call>()
  status = vi.fn<Call>().mockImplementation(captured('statusNew'))
  vi.stubGlobal('fetch', (url: string, options: RequestInit) => {
    switch (url) {
      case '/api/setup/status':
        return status(options)
      case '/api/setup/code/verify':
        return captured('accepted')()
      case '/api/setup/restore':
        return restore(options)
      default:
        // The login screen asks about a session
        return Promise.resolve(new Response(null, { status: 401 }))
    }
  })
})

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

const app = () =>
  render(
    <MemoryRouter initialEntries={['/setup']}>
      <App />
    </MemoryRouter>,
  )

/** Opens /setup and gets past the setup code. */
async function reach() {
  app()
  const user = userEvent.setup()
  await user.type(await screen.findByLabelText('Código de configuração'), 'ABCD-EFGH{Enter}')
  await screen.findByRole('heading', { name: TITLE })
  return user
}

const fileInput = () => screen.getByLabelText<HTMLInputElement>('Arquivo de backup Escolher arquivo')
const password = () => screen.getByLabelText<HTMLInputElement>('Senha do backup')
const button = () => screen.getByRole<HTMLButtonElement>('button', { name: /Restaurar backup|Restaurando…|Tentar de novo/ })
const backup = (size = 4) => new File([new Uint8Array(size)], FILE_NAME)

async function fill() {
  const user = await reach()
  await user.upload(fileInput(), backup())
  await user.type(password(), PASSWORD)
  return user
}

async function send() {
  const user = await fill()
  await user.click(button())
  return user
}

describe('first use with a backup to restore', () => {
  it('shows the two choices, with letters and the subtitle of the prototype', async () => {
    await reach()

    expect(screen.getByRole('region', { name: 'Começar do zero' })).toBeTruthy()
    expect(screen.getByRole('region', { name: 'Restaurar um backup' })).toBeTruthy()
    expect([screen.getByText('A'), screen.getByText('B')].map((letter) => letter.getAttribute('aria-hidden'))).toEqual([
      'true',
      'true',
    ])
    expect(screen.getByText(/Escolha como começar: um cadastro novo ou os dados de um backup\./)).toBeTruthy()
    expect(document.querySelector('main')?.className).toBe('wide')
  })

  it('shows one card, no letters and the old subtitle when nothing can be restored', async () => {
    status.mockImplementation(() => Promise.resolve(new Response('{"setupRequired":true,"canRestore":false}')))

    await reach()

    expect(screen.getByRole('region', { name: 'Começar do zero' })).toBeTruthy()
    expect(screen.queryByText('Restaurar um backup')).toBeNull()
    expect(screen.queryByText('A')).toBeNull()
    expect(screen.getByText('É o primeiro acesso. Crie o usuário para começar.')).toBeTruthy()
    expect(document.querySelector('main')?.className).toBe('')
  })

  it('shows the name of the chosen file', async () => {
    const user = await reach()
    const before = screen.queryByText('Nenhum arquivo escolhido') !== null

    await user.upload(fileInput(), backup())

    expect(before).toBe(true)
    expect(screen.getByText(FILE_NAME).getAttribute('aria-live')).toBe('polite')
    expect(fileInput().hasAttribute('accept')).toBe(false)
  })

  it('goes to the login with the notice after restoring, with the code only in the header', async () => {
    restores()

    await send()

    expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeTruthy()
    expect(screen.getByRole('status').textContent).toBe(RESTORED)
    expect(restore.mock.calls[0][0].headers).toMatchObject({ 'X-Setup-Code': 'ABCDEFGH' })
  })

  it('forgets the notice when the page is loaded again', async () => {
    restores()
    await send()
    await screen.findByText(RESTORED)
    cleanup()

    render(
      <MemoryRouter initialEntries={['/login']}>
        <App />
      </MemoryRouter>,
    )
    await screen.findByRole('heading', { name: 'Entrar' })

    expect(screen.queryByText(RESTORED)).toBeNull()
  })

  it('sends once for a double click and repeated Enter, and blocks both cards meanwhile', async () => {
    let finish: (response: Response) => void = () => {}
    restore.mockImplementation(() => new Promise((resolve) => (finish = resolve)))
    const user = await fill()

    await user.dblClick(button())
    fireEvent.submit(button().closest('form') as HTMLFormElement)
    await user.type(password(), '{Enter}{Enter}')

    expect(restore).toHaveBeenCalledTimes(1)
    expect(button().textContent).toBe('Restaurando…')
    expect([button().disabled, password().disabled, fileInput().disabled]).toEqual([true, true, true])
    expect(screen.getByRole<HTMLButtonElement>('button', { name: 'Criar usuário' }).disabled).toBe(true)
    await act(async () => finish(capturedResponse('restoreOk')))
  })

  it.each<[string, File | undefined, string, string]>([
    ['there is no file', undefined, PASSWORD, 'Escolha o arquivo de backup.'],
    [
      'the file is one byte over 16 MB',
      backup(16 * 1024 * 1024 + 1),
      PASSWORD,
      'O arquivo passa de 16 MB, o limite de um backup. Escolha o arquivo gerado pelo sistema.',
    ],
    ['there is no password', backup(), '', 'Informe a senha do backup.'],
  ])('does not send when %s', async (_name, file, typed, message) => {
    const user = await reach()
    if (file) {
      await user.upload(fileInput(), file)
    }
    if (typed) {
      await user.type(password(), typed)
    }

    await user.click(button())

    expect(screen.getByRole('alert').textContent).toBe(message)
    expect(document.activeElement).toBe(typed ? fileInput() : password())
    expect(restore).not.toHaveBeenCalled()
  })

  it('sends a file of exactly 16 MB', async () => {
    answer('restoreOk')
    const user = await reach()
    await user.upload(fileInput(), backup(16 * 1024 * 1024))
    await user.type(password(), PASSWORD)

    await user.click(button())

    expect(restore).toHaveBeenCalledTimes(1)
  })

  it('refuses a password longer than the export takes, without cutting it', async () => {
    const user = await reach()
    await user.click(password())
    await user.paste('a'.repeat(129))
    const refused = [password().value, screen.getByRole('alert').textContent]

    await user.paste('🔑'.repeat(128))

    expect(refused).toEqual(['', 'A senha é longa demais. Confira o que foi digitado.'])
    expect(password().value).toBe('🔑'.repeat(128))
    expect(password().maxLength).toBe(1024)
  })
})
