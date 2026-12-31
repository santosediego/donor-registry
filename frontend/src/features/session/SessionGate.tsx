import { useEffect, useState, type ReactNode } from 'react'
import { checkSession, type SessionState } from '../../api/session'
import { Button } from '../../components/Button'
import { Card } from '../../components/Card'
import { StepTitle } from '../../components/StepTitle'

type Props = {
  /** Shown with a session */
  active: ReactNode
  /** Shown without one */
  none: ReactNode
}

/** Asks the server whether there is a session, and never guesses when it does not answer. */
export function SessionGate({ active, none }: Props) {
  const [state, setState] = useState<SessionState>()
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    let current = true
    void checkSession().then((next) => {
      if (current) {
        setState(next)
      }
    })
    return () => {
      current = false
    }
  }, [attempt])

  if (state === 'active') {
    return active
  }
  if (state === 'none') {
    return none
  }
  return (
    <Card>
      <div aria-live="polite">
        {state === 'unknown' ? (
          <>
            <StepTitle>Não consegui verificar</StepTitle>
            <p>Não foi possível saber se você já entrou. Confira a conexão e tente de novo.</p>
          </>
        ) : (
          <h1>Consultando o servidor…</h1>
        )}
      </div>
      {state === 'unknown' && (
        <Button
          type="button"
          onClick={() => {
            setState(undefined)
            setAttempt(attempt + 1)
          }}
        >
          Tentar de novo
        </Button>
      )}
    </Card>
  )
}
