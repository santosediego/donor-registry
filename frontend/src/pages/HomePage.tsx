import { Navigate } from 'react-router'
import { usePendingOutcome } from '../components/PendingOutcome'
import { StatusPending } from '../components/StatusPending'
import { SessionGate } from '../features/session/SessionGate'
import { SignedIn } from '../features/session/SignedIn'
import { useSetupStatus } from '../features/setup/useSetupStatus'

export function HomePage() {
  const result = useSetupStatus()
  const { pending } = usePendingOutcome()

  // A recovery code, or what happened to it, is still waiting to be seen
  if (pending) {
    return <Navigate to={pending.screen} replace />
  }
  if (result?.kind !== 'ok') {
    return <StatusPending problem={result?.kind} />
  }
  if (result.status.setupRequired) {
    return <Navigate to="/setup" replace />
  }
  return <SessionGate active={<SignedIn />} none={<Navigate to="/login" replace />} />
}
