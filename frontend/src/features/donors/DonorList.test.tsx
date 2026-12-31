// @vitest-environment jsdom
import { act, cleanup, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, useNavigate } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { App } from '../../App'
import { capturedResponse, type Captured } from '../../test/responses'

/** A request for the list, as the screen sent it. */
type Sent = { search: string; page: number; url: string }

/** How the fake server answers the list; each test may replace it. */
let donors: (sent: Sent) => Response | Promise<Response>
let sent: Sent[]
let session: Captured

beforeEach(() => {
  donors = () => capturedResponse('donorsPage')
  sent = []
  session = 'sessionActive'
  vi.stubGlobal('fetch', async (url: string) => {
    const address = new URL(url, 'http://localhost')
    switch (address.pathname) {
      case '/api/setup/status':
        return capturedResponse('statusDone')
      case '/api/settings':
        return capturedResponse(session)
      case '/api/donors': {
        const request = {
          url,
          search: address.searchParams.get('search') ?? '',
          page: Number(address.searchParams.get('page')),
        }
        sent.push(request)
        return donors(request)
      }
      default:
        throw new TypeError(`unexpected ${url}`)
    }
  })
})

afterEach(() => {
  cleanup()
  vi.useRealTimers()
  vi.unstubAllGlobals()
  vi.restoreAllMocks()
})

type Row = Partial<{ id: number; name: string; phone: string; cpf: string; rg: string | null; bloodType: string | null; city: string | null }>

const row = (id: number, over: Row = {}) => ({
  id,
  name: `Pessoa Inventada ${id}`,
  phone: '34900000000',
  cpf: '70000000078',
  rg: 'MG-10.000.000',
  bloodType: 'O+',
  city: 'Uberlândia',
  ...over,
})

/** An answer written by hand (not captured), in the format of the captured ones. */
function pageOf(rows: object[], total = rows.length, number = 0): Response {
  const page = { size: 10, number, totalElements: total, totalPages: Math.ceil(total / 10) }
  return new Response(JSON.stringify({ content: rows, page }), { status: 200 })
}

function Around() {
  const navigate = useNavigate()
  return <button onClick={() => void navigate(-1)}>voltar do navegador</button>
}

function open() {
  render(
    <MemoryRouter initialEntries={['/']}>
      <Around />
      <App />
    </MemoryRouter>,
  )
}

const count = () => document.querySelector('.list-count')!.textContent
const rows = () => screen.queryAllByRole('row').slice(1)
const shown = (name: string) => screen.findByText(name, { selector: '.donor-name' })
const failure = 'Não foi possível carregar os doadores.'

describe('the list', () => {
  it('says it is loading until the answer arrives', async () => {
    donors = () => new Promise(() => {})

    open()

    expect((await screen.findByText('Carregando doadores…')).getAttribute('role')).toBe('status')
    expect(count()).toBe('')
  })

  it('shows the donors of the captured page, masked only on the screen', async () => {
    open()

    await shown('Ana Almeida Duarte')
    expect(rows()).toHaveLength(10)
    expect(count()).toBe('12 doadores cadastrados')
    const first = within(rows()[0]).getAllByRole('cell')
    expect(first.map((cell) => cell.textContent)).toEqual([
      'AA' + 'Ana Almeida Duarte' + '(34) 90000-0000',
      '700.000.000-78',
      'MG-10.000.000',
      'O+',
      'Uberlândia',
    ])
    expect(rows()[1].textContent).toContain('—')
    expect(screen.getAllByRole('columnheader').map((header) => header.textContent)).toEqual([
      'Nome',
      'CPF',
      'RG',
      'Grupo',
      'Cidade',
    ])
    expect(sent.map((request) => request.url)).toEqual(['/api/donors?page=0&size=10'])
  })

  it('keeps the initials out of what a screen reader says', async () => {
    open()

    await shown('Ana Almeida Duarte')
    expect(document.querySelector('.initials')!.getAttribute('aria-hidden')).toBe('true')
  })

  it('shows a name with HTML as the text it is', async () => {
    const name = '<img src=x onerror=alert(1)> <script>alert(2)</script>'
    donors = () => pageOf([row(1, { name })])

    open()

    await shown(name)
    expect(document.querySelector('img, script')).toBeNull()
  })

  it('counts one donor in the singular', async () => {
    donors = () => pageOf([row(1)])

    open()

    await shown('Pessoa Inventada 1')
    expect(count()).toBe('1 doador cadastrado')
  })

  it('says there is no donor yet', async () => {
    donors = () => pageOf([])

    open()

    expect(await screen.findByText('Nenhum doador cadastrado.')).toBeTruthy()
    expect(count()).toBe('Nenhum doador cadastrado')
    expect(screen.queryByRole('table')).toBeNull()
  })

  it.each([
    ['no answer', () => Promise.reject(new TypeError('Failed to fetch'))],
    ['a 502 of the proxy', () => capturedResponse('appDown')],
    ['another 4xx', () => capturedResponse('donorsInvalidSort')],
    ['a body it cannot read', () => new Response('<html></html>', { status: 200 })],
  ])('says it could not load with %s, and "Tentar de novo" asks again', async (_what, answer) => {
    donors = answer
    open()
    expect((await screen.findByRole('alert')).textContent).toBe(failure)
    expect(count()).toBe('')
    donors = () => capturedResponse('donorsPage')

    await userEvent.click(screen.getByRole('button', { name: 'Tentar de novo' }))

    await shown('Ana Almeida Duarte')
    expect(screen.queryByRole('alert')).toBeNull()
    expect(sent).toHaveLength(2)
    expect(sent[1].url).toBe(sent[0].url)
    expect(document.activeElement).toBe(screen.getByRole('region', { name: 'Lista de doadores' }))
  })
})

