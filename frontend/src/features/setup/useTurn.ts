import { useRef, useState } from 'react'
import { useLockout } from '../../components/useLockout'

export type Sender = 'create' | 'restore'

/**
 * What the two cards of the account step share: one request at a time on the screen, and one lock, since
 * both are checked by the server with the same setup code and the same counter of wrong attempts.
 */
export function useTurn() {
  const { locked, minutes, lock } = useLockout()
  const [sending, setSending] = useState<Sender>()
  // A second Enter can arrive before the screen disables the button
  const taken = useRef(false)

  return {
    locked,
    minutes,
    lock,
    sending,
    /** False while locked or while a request is on the way */
    free: () => !taken.current && !locked,
    start: (sender: Sender) => {
      taken.current = true
      setSending(sender)
    },
    end: () => {
      taken.current = false
      setSending(undefined)
    },
  }
}

export type Turn = ReturnType<typeof useTurn>
