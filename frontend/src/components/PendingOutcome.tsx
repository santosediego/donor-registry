import { createContext, useContext, useState, type ReactNode } from 'react'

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

type PendingState = {
  pending: Pending | null
  setPending: (pending: Pending | null) => void
}

const PendingContext = createContext<PendingState | null>(null)

/**
 * Sits above the routes, so neither a navigation nor a form that left the screen loses a recovery
 * code, which is shown only once. Only in memory, never in storage, address or console: reloading
 * the page forgets it.
 */
export function PendingOutcomeProvider({ children }: { children: ReactNode }) {
  const [pending, setPending] = useState<Pending | null>(null)
  return <PendingContext value={{ pending, setPending }}>{children}</PendingContext>
}

export function usePendingOutcome(): PendingState {
  const state = useContext(PendingContext)
  if (!state) {
    throw new Error('usePendingOutcome needs a PendingOutcomeProvider')
  }
  return state
}
