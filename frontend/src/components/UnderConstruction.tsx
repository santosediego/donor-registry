import { Card } from './Card'

type Props = {
  title: string
  /** What is still missing, as the subject of the sentence: "A tela de login" */
  destination: string
  /** The part of the roadmap that brings it */
  part: number
}

/** The page of a destination that does not exist yet. */
export function UnderConstruction({ title, destination, part }: Props) {
  return (
    <Card>
      <h1>{title}</h1>
      <p>
        {destination} chega na Parte {part}.
      </p>
    </Card>
  )
}
