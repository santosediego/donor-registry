import { describe, expect, it } from 'vitest'
import { pageWindow, shownRange } from './pagination'

describe('shownRange', () => {
  it.each([
    [0, 10, { from: 1, to: 10 }],
    [1, 6, { from: 11, to: 16 }],
    [11, 10, { from: 111, to: 120 }],
    [1, 1, { from: 11, to: 11 }],
  ])('on page %i with %i rows', (page, count, expected) => {
    expect(shownRange(page, 10, count)).toEqual(expected)
  })
})

describe('pageWindow', () => {
  const draw = (current: number, last: number) =>
    pageWindow(current, last)
      .map((item) => (item === 'gap' ? '…' : item))
      .join(' ')

  it.each([
    [1, 1, '1'],
    [1, 2, '1 2'],
    [2, 2, '1 2'],
    [1, 7, '1 2 … 7'],
    [4, 7, '1 2 3 4 5 6 7'],
    [7, 7, '1 … 6 7'],
    [1, 100, '1 2 … 100'],
    [5, 100, '1 … 4 5 6 … 100'],
    [50, 100, '1 … 49 50 51 … 100'],
    [100, 100, '1 … 99 100'],
    // A gap that would hide one page only shows its number
    [3, 12, '1 2 3 4 … 12'],
    [4, 12, '1 2 3 4 5 … 12'],
    [9, 12, '1 … 8 9 10 11 12'],
  ])('page %i of %i is "%s"', (current, last, expected) => {
    expect(draw(current, last)).toBe(expected)
  })
})
