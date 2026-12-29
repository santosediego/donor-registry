import type { InputHTMLAttributes, Ref } from 'react'

type Props = InputHTMLAttributes<HTMLInputElement> & {
  id: string
  label: string
  hint: string
  /** Takes the place of the hint, and is announced */
  error?: string
  ref?: Ref<HTMLInputElement>
}

export function TextField({ id, label, hint, error, ref, ...input }: Props) {
  const messageId = `${id}-message`
  return (
    <>
      <label className="label" htmlFor={id}>
        {label}
      </label>
      <input
        {...input}
        id={id}
        ref={ref}
        className="field"
        type="text"
        aria-invalid={error ? true : undefined}
        aria-describedby={messageId}
      />
      {error ? (
        <p id={messageId} className="error" role="alert">
          <svg className="icon" width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
            <circle cx="12" cy="12" r="9" />
            <path d="M12 8v5" />
            <path d="M12 16.2v.01" />
          </svg>
          <span>{error}</span>
        </p>
      ) : (
        <p id={messageId} className="hint">
          {hint}
        </p>
      )}
    </>
  )
}