const EXPIRED = 'Sua sessão expirou. Entre de novo.'
const DONOR = 'Ana Almeida Duarte'
const leaveButton = () => screen.getByRole('button', { name: 'Sair' })
const back = () => userEvent.click(screen.getByRole('button', { name: 'voltar do navegador' }))

/** As the real server: after this answer there is no session. */
function expire() {
  session = 'sessionNone'
  return capturedResponse('donorsSessionNone')
}

describe('an expired session', () => {
  it('empties the list and takes the person to the login, with a warning', async () => {
    let first = true
    donors = () => {
      if (first) {
        first = false
        return new Response(null, { status: 502 })
      }
      return expire()
    }
    open()
    await screen.findByText(failure)

    await userEvent.click(screen.getByRole('button', { name: 'Tentar de novo' }))

    const warning = await screen.findByRole('alert')
    expect(warning.textContent).toBe(EXPIRED)
    expect(warning.className).toBe('notice')
    expect(screen.getByRole('heading', { name: 'Entrar' })).toBeTruthy()
    expect(document.querySelector('.donors')).toBeNull()
  })

  it('does not come back with "back"', async () => {
    donors = expire
    open()
    await screen.findByText(EXPIRED)

    await back()

    expect(screen.queryByRole('heading', { name: 'Doadores' })).toBeNull()
  })

  it('drops the warning on a reload', async () => {
    donors = expire
    open()
    await screen.findByText(EXPIRED)

    cleanup()
    open()

    await screen.findByRole('heading', { name: 'Entrar' })
    expect(screen.queryByText(EXPIRED)).toBeNull()
  })

  it('drops the warning once the person is in again', async () => {
    donors = expire
    open()
    await screen.findByText(EXPIRED)
    donors = () => capturedResponse('donorsPage')
    session = 'sessionActive'
    vi.stubGlobal('fetch', withLogin(globalThis.fetch))
    const user = userEvent.setup()
    await user.type(screen.getByLabelText('Usuário'), 'maria.teste')
    await user.type(screen.getByLabelText('Senha'), 'uma senha só de teste')

    await user.click(screen.getByRole('button', { name: 'Entrar' }))

    await shown(DONOR)
    session = 'sessionNone'
    await user.click(leaveButton())
    await screen.findByRole('heading', { name: 'Entrar' })
    expect(screen.queryByText(EXPIRED)).toBeNull()
  })
})

function withLogin(fake: typeof fetch): typeof fetch {
  return async (url, init) => {
    if (url === '/api/auth/login') {
      return capturedResponse('loginOk')
    }
    if (url === '/api/auth/logout') {
      return capturedResponse('logoutOk')
    }
    return fake(url, init)
  }
}

describe('leaving', () => {
  it('leaves no donor on the screen, not even with "back"', async () => {
    vi.stubGlobal('fetch', withLogin(globalThis.fetch))
    open()
    await shown(DONOR)
    session = 'sessionNone'

    await userEvent.click(leaveButton())
    await screen.findByRole('heading', { name: 'Entrar' })
    expect(document.body.textContent).not.toContain(DONOR)
    await back()

    await screen.findByRole('heading', { name: 'Entrar' })
    expect(document.body.textContent).not.toContain(DONOR)
    expect(screen.queryByText(EXPIRED)).toBeNull()
  })

  it.each([
    [204, false],
    [502, true],
  ])('with a list that expires while "Sair" is answered %i, warns of it: %s', async (status, warns) => {
    let answerList: (response: Response) => void = () => {}
    let answerLogout: (response: Response) => void = () => {}
    donors = () => new Promise((resolve) => (answerList = resolve))
    const fake = globalThis.fetch
    vi.stubGlobal('fetch', (url: string) =>
      url === '/api/auth/logout' ? new Promise((resolve) => (answerLogout = resolve)) : fake(url),
    )
    open()
    await screen.findByText('Carregando doadores…')
    await userEvent.click(leaveButton())

    await act(async () => answerList(expire()))
    await act(async () => answerLogout(new Response(null, { status })))

    await screen.findByRole('heading', { name: 'Entrar' })
    expect(screen.queryByText(EXPIRED) !== null).toBe(warns)
  })
})
