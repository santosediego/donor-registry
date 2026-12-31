import { useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { logout } from '../../api/logout'
import { Button } from '../../components/Button'
import { UnderConstruction } from '../../components/UnderConstruction'

/** Provisional, until the list of donors: it says the person is in, and lets them leave. */
export function SignedIn() {
  const [busy, setBusy] = useState(false)
  const [failed, setFailed] = useState(false)
  const sending = useRef(false)
  const navigate = useNavigate()

  async function leave() {
    if (sending.current) {
      return
    }
    sending.current = true
    setBusy(true)
    setFailed(false)
    if (await logout()) {
      void navigate('/login')
      return
    }
    sending.current = false
    setBusy(false)
    setFailed(true)
  }

  return (
    <UnderConstruction title="Você entrou no sistema." destination="A lista de doadores" part={26}>
      {failed && (
        <p className="error" role="alert">
          Não foi possível confirmar a saída. Tente de novo.
        </p>
      )}
      <Button type="button" variant="secondary" busy={busy} onClick={() => void leave()}>
        Sair
      </Button>
    </UnderConstruction>
  )
}
