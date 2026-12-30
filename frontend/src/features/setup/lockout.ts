/** Whole minutes to show for a lock, rounded up: never "0 minutes" while it lasts. */
export function minutesLeft(seconds: number): number {
  return Math.max(1, Math.ceil(seconds / 60))
}

/** Seconds from now to the end of the lock; 0 once it is over. Both in milliseconds. */
export function secondsUntil(end: number, now: number): number {
  return Math.max(0, Math.ceil((end - now) / 1000))
}
