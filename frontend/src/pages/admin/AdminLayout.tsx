import { NavLink, Outlet } from 'react-router-dom'
import { Container, Kicker } from '../../components/ui'

const tabClass = ({ isActive }: { isActive: boolean }) =>
  `border-b-2 px-1 pb-2.5 text-sm transition-colors ${
    isActive ? 'border-ink font-semibold text-ink' : 'border-transparent text-muted hover:text-terra'
  }`

export default function AdminLayout() {
  return (
    <Container className="flex flex-col gap-7 pt-8">
      <div className="flex flex-col gap-3">
        <Kicker>Administração</Kicker>
        <nav aria-label="Administração" className="flex gap-6 border-b border-line">
          <NavLink to="/admin" end className={tabClass}>
            Resumo
          </NavLink>
          <NavLink to="/admin/products" className={tabClass}>
            Produtos
          </NavLink>
          <NavLink to="/admin/orders" className={tabClass}>
            Pedidos
          </NavLink>
          <NavLink to="/admin/promotions" className={tabClass}>
            Promoções
          </NavLink>
          <NavLink to="/admin/coupons" className={tabClass}>
            Cupons
          </NavLink>
        </nav>
      </div>
      <Outlet />
    </Container>
  )
}
