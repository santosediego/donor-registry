import { useRef, useState, type SubmitEvent } from 'react'
import { verifySetupCode, type VerifyResult } from '../../api/verifySetupCode'
import { Button } from '../../components/Button'
import { LockNotice } from '../../components/LockNotice'
import { Notice } from '../../components/Notice'
import { SERVER_PROBLEMS } from '../../components/serverProblems'
import { TextField } from '../../components/TextField'
import { useLockout } from '../../components/useLockout'
import { findCodeProblem, type CodeProblem } from './setupCode'

// Written here from the kind of the answer, never copied from the server
const FORMAT_MESSAGES: Record<CodeProblem, string> = {
  length: 'O código tem 8 caracteres. Confira o que foi digitado.',
  character: 'O código não usa 0, O, 1, I, L nem símbolos. Confira o que foi digitado.',
}

type Feedback =
  | { kind: 'field'; message: string }
  | { kind: 'notice'; title: string; message: string }

type Props = {
  /** Shown until the next attempt */
  initialNotice?: { title: string; message: string }
  onAccepted: (code: string) => void
  onClosed: () => void
}

export function SetupCodeForm({ initialNotice, onAccepted, onClosed }: Props) {
  const [code, setCode] = useState('')
  const [feedback, setFeedback] = useState<Feedback | undefined>(
    initialNotice && { kind: 'notice', ...initialNotice },
  )
  const [busy, setBusy] = useState(false)
  const input = useRef<HTMLInputElement>(null)
  // A second Enter can arrive before the screen disables the button
  const sending = useRef(false)
  const { locked, minutes, lock } = useLockout()

  function show(result: VerifyResult) {
    switch (result.kind) {
      case 'accepted':
        onAccepted(code)
        return
      case 'closed':
        onClosed()
        return
      case 'wrongCode':
        setFeedback({
          kind: 'field',
          message:
            'Código incorreto. Confira o código e tente de novo. ' +
            (result.attemptsLeft === 1 ? 'Resta 1 tentativa.' : `Restam ${result.attemptsLeft} tentativas.`),
        })
        input.current?.focus()
        return
      case 'locked':
        lock(result.retryAfterSeconds)
        return
      case 'proxyLimit':
      default:
        setFeedback({
          kind: 'notice',
          title: `${SERVER_PROBLEMS[result.kind].title}.`,
          message: SERVER_PROBLEMS[result.kind].text,
        })
        // The button lost the focus when it was disabled
        input.current?.focus()
    }
  }

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    if (sending.current || locked) {
      return
    }
    const problem = findCodeProblem(code)
    if (problem) {
      setFeedback({ kind: 'field', message: FORMAT_MESSAGES[problem] })
      input.current?.focus()
      return
    }
    sending.current = true
    setBusy(true)
    setFeedback(undefined)
    const result = await verifySetupCode(code)
    sending.current = false
    setBusy(false)
    show(result)
  }

  return (
    <>
      {locked && <LockNotice minutes={minutes} />}
      {feedback?.kind === 'notice' && (
        <Notice>
          <strong>{feedback.title}</strong> {feedback.message}
        </Notice>
      )}
      <form onSubmit={(event) => void submit(event)} noValidate>
        <TextField
          id="setup-code"
          label="Código de configuração"
          hint={
            locked
              ? 'O campo volta a funcionar quando o bloqueio terminar.'
              : '8 caracteres. Maiúsculas e minúsculas não fazem diferença.'
          }
          error={!locked && feedback?.kind === 'field' ? feedback.message : undefined}
          ref={input}
          value={code}
          onChange={(event) => setCode(event.target.value)}
          disabled={locked}
          readOnly={busy}
          autoComplete="off"
          autoCapitalize="characters"
          autoCorrect="off"
          spellCheck={false}
        />
        <Button busy={busy} disabled={locked}>
          Continuar
        </Button>
      </form>
    </>
  )
}
