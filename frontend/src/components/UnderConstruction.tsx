import type { ReactNode } from 'react'
import { Card } from './Card'
import { StepTitle } from './StepTitle'

type Props = {
  title: string
  /** What is still missing, as the subject of the sentence: "A lista de doadores" */
  destination: string
  /** The part of the roadmap that brings it */
  part: number
  /** What can still be done from here */
  children?: ReactNode
}

/** The page of a destination that does not exist yet. */
export function UnderConstruction({ title, destination, part, children }: Props) {
  return (
    <Card>
      <StepTitle>{title}</StepTitle>
      <p>
        {destination} chega na Parte {part}.
      </p>
      {children}
    </Card>
  )
}
