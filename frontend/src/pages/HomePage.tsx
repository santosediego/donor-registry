import { Navigate } from 'react-router'
import { Card } from '../components/Card'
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
  return (
    <Card>
      <h1>O sistema já foi configurado.</h1>
      <p>A tela de login chega na Parte 25.</p>
    </Card>
  )
}
