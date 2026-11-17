import { useEffect } from 'react'
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom'
import type { Cart } from '../api/types'
import { useAuth } from '../auth/useAuth'
import { useFetch } from '../hooks/useFetch'

const linkClass = ({ isActive }: { isActive: boolean }) =>
  `rounded-md px-3 py-1.5 text-sm font-medium ${
    isActive ? 'bg-indigo-50 text-indigo-700' : 'text-slate-600 hover:text-slate-900'
  }`

export default function Layout() {
  const { email, isAdmin, logout } = useAuth()
  const navigate = useNavigate()
  const cart = useFetch<Cart>('/api/cart')
  const { reload } = cart

  useEffect(() => {
    window.addEventListener('cart:changed', reload)
    return () => window.removeEventListener('cart:changed', reload)
  }, [reload])

  const count = cart.data?.items.reduce((sum, item) => sum + item.quantity, 0) ?? 0

  return (
    <div className="min-h-screen bg-slate-50">
      <header className="border-b border-slate-200 bg-white">
        <nav className="mx-auto flex max-w-5xl items-center gap-2 px-4 py-3">
          <Link to="/" className="mr-4 text-lg font-bold text-indigo-600">
            Shop Test
          </Link>
          <NavLink to="/" end className={linkClass}>
            Catalog
          </NavLink>
          <NavLink to="/cart" className={linkClass}>
            Cart{count > 0 && <span className="ml-1 rounded-full bg-indigo-600 px-1.5 text-xs text-white">{count}</span>}
          </NavLink>
          <NavLink to="/orders" className={linkClass}>
            Orders
          </NavLink>
          <a
            href="http://localhost:8025"
            target="_blank"
            rel="noreferrer"
            className="rounded-md px-3 py-1.5 text-sm text-slate-500 hover:text-slate-900"
          >
            Emails (Mailpit) ↗
          </a>
          <div className="ml-auto flex items-center gap-3 text-sm text-slate-600">
            {isAdmin && (
              <span className="rounded-full bg-amber-100 px-2 py-0.5 text-xs font-semibold text-amber-800">Admin</span>
            )}
            <span className="hidden sm:inline">{email}</span>
            <button
              onClick={() => {
                logout()
                navigate('/login')
              }}
              className="rounded-md border border-slate-300 px-3 py-1.5 hover:bg-slate-50"
            >
              Log out
            </button>
          </div>
        </nav>
      </header>
      <main className="mx-auto max-w-5xl px-4 py-8">
        <Outlet />
      </main>
    </div>
  )
}
