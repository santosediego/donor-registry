import { callApi, field, type ApiAnswer } from './request'
import { isSessionExpired } from './session'

/** A row of the list. CPF and phone come as digits only: the masks belong to the screen. */
export type Donor = {
  id: number
  name: string
  phone: string
  cpf: string
  rg: string | null
  bloodType: string | null
  city: string | null
}

export type DonorPage = {
  donors: Donor[]
  /** Starts at 0 */
  page: number
  size: number
  totalElements: number
  /** 0 when there is nothing */
  totalPages: number
}

export type ListDonorsResult =
  | ({ kind: 'page' } & DonorPage)
  | { kind: 'sessionExpired' }
  // Another 4xx: the front asked for something the API does not take
  | { kind: 'unexpected' }
  | { kind: 'serverError' }
  // Network failure or time limit
  | { kind: 'noAnswer' }
  // A 2xx whose body is not what the API promises
  | { kind: 'unreadable' }
  // The caller gave it up: not an error, nothing to show
  | { kind: 'cancelled' }

type Query = { search: string; page: number; size: number }

/** Never rejects. No "sort": the server orders by name. */
export async function listDonors(query: Query, options: { signal?: AbortSignal } = {}): Promise<ListDonorsResult> {
  const params = new URLSearchParams()
  if (query.search) {
    params.set('search', query.search)
  }
  params.set('page', String(query.page))
  // Always sent: a change of the server's default must not change the screen
  params.set('size', String(query.size))
  const answer = await callApi(`/donors?${params}`, { signal: options.signal })
  // Also when it was given up while the body was arriving
  if (options.signal?.aborted) {
    return { kind: 'cancelled' }
  }
  return classify(answer)
}

function classify(answer: ApiAnswer | null): ListDonorsResult {
  if (!answer) {
    return { kind: 'noAnswer' }
  }
  if (isSessionExpired(answer)) {
    return { kind: 'sessionExpired' }
  }
  if (answer.status >= 500) {
    return { kind: 'serverError' }
  }
  if (!answer.ok) {
    return { kind: 'unexpected' }
  }
  const page = readPage(answer.body)
  return page ? { kind: 'page', ...page } : { kind: 'unreadable' }
}

/** Null unless every field is there, with its type. */
function readPage(body: unknown): DonorPage | null {
  const content = field(body, 'content')
  const info = field(body, 'page')
  const page = field(info, 'number')
  const size = field(info, 'size')
  const totalElements = field(info, 'totalElements')
  const totalPages = field(info, 'totalPages')
  if (!Array.isArray(content) || !isCount(page) || !isCount(size) || !isCount(totalElements) || !isCount(totalPages)) {
    return null
  }
  const donors = content.map(readDonor)
  if (!donors.every((donor) => donor !== null)) {
    return null
  }
  return { donors, page, size, totalElements, totalPages }
}

function readDonor(value: unknown): Donor | null {
  const id = field(value, 'id')
  const name = field(value, 'name')
  const phone = field(value, 'phone')
  const cpf = field(value, 'cpf')
  const rg = field(value, 'rg')
  const bloodType = field(value, 'bloodType')
  const city = field(value, 'city')
  if (!isCount(id) || typeof name !== 'string' || typeof phone !== 'string' || typeof cpf !== 'string') {
    return null
  }
  if (!isText(rg) || !isText(bloodType) || !isText(city)) {
    return null
  }
  return { id, name, phone, cpf, rg, bloodType, city }
}

function isCount(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value >= 0
}

/** A column that may be empty: present, as a text or null. */
function isText(value: unknown): value is string | null {
  return value === null || typeof value === 'string'
}
