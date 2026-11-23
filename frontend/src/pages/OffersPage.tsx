import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useCatalog } from '../catalog/useCatalog'
import ProductCard from '../components/ProductCard'
import { Countdown } from '../components/PromoParts'
import { Alert, Container, EmptyState, Kicker, Loading } from '../components/ui'
import { discountOf, offersOf, priceRange, soonestEnd } from '../lib/catalog'

type Sort = 'discount' | 'asc' | 'desc'

/** Everything on promotion right now. Which products appear is decided by the server (promotion.running). */
export default function OffersPage() {
  const { products, loading, error, reload } = useCatalog()
  const [sort, setSort] = useState<Sort>('discount')

  if (loading) return <Loading />

  const offers = offersOf(products)
  const sorted = [...offers].sort((a, b) =>
    sort === 'discount'
      ? discountOf(b) - discountOf(a)
      : sort === 'asc'
        ? priceRange(a).min - priceRange(b).min
        : priceRange(b).min - priceRange(a).min,
  )
  const ends = soonestEnd(offers)

  return (
    <Container className="flex flex-col gap-7 pt-8">
      <section className="flex flex-col gap-3 rounded-[20px] bg-terra-soft p-[clamp(24px,4vw,48px)]">
        <Kicker>Ofertas</Kicker>
        <h1 className="font-serif text-[clamp(44px,5vw,64px)] leading-none font-normal">Ofertas da semana</h1>
        <p className="max-w-[520px] leading-relaxed text-muted">
          Peças com preço especial por tempo limitado. O desconto já está aplicado no preço.
        </p>
        {ends && (
          <p className="text-sm font-medium text-[#a4512d]">
            A próxima termina em <Countdown endsAt={ends} onEnd={reload} />
          </p>
        )}
      </section>

      {error && <Alert type="error">{error}</Alert>}

      {offers.length === 0 ? (
        <EmptyState>
          Não há ofertas no momento.
          <Link to="/" className="text-terra">
            Ver todos os produtos
          </Link>
        </EmptyState>
      ) : (
        <>
          <div className="flex flex-wrap items-center justify-between gap-3 text-sm text-muted">
            <span>
              {offers.length} {offers.length === 1 ? 'produto em oferta' : 'produtos em oferta'}
            </span>
            <select
              value={sort}
              onChange={(e) => setSort(e.target.value as Sort)}
              aria-label="Ordenar"
              className="rounded-[10px] border border-edge bg-paper px-3 py-[9px] text-ink"
            >
              <option value="discount">Maior desconto</option>
              <option value="asc">Menor preço</option>
              <option value="desc">Maior preço</option>
            </select>
          </div>
          <div className="grid grid-cols-[repeat(auto-fill,minmax(220px,1fr))] gap-x-6 gap-y-7">
            {sorted.map((product, index) => (
              <ProductCard key={product.id} product={product} index={index} />
            ))}
          </div>
        </>
      )}
    </Container>
  )
}
