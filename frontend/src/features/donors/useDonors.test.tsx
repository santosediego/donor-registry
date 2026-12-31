// @vitest-environment jsdom
import { act, cleanup, renderHook } from '@testing-library/react'
import type { ReactNode } from 'react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { ListDonorsResult } from '../../api/donors'
import { SessionExpiry } from '../../components/SessionExpiry'
import { SEARCH_DEBOUNCE_MS, useDonors } from './useDonors'

// A call that cannot be cancelled: what is left to protect the screen is the check of the hook
const answers = vi.hoisted(() => [] as ((result: ListDonorsResult) => void)[])
vi.mock('../../api/donors', () => ({
  listDonors: () => new Promise((resolve) => answers.push(resolve)),
}))

const expired = vi.fn()
const wrapper = ({ children }: { children: ReactNode }) => <SessionExpiry value={expired}>{children}</SessionExpiry>

afterEach(() => {
  cleanup()
  vi.useRealTimers()
  answers.length = 0
  expired.mockClear()
})

const page: ListDonorsResult = { kind: 'page', donors: [], page: 0, size: 10, totalElements: 0, totalPages: 0 }

describe('useDonors', () => {
  it('throws away the answer of an older request even if it could not be cancelled', async () => {
    vi.useFakeTimers()
    const { result } = renderHook(useDonors, { wrapper })
    act(() => result.current.type('nova'))
    await act(() => vi.advanceTimersByTimeAsync(SEARCH_DEBOUNCE_MS))

    await act(async () => answers[1](page))
    await act(async () => answers[0]({ kind: 'sessionExpired' }))

    expect(result.current.search).toBe('nova')
    expect(result.current.result).toEqual(page)
    expect(expired).not.toHaveBeenCalled()
  })

  it('throws away an answer that arrives after a new key, before the next request', async () => {
    vi.useFakeTimers()
    const { result } = renderHook(useDonors, { wrapper })
    act(() => result.current.type('a'))

    await act(async () => answers[0](page))

    expect(result.current.result).toBeUndefined()
  })
})
