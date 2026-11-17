import { Link, Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'
import { Container, EmptyState, Loading } from './ui'

/** The backend is the real guard (/api/admin/** needs ROLE_ADMIN); this only keeps customers off empty screens. */
export default function RequireAdmin() {
  const { token, role, isAdmin } = useAuth()
  const location = useLocation()

  if (!token) return <Navigate to={`/login?next=${encodeURIComponent(location.pathname)}`} replace />
  if (role === null) return <Loading />
  if (!isAdmin) {
    return (
      <Container>
        <EmptyState>
          Acesso restrito a administradores.
          <Link to="/" className="text-terra">
            Voltar para a loja
          </Link>
        </EmptyState>
      </Container>
    )
  }
  return <Outlet />
}
