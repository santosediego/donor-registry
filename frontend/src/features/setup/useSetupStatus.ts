import { useEffect, useState } from 'react'
import { fetchSetupStatus, type SetupStatusResult } from '../../api/setupStatus'

/** Undefined while the server has not answered. */
export function useSetupStatus(): SetupStatusResult | undefined {
  const [result, setResult] = useState<SetupStatusResult>()
  useEffect(() => {
    void fetchSetupStatus().then(setResult)
  }, [])
  return result
}
