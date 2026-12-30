import type { InputHTMLAttributes, ReactNode, Ref } from 'react'

export type TextFieldProps = InputHTMLAttributes<HTMLInputElement> & {
  id: string
  label: string
  hint?: string
  /** Takes the place of the hint, and is announced */
  error?: string
  ref?: Ref<HTMLInputElement>
  /** A control drawn inside the field, at its right end */
  adornment?: ReactNode
}

export function TextField({ id, label, hint, error, ref, adornment, className, ...input }: TextFieldProps) {
  const messageId = `${id}-message`
  const control = (
    <input
      type="text"
      {...input}
      id={id}
      ref={ref}
      className={className ? `field ${className}` : 'field'}
      aria-invalid={error ? true : undefined}
      aria-describedby={error || hint ? messageId : undefined}
    />
  )
  return (
    <>
      <label className="label" htmlFor={id}>
        {label}
      </label>
      {adornment ? (
        <div className="field-box">
          {control}
          {adornment}
        </div>
      ) : (
        control
      )}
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
        hint && (
          <p id={messageId} className="hint">
            {hint}
          </p>
        )
      )}
    </>
  )
}
