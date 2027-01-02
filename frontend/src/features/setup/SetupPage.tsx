import { useState } from 'react'
import { Link, Navigate } from 'react-router'
import { Card } from '../../components/Card'
import { usePendingOutcome } from '../../components/PendingOutcome'
import { RecoveryCodeStep } from '../../components/RecoveryCodeStep'
import { StatusPending } from '../../components/StatusPending'
import { StepTitle } from '../../components/StepTitle'
import { AccountStep } from './AccountStep'
import { LostOutcome } from './LostOutcome'
import { useSetupCode } from './SetupCodeContext'
import { SetupCodeForm } from './SetupCodeForm'
import { SetupHelp } from './SetupHelp'
import { useSetupStatus } from './useSetupStatus'

export function SetupPage() {
  const result = useSetupStatus()
  const { setupCode, setSetupCode, outcome, setOutcome } = useSetupCode()
  // The accepted code was refused later, at the creation of the account
  const [attemptsLeft, setAttemptsLeft] = useState<number>()
  // The administrator was created while this page was open
  const [closed, setClosed] = useState(false)
  // A backup was restored here, or the account appeared while a restoration was being asked
  const [toLogin, setToLogin] = useState(false)
  const { announceOnLogin } = usePendingOutcome()

  if (toLogin) {
    return <Navigate to="/login" replace />
  }
  // Before the status: once the account exists, the status says there is nothing to set up
  if (outcome?.kind === 'done') {
    return <Navigate to="/" replace />
  }
  if (outcome?.kind === 'code') {
    return (
      <RecoveryCodeStep
        code={outcome.recoveryCode}
        title="Guarde seu código de recuperação"
        lead={
          <>
            Se esquecer a senha, este código permite criar uma nova. <strong>Ele aparece só desta vez</strong> e não
            fica salvo em lugar nenhum do programa.
          </>
        }
        onContinue={() => setOutcome({ kind: 'done' })}
      />
    )
  }
  if (outcome) {
    return <LostOutcome created={outcome.kind === 'createdUnreadable'} />
  }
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
        <StepTitle>O sistema já foi configurado</StepTitle>
        <p>
          <Link to="/">Ir para o início</Link>
        </p>
      </Card>
    )
  }
  if (setupCode !== null) {
    return (
      <AccountStep
        canRestore={result.status.canRestore}
        setupCode={setupCode}
        onLogin={(notice) => {
          if (notice) {
            announceOnLogin(notice)
          }
          setSetupCode(null)
          setToLogin(true)
        }}
        onRejected={(left) => {
          setSetupCode(null)
          setAttemptsLeft(left)
        }}
        onClosed={() => {
          setSetupCode(null)
          setClosed(true)
        }}
        onOutcome={(next) => {
          setSetupCode(null)
          setOutcome(next)
        }}
      />
    )
  }
  return (
    <Card footer="Depois que o usuário é criado, esta tela deixa de existir.">
      <p className="kicker">
        <svg className="icon" width="22" height="22" viewBox="0 0 24 24" aria-hidden="true">
          <path d="M12 3 5 6v5c0 4.4 2.9 8.4 7 10 4.1-1.6 7-5.6 7-10V6Z" />
          <path d="m9.5 12 2 2 3.5-4" />
        </svg>
        <span>Primeiro acesso</span>
      </p>
      {attemptsLeft === undefined ? (
        <h1 className="title">Informe o código de configuração</h1>
      ) : (
        <StepTitle className="title">Informe o código de configuração</StepTitle>
      )}
      <p className="lead">
        Ao iniciar pela primeira vez, o sistema gerou um código de configuração e o deixou no local onde está
        instalado. Assim, só quem tem acesso a esse local consegue criar o usuário.
      </p>
      <SetupCodeForm
        initialNotice={
          attemptsLeft === undefined
            ? undefined
            : {
                title: 'O código de configuração não foi aceito.',
                message:
                  'Digite-o de novo. ' +
                  (attemptsLeft === 1 ? 'Resta 1 tentativa.' : `Restam ${attemptsLeft} tentativas.`),
              }
        }
        onAccepted={(code) => {
          setAttemptsLeft(undefined)
          setSetupCode(code)
        }}
        onClosed={() => setClosed(true)}
      />
      <SetupHelp />
    </Card>
  )
}
