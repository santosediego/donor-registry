import { afterEach, describe, expect, it, vi } from 'vitest'
import { capturedResponse, type Captured } from '../test/responses'
import { listDonors } from './donors'
import { callApi, TIMEOUT_MS } from './request'

const QUERY = { search: '', page: 0, size: 10 }
// Invented donor, written by hand for the format checks
const ROW = { id: 1, name: 'Pessoa Inventada', phone: '34900000000', cpf: '70000000078', rg: null, bloodType: null, city: null }
const PAGE = { size: 10, number: 0, totalElements: 1, totalPages: 1 }

function respondWith(response: Response | Error) {
  const fetchMock =
    response instanceof Error ? vi.fn().mockRejectedValue(response) : vi.fn().mockResolvedValue(response)
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

/** A fetch that only ends when its signal aborts, as the real one does. */
function hang() {
  vi.stubGlobal(
    'fetch',
    (_url: string, init: RequestInit) =>
      new Promise((_resolve, reject) => {
        const give = () => reject(new Error('aborted'))
        if (init.signal!.aborted) {
          give()
        }
        init.signal!.addEventListener('abort', give)
      }),
  )
}

afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

describe('listDonors', () => {
  it('sends page and size, and no search nor sort when there is no term', async () => {
    const fetchMock = respondWith(capturedResponse('donorsPage'))

    await listDonors(QUERY)

    expect(fetchMock.mock.calls[0][0]).toBe('/api/donors?page=0&size=10')
  })

  it('encodes the term', async () => {
    const fetchMock = respondWith(capturedResponse('donorsNoResult'))

    await listDonors({ search: 'a&b=%', page: 2, size: 10 })

    expect(fetchMock.mock.calls[0][0]).toBe('/api/donors?search=a%26b%3D%25&page=2&size=10')
  })

  it('reads a captured page, with the empty columns as null', async () => {
    respondWith(capturedResponse('donorsPage'))

    const result = await listDonors(QUERY)

    expect(result).toMatchObject({ kind: 'page', page: 0, size: 10, totalElements: 12, totalPages: 2 })
    const donors = result.kind === 'page' ? result.donors : []
    expect(donors).toHaveLength(10)
    expect([donors[1].rg, donors[2].bloodType, donors[3].city]).toEqual([null, null, null])
  })

  it.each<[Captured, object]>([
    ['donorsLastPage', { kind: 'page', page: 1, totalPages: 2 }],
    ['donorsNoResult', { kind: 'page', donors: [], totalElements: 0, totalPages: 0 }],
    ['donorsBeyondTheEnd', { kind: 'page', donors: [], page: 5, totalPages: 2 }],
    ['donorsSessionNone', { kind: 'sessionExpired' }],
    ['donorsInvalidSort', { kind: 'unexpected' }],
    ['appDown', { kind: 'serverError' }],
  ])('classifies the captured %s', async (name, expected) => {
    respondWith(capturedResponse(name))

    expect(await listDonors(QUERY)).toMatchObject(expected)
  })

  it('says there was no answer when the network fails', async () => {
    respondWith(new TypeError('Failed to fetch'))

    expect(await listDonors(QUERY)).toEqual({ kind: 'noAnswer' })
  })

  it.each([
    ['no JSON', '<html></html>'],
    ['no content', JSON.stringify({ page: PAGE })],
    ['content that is not a list', JSON.stringify({ content: {}, page: PAGE })],
    ['no page', JSON.stringify({ content: [ROW] })],
    ['a total that is a text', JSON.stringify({ content: [ROW], page: { ...PAGE, totalElements: '1' } })],
    ['a negative number of pages', JSON.stringify({ content: [ROW], page: { ...PAGE, totalPages: -1 } })],
    ['an id that is not a number', JSON.stringify({ content: [{ ...ROW, id: '1' }], page: PAGE })],
    ['a donor without a name', JSON.stringify({ content: [{ ...ROW, name: undefined }], page: PAGE })],
    ['a donor without the rg field', JSON.stringify({ content: [{ ...ROW, rg: undefined }], page: PAGE })],
    ['a city that is a number', JSON.stringify({ content: [{ ...ROW, city: 3 }], page: PAGE })],
    ['a row that is null', JSON.stringify({ content: [null], page: PAGE })],
  ])('does not read a 200 with %s', async (_what, body) => {
    respondWith(new Response(body, { status: 200 }))

    expect(await listDonors(QUERY)).toEqual({ kind: 'unreadable' })
  })

  it('is cancelled, and not without an answer, when the caller gives it up', async () => {
    hang()
    const controller = new AbortController()

    const result = listDonors(QUERY, { signal: controller.signal })
    controller.abort()

    expect(await result).toEqual({ kind: 'cancelled' })
  })

  it('is cancelled when the signal was already aborted', async () => {
    hang()

    expect(await listDonors(QUERY, { signal: AbortSignal.abort() })).toEqual({ kind: 'cancelled' })
  })
})

describe('callApi with a signal', () => {
  it('still gives up at the time limit', async () => {
    vi.useFakeTimers()
    hang()

    const answer = callApi('/donors', { signal: new AbortController().signal })
    await vi.advanceTimersByTimeAsync(TIMEOUT_MS)

    expect(await answer).toBeNull()
  })
})
