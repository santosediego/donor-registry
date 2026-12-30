import type { ReactNode } from 'react'
import { BrandHeader } from './BrandHeader'

/** The page of the screens without login: the brand and what comes below it. */
export function Page({ children }: { children: ReactNode }) {
  return (
    <main>
      <BrandHeader />
      {children}
    </main>
  )
}
