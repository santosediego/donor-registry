import type { ReactNode } from 'react'
import { BrandHeader } from './BrandHeader'

/** The page of the screens without login: the brand, a card and, optionally, a line below it. */
export function Card({ children, footer }: { children: ReactNode; footer?: string }) {
  return (
    <main>
      <BrandHeader />
      <div className="card">{children}</div>
      {footer && <p className="footnote">{footer}</p>}
    </main>
  )
}
