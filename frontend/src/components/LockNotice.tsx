import { Notice } from './Notice'

type Props = {
  minutes: number
  /** What restarting the system frees on this screen */
  frees?: string
}

export function LockNotice({ minutes, frees = 'o campo' }: Props) {
  return (
    <Notice>
      <strong>Muitas tentativas.</strong> Tente de novo em {minutes} {minutes === 1 ? 'minuto' : 'minutos'}. Reiniciar o
      sistema também libera {frees}; depois, recarregue a página.
    </Notice>
  )
}
