import { useRef } from 'react'
import { Button } from '../../components/Button'
import { DonorTable } from './DonorTable'
import { useDonors } from './useDonors'

const number = (value: number) => value.toLocaleString('pt-BR')

function countText(total: number, search: string): string {
  if (search) {
    if (total === 0) {
      return `Nenhum resultado para “${search}”`
    }
    return total === 1 ? `1 resultado para “${search}”` : `${number(total)} resultados para “${search}”`
  }
  if (total === 0) {
    return 'Nenhum doador cadastrado'
  }
  return total === 1 ? '1 doador cadastrado' : `${number(total)} doadores cadastrados`
}

export function DonorList() {
  const { text, type, result, search, loading, searching, retry } = useDonors()
  const region = useRef<HTMLElement>(null)
  // While asking again an old error is no longer news
  const failed = !loading && result !== undefined && result.kind !== 'page'
  const page = result?.kind === 'page' ? result : undefined
  // An old "nothing found" is not kept while asking: it would look like the answer to the new request
  const waiting = !page || (loading && page.donors.length === 0)
  let count = ''
  if (searching) {
    count = 'Buscando…'
  } else if (page && !waiting) {
    count = countText(page.totalElements, search)
  }

  return (
    <>
      <h1 className="list-title">Doadores</h1>
      <p className="list-count">{count}</p>
      <div className="search">
        <label className="visually-hidden" htmlFor="search">
          Buscar doador
        </label>
        <svg className="icon" width="20" height="20" viewBox="0 0 24 24" aria-hidden="true">
          <circle cx="11" cy="11" r="7" />
          <path d="m20 20-3.5-3.5" />
        </svg>
        {/* No focus on opening: on a phone it would raise the keyboard. No longer than the longest name */}
        <input
          id="search"
          type="search"
          placeholder="Buscar por nome, CPF ou RG"
          maxLength={120}
          autoComplete="off"
          spellCheck={false}
          value={text}
          onChange={(event) => type(event.target.value)}
        />
      </div>
      {/* Always on the page, so that a screen reader hears what changes in it */}
      <p className="visually-hidden announcement" aria-live="polite">
        {loading || failed ? '' : count}
      </p>
      <section
        className={loading && !waiting ? 'list-card stale' : 'list-card'}
        aria-label="Lista de doadores"
        aria-busy={loading}
        tabIndex={-1}
        ref={region}
      >
        {failed ? (
          // The old rows go: they would look like the answer to what was asked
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
        ) : waiting ? (
          <p className="list-message" role="status">
            Carregando doadores…
          </p>
        ) : page.totalElements === 0 ? (
          <div className="list-message">
            {search ? (
              <>
                <p>Nenhum doador encontrado para “{search}”.</p>
                <p className="list-hint">Procure pelo nome, CPF ou RG.</p>
              </>
            ) : (
              <p>Nenhum doador cadastrado.</p>
            )}
          </div>
        ) : (
          <>
            {loading && (
              <p className="updating" role="status">
                Atualizando…
              </p>
            )}
            <DonorTable donors={page.donors} />
          </>
        )}
      </section>
    </>
  )
}
