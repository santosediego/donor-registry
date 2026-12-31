import { useRef } from 'react'
import { Button } from '../../components/Button'
import { DonorTable } from './DonorTable'
import { useDonors } from './useDonors'

const number = (value: number) => value.toLocaleString('pt-BR')

function countText(total: number): string {
  if (total === 0) {
    return 'Nenhum doador cadastrado'
  }
  return total === 1 ? '1 doador cadastrado' : `${number(total)} doadores cadastrados`
}

export function DonorList() {
  const { result, loading, retry } = useDonors()
  const region = useRef<HTMLElement>(null)
  // While asking again an old error is no longer news
  const failed = !loading && result !== undefined && result.kind !== 'page'
  const page = result?.kind === 'page' ? result : undefined

  return (
    <>
      <h1 className="list-title">Doadores</h1>
      <p className="list-count">{page && countText(page.totalElements)}</p>
      <section className="list-card" aria-label="Lista de doadores" tabIndex={-1} ref={region}>
        {failed ? (
          <div className="list-message">
            <p role="alert">Não foi possível carregar os doadores.</p>
            <Button
              type="button"
              variant="secondary"
              onClick={() => {
                // The button leaves the screen: the focus must not go with it
                region.current?.focus()
                retry()
              }}
            >
              Tentar de novo
            </Button>
          </div>
        ) : !page ? (
          <p className="list-message" role="status">
            Carregando doadores…
          </p>
        ) : page.totalElements === 0 ? (
          <p className="list-message">Nenhum doador cadastrado.</p>
        ) : (
          <DonorTable donors={page.donors} />
        )}
      </section>
    </>
  )
}
