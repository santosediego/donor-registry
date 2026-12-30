import type { ReactNode } from 'react'
import { Page } from './Page'

/** A page with one card and, optionally, a line below it. */
export function Card({ children, footer }: { children: ReactNode; footer?: string }) {
  return (
    <Page>
      <div className="card">{children}</div>
      {footer && <p className="footnote">{footer}</p>}
    </Page>
  )
}
