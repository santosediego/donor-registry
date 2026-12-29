import { createContext, useContext, useState, type ReactNode } from 'react'

type SetupCodeState = {
  /** The code the server accepted, or null */
  setupCode: string | null
  setSetupCode: (code: string | null) => void
}

const SetupCodeContext = createContext<SetupCodeState | null>(null)

/**
 * Where the accepted code waits for the creation of the administrator (part 24), which sends it
 * again. Only in memory, never in storage, address or console: reloading the page forgets it.
 */
export function SetupCodeProvider({ children }: { children: ReactNode }) {
  const [setupCode, setSetupCode] = useState<string | null>(null)
  return <SetupCodeContext value={{ setupCode, setSetupCode }}>{children}</SetupCodeContext>
}

export function useSetupCode(): SetupCodeState {
  const state = useContext(SetupCodeContext)
  if (!state) {
    throw new Error('useSetupCode needs a SetupCodeProvider')
  }
  return state
}
