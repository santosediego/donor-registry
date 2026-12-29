export function Button({ busy, disabled, children }: { busy: boolean; disabled: boolean; children: string }) {
  return (
    <button type="submit" className="button" disabled={disabled || busy} aria-busy={busy}>
      {busy && <span className="spinner" aria-hidden="true" />}
      {children}
    </button>
  )
}
