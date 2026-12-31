import { useEffect, useEffectEvent, useState } from 'react'
import { listDonors, type ListDonorsResult } from '../../api/donors'
import { useSessionExpired } from '../../components/SessionExpiry'

/** Sent in every request, whatever the server's default is. */
export const PAGE_SIZE = 10

/** The donors, only in the memory of the screen: gone when it leaves. */
export function useDonors() {
  // A new object is a new request, also when it asks for the same
  const [query, setQuery] = useState({ search: '', page: 0 })
  const [answer, setAnswer] = useState<{ query: typeof query; result: ListDonorsResult }>()

  const sessionExpired = useSessionExpired()
  // Not a dependency of the request: a new function must not ask for the list again
  const leave = useEffectEvent(sessionExpired)

  useEffect(() => {
    const controller = new AbortController()
    void listDonors({ ...query, size: PAGE_SIZE }, { signal: controller.signal }).then((result) => {
      if (result.kind === 'sessionExpired') {
        // No donor stays on the screen of someone who is no longer in
        setAnswer(undefined)
        leave()
      } else if (result.kind !== 'cancelled') {
        setAnswer({ query, result })
      }
    })
    return () => controller.abort()
  }, [query])

  return {
    /** The last answer; while loading it is still the one of the previous request */
    result: answer?.result,
    loading: answer?.query !== query,
    retry: () => setQuery({ ...query }),
  }
}
