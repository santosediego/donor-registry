import type { ReactNode } from 'react'

type Props = {
  children: ReactNode
  /** "button" does not submit the form around it */
  type?: 'submit' | 'button'
  variant?: 'primary' | 'secondary'
  busy?: boolean
  disabled?: boolean
  onClick?: () => void
}

export function Button({ children, type = 'submit', variant = 'primary', busy = false, disabled, onClick }: Props) {
  return (
    <button
      type={type}
      className={variant === 'secondary' ? 'button secondary' : 'button'}
      disabled={disabled || busy}
      aria-busy={busy}
      onClick={onClick}
    >
      {busy && <span className="spinner" aria-hidden="true" />}
      {children}
    </button>
  )
}
