import { useState } from 'react'
import { Link, Navigate } from 'react-router'
import { Card } from '../components/Card'
import { useSetupCode } from '../setup/SetupCodeContext'
import { SetupCodeForm } from './SetupCodeForm'
import { SetupHelp } from './SetupHelp'
import { StatusPending } from './StatusPending'
import { useSetupStatus } from './useSetupStatus'

export function SetupPage() {
  const result = useSetupStatus()
  const { setupCode, setSetupCode } = useSetupCode()
  // The administrator was created while this page was open
  const [closed, setClosed] = useState(false)

  if (result?.kind !== 'ok') {
    return <StatusPending problem={result?.kind} />
  }
  if (!result.status.setupRequired) {
    return <Navigate to="/" replace />
  }
  if (closed) {
    // A link, not a redirect: with no code loaded yet the status still asks for the setup
    return (
      <Card>
        <h1>O sistema já foi configurado</h1>
        <p>
          <Link to="/">Ir para o início</Link>
        </p>
      </Card>
    )
  }
  if (setupCode !== null) {
    return (
      <Card>
        <p className="eyebrow">Em construção</p>
        <h1>Código confirmado.</h1>
        <p>Criar o administrador chega na Parte 24.</p>
      </Card>
    )
  }
  return (
    <Card footer="Depois que o administrador é criado, esta tela deixa de existir.">
      <p className="kicker">
        <svg className="icon" width="22" height="22" viewBox="0 0 24 24" aria-hidden="true">
          <path d="M12 3 5 6v5c0 4.4 2.9 8.4 7 10 4.1-1.6 7-5.6 7-10V6Z" />
          <path d="m9.5 12 2 2 3.5-4" />
        </svg>
        <span>Primeiro acesso</span>
      </p>
      <h1 className="title">Informe o código de configuração</h1>
      <p className="lead">
        Ao iniciar pela primeira vez, o sistema gerou um código de configuração e o deixou no local onde está
        instalado. Assim, só quem tem acesso a esse local consegue criar o administrador.
      </p>
      <SetupCodeForm onAccepted={setSetupCode} onClosed={() => setClosed(true)} />
      <SetupHelp />
    </Card>
  )
}
