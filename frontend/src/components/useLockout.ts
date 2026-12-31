import { useEffect, useState } from 'react'
import { minutesLeft, secondsUntil } from './lockout'

/** The wait after too many wrong attempts, counted down on the screen. */
export function useLockout() {
  const [secondsLeft, setSecondsLeft] = useState(0)
  const [lockEnd, setLockEnd] = useState<number>()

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

  function lock(seconds: number) {
    setSecondsLeft(seconds)
    setLockEnd(Date.now() + seconds * 1000)
  }

  return { locked: lockEnd !== undefined, minutes: minutesLeft(secondsLeft), lock }
}
