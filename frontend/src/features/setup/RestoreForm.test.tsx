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
let asked: string[]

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
  asked = []
  vi.stubGlobal('fetch', (url: string, options: RequestInit) => {
    asked.push(url)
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

  it('does not try to sign in by itself after restoring', async () => {
    restores()

    await send()
    await screen.findByText(RESTORED)

    expect(asked).not.toContain('/api/auth/login')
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

  it('says that a slow upload may take minutes, only after ten seconds and only while sending', async () => {
    const SLOW = 'Enviando o arquivo. Numa conexão lenta isso pode levar alguns minutos.'
    let finish: (response: Response) => void = () => {}
    restore.mockImplementation(() => new Promise((resolve) => (finish = resolve)))
    await fill()
    vi.useFakeTimers()
    const after = async (milliseconds: number) => {
      await act(async () => {
        await vi.advanceTimersByTimeAsync(milliseconds)
      })
      return screen.queryByText(SLOW)?.getAttribute('aria-live') ?? null
    }

    fireEvent.click(button())
    const early = await after(9_999)
    const late = await after(1)
    await act(async () => finish(capturedResponse('restoreWrongPassword')))
    const done = await after(0)
    vi.useRealTimers()

    expect([early, late, done]).toEqual([null, 'polite', null])
  })
})

describe('what the server refuses in a restoration', () => {
  const NOT_A_BACKUP =
    'Este arquivo não é um backup do Registro de Doadores. Escolha o arquivo terminado em .drbak.'
  const WRONG =
    'A senha do backup está incorreta ou o arquivo foi alterado. Confira a senha; se estiver certa, use outra ' +
    'cópia do arquivo.'
  const TOO_LARGE = 'O arquivo é grande demais para o servidor. Escolha o arquivo gerado pelo sistema.'

  it.each<[Captured, string, 'file' | 'password', 'kept' | 'cleared']>([
    ['restoreWrongPassword', WRONG, 'password', 'kept'],
    ['restoreBadFrame', WRONG, 'password', 'kept'],
    ['restoreNotABackup', NOT_A_BACKUP, 'file', 'kept'],
    ['restoreTooLarge', TOO_LARGE, 'file', 'kept'],
    ['restoreTooLargeProxy', TOO_LARGE, 'file', 'kept'],
    [
      'restoreHasDonors',
      'Este sistema já tem doadores, então não dá para restaurar um backup aqui.',
      'file',
      'cleared',
    ],
    [
      'restoreNewerVersion',
      'Este backup foi criado por uma versão mais nova do sistema. Atualize o sistema e tente de novo.',
      'file',
      'cleared',
    ],
    [
      'restoreInvalidData',
      'O backup tem dados que o sistema não aceita, e nada foi restaurado. Gere um novo backup ou fale com quem ' +
        'cuida do sistema.',
      'file',
      'cleared',
    ],
    ['restoreBusy', 'O servidor está ocupado. Espere alguns segundos e tente de novo.', 'password', 'kept'],
  ])('answers %s with its own message', async (name, message, focused, kept) => {
    answer(name)

    await send()

    expect((await screen.findByRole('alert')).textContent).toBe(message)
    expect(document.activeElement).toBe(focused === 'file' ? fileInput() : password())
    expect(password().value).toBe(kept === 'kept' ? PASSWORD : '')
    expect(screen.getByText(FILE_NAME)).toBeTruthy()
    expect(button().disabled).toBe(false)
  })

  it('never puts the text of the server on the screen', async () => {
    answer('restoreInvalidData')

    await send()
    await screen.findByRole('alert')

    expect(document.body.textContent).not.toMatch(/doador 1|O telefone deve|O backup contém dados inválidos/)
  })

  it('says the browser is offline without sending', async () => {
    const user = await fill()
    vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(false)

    await user.click(button())

    expect(screen.getByRole('alert').textContent).toBe(
      'Você está sem conexão, e nada foi enviado. Conecte-se e tente de novo.',
    )
    expect(restore).not.toHaveBeenCalled()
    vi.restoreAllMocks()
  })

  it('goes back to the code screen when the code is no longer accepted', async () => {
    answer('restoreWrongCode')

    await send()

    expect(await screen.findByRole('heading', { name: 'Informe o código de configuração' })).toBeTruthy()
    expect(screen.getByRole('alert').textContent).toContain('Restam 4 tentativas.')
  })

  it('locks both cards with one notice above them', async () => {
    answer('restoreLocked')

    await send()
    const notice = await screen.findByRole('alert')

    expect(screen.getAllByRole('alert')).toHaveLength(1)
    expect(notice.textContent).toContain('Tente de novo em 5 minutos.')
    expect(notice.closest('section')).toBeNull()
    expect([button().disabled, password().disabled, fileInput().disabled]).toEqual([true, true, true])
    expect(screen.getByRole<HTMLButtonElement>('button', { name: 'Criar usuário' }).disabled).toBe(true)
    expect(screen.getByLabelText<HTMLInputElement>('Usuário').disabled).toBe(true)
  })

  it('goes to the login without a notice when there is an administrator already', async () => {
    restore.mockImplementation(() => {
      status.mockImplementation(configured)
      return captured('restoreClosed')()
    })

    await send()

    expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeTruthy()
    expect(screen.queryByRole('status')).toBeNull()
    expect(screen.queryByRole('alert')).toBeNull()
  })
})

describe('a restoration whose outcome is unknown', () => {
  const STILL_OPEN =
    'Não foi possível saber se o servidor terminou, e nada foi confirmado. Espere um pouco e tente de novo. ' +
    'Se o arquivo mudou de lugar, escolha-o outra vez.'
  const NO_STATUS =
    'Não foi possível falar com o servidor para saber se a restauração terminou. Aguarde um instante e tente de novo.'
  const PROBABLY = 'Parece que a restauração terminou. Entre com o usuário e a senha da instalação anterior.'

  const lost = () => Promise.reject(new TypeError('Failed to fetch'))

  it.each<[string, Call]>([
    ['the network fails', lost],
    ['the proxy gives up with a 5xx', captured('appDown')],
    ['the answer makes no sense', captured('htmlPage')],
  ])('goes to the login with the honest notice when %s and the server is set up', async (_name, respond) => {
    restore.mockImplementation((options) => {
      status.mockImplementation(configured)
      return respond(options)
    })

    await send()

    expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeTruthy()
    expect(screen.getByRole('alert').textContent).toBe(PROBABLY)
    expect(screen.queryByText(RESTORED)).toBeNull()
  })

  it('offers "Tentar de novo" when the server still asks for the setup', async () => {
    restore.mockImplementationOnce(lost)
    const user = await send()
    const first = (await screen.findByRole('alert')).textContent
    const label = button().textContent
    restores()

    await user.click(button())

    expect([first, label]).toEqual([STILL_OPEN, 'Tentar de novo'])
    expect(restore).toHaveBeenCalledTimes(2)
    expect(await screen.findByText(RESTORED)).toBeTruthy()
  })

  it('says it could not even ask', async () => {
    restore.mockImplementation(() => {
      status.mockImplementation(lost)
      return lost()
    })

    await send()

    expect((await screen.findByRole('alert')).textContent).toBe(NO_STATUS)
    expect(button().textContent).toBe('Tentar de novo')
    expect(password().value).toBe(PASSWORD)
    expect(document.activeElement).toBe(password())
  })

  it('keeps the honest notice when the next try finds the administrator there', async () => {
    restore.mockImplementationOnce(lost)
    const user = await send()
    await screen.findByRole('alert')
    restore.mockImplementation(() => {
      status.mockImplementation(configured)
      return captured('restoreClosed')()
    })

    await user.click(button())

    expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeTruthy()
    expect(screen.getByRole('alert').textContent).toBe(PROBABLY)
  })

  it('stays busy while asking the server', async () => {
    let finish: (response: Response) => void = () => {}
    restore.mockImplementation(() => {
      status.mockImplementation(() => new Promise((resolve) => (finish = resolve)))
      return lost()
    })

    await send()

    expect([button().textContent, button().disabled]).toEqual(['Restaurando…', true])
    await act(async () => finish(capturedResponse('statusNew')))
    expect(button().disabled).toBe(false)
  })
})

describe('what is never kept', () => {
  it.each<Captured>(['restoreOk', 'restoreWrongPassword'])(
    'leaves no password or file name outside the screen after %s',
    async (name) => {
      const stored = vi.spyOn(Storage.prototype, 'setItem')
      const said = (['log', 'info', 'warn', 'error', 'debug'] as const).map((level) => vi.spyOn(console, level))
      answer(name)

      await send()
      await screen.findByRole(name === 'restoreOk' ? 'heading' : 'alert')

      const outside = JSON.stringify([
        stored.mock.calls,
        said.flatMap((spy) => spy.mock.calls),
        { ...localStorage },
        { ...sessionStorage },
        window.location.href,
        document.title,
        document.cookie,
      ])
      expect(outside).not.toContain(PASSWORD)
      expect(outside).not.toContain(FILE_NAME)
      vi.restoreAllMocks()
    },
  )
})

