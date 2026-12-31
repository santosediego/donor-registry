/** "Mostrando from–to de total". Pages start at 0, as in the API. */
export function shownRange(page: number, size: number, count: number): { from: number; to: number } {
  return { from: page * size + 1, to: page * size + count }
}

/**
 * The page numbers to draw (starting at 1): the first, the last, the current one and one on each side.
 * A gap stands for the others, but never for one page only: then its number is shown.
 */
export function pageWindow(current: number, last: number): (number | 'gap')[] {
  const wanted = [...new Set([1, current - 1, current, current + 1, last])]
    .filter((page) => page >= 1 && page <= last)
    .sort((a, b) => a - b)
  return wanted.flatMap((page, index) => {
    const hidden = index === 0 ? 0 : page - wanted[index - 1] - 1
    if (hidden === 0) {
      return [page]
    }
    return [hidden === 1 ? page - 1 : ('gap' as const), page]
  })
}
