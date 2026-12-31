// @vitest-environment jsdom
import { cleanup, render, screen, within } from '@testing-library/react'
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
