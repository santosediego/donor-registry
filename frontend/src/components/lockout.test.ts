import { describe, expect, it } from 'vitest'
import { minutesLeft, secondsUntil } from './lockout'

describe('lock time', () => {
  it.each([
    [1, 1],
    [60, 1],
    [61, 2],
    [300, 5],
    [3600, 60],
  ])('shows %i seconds as %i minutes', (seconds, minutes) => {
    expect(minutesLeft(seconds)).toBe(minutes)
  })

  it('counts the seconds that are left, rounded up', () => {
    expect(secondsUntil(10_000, 8_500)).toBe(2)
  })

  it('stops at zero after the end', () => {
    expect(secondsUntil(10_000, 12_000)).toBe(0)
  })
})
