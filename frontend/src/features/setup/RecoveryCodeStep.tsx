import { useEffect, useState } from 'react'
import { Button } from '../../components/Button'
import { Card } from '../../components/Card'
import { StepTitle } from './StepTitle'

type Props = { code: string; onContinue: () => void }

/** The only time the recovery code is on a screen. The print style of app.css keeps the text and drops the controls. */
export function RecoveryCodeStep({ code, onContinue }: Props) {
  const [saved, setSaved] = useState(false)
  const [copy, setCopy] = useState<'copied' | 'failed'>()

  // The code does not come back: closing or reloading asks first, until the person says it is kept
  useEffect(() => {
    if (saved) {
      return
    }
    const warn = (event: BeforeUnloadEvent) => {
      event.preventDefault()
      // Older browsers ask only with this
      event.returnValue = ''
    }
    window.addEventListener('beforeunload', warn)
    return () => window.removeEventListener('beforeunload', warn)
  }, [saved])

  async function copyCode() {
    try {
      // Absent outside HTTPS and localhost: reading writeText from it throws, like a refusal
      await navigator.clipboard.writeText(code)
      setCopy('copied')
    } catch {
      setCopy('failed')
    }
  }

  return (
    <Card>
      <p className="kicker">
        <svg className="icon" width="22" height="22" viewBox="0 0 24 24" aria-hidden="true">
          <circle cx="8" cy="15" r="4" />
          <path d="m10.8 12.2 8.2-8.2m-3 3 3 3m-5-1 2 2" />
        </svg>
        <span>Passo final</span>
      </p>
      <StepTitle className="title">Guarde seu código de recuperação</StepTitle>
      <p className="lead">
        Se esquecer a senha, este código permite criar uma nova. <strong>Ele aparece só desta vez</strong> e não fica
        salvo em lugar nenhum do programa.
      </p>
      <div className="code-box" role="group" aria-label="Código de recuperação">
        <span>Seu código</span>
        <p className="recovery-code" translate="no" spellCheck={false}>
          {code}
        </p>
      </div>
      <div className="actions">
        <Button type="button" variant="secondary" onClick={() => void copyCode()}>
          <svg className="icon" width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
            <rect x="9" y="9" width="11" height="11" rx="2" />
            <path d="M5 15V6a2 2 0 0 1 2-2h9" />
          </svg>
          {copy === 'copied' ? 'Copiado' : 'Copiar código'}
        </Button>
        <Button type="button" variant="secondary" onClick={() => window.print()}>
          <svg className="icon" width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M7 9V4h10v5" />
            <rect x="4" y="9" width="16" height="8" rx="2" />
            <path d="M7 14h10v6H7z" />
          </svg>
          Imprimir
        </Button>
      </div>
      {/* Always on the page: a live region only announces what changes inside it */}
      <p className={copy === 'failed' ? 'copy-status error' : 'copy-status visually-hidden'} aria-live="polite">
        {copy === 'copied' && 'Código copiado.'}
        {copy === 'failed' && 'Não foi possível copiar. Selecione o código e use Ctrl+C.'}
      </p>
      <ul className="advice">
        <li>Anote em papel ou imprima, e guarde em um lugar seguro.</li>
        <li>Quem tiver este código consegue trocar a senha. Não deixe à vista.</li>
        <li>
          Se perder o código e esquecer a senha, a redefinição é feita onde o sistema está instalado, pelo comando{' '}
          <code>reset-admin</code>.
        </li>
      </ul>
      <label className="confirm">
        <input type="checkbox" checked={saved} onChange={(event) => setSaved(event.target.checked)} />
        <span>Anotei o código em um lugar seguro</span>
      </label>
      <Button type="button" disabled={!saved} onClick={onContinue}>
        Continuar
      </Button>
    </Card>
  )
}
