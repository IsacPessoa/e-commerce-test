import { useMemo, type ReactNode } from 'react'
import type { Product } from '../api/types'
import { useFetch } from '../hooks/useFetch'
import { categoriesOf } from '../lib/catalog'
import { CatalogContext } from './catalog-context'

export default function CatalogProvider({ children }: { children: ReactNode }) {
  const { data, error, loading, reload } = useFetch<Product[]>('/api/products')

  const value = useMemo(() => {
    const products = (data ?? []).filter((p) => p.active)
    return { products, categories: categoriesOf(products), loading: loading && !data, error, reload }
  }, [data, error, loading, reload])

  return <CatalogContext.Provider value={value}>{children}</CatalogContext.Provider>
}
