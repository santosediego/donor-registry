import type { ReactNode } from 'react'
import { LockNotice } from '../../components/LockNotice'
import { Page } from '../../components/Page'
import { StepTitle } from '../../components/StepTitle'
import { NewAccountForm, type NewAccountFormProps } from './NewAccountForm'
import { RestoreForm, type RestoreFormProps } from './RestoreForm'
import { useTurn } from './useTurn'

type Props = Omit<NewAccountFormProps, 'turn' | 'lockNotice'> &
  Pick<RestoreFormProps, 'onLogin'> & {
    /** A backup can be restored: the second card, and the wider page, exist only then */
    canRestore: boolean
  }

/** The second step: how to start. */
export function AccountStep({ canRestore, onLogin, ...account }: Props) {
  const turn = useTurn()
  return (
    <Page wide={canRestore}>
      <p className="badge">
        <svg className="icon" width="16" height="16" viewBox="0 0 24 24" aria-hidden="true">
          <path d="m5 12.5 4.5 4.5L19 7.5" />
        </svg>
        Código de configuração confirmado
      </p>
      <StepTitle className="title">Bem-vindo. Vamos configurar o sistema.</StepTitle>
      <p className="lead">
        {canRestore
          ? 'É o primeiro acesso. Escolha como começar: um cadastro novo ou os dados de um backup.'
          : 'É o primeiro acesso. Crie o usuário para começar.'}
      </p>
      {/* One notice for the two cards, which share the lock */}
      {canRestore && turn.locked && <LockNotice minutes={turn.minutes} />}
      <div className="choices">
        <Choice id="new-account" letter={canRestore ? 'A' : undefined} title="Começar do zero">
          <p>Crie o usuário. Só ele poderá entrar no programa.</p>
          <NewAccountForm {...account} turn={turn} lockNotice={!canRestore} />
        </Choice>
        {canRestore && (
          <Choice id="restore" letter="B" title="Restaurar um backup">
            <p>Tem uma instalação anterior? Traga tudo de volta: doadores, usuário e configurações.</p>
            <RestoreForm setupCode={account.setupCode} turn={turn} onRejected={account.onRejected} onLogin={onLogin} />
          </Choice>
        )}
      </div>
    </Page>
  )
}

type ChoiceProps = { id: string; letter?: string; title: string; children: ReactNode }

function Choice({ id, letter, title, children }: ChoiceProps) {
  return (
    <section className="card" aria-labelledby={`${id}-title`}>
      <div className="card-heading">
        {letter && (
          <span className="letter" aria-hidden="true">
            {letter}
          </span>
        )}
        <h2 id={`${id}-title`}>{title}</h2>
      </div>
      {children}
    </section>
  )
}
