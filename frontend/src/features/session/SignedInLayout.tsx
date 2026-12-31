import { useRef, useState } from 'react'
import { Outlet, useNavigate } from 'react-router'
import { logout } from '../../api/logout'
import { TopBar } from '../../components/TopBar'

/** The bar with "Sair" and, below it, the screen of the route. */
export function SignedInLayout() {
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
      // Leaving unmounts the screen, and with it whatever donor data it held
      void navigate('/login')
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
        <Outlet />
      </main>
    </>
  )
}
