import { createContext, useContext } from 'react'

/**
 * What a screen behind the login calls when a request of its own comes back with "no session". The layout
 * provides it: the features do not know the way out, and do not import from one another.
 */
export const SessionExpiry = createContext<(() => void) | null>(null)

export function useSessionExpired(): () => void {
  const expired = useContext(SessionExpiry)
  if (!expired) {
    throw new Error('useSessionExpired needs the signed-in layout')
  }
  return expired
}
