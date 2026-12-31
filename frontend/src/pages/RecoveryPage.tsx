import { Navigate, useNavigate } from 'react-router'
import { usePendingOutcome } from '../components/PendingOutcome'
import { RecoveryCodeStep } from '../components/RecoveryCodeStep'
import { StatusPending } from '../components/StatusPending'
import { LostRecovery } from '../features/recovery/LostRecovery'
import { RecoveryForm } from '../features/recovery/RecoveryForm'
import { useSetupStatus } from '../features/setup/useSetupStatus'

export function RecoveryPage() {
  const result = useSetupStatus()
  const { pending, setPending, announceOnLogin } = usePendingOutcome()
  const navigate = useNavigate()

  function leave() {
    setPending(null)
    void navigate('/login')
  }

  // Before the status: what is waiting to be seen does not depend on the server
  if (pending) {
    if (pending.screen !== '/recuperar-senha') {
      return <Navigate to={pending.screen} replace />
    }
    if (pending.kind !== 'code') {
      return <LostRecovery changed={pending.kind === 'unreadable'} onLeave={leave} />
    }
    return (
      <RecoveryCodeStep
        code={pending.recoveryCode}
        title="Guarde seu novo código de recuperação"
        lead={
          <>
            O código anterior deixou de valer. <strong>Este aparece só desta vez.</strong>
          </>
        }
        onContinue={() => {
          announceOnLogin('passwordReset')
          leave()
        }}
      />
    )
  }
  if (result?.kind !== 'ok') {
    return <StatusPending problem={result?.kind} />
  }
  if (result.status.setupRequired) {
    return <Navigate to="/setup" replace />
  }
  return <RecoveryForm />
}
