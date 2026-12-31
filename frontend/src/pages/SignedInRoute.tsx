import { Navigate } from 'react-router'
import { usePendingOutcome } from '../components/PendingOutcome'
import { StatusPending } from '../components/StatusPending'
import { SessionGate } from '../features/session/SessionGate'
import { SignedInLayout } from '../features/session/SignedInLayout'
import { useSetupStatus } from '../features/setup/useSetupStatus'

/** What every screen behind the login asks first; then the layout with the screen inside. */
export function SignedInRoute() {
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
  return <SessionGate active={<SignedInLayout />} none={<Navigate to="/login" replace />} />
}
