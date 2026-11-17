import { createContext } from 'react'
import type { Product } from '../api/types'
import type { Category } from '../lib/catalog'

export interface CatalogState {
  products: Product[]
  categories: Category[]
  loading: boolean
  error: string | undefined
  reload: () => void
}

export const CatalogContext = createContext<CatalogState | null>(null)
