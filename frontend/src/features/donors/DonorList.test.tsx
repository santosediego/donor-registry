// @vitest-environment jsdom
import { act, cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, useLocation, useNavigate } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { App } from '../../App'
import { SEARCH_DEBOUNCE_MS } from './useDonors'
import { capturedResponse, type Captured } from '../../test/responses'

/** A request for the list, as the screen sent it. */
type Sent = { search: string; page: number; url: string; signal: AbortSignal }

/** How the fake server answers the list; each test may replace it. */
let donors: (sent: Sent) => Response | Promise<Response>
let sent: Sent[]
let session: Captured

beforeEach(() => {
  donors = () => capturedResponse('donorsPage')
  sent = []
  session = 'sessionActive'
  // jsdom does not scroll, and says so loudly
  vi.stubGlobal('scrollTo', vi.fn())
  vi.stubGlobal('fetch', async (url: string, init: RequestInit) => {
    const address = new URL(url, 'http://localhost')
    switch (address.pathname) {
      case '/api/setup/status':
        return capturedResponse('statusDone')
      case '/api/settings':
        return capturedResponse(session)
      case '/api/donors': {
        const request = {
          url,
          signal: init.signal!,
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
  const { pathname, search, hash } = useLocation()
  return (
    <>
      <button onClick={() => void navigate(-1)}>voltar do navegador</button>
      <output>{pathname + search + hash}</output>
    </>
  )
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
const names = () => rows().map((line) => line.querySelector('.donor-name')!.textContent)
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
      'CPF' + '700.000.000-78',
      'RG' + 'MG-10.000.000',
      'Grupo' + 'O+',
      'Cidade' + 'Uberlândia',
    ])
    expect(rows()[1].textContent).toContain('—')
    // The lack of a blood type gets no badge
    expect(rows()[2].querySelector('.blood')).toBeNull()
    expect(screen.getAllByRole('columnheader').map((header) => header.textContent)).toEqual([
      'Nome',
      'CPF',
      'RG',
      'Grupo',
      'Cidade',
    ])
    expect(sent.map((request) => request.url)).toEqual(['/api/donors?page=0&size=10'])
  })

  // One structure for the table and the cards: nothing is said twice
  it('is one table with its roles written out, and labels that a screen reader skips', async () => {
    open()

    await shown('Ana Almeida Duarte')
    expect(screen.getAllByRole('table')).toHaveLength(1)
    expect(screen.getAllByText('Ana Almeida Duarte')).toHaveLength(1)
    expect([...document.querySelectorAll('table, thead, tbody, tr, th, td')].every((it) => it.hasAttribute('role'))).toBe(true)
    const extras = [...document.querySelectorAll('.cell-label, .initials')]
    expect(extras).toHaveLength(50)
    expect(extras.every((extra) => extra.getAttribute('aria-hidden') === 'true')).toBe(true)
  })

  it('names the two blood types whose code says nothing', async () => {
    donors = () => pageOf([row(1, { bloodType: 'FO-' }), row(2, { bloodType: 'SD' })])

    open()

    expect(await screen.findByText('Falso O-')).toBeTruthy()
    expect(screen.getByText('Sangue dourado')).toBeTruthy()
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
    vi.stubGlobal('fetch', (url: string, init: RequestInit) =>
      url === '/api/auth/logout' ? new Promise((resolve) => (answerLogout = resolve)) : fake(url, init),
    )
    open()
    await screen.findByText('Carregando doadores…')
    await userEvent.click(leaveButton())

    // The list really is waiting for this answer
    expect(sent).toHaveLength(1)
    await act(async () => answerList(expire()))
    await act(async () => answerLogout(new Response(null, { status })))

    await screen.findByRole('heading', { name: 'Entrar' })
    expect(screen.queryByText(EXPIRED) !== null).toBe(warns)
  })
})

const searchField = () => screen.getByLabelText<HTMLInputElement>('Buscar doador')
const type = (value: string) => fireEvent.change(searchField(), { target: { value } })
const wait = (ms = SEARCH_DEBOUNCE_MS) => act(() => vi.advanceTimersByTimeAsync(ms))
const terms = () => sent.map((request) => request.search)

/** Opens the list and only then takes over the clock. */
async function openLoaded() {
  open()
  await shown(DONOR)
  vi.useFakeTimers()
}

/** Each request waits until the test answers it, whether or not it was given up. */
function answeredByHand() {
  const waiting: ((response: Response) => void)[] = []
  donors = () => new Promise((resolve) => waiting.push(resolve))
  return (index: number, response: Response) => act(async () => waiting[index](response))
}

const named = (name: string) => pageOf([row(1, { name })])

describe('the search', () => {
  it('has a label, a limit and no focus on its own', async () => {
    await openLoaded()

    expect(searchField().type).toBe('search')
    expect(searchField().maxLength).toBe(120)
    expect(searchField().getAttribute('autocomplete')).toBe('off')
    expect(searchField().getAttribute('spellcheck')).toBe('false')
    expect(searchField().placeholder).toBe('Buscar por nome, CPF ou RG')
    expect(document.activeElement).not.toBe(searchField())
  })

  it('asks once, a pause after the last of several keys', async () => {
    await openLoaded()

    for (const value of ['h', 'he', 'hel']) {
      type(value)
      await wait(SEARCH_DEBOUNCE_MS - 1)
    }
    expect(terms()).toEqual([''])
    await wait(1)

    expect(terms()).toEqual(['', 'hel'])
  })

  it('sends the term trimmed, and only spaces are the whole list', async () => {
    await openLoaded()

    type('   ')
    await wait()
    expect(terms()).toEqual([''])
    type('  ana  ')
    await wait()
    type('  ana   ')
    await wait()

    expect(terms()).toEqual(['', 'ana'])
  })

  it('gives up the request in the air at the next key', async () => {
    await openLoaded()
    answeredByHand()
    type('ana')
    await wait()

    type('anab')

    expect(sent[1].signal.aborted).toBe(true)
  })

  it('does not let an old answer that arrives last replace the new one', async () => {
    await openLoaded()
    const answer = answeredByHand()
    type('velha')
    await wait()
    type('nova')
    await wait()

    await answer(1, named('Resposta Nova'))
    await answer(0, named('Resposta Velha'))

    expect(names()).toEqual(['Resposta Nova'])
    expect(count()).toBe('1 resultado para “nova”')
  })

  it('asks again when the term goes back before the pause ends', async () => {
    await openLoaded()
    answeredByHand()
    type('ana')
    await wait()

    type('anab')
    type('ana')
    await wait()

    expect(terms()).toEqual(['', 'ana', 'ana'])
  })

  it('keeps the old rows, marked as busy and without a count, while another term loads', async () => {
    await openLoaded()
    const answer = answeredByHand()

    type('ana')
    await wait()

    expect(rows()).toHaveLength(10)
    expect(count()).toBe('Buscando…')
    expect(screen.getByRole('region').getAttribute('aria-busy')).toBe('true')
    expect(screen.getByText('Atualizando…')).toBeTruthy()
    await answer(0, pageOf([row(1), row(2), row(3)]))
    expect(count()).toBe('3 resultados para “ana”')
    expect(document.querySelector('.announcement')!.textContent).toContain('3 resultados para “ana”')
    expect(screen.getByRole('region').getAttribute('aria-busy')).toBe('false')
  })

  it('says that nothing was found, and never while the next term loads', async () => {
    await openLoaded()
    donors = () => pageOf([])
    type('zz')
    await wait()
    expect(screen.getByText('Nenhum doador encontrado para “zz”.')).toBeTruthy()
    expect(screen.getByText('Procure pelo nome, CPF ou RG.')).toBeTruthy()
    expect(count()).toBe('Nenhum resultado para “zz”')
    answeredByHand()

    type('zzz')
    await wait()

    expect(screen.queryByText(/Nenhum doador/)).toBeNull()
    expect(screen.getByText('Carregando doadores…')).toBeTruthy()
  })

  it('takes the old rows away when the new request fails, and retries the same term', async () => {
    await openLoaded()
    donors = () => capturedResponse('appDown')
    type('ana')
    await wait()

    expect(screen.getByRole('alert').textContent).toBe(failure)
    expect(rows()).toHaveLength(0)
    expect(count()).toBe('')
    fireEvent.click(screen.getByRole('button', { name: 'Tentar de novo' }))
    await wait(0)

    expect(terms()).toEqual(['', 'ana', 'ana'])
  })

  it('leaves the term and the names nowhere but on the screen', async () => {
    const consoles = (['log', 'info', 'warn', 'error', 'debug'] as const).map((level) => vi.spyOn(console, level))
    const title = document.title
    await openLoaded()
    type('700.000.000-78')
    await wait()
    donors = () => capturedResponse('appDown')
    type('700.000.000-78 x')
    await wait()

    const outside = JSON.stringify([
      { ...localStorage },
      { ...sessionStorage },
      document.cookie,
      window.location.href,
      document.querySelector('output')!.textContent,
      consoles.flatMap((spy) => spy.mock.calls),
    ])
    expect(outside).not.toContain('700.000')
    expect(outside).not.toContain('Almeida')
    expect(document.title).toBe(title)
  })
})

const pageButton = (name: string) => screen.getByRole<HTMLButtonElement>('button', { name })
const click = async (name: string) => {
  fireEvent.click(pageButton(name))
  await wait(0)
}
const footer = () => document.querySelector('.list-footer > span')!.textContent
const current = () => document.querySelector('[aria-current="page"]')!.textContent
const listRegion = () => screen.getByRole('region', { name: 'Lista de doadores' })

/** A server with "total" donors, in pages of 10. */
function server(total: () => number) {
  return ({ page }: Sent) => {
    const rows = Array.from({ length: Math.max(0, Math.min(10, total() - page * 10)) }, (_, i) => row(page * 10 + i + 1))
    return pageOf(rows, total(), page)
  }
}

async function openWith(total: () => number) {
  donors = server(total)
  open()
  await shown('Pessoa Inventada 1')
  vi.useFakeTimers()
}

describe('the pages', () => {
  it('goes forward, back and to a number, and stops at both ends', async () => {
    await openWith(() => 25)
    expect(footer()).toBe('Mostrando 1–10 de 25 doadores')
    expect([pageButton('Anterior').disabled, pageButton('Próxima').disabled]).toEqual([true, false])
    expect(current()).toBe('1')

    await click('Próxima')
    expect(footer()).toBe('Mostrando 11–20 de 25 doadores')
    await click('Página 3')
    expect(footer()).toBe('Mostrando 21–25 de 25 doadores')
    expect([pageButton('Anterior').disabled, pageButton('Próxima').disabled]).toEqual([false, true])
    expect(current()).toBe('3')
    await click('Anterior')

    expect(sent.map((request) => request.page)).toEqual([0, 1, 2, 1])
  })

  it('takes the focus to the list and announces where it is', async () => {
    await openWith(() => 25)

    await click('Próxima')

    expect(document.activeElement).toBe(listRegion())
    const announcement = document.querySelector('.announcement')!
    expect(announcement.getAttribute('aria-live')).toBe('polite')
    expect(announcement.textContent).toBe(
      '25 doadores cadastrados. Página 2 de 3. Mostrando 11–20 de 25 doadores.',
    )
  })

  it('scrolls to the start of the page, not to the list, and leaves the focus on the list', async () => {
    await openWith(() => 25)
    const toList = vi.fn()
    listRegion().scrollIntoView = toList

    await click('Próxima')

    expect(vi.mocked(window.scrollTo).mock.calls).toEqual([[{ top: 0, left: 0, behavior: 'smooth' }]])
    expect(toList).not.toHaveBeenCalled()
    expect(document.activeElement).toBe(listRegion())
  })

  it('scrolls with no animation for a person who asked for less motion', async () => {
    const matchMedia = vi.fn((query: string) => ({ matches: query === '(prefers-reduced-motion: reduce)' }))
    vi.stubGlobal('matchMedia', matchMedia)
    await openWith(() => 25)

    await click('Próxima')

    expect(vi.mocked(window.scrollTo).mock.calls).toEqual([[{ top: 0, left: 0, behavior: 'auto' }]])
  })

  it('shows a gap in a long list', async () => {
    await openWith(() => 1000)

    await click('Página 2')
    await click('Página 3')
    await click('Página 4')
    await click('Página 5')

    const nav = screen.getByRole('navigation', { name: 'Paginação' })
    expect(nav.textContent).toBe('Anterior1…456…100Página 5 de 100Próxima')
    expect(count()).toBe('1.000 doadores cadastrados')
  })

  it('says the position, for the narrow screen, and it follows the page', async () => {
    await openWith(() => 25)
    const nav = screen.getByRole('navigation', { name: 'Paginação' })
    expect(within(nav).getByText('Página 1 de 3')).toBeTruthy()

    await click('Próxima')

    expect(within(nav).getByText('Página 2 de 3')).toBeTruthy()
  })

  it('writes a position past a thousand as a Brazilian number', async () => {
    donors = server(() => 10_016)
    open()
    await shown('Pessoa Inventada 1')

    const nav = screen.getByRole('navigation', { name: 'Paginação' })
    expect(within(nav).getByText('Página 1 de 1.002')).toBeTruthy()
  })

  it('shows one donor in the singular, with both ends off', async () => {
    donors = server(() => 1)
    open()
    await shown('Pessoa Inventada 1')

    expect(footer()).toBe('Mostrando 1–1 de 1 doador')
    expect([pageButton('Anterior').disabled, pageButton('Próxima').disabled]).toEqual([true, true])
  })

  it('goes back to the first page with a new term', async () => {
    await openWith(() => 25)
    await click('Próxima')

    type('pessoa')
    await wait()

    expect(sent.at(-1)).toMatchObject({ search: 'pessoa', page: 0 })
  })

  it('asks for the last page when the one asked is past the end', async () => {
    let total = 25
    await openWith(() => total)
    await click('Próxima')
    total = 15

    await click('Página 3')

    expect(sent.map((request) => request.page)).toEqual([0, 1, 2, 1])
    expect(footer()).toBe('Mostrando 11–15 de 15 doadores')
  })

  it('corrects only once, and then says it could not load', async () => {
    await openWith(() => 25)
    donors = ({ page }) => pageOf([], 15, page)

    await click('Próxima')
    await wait(1000)

    expect(sent.map((request) => request.page)).toEqual([0, 1])
    expect(screen.getByRole('alert').textContent).toBe(failure)
  })

  it('corrects only once, even if the list keeps shrinking', async () => {
    await openWith(() => 25)
    // Whatever page is asked, it is already past the end
    donors = ({ page }) =>
      new Response(
        JSON.stringify({ content: [], page: { size: 10, number: page, totalElements: 5, totalPages: page } }),
      )

    await click('Página 3')
    await wait(1000)

    expect(sent.map((request) => request.page)).toEqual([0, 2, 1])
    expect(screen.getByRole('alert').textContent).toBe(failure)
  })

  it('keeps the count while another page loads, with the old rows', async () => {
    await openWith(() => 25)
    answeredByHand()

    await click('Próxima')

    expect(count()).toBe('25 doadores cadastrados')
    expect(rows()).toHaveLength(10)
  })

  it('retries the same page', async () => {
    await openWith(() => 25)
    donors = () => capturedResponse('appDown')
    await click('Próxima')
    donors = server(() => 25)

    await click('Tentar de novo')

    expect(sent.map((request) => request.page)).toEqual([0, 1, 1])
    expect(footer()).toBe('Mostrando 11–20 de 25 doadores')
  })
})
