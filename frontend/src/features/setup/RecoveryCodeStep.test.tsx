// @vitest-environment jsdom
import { act, cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Link, MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { App } from '../../App'
import { SignedInRoute } from '../../pages/SignedInRoute'
import { SetupCodeProvider, useSetupCode } from './SetupCodeContext'
import { SetupPage } from './SetupPage'
import { capturedResponse, type Captured } from '../../test/responses'

const TITLE = 'Guarde seu código de recuperação'
// Artificial: the one of the captured 201
const CODE = 'ABCD-EFGH-JKMN-PQRS'
const PASSWORD = 'uma senha só de teste'
const COPY_FAILED = 'Não foi possível copiar. Selecione o código e use Ctrl+C.'

let status: Captured

beforeEach(() => {
  status = 'statusNew'
  vi.stubGlobal('fetch', (url: string) => {
    if (url === '/api/setup/status') {
      return Promise.resolve(capturedResponse(status))
    }
    if (url === '/api/setup/code/verify') {
      return Promise.resolve(capturedResponse('accepted'))
    }
    // Nobody logged in: the creation of the account does not log in
    if (url === '/api/settings') {
      return Promise.resolve(capturedResponse('sessionNone'))
    }
    // From here on the server has an account
    status = 'statusDone'
    return Promise.resolve(capturedResponse('adminCreated'))
  })
})

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  vi.restoreAllMocks()
  sessionStorage.clear()
  localStorage.clear()
})

/** Goes through the three steps. The links are a way to leave /setup, which the screens do not offer. */
async function reach() {
  const user = userEvent.setup()
  render(
    <MemoryRouter initialEntries={['/setup']}>
      <Link to="/">sair</Link>
      <Link to="/donors">outra</Link>
      <Link to="/setup">voltar</Link>
      <App />
    </MemoryRouter>,
  )
  await user.type(await screen.findByLabelText('Código de configuração'), 'ABCD-EFGH{Enter}')
  await user.type(await screen.findByLabelText('Usuário'), 'maria.teste')
  await user.type(screen.getByLabelText('Senha'), PASSWORD)
  await user.type(screen.getByLabelText('Repetir senha'), `${PASSWORD}{Enter}`)
  await screen.findByRole('heading', { name: TITLE })
  return user
}

const proceed = () => screen.getByRole<HTMLButtonElement>('button', { name: 'Continuar' })
const kept = () => screen.getByRole('checkbox', { name: 'Anotei o código em um lugar seguro' })
/** True when the browser would ask before leaving */
const asksBeforeLeaving = () => !window.dispatchEvent(new Event('beforeunload', { cancelable: true }))

