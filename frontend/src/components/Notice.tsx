import type { ReactNode } from 'react'

type Props = {
  children: ReactNode
  /** Good news, announced without interrupting */
  success?: boolean
}

export function Notice({ children, success }: Props) {
  return (
    <div className={success ? 'notice success' : 'notice'} role={success ? 'status' : 'alert'}>
      <svg className="icon" width="20" height="20" viewBox="0 0 24 24" aria-hidden="true">
        {success ? (
          <path d="m5 12.5 4.5 4.5L19 7.5" />
        ) : (
          <>
            <circle cx="12" cy="12" r="9" />
            <path d="M12 7v5l3 2" />
          </>
        )}
      </svg>
      <div>{children}</div>
    </div>
  )
}
