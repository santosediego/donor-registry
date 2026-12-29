import { Card } from '../../components/Card'
import { SERVER_PROBLEMS } from './serverProblems'

/** What a page shows while it does not know the status of the installation. */
export function StatusPending({ problem }: { problem?: keyof typeof SERVER_PROBLEMS }) {
  return (
    <Card>
      <div aria-live="polite">
        {problem ? (
          <>
            <h1>{SERVER_PROBLEMS[problem].title}</h1>
            <p>{SERVER_PROBLEMS[problem].text}</p>
          </>
        ) : (
          <h1>Consultando o servidor…</h1>
        )}
      </div>
    </Card>
  )
}
