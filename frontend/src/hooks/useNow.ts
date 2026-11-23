import { useEffect, useState } from 'react'

/** The current time in ms, refreshed every `intervalMs` while `enabled` (a countdown must not tick forever). */
export function useNow(enabled = true, intervalMs = 1000) {
  const [now, setNow] = useState(() => Date.now())

  useEffect(() => {
    if (!enabled) return
    const id = setInterval(() => setNow(Date.now()), intervalMs)
    return () => clearInterval(id)
  }, [enabled, intervalMs])

  return now
}
