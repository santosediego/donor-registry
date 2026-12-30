import { Page } from '../../components/Page'
import { StepTitle } from '../../components/StepTitle'
import { NewAccountForm, type NewAccountFormProps } from './NewAccountForm'

/** The second step: how to start. Restoring a backup will be a second card in "choices". */
export function AccountStep(props: NewAccountFormProps) {
  return (
    <Page>
      <p className="badge">
        <svg className="icon" width="16" height="16" viewBox="0 0 24 24" aria-hidden="true">
          <path d="m5 12.5 4.5 4.5L19 7.5" />
        </svg>
        Código de configuração confirmado
      </p>
      <StepTitle className="title">Bem-vindo. Vamos configurar o sistema.</StepTitle>
      <p className="lead">É o primeiro acesso. Crie o usuário para começar.</p>
      <div className="choices">
        <section className="card">
          <h2>Começar do zero</h2>
          <p>Crie o usuário. Só ele poderá entrar no programa.</p>
          <NewAccountForm {...props} />
        </section>
      </div>
    </Page>
  )
}
