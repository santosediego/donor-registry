import { TextField, type TextFieldProps } from './TextField'

type Props = Omit<TextFieldProps, 'type' | 'adornment'> & {
  /** Owned by the form, so that one button can show several fields at once */
  visible: boolean
  /** Without it the field has no button and only follows "visible" */
  onToggle?: () => void
  /** For a second password on the same screen: each button needs a name of its own */
  toggleLabel?: string
}

export function PasswordField({ visible, onToggle, toggleLabel = 'Mostrar senha', className, ...field }: Props) {
  return (
    <TextField
      // A visible password is a text field: keep the browser from correcting or "checking" it
      spellCheck={false}
      autoCorrect="off"
      autoCapitalize="none"
      {...field}
      className={onToggle ? `${className ?? ''} with-button`.trim() : className}
      type={visible ? 'text' : 'password'}
      adornment={
        onToggle && (
          <button
            type="button"
            className="reveal"
            aria-pressed={visible}
            aria-label={toggleLabel}
            onClick={onToggle}
            disabled={field.disabled}
          >
            <svg className="icon" width="20" height="20" viewBox="0 0 24 24" aria-hidden="true">
              <path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12Z" />
              <circle cx="12" cy="12" r="3" />
              {visible && <path d="m4 20 16-16" />}
            </svg>
          </button>
        )
      }
    />
  )
}
