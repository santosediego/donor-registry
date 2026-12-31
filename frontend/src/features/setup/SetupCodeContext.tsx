import { createContext, useContext, useState, type ReactNode } from 'react'
import { PendingOutcomeProvider, usePendingOutcome, type Pending } from '../../components/PendingOutcome'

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
 * What the first use keeps between its steps: the accepted setup code and the outcome. The recovery
 * code itself is held by PendingOutcomeProvider, which the other screens share. Only in memory.
 */
export function SetupCodeProvider({ children }: { children: ReactNode }) {
  return (
    <PendingOutcomeProvider>
      <SetupState>{children}</SetupState>
    </PendingOutcomeProvider>
  )
}

function SetupState({ children }: { children: ReactNode }) {
  const [setupCode, setSetupCode] = useState<string | null>(null)
  const [done, setDone] = useState(false)
  const { pending, setPending } = usePendingOutcome()

  function setOutcome(next: Outcome) {
    setDone(next.kind === 'done')
    setPending(next.kind === 'done' ? null : toPending(next))
  }

  const outcome: Outcome | null = done ? { kind: 'done' } : toOutcome(pending)
  return <SetupCodeContext value={{ setupCode, setSetupCode, outcome, setOutcome }}>{children}</SetupCodeContext>
}

function toPending(outcome: Exclude<Outcome, { kind: 'done' }>): Pending {
  return outcome.kind === 'createdUnreadable'
    ? { screen: '/setup', kind: 'unreadable' }
    : { screen: '/setup', ...outcome }
}

function toOutcome(pending: Pending | null): Outcome | null {
  if (pending?.screen !== '/setup') {
    return null
  }
  if (pending.kind === 'code') {
    return { kind: 'code', recoveryCode: pending.recoveryCode }
  }
  return { kind: pending.kind === 'unreadable' ? 'createdUnreadable' : 'unknown' }
}

export function useSetupCode(): SetupCodeState {
  const state = useContext(SetupCodeContext)
  if (!state) {
    throw new Error('useSetupCode needs a SetupCodeProvider')
  }
  return state
}
