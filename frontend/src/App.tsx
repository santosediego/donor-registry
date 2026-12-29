import { useEffect, useState } from 'react'
import { fetchSetupStatus, type SetupStatusResult } from './api/setupStatus'

/** Proof page: shows that the front, the proxy, the app and the database talk to each other. */
export function App() {
  const [result, setResult] = useState<SetupStatusResult>()

  useEffect(() => {
    void fetchSetupStatus().then(setResult)
  }, [])

  return (
    <main>
      <header>
        <span className="mark">
          <svg width="24" height="24" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M12 3.2c3.4 4.2 6 7.2 6 10.6a6 6 0 0 1-12 0c0-3.4 2.6-6.4 6-10.6Z" fill="currentColor" />
          </svg>
        </span>
        <span className="brand">Registro de Doadores</span>
      </header>
      <section className="card" aria-live="polite">
        <p className="eyebrow">Página de prova</p>
        <Status result={result} />
      </section>
    </main>
  )
}

function Status({ result }: { result: SetupStatusResult | undefined }) {
  if (!result) {
    return <h1>Consultando o servidor…</h1>
  }
  if (result.kind === 'unavailable') {
    return (
      <>
        <h1>Servidor fora do ar</h1>
        <p>Não foi possível falar com o servidor. Aguarde um instante e recarregue a página.</p>
      </>
    )
  }
  if (result.kind === 'invalid') {
    return (
      <>
        <h1>Resposta inesperada</h1>
        <p>O servidor respondeu de um jeito que esta página não entende. Recarregue a página em instantes.</p>
      </>
    )
  }
  const { setupRequired, canRestore } = result.status
  return (
    <>
      <h1>{setupRequired ? 'Instalação nova: falta criar o administrador.' : 'O administrador já foi criado.'}</h1>
      <p>
        {canRestore
          ? 'Esta instalação pode receber a restauração de um backup.'
          : 'Não é possível restaurar um backup: a instalação já está em uso.'}
      </p>
    </>
  )
}
