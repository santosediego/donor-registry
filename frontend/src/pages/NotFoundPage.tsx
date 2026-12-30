import { Link } from 'react-router'
import { Card } from '../components/Card'

export function NotFoundPage() {
  return (
    <Card>
      <h1>Página não encontrada</h1>
      <p>
        <Link to="/">Ir para o início</Link>
      </p>
    </Card>
  )
}
