import type { Ref } from 'react'

type Props = {
  id: string
  label: string
  fileName?: string
  error?: string
  disabled?: boolean
  ref?: Ref<HTMLInputElement>
  onChoose: (file: File) => void
}

/**
 * The real file input, hidden from the eye only (it takes the focus and opens with Enter or Space), and
 * its label drawn as a button. No "accept": what is a backup is for the server to say.
 */
export function FileField({ id, label, fileName, error, disabled, ref, onChoose }: Props) {
  const [titleId, chooseId, nameId, errorId] = ['title', 'choose', 'name', 'error'].map((part) => `${id}-${part}`)
  return (
    <>
      <span id={titleId} className="label">
        {label}
      </span>
      <div className="file-row">
        <input
          type="file"
          id={id}
          ref={ref}
          className="visually-hidden file-input"
          disabled={disabled}
          aria-labelledby={`${titleId} ${chooseId}`}
          aria-describedby={error ? `${nameId} ${errorId}` : nameId}
          aria-invalid={error ? true : undefined}
          onChange={(event) => {
            const file = event.target.files?.[0]
            // Closing the picker without choosing keeps the file already chosen
            if (file) {
              onChoose(file)
            }
          }}
        />
        <label id={chooseId} htmlFor={id} className="button secondary">
          <svg className="icon" width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
            <path d="M4 7a2 2 0 0 1 2-2h4l2 2h6a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2Z" />
          </svg>
          Escolher arquivo
        </label>
        <span id={nameId} className="file-name" aria-live="polite">
          {fileName ?? 'Nenhum arquivo escolhido'}
        </span>
      </div>
      {error && (
        <p id={errorId} className="error" role="alert">
          <svg className="icon" width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
            <circle cx="12" cy="12" r="9" />
            <path d="M12 8v5" />
            <path d="M12 16.2v.01" />
          </svg>
          <span>{error}</span>
        </p>
      )}
    </>
  )
}
