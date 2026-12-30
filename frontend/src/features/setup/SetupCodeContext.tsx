import { createContext, useContext, useState, type ReactNode } from 'react'

/** How the creation of the account ended, when it did not end on a form to try again. */
export type Outcome =
  | { kind: 'code'; recoveryCode: string }
  | { kind: 'createdUnreadable' }
  | { kind: 'unknown' }
  // The person kept the code: nothing is held anymore
  | { kind: 'done' }

type SetupCodeState = {
  /** The code the server accepted, or null */
  setupCode: string | null
  setSetupCode: (code: string | null) => void
  outcome: Outcome | null
  setOutcome: (outcome: Outcome) => void
}

const SetupCodeContext = createContext<SetupCodeState | null>(null)

/**
 * What the first use keeps between its steps: the accepted setup code and the outcome, with the
 * recovery code. It sits above the routes, so neither a new status nor a navigation loses the code,
 * which is shown only once. Only in memory, never in storage, address or console: reloading the page
 * forgets it.
 */
export function SetupCodeProvider({ children }: { children: ReactNode }) {
  const [setupCode, setSetupCode] = useState<string | null>(null)
  const [outcome, setOutcome] = useState<Outcome | null>(null)
  return <SetupCodeContext value={{ setupCode, setSetupCode, outcome, setOutcome }}>{children}</SetupCodeContext>
}

export function useSetupCode(): SetupCodeState {
  const state = useContext(SetupCodeContext)
  if (!state) {
    throw new Error('useSetupCode needs a SetupCodeProvider')
  }
  return state
}