describe('recovery code step', () => {
  it('shows the code as it came, with the focus on the title', async () => {
    await reach()

    const code = screen.getByText(CODE)
    expect(code.getAttribute('translate')).toBe('no')
    expect(code.className).toBe('recovery-code')
    expect(document.activeElement).toBe(screen.getByRole('heading', { name: TITLE }))
  })

  it('keeps the code on the screen when the status says the system is configured', async () => {
    const user = await reach()

    // "/" asks for the status again, which now says there is nothing to set up
    await user.click(screen.getByRole('link', { name: 'sair' }))

    expect(await screen.findByText(CODE)).toBeTruthy()
    expect(screen.queryByRole('heading', { name: 'Entrar' })).toBeNull()
  })

  it('keeps the code after the setup page is left and opened again', async () => {
    const user = await reach()

    await user.click(screen.getByRole('link', { name: 'outra' }))
    await user.click(screen.getByRole('link', { name: 'voltar' }))
    const shown = await screen.findByText(CODE)
    // Time for the status to be answered. A redirect to "/" that "/" sends back would draw the code again
    await act(() => new Promise((resolve) => setTimeout(resolve, 50)))

    expect(shown.isConnected).toBe(true)
  })

  it('drops the setup code from memory once the account exists', async () => {
    // Nothing on the screen shows what is held, so the test reads it beside the pages
    function Held() {
      return <output>{useSetupCode().setupCode ?? 'nenhum'}</output>
    }
    const user = userEvent.setup()
    render(
      <MemoryRouter initialEntries={['/setup']}>
        <SetupCodeProvider>
          <Held />
          <Routes>
            <Route path="/" element={<SignedInRoute />} />
            <Route path="/setup" element={<SetupPage />} />
          </Routes>
        </SetupCodeProvider>
      </MemoryRouter>,
    )
    await user.type(await screen.findByLabelText('Código de configuração'), 'ABCD-EFGH{Enter}')
    await user.type(await screen.findByLabelText('Usuário'), 'maria.teste')
    const held = document.querySelector('output')!
    const before = held.textContent
    await user.type(screen.getByLabelText('Senha'), PASSWORD)
    await user.type(screen.getByLabelText('Repetir senha'), `${PASSWORD}{Enter}`)
    await screen.findByRole('heading', { name: TITLE })

    expect([before, held.textContent]).toEqual(['ABCD-EFGH', 'nenhum'])
  })

  it('only continues with the box checked, then drops the code and goes to /', async () => {
    const user = await reach()
    const before = proceed().disabled

    await user.click(kept())
    await user.click(proceed())

    expect(before).toBe(true)
    expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeTruthy()
    await user.click(screen.getByRole('link', { name: 'voltar' }))
    expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeTruthy()
    expect(document.body.textContent).not.toContain(CODE)
  })

  it('asks before leaving only while the box is not checked', async () => {
    const user = await reach()
    const unchecked = asksBeforeLeaving()

    await user.click(kept())
    const checked = asksBeforeLeaving()
    await user.click(kept())
    const uncheckedAgain = asksBeforeLeaving()
    await user.click(kept())
    await user.click(proceed())

    expect([unchecked, checked, uncheckedAgain, asksBeforeLeaving()]).toEqual([true, false, true, false])
  })

  it('copies the code and says so', async () => {
    const user = await reach()

    await user.click(screen.getByRole('button', { name: 'Copiar código' }))

    expect(await navigator.clipboard.readText()).toBe(CODE)
    expect(screen.getByRole('button', { name: 'Copiado' })).toBeTruthy()
    expect(document.querySelector('[aria-live]')!.textContent).toBe('Código copiado.')
  })

  it('explains how to copy by hand where the browser has no clipboard', async () => {
    const user = await reach()
    vi.spyOn(navigator, 'clipboard', 'get').mockReturnValue(undefined as unknown as Clipboard)

    await user.click(screen.getByRole('button', { name: 'Copiar código' }))

    expect(document.querySelector('[aria-live]')!.textContent).toBe(COPY_FAILED)
    expect(screen.getByText(CODE)).toBeTruthy()
  })

  it('says the same when the browser refuses to copy', async () => {
    const user = await reach()
    vi.spyOn(navigator.clipboard, 'writeText').mockRejectedValue(new DOMException('no', 'NotAllowedError'))

    await user.click(screen.getByRole('button', { name: 'Copiar código' }))

    expect(document.querySelector('[aria-live]')!.textContent).toBe(COPY_FAILED)
  })

  it('prints with the browser', async () => {
    const print = vi.fn()
    vi.stubGlobal('print', print)
    const user = await reach()

    await user.click(screen.getByRole('button', { name: 'Imprimir' }))

    expect(print).toHaveBeenCalledTimes(1)
  })

  it('keeps the password and the recovery code out of storage, cookies, address, title and console', async () => {
    const consoles = (['log', 'info', 'warn', 'error', 'debug'] as const).map((level) => vi.spyOn(console, level))
    const user = await reach()
    const places = () =>
      JSON.stringify([
        { ...sessionStorage },
        { ...localStorage },
        document.cookie,
        window.location.href,
        document.title,
        consoles.flatMap((spy) => spy.mock.calls),
      ])

    const onTheCode = places()
    await user.click(kept())
    await user.click(proceed())
    await screen.findByRole('heading', { name: 'Entrar' })

    for (const seen of [onTheCode, places()]) {
      expect(seen).not.toContain(PASSWORD)
      expect(seen).not.toContain(CODE)
    }
  })
})
