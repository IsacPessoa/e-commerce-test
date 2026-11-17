import { createContext } from 'react'

export type Role = 'CUSTOMER' | 'ADMIN'

export interface AuthState {
  token: string | null
  email: string | null
  name: string | null
  role: Role | null
  isAdmin: boolean
  login: (email: string, password: string) => Promise<void>
  register: (name: string, email: string, password: string) => Promise<void>
  logout: () => void
}

export const AuthContext = createContext<AuthState | null>(null)
