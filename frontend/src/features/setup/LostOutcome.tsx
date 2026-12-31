import { Button } from '../../components/Button'
import { Card } from '../../components/Card'
import { StepTitle } from '../../components/StepTitle'

/** The cases where the recovery code will not be shown: never said as a plain failure. */
export function LostOutcome({ created }: { created: boolean }) {
  return (
    <Card>
      <StepTitle>
        {created
          ? 'O usuário foi criado, mas não foi possível ler o código de recuperação'
          : 'Não foi possível confirmar se o usuário foi criado'}
      </StepTitle>
      <p>
        {created
          ? 'Recarregue a página: ela deve dizer que o sistema já foi configurado.'
          : 'Recarregue a página. Se ela disser que o sistema já foi configurado, o usuário existe.'}
      </p>
      <p>
        {created ? 'O código' : 'Nesse caso, o código'} de recuperação não pode ser mostrado de novo. Para ter um código
        novo, use o comando <code>reset-admin</code>, que também define uma senha nova. Ele está descrito em{' '}
        <code>docs/EXECUTAR-LOCAL.md</code>, seção "Perdi a senha".
      </p>
      <Button type="button" onClick={() => window.location.reload()}>
        Recarregar a página
      </Button>
    </Card>
  )
}
