import { useCallback, useEffect, useState } from 'react'
import { api, errorMessage } from '../api/client'

interface Result<T> {
  key: string
  path: string
  data?: T
  error?: string
}

export function useFetch<T>(path: string | null) {
  const [version, setVersion] = useState(0)
  const [result, setResult] = useState<Result<T> | null>(null)

  const key = `${path}#${version}`

  useEffect(() => {
    if (path === null) return

    let cancelled = false
    api<T>(path)
      .then((data) => !cancelled && setResult({ key, path, data }))
      .catch((error) => !cancelled && setResult({ key, path, error: errorMessage(error) }))

    return () => {
      cancelled = true
    }
  }, [path, key])

  const reload = useCallback(() => setVersion((v) => v + 1), [])

  const fresh = result?.key === key ? result : null
  const visible = fresh ?? (result?.path === path ? result : null)

  return {
    data: visible?.data,
    error: fresh?.error,
    loading: path !== null && fresh === null,
    reload,
  }
}
