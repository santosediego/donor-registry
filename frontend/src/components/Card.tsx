import type { ReactNode } from 'react'
import { Page } from './Page'

type Props = {
  children: ReactNode
  footer?: string
  /** Something of its own below the card */
  after?: ReactNode
  /** For a form of few fields: a narrower column */
  narrow?: boolean
}

/** A page with one card and, optionally, a line below it. */
export function Card({ children, footer, after, narrow }: Props) {
  return (
    <Page>
      <div className={narrow ? 'narrow' : undefined}>
        <div className="card">{children}</div>
        {footer && <p className="footnote">{footer}</p>}
        {after}
      </div>
    </Page>
  )
}
