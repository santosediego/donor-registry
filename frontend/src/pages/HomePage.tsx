import { Navigate } from 'react-router'
import { UnderConstruction } from '../components/UnderConstruction'
import { StatusPending } from '../features/setup/StatusPending'
import { useSetupStatus } from '../features/setup/useSetupStatus'

export function HomePage() {
  const result = useSetupStatus()

  if (result?.kind !== 'ok') {
    return <StatusPending problem={result?.kind} />
  }
  if (result.status.setupRequired) {
    return <Navigate to="/setup" replace />
  }
  // Until the login exists
  return <UnderConstruction title="O sistema já foi configurado." destination="A tela de login" part={25} />
}
