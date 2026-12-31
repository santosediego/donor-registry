import { BrandMark } from './BrandMark'
import { Button } from './Button'

type Props = {
  busy: boolean
  /** The server did not confirm the logout */
  failed: boolean
  onLeave: () => void
}

/** The bar of every screen behind the login. No user name: the server does not say who is in. */
export function TopBar({ busy, failed, onLeave }: Props) {
  return (
    <>
      <header className="topbar">
        <div className="topbar-inner">
          <div className="topbar-brand">
            <BrandMark />
            <span className="brand">Registro de Doadores</span>
          </div>
          <Button type="button" variant="ghost" busy={busy} onClick={onLeave}>
            {!busy && (
              <svg className="icon" width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
                <path d="M10 4H5v16h5" />
                <path d="m15 8 4 4-4 4" />
                <path d="M19 12H9" />
              </svg>
            )}
            Sair
          </Button>
        </div>
      </header>
      {failed && (
        <p className="error topbar-error" role="alert">
          Não foi possível confirmar a saída. Tente de novo.
        </p>
      )}
    </>
  )
}
