import { createContext, useContext, useEffect, useRef, useState, type ReactNode } from 'react'
import { useLocation } from 'react-router'

/** The screen that owns what is waiting to be seen. */
export type Screen = '/setup' | '/recuperar-senha'

/** Something that happened only once and must be seen: a recovery code, or why there is none. */
export type Pending = { screen: Screen } & (
  | { kind: 'code'; recoveryCode: string }
  // The server did it, but the code did not arrive as promised
  | { kind: 'unreadable' }
  // No way to know whether the server did it
  | { kind: 'unknown' }
)

/** Said once by the login screen, to who was sent there or came back from another screen. */
export type LoginNotice =
  | 'passwordReset'
  | 'sessionExpired'
  | 'backupRestored'
  // The answer of the restoration was lost, and then the server said there is an administrator
  | 'backupProbablyRestored'

type PendingState = {
  pending: Pending | null
  setPending: (pending: Pending | null) => void
  /** Kept until the person leaves the login screen */
  loginNotice: LoginNotice | null
  announceOnLogin: (notice: LoginNotice) => void
}

const PendingContext = createContext<PendingState | null>(null)

/**
 * Sits above the routes, so neither a navigation nor a form that left the screen loses a recovery
 * code, which is shown only once. Only in memory, never in storage, address or console: reloading
 * the page forgets it.
 */
export function PendingOutcomeProvider({ children }: { children: ReactNode }) {
  const [pending, setPending] = useState<Pending | null>(null)
  const [loginNotice, setLoginNotice] = useState<LoginNotice | null>(null)
  const { pathname } = useLocation()
  const previous = useRef(pathname)

  // Gone once the person leaves the login screen, by entering or by any other way
  useEffect(() => {
    if (previous.current === '/login' && pathname !== '/login') {
      setLoginNotice(null)
    }
    previous.current = pathname
  }, [pathname])

  return (
    <PendingContext value={{ pending, setPending, loginNotice, announceOnLogin: setLoginNotice }}>
      {children}
    </PendingContext>
  )
}

export function usePendingOutcome(): PendingState {
  const state = useContext(PendingContext)
  if (!state) {
    throw new Error('usePendingOutcome needs a PendingOutcomeProvider')
  }
  return state
}
