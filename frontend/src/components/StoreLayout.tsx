import { useEffect, useState, type FormEvent } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'
import { useCart } from '../cart/useCart'
import { useCatalog } from '../catalog/useCatalog'
import CartDrawer from './CartDrawer'

const navClass = ({ isActive }: { isActive: boolean }) =>
  `cursor-pointer border-b-[1.5px] pb-[3px] transition-colors hover:text-terra ${
    isActive ? 'border-terra font-semibold text-ink' : 'border-transparent text-muted'
  }`

function Search() {
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const location = useLocation()
  const [query, setQuery] = useState(location.pathname === '/busca' ? (params.get('q') ?? '') : '')

  function submit(event: FormEvent) {
    event.preventDefault()
    if (query.trim()) navigate(`/busca?q=${encodeURIComponent(query.trim())}`)
  }

  return (
    <form
      onSubmit={submit}
      role="search"
      className="hidden max-w-[420px] flex-1 items-center gap-2 rounded-full border border-edge bg-paper px-4 py-[9px] text-sm md:flex"
    >
      <span aria-hidden className="h-3 w-3 flex-none rounded-full border-[1.5px] border-faint" />
      <input
        value={query}
        onChange={(e) => setQuery(e.target.value)}
        placeholder="Buscar produtos e categorias"
        aria-label="Buscar produtos"
        className="min-w-0 flex-1 bg-transparent text-ink outline-none"
      />
    </form>
  )
}

export default function StoreLayout() {
  const { token, name, isAdmin, logout } = useAuth()
  const { categories, products } = useCatalog()
  const hasOffers = products.some((p) => p.promotion)
  const { count, openDrawer } = useCart()
  const navigate = useNavigate()
  const { pathname } = useLocation()

  useEffect(() => {
    window.scrollTo(0, 0)
  }, [pathname])

  const firstName = name?.split(' ')[0]

  return (
    <div className="flex min-h-screen flex-col bg-cream">
      <div className="flex flex-wrap justify-center gap-x-8 gap-y-1 bg-forest px-4 py-2 text-[13px] tracking-[0.02em] text-cream">
        <span>Frete grátis acima de R$ 300</span>
        <span>Troca grátis em 30 dias</span>
      </div>

      <header className="sticky top-0 z-20 border-b border-line bg-cream">
        <div className="mx-auto flex max-w-[1320px] items-center justify-between gap-5 px-[clamp(16px,4vw,48px)] py-4">
          <Link to="/" className="font-serif text-[32px] leading-none">
            Ateliê<span className="text-terra">.</span>
          </Link>
          <Search />
          <div className="flex items-center gap-[18px]">
            {token ? (
              <div className="flex items-center gap-2.5 text-sm whitespace-nowrap">
                <span className="grid h-[30px] w-[30px] place-items-center rounded-full bg-forest text-[13px] font-semibold text-cream">
                  {(firstName ?? '·').charAt(0).toUpperCase()}
                </span>
                <span className="hidden sm:inline">Olá, {firstName ?? '...'}</span>
                <button
                  onClick={() => {
                    logout()
                    navigate('/')
                  }}
                  className="cursor-pointer text-[13px] text-faint transition-colors hover:text-terra"
                >
                  Sair
                </button>
              </div>
            ) : (
              <Link to="/login" className="text-sm text-muted transition-colors hover:text-terra">
                Entrar
              </Link>
            )}
            <button
              onClick={openDrawer}
              className="lift flex cursor-pointer items-center gap-2 rounded-full bg-ink px-[18px] py-2.5 text-sm text-cream"
            >
              Sacola
              <span className="grid h-[22px] min-w-[22px] place-items-center rounded-full bg-terra text-xs font-semibold">
                {count}
              </span>
            </button>
          </div>
        </div>
        <nav className="flex flex-wrap justify-center gap-[clamp(14px,3vw,36px)] px-4 pb-3.5 text-sm">
          <NavLink to="/" end className={navClass}>
            Início
          </NavLink>
          {categories.map((category) => (
            <NavLink key={category.slug} to={`/c/${category.slug}`} className={navClass}>
              {category.name}
            </NavLink>
          ))}
          {hasOffers && (
            <NavLink to="/ofertas" className={navClass}>
              <span className="font-medium text-terra">Ofertas</span>
            </NavLink>
          )}
          {token && (
            <NavLink to="/orders" className={navClass}>
              Meus pedidos
            </NavLink>
          )}
          {isAdmin && (
            <NavLink
              to="/admin"
              className="rounded-full bg-sand px-2.5 py-0.5 text-xs font-semibold text-ink transition-colors hover:bg-terra-soft"
            >
              Painel admin
            </NavLink>
          )}
        </nav>
      </header>

      <div className="flex-1">
        <Outlet />
      </div>

      <footer className="bg-ink px-[clamp(16px,4vw,48px)] pt-14 pb-7 text-[#c9d1cc]">
        <div className="mx-auto grid max-w-[1320px] grid-cols-[repeat(auto-fit,minmax(180px,1fr))] gap-8">
          <div className="flex flex-col gap-3">
            <div className="font-serif text-[32px] leading-none text-cream">
              Ateliê<span className="text-terra">.</span>
            </div>
            <p className="max-w-[260px] text-sm leading-relaxed">Peças atemporais, feitas com cuidado e pensadas para durar.</p>
          </div>
          <div className="flex flex-col gap-2.5 text-sm">
            <div className="mb-1 font-medium text-cream">Loja</div>
            {categories.map((category) => (
              <Link key={category.slug} to={`/c/${category.slug}`} className="hover:text-cream">
                {category.name}
              </Link>
            ))}
          </div>
          <div className="flex flex-col gap-2.5 text-sm">
            <div className="mb-1 font-medium text-cream">Ajuda</div>
            <span>Trocas e devoluções</span>
            <span>Prazos de entrega</span>
            <span>Formas de pagamento</span>
            {import.meta.env.DEV && (
              <a href="http://localhost:8025" target="_blank" rel="noreferrer" className="hover:text-cream">
                Emails de teste (Mailpit) ↗
              </a>
            )}
          </div>
        </div>
        <div className="mx-auto mt-10 max-w-[1320px] border-t border-[#3a4a42] pt-5 text-xs text-[#8d9a93]">
          © 2026 Ateliê. Todos os direitos reservados. Ambiente de demonstração: nenhum pagamento é real.
        </div>
      </footer>

      <CartDrawer />
    </div>
  )
}
