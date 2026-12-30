import { Notice } from '../../components/Notice'

export function LockNotice({ minutes }: { minutes: number }) {
  return (
    <Notice>
      <strong>Muitas tentativas.</strong> Tente de novo em {minutes} {minutes === 1 ? 'minuto' : 'minutos'}. Reiniciar o
      sistema também libera o campo; depois, recarregue a página.
    </Notice>
  )
}
