import { useEffect, useRef, type ReactNode } from 'react'

/**
 * The title of a step that replaced another one without changing the address: it takes the focus, so
 * that a screen reader announces the change.
 */
export function StepTitle({ children, className }: { children: ReactNode; className?: string }) {
  const title = useRef<HTMLHeadingElement>(null)
  useEffect(() => title.current?.focus(), [])
  return (
    <h1 ref={title} tabIndex={-1} className={className}>
      {children}
    </h1>
  )
}
