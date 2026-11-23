import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { useCatalog } from '../catalog/useCatalog'
import ProductCard from '../components/ProductCard'
import ProductImage from '../components/ProductImage'
import { Breadcrumb, Container, EmptyState, Kicker, Loading } from '../components/ui'
import {
  activeVariations,
  categoryCopy,
  colorHex,
  coverOf,
  compareSizes,
  discountOf,
  priceRange,
  type Category,
} from '../lib/catalog'

const PRICE_OPTIONS = [
  { id: 'all', label: 'Todos os preços', test: () => true },
  { id: 'a', label: 'Até R$ 200', test: (price: number) => price < 200 },
  { id: 'b', label: 'R$ 200 a R$ 400', test: (price: number) => price >= 200 && price < 400 },
  { id: 'c', label: 'Acima de R$ 400', test: (price: number) => price >= 400 },
]

const FILTER_TITLE = 'text-xs font-semibold tracking-[0.1em] text-faint uppercase'

function CategoryView({ category }: { category: Category }) {
  const [price, setPrice] = useState('all')
  const [size, setSize] = useState<string | null>(null)
  const [color, setColor] = useState<string | null>(null)
  const [sort, setSort] = useState('rel')
  const [onlyOffers, setOnlyOffers] = useState(false)

  const copy = categoryCopy(category.slug)
  const sizes = [...new Set(category.products.flatMap((p) => activeVariations(p).map((v) => v.size)).filter((s): s is string => !!s))].sort(compareSizes)
  const colors = [...new Set(category.products.flatMap((p) => activeVariations(p).map((v) => v.color)).filter((c): c is string => !!c))]

  const priceTest = PRICE_OPTIONS.find((o) => o.id === price)!.test
  let list = category.products.filter(
    (p) =>
      priceTest(priceRange(p).min) &&
      (!onlyOffers || !!p.promotion) &&
      (!size || activeVariations(p).some((v) => v.size === size)) &&
      (!color || activeVariations(p).some((v) => v.color === color)),
  )
  if (sort === 'asc') list = [...list].sort((a, b) => priceRange(a).min - priceRange(b).min)
  if (sort === 'desc') list = [...list].sort((a, b) => priceRange(b).min - priceRange(a).min)
  if (sort === 'discount') list = [...list].sort((a, b) => discountOf(b) - discountOf(a))

  const filterCount = [price !== 'all', size, color, onlyOffers].filter(Boolean).length
  const clear = () => {
    setPrice('all')
    setSize(null)
    setColor(null)
    setOnlyOffers(false)
  }

  return (
    <Container className="pt-7">
      <Breadcrumb items={[{ label: 'Início', to: '/' }, { label: category.name }]} />

      <section className="mb-6 grid overflow-hidden rounded-[20px] bg-sand md:grid-cols-2">
        <div className="flex flex-col justify-center gap-3 p-[clamp(24px,4vw,48px)]">
          <Kicker>{copy.kicker}</Kicker>
          <h1 className="font-serif text-[clamp(44px,5vw,64px)] leading-none font-normal">{category.name}</h1>
          <p className="max-w-[440px] leading-relaxed text-muted">{copy.desc}</p>
        </div>
        <div className="h-[260px] overflow-hidden bg-sand-3">
          <ProductImage seed={category.products[0].id} label={category.name} src={coverOf(category.products)} />
        </div>
      </section>

      <div className="flex flex-wrap items-start gap-10">
        <aside className="flex flex-[0_0_220px] flex-col gap-7">
          <div className="flex items-baseline justify-between border-b border-line pb-3">
            <span className="font-semibold">Filtros</span>
            {filterCount > 0 && (
              <button onClick={clear} className="cursor-pointer text-[13px] text-terra">
                Limpar ({filterCount})
              </button>
            )}
          </div>

          {category.products.some((p) => p.promotion) && (
            <label className="flex cursor-pointer items-center gap-2.5 text-sm">
              <input
                type="checkbox"
                checked={onlyOffers}
                onChange={(e) => setOnlyOffers(e.target.checked)}
                className="h-4 w-4 accent-terra"
              />
              Somente ofertas
            </label>
          )}

          <div className="flex flex-col gap-2.5">
            <div className={FILTER_TITLE}>Preço</div>
            {PRICE_OPTIONS.map((option) => (
              <button
                key={option.id}
                onClick={() => setPrice(option.id)}
                className="flex cursor-pointer items-center gap-2.5 text-left text-sm"
              >
                <span
                  className="h-4 w-4 flex-none rounded-full border-[1.5px] border-ink shadow-[inset_0_0_0_3px_#f6f2ec] transition-colors"
                  style={{ background: price === option.id ? '#22302a' : 'transparent' }}
                />
                {option.label}
              </button>
            ))}
          </div>

          {sizes.length > 1 && (
            <div className="flex flex-col gap-2.5">
              <div className={FILTER_TITLE}>Tamanho</div>
              <div className="flex flex-wrap gap-1.5">
                {sizes.map((s) => (
                  <button
                    key={s}
                    onClick={() => setSize(size === s ? null : s)}
                    className={`h-9 min-w-[42px] cursor-pointer rounded-lg border px-2.5 text-[13px] transition-colors hover:border-ink ${
                      size === s ? 'border-ink bg-ink text-cream' : 'border-edge'
                    }`}
                  >
                    {s}
                  </button>
                ))}
              </div>
            </div>
          )}

          {colors.length > 0 && (
            <div className="flex flex-col gap-2.5">
              <div className={FILTER_TITLE}>Cor</div>
              <div className="flex flex-wrap gap-2">
                {colors.map((c) => (
                  <button
                    key={c}
                    onClick={() => setColor(color === c ? null : c)}
                    title={c}
                    aria-label={c}
                    aria-pressed={color === c}
                    className="h-[26px] w-[26px] cursor-pointer rounded-full transition-transform hover:scale-110"
                    style={{
                      background: colorHex(c),
                      boxShadow: `inset 0 0 0 1px rgba(0,0,0,.15), 0 0 0 2px #f6f2ec, 0 0 0 3.5px ${color === c ? '#22302a' : 'transparent'}`,
                    }}
                  />
                ))}
              </div>
            </div>
          )}
        </aside>

        <div className="flex min-w-0 flex-[1_1_560px] flex-col gap-5">
          <div className="flex flex-wrap items-center justify-between gap-3 text-sm text-muted">
            <span>
              {list.length} {list.length === 1 ? 'produto' : 'produtos'}
            </span>
            <select
              value={sort}
              onChange={(e) => setSort(e.target.value)}
              aria-label="Ordenar"
              className="rounded-[10px] border border-edge bg-paper px-3 py-[9px] text-ink"
            >
              <option value="rel">Relevância</option>
              <option value="asc">Menor preço</option>
              <option value="desc">Maior preço</option>
              <option value="discount">Maior desconto</option>
            </select>
          </div>

          {list.length === 0 ? (
            <EmptyState>
              Nenhum produto com esses filtros.
              <button onClick={clear} className="cursor-pointer text-terra">
                Limpar filtros
              </button>
            </EmptyState>
          ) : (
            <div className="grid grid-cols-[repeat(auto-fill,minmax(220px,1fr))] gap-x-6 gap-y-7">
              {list.map((product, index) => (
                <ProductCard key={product.id} product={product} index={index} />
              ))}
            </div>
          )}
        </div>
      </div>
    </Container>
  )
}

export default function CategoryPage() {
  const { slug } = useParams()
  const { categories, loading } = useCatalog()
  const category = categories.find((c) => c.slug === slug)

  if (loading) return <Loading />

  if (!category) {
    return (
      <Container>
        <EmptyState>
          Categoria não encontrada.
          <Link to="/" className="text-terra">
            Voltar para o início
          </Link>
        </EmptyState>
      </Container>
    )
  }

  return <CategoryView key={category.slug} category={category} />
}
