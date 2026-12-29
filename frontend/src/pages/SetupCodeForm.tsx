import { useEffect, useRef, useState, type SubmitEvent } from 'react'
import { verifySetupCode, type VerifyResult } from '../api/verifySetupCode'
import { Button } from '../components/Button'
import { Notice } from '../components/Notice'
import { TextField } from '../components/TextField'
import { minutesLeft, secondsUntil } from '../setup/lockout'
import { findCodeProblem, type CodeProblem } from '../setup/setupCode'
import { SERVER_PROBLEMS } from './serverProblems'

// Written here from the kind of the answer, never copied from the server
const FORMAT_MESSAGES: Record<CodeProblem, string> = {
  length: 'O código tem 8 caracteres. Confira o que foi digitado.',
  character: 'O código não usa 0, O, 1, I, L nem símbolos. Confira o que foi digitado.',
}

type Feedback =
  | { kind: 'field'; message: string }
  | { kind: 'notice'; title: string; message: string }

type Props = {
  onAccepted: (code: string) => void
  onClosed: () => void
}

export function SetupCodeForm({ onAccepted, onClosed }: Props) {
  const [code, setCode] = useState('')
  const [feedback, setFeedback] = useState<Feedback>()
  const [busy, setBusy] = useState(false)
  const [secondsLeft, setSecondsLeft] = useState(0)
  const [lockEnd, setLockEnd] = useState<number>()
  const input = useRef<HTMLInputElement>(null)
  // A second Enter can arrive before the screen disables the button
  const sending = useRef(false)
  const locked = lockEnd !== undefined

  useEffect(() => {
    if (lockEnd === undefined) {
      return
    }
    const timer = setInterval(() => {
      const left = secondsUntil(lockEnd, Date.now())
      setSecondsLeft(left)
      if (left === 0) {
        setLockEnd(undefined)
      }
    }, 1000)
    return () => clearInterval(timer)
  }, [lockEnd])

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
        setSecondsLeft(result.retryAfterSeconds)
        setLockEnd(Date.now() + result.retryAfterSeconds * 1000)
        return
      case 'proxyLimit':
        setFeedback({
          kind: 'notice',
          title: 'Muitos pedidos seguidos.',
          message: 'Espere alguns segundos.',
        })
        // The button lost the focus when it was disabled
        input.current?.focus()
        return
      default:
        setFeedback({
          kind: 'notice',
          title: `${SERVER_PROBLEMS[result.kind].title}.`,
          message: SERVER_PROBLEMS[result.kind].text,
        })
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

  const minutes = minutesLeft(secondsLeft)
  return (
    <>
      {locked && (
        <Notice>
          <strong>Muitas tentativas.</strong> Tente de novo em {minutes} {minutes === 1 ? 'minuto' : 'minutos'}.
          Reiniciar o sistema também libera o campo; depois, recarregue a página.
        </Notice>
      )}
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
