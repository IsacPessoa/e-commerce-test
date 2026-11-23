import { Link } from 'react-router-dom'
import { useCatalog } from '../catalog/useCatalog'
import ProductCard from '../components/ProductCard'
import ProductImage from '../components/ProductImage'
import RemoteImage from '../components/RemoteImage'
import { Alert, Container, Kicker, Loading } from '../components/ui'
import { categoryCopy, coverOf, discountOf, offersOf, soonestEnd } from '../lib/catalog'
import { Countdown } from '../components/PromoParts'

const HERO_IMAGE =
  'https://images.unsplash.com/photo-1441986300917-64674bd600d8?w=1000&h=900&fit=crop&crop=center&q=80'

function HeroFallback() {
  return (
    <div className="grid h-full min-h-[420px] w-full place-items-center bg-sand-3">
      <span className="font-serif text-[clamp(80px,12vw,160px)] leading-none text-[#c9bda9] italic">Ateliê.</span>
    </div>
  )
}

export default function HomePage() {
  const { categories, products, loading, error, reload } = useCatalog()
  const offers = offersOf(products)
  const ends = soonestEnd(offers)

  const first = categories[0]
  const second = categories.find((c) => c.slug === 'calcados') ?? categories[1]

  return (
    <Container className="flex flex-col gap-16 pt-8">
      <section className="grid overflow-hidden rounded-[20px] bg-sand md:grid-cols-2">
        <div className="flex flex-col justify-center gap-5 p-[clamp(28px,5vw,64px)]">
          <Kicker className="text-[13px]">Coleção Outono 2026</Kicker>
          <h1 className="font-serif text-[clamp(44px,6vw,76px)] leading-[0.98] font-normal text-pretty">
            Peças feitas para <em>durar</em> mais que a estação
          </h1>
          <p className="max-w-[420px] text-base leading-relaxed text-muted">
            Materiais naturais, cortes atemporais e tons da terra. Descubra os novos essenciais.
          </p>
          <div className="mt-2 flex flex-wrap gap-3">
            <Link
              to={first ? `/c/${first.slug}` : '/'}
              className="lift rounded-[10px] bg-ink px-[26px] py-3.5 text-[15px] font-medium text-cream"
            >
              Comprar coleção
            </Link>
            {second && (
              <Link
                to={`/c/${second.slug}`}
                className="lift rounded-[10px] border border-ink px-[26px] py-3.5 text-[15px] font-medium"
              >
                Ver {second.name.toLowerCase()}
              </Link>
            )}
          </div>
        </div>
        <div className="min-h-[420px] overflow-hidden bg-sand-3">
          <RemoteImage src={HERO_IMAGE} alt="Coleção Outono 2026" fallback={<HeroFallback />} />
        </div>
      </section>

      {loading && <Loading />}
      {error && <Alert type="error">Não foi possível carregar o catálogo: {error}</Alert>}
      {!loading && !error && products.length === 0 && (
        <Alert>Ainda não há produtos no catálogo.</Alert>
      )}

      {offers.length > 0 && (
        <section className="flex flex-col gap-5">
          <div className="flex flex-wrap items-end justify-between gap-3">
            <div>
              <Kicker className="mb-1.5">Ofertas</Kicker>
              <h2 className="font-serif text-[38px] leading-none font-normal">Ofertas da semana</h2>
              {ends && (
                <p className="mt-2 text-sm font-medium text-[#a4512d]">
                  Termina em <Countdown endsAt={ends} onEnd={reload} />
                </p>
              )}
            </div>
            <Link to="/ofertas" className="text-sm text-forest hover:text-terra">
              Ver todas as ofertas ({offers.length})
            </Link>
          </div>
          <div className="grid grid-cols-[repeat(auto-fill,minmax(220px,1fr))] gap-x-6 gap-y-7">
            {[...offers]
              .sort((a, b) => discountOf(b) - discountOf(a))
              .slice(0, 4)
              .map((product, index) => (
                <ProductCard key={product.id} product={product} index={index} />
              ))}
          </div>
        </section>
      )}

      {categories.length > 0 && (
        <section className="flex flex-col gap-5">
          <h2 className="font-serif text-[38px] font-normal">Compre por categoria</h2>
          <div className="grid grid-cols-[repeat(auto-fill,minmax(170px,1fr))] gap-4">
            {categories.map((category, index) => (
              <Link
                key={category.slug}
                to={`/c/${category.slug}`}
                className="group animate-fade-up flex flex-col gap-2.5"
                style={{ animationDelay: `${index * 70}ms` }}
              >
                <div className="aspect-square overflow-hidden rounded-[14px] bg-sand-2">
                  <ProductImage seed={category.products[0].id} label={category.name} src={coverOf(category.products)} />
                </div>
                <div className="flex items-baseline justify-between">
                  <span className="font-medium">{category.name}</span>
                  <span className="text-xs whitespace-nowrap text-faint">{category.products.length} itens</span>
                </div>
              </Link>
            ))}
          </div>
        </section>
      )}

      {categories.map((category) => (
        <section key={category.slug} className="flex flex-col gap-5">
          <div className="flex items-end justify-between gap-4 border-b border-line pb-3.5">
            <div>
              <Kicker className="mb-1.5">{categoryCopy(category.slug).kicker}</Kicker>
              <h2 className="font-serif text-[38px] leading-none font-normal">{category.name}</h2>
            </div>
            <Link
              to={`/c/${category.slug}`}
              className="border-b border-forest text-sm whitespace-nowrap text-forest hover:text-terra"
            >
              Ver tudo ({category.products.length})
            </Link>
          </div>
          <div className="grid grid-cols-[repeat(auto-fill,minmax(220px,1fr))] gap-6">
            {category.products.slice(0, 4).map((product, index) => (
              <ProductCard key={product.id} product={product} index={index} />
            ))}
          </div>
        </section>
      ))}
    </Container>
  )
}
