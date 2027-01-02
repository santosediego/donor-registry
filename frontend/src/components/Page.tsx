import type { ReactNode } from 'react'
import { BrandHeader } from './BrandHeader'

/** The page of the screens without login: the brand and what comes below it. */
export function Page({ children, wide }: { children: ReactNode; wide?: boolean }) {
  return (
    // "wide": two columns side by side, with the brand over both, at the left
    <main className={wide ? 'wide' : undefined}>
      <BrandHeader />
      {children}
    </main>
  )
}
