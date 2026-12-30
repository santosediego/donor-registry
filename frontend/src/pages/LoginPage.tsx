import { Navigate } from 'react-router'
import { usePendingOutcome } from '../components/PendingOutcome'
import { StatusPending } from '../components/StatusPending'
import { LoginForm } from '../features/login/LoginForm'
import { SessionGate } from '../features/session/SessionGate'
import { useSetupStatus } from '../features/setup/useSetupStatus'

export function LoginPage() {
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
  return <SessionGate active={<Navigate to="/" replace />} none={<LoginForm />} />
}
