import { useEffect, useEffectEvent, useRef, useState } from 'react'
import { listDonors, type ListDonorsResult } from '../../api/donors'
import { useSessionExpired } from '../../components/SessionExpiry'

/** Sent in every request, whatever the server's default is. */
export const PAGE_SIZE = 10

/** A pause long enough not to ask once per letter, short enough to feel immediate. */
export const SEARCH_DEBOUNCE_MS = 300

/**
 * The donors and what was asked about them, only in the memory of the screen: gone when it leaves. The
 * term may be a CPF, so it is never put in the address, in a storage or in the title.
 */
export function useDonors() {
  const [text, setText] = useState('')
  // A new object is a new request, also when it asks for the same
  // "corrected": this page was already asked in place of one past the end
  const [query, setQuery] = useState({ search: '', page: 0, corrected: false })
  const [answer, setAnswer] = useState<{ query: typeof query; result: ListDonorsResult }>()
  // The trimmed term last typed
  const typed = useRef('')
  const timer = useRef<ReturnType<typeof setTimeout>>(undefined)
  const running = useRef<AbortController>(null)
  // Which request is the current one: an answer of any other is thrown away
  const latest = useRef(0)
  const sessionExpired = useSessionExpired()
  // Not a dependency of the request: a new function must not ask for the list again
  const leave = useEffectEvent(sessionExpired)

  useEffect(() => () => clearTimeout(timer.current), [])

  useEffect(() => {
    const controller = new AbortController()
    running.current = controller
    const mine = ++latest.current
    void listDonors({ ...query, size: PAGE_SIZE }, { signal: controller.signal }).then((result) => {
      // Cancelling is not enough by itself: an answer may already be on its way here
      if (mine !== latest.current || result.kind === 'cancelled') {
        return
      }
      if (result.kind === 'sessionExpired') {
        // No donor stays on the screen of someone who is no longer in
        setAnswer(undefined)
        leave()
        return
      }
      // Donors were removed and the page asked is past the end: the last one that exists, only once
      if (result.kind === 'page' && result.donors.length === 0 && result.totalElements > 0) {
        if (!query.corrected && query.page >= result.totalPages) {
          setQuery({ search: query.search, page: result.totalPages - 1, corrected: true })
          return
        }
        setAnswer({ query, result: { kind: 'unexpected' } })
        return
      }
      setAnswer({ query, result })
    })
    return () => controller.abort()
  }, [query])

  function type(value: string) {
    setText(value)
    const search = value.trim()
    // Spaces at the ends change nothing
    if (search === typed.current) {
      return
    }
    typed.current = search
    clearTimeout(timer.current)
    // What is being asked is already old
    latest.current++
    running.current?.abort()
    timer.current = setTimeout(
      // A new term starts at the first page; back to the same term, the request given up is made again
      () => setQuery((last) => ({ search, page: search === last.search ? last.page : 0, corrected: false })),
      SEARCH_DEBOUNCE_MS,
    )
  }

  const loading = answer?.query !== query
  return {
    text,
    type,
    /** The last answer; while loading it is still the one of the previous request */
    result: answer?.result,
    /** The term that answer is about */
    search: answer?.query.search ?? '',
    loading,
    /** Loading another term: the numbers on the screen are about the old one */
    searching: loading && answer !== undefined && answer.query.search !== query.search,
    /** Another page of the same term */
    goTo: (page: number) => setQuery({ search: query.search, page, corrected: false }),
    retry: () => setQuery({ ...query, corrected: false }),
  }
}
