import { useCallback, useRef, useState } from 'react'
import { Outlet, useNavigate } from 'react-router'
import { logout } from '../../api/logout'
import { usePendingOutcome } from '../../components/PendingOutcome'
import { SessionExpiry } from '../../components/SessionExpiry'
import { TopBar } from '../../components/TopBar'

/** The bar with "Sair", what to do when the session ends and, below, the screen of the route. */
export function SignedInLayout() {
  const [busy, setBusy] = useState(false)
  const [failed, setFailed] = useState(false)
  const sending = useRef(false)
  // A screen found the session ended while "Sair" was on its way
  const expiredMeanwhile = useRef(false)
  const navigate = useNavigate()
  const { announceOnLogin } = usePendingOutcome()

  const goToLoginAsExpired = useCallback(() => {
    announceOnLogin('sessionExpired')
    // Replace: "back" must not return to a screen that can no longer be shown
    void navigate('/login', { replace: true })
  }, [announceOnLogin, navigate])

  const sessionExpired = useCallback(() => {
    // Who is leaving is not told that the session expired
    if (sending.current) {
      expiredMeanwhile.current = true
      return
    }
    goToLoginAsExpired()
  }, [goToLoginAsExpired])

  async function leave() {
    if (sending.current) {
      return
    }
    sending.current = true
    setBusy(true)
    setFailed(false)
    if (await logout()) {
      // Leaving unmounts the screen, and with it whatever donor data it held
      void navigate('/login')
      return
    }
    if (expiredMeanwhile.current) {
      goToLoginAsExpired()
      return
    }
    sending.current = false
    setBusy(false)
    setFailed(true)
  }

  return (
    <>
      <TopBar busy={busy} failed={failed} onLeave={() => void leave()} />
      <main className="app">
        <SessionExpiry value={sessionExpired}>
          <Outlet />
        </SessionExpiry>
      </main>
    </>
  )
}
