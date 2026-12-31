import { Button } from '../../components/Button'
import { Card } from '../../components/Card'
import { StepTitle } from '../../components/StepTitle'

type Props = {
  /** The server said it changed; otherwise there is no way to know */
  changed: boolean
  onLeave: () => void
}

/** The cases where the new recovery code will not be shown: never said as a plain failure. */
export function LostRecovery({ changed, onLeave }: Props) {
  return (
    <Card>
      <StepTitle>
        {changed
          ? 'A senha foi trocada, mas não deu para ler o código novo'
          : 'Não foi possível confirmar se a senha foi trocada'}
      </StepTitle>
      {changed ? (
        <p>
          Entre com a <strong>senha nova</strong>. O código antigo deixou de valer e o novo não pode ser mostrado de
          novo: para ter outro, use o comando <code>reset-admin</code>, que também define outra senha.
        </p>
      ) : (
        <>
          <p>
            O servidor pode ainda estar terminando o pedido. Espere um minuto e tente entrar com a{' '}
            <strong>senha nova</strong>. Se funcionar, a troca foi feita, mas o código novo não pode ser mostrado de
            novo: para ter outro, use o <code>reset-admin</code>, que também define outra senha.
          </p>
          <p>
            Se não funcionar, repita a recuperação com o mesmo código. Se ele for recusado, a troca pode ter sido feita
            (tente entrar com a senha nova) ou o código foi digitado errado.
          </p>
        </>
      )}
      <Button type="button" onClick={onLeave}>
        Ir para o login
      </Button>
    </Card>
  )
}
