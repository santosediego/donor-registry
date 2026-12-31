import { formatNumber } from './format'
import { pageWindow } from './pagination'

type Props = {
  /** Starts at 0, as in the API */
  page: number
  totalPages: number
  onGo: (page: number) => void
}

// Nothing is disabled while a page loads: the button would drop the focus
export function Pagination({ page, totalPages, onGo }: Props) {
  return (
    <nav className="pagination" aria-label="Paginação">
      <button type="button" className="pg pg-step" disabled={page === 0} onClick={() => onGo(page - 1)}>
        <svg className="icon" width="16" height="16" viewBox="0 0 24 24" aria-hidden="true">
          <path d="m15 6-6 6 6 6" />
        </svg>
        Anterior
      </button>
      {pageWindow(page + 1, totalPages).map((item, index) =>
        item === 'gap' ? (
          <span className="pg-gap" key={`gap-${index}`}>
            …
          </span>
        ) : (
          <button
            type="button"
            className="pg"
            key={item}
            aria-label={`Página ${item}`}
            aria-current={item === page + 1 ? 'page' : undefined}
            onClick={() => onGo(item - 1)}
          >
            {item}
          </button>
        ),
      )}
      {/* On a narrow screen it takes the place of the numbers; the CSS shows one or the other */}
      <span className="pg-position">
        Página {formatNumber(page + 1)} de {formatNumber(totalPages)}
      </span>
      <button type="button" className="pg pg-step" disabled={page >= totalPages - 1} onClick={() => onGo(page + 1)}>
        Próxima
        <svg className="icon" width="16" height="16" viewBox="0 0 24 24" aria-hidden="true">
          <path d="m9 6 6 6-6 6" />
        </svg>
      </button>
    </nav>
  )
}
