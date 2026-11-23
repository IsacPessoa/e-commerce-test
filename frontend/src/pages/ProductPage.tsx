import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import type { Product } from '../api/types'
import { useCart } from '../cart/useCart'
import { useCatalog } from '../catalog/useCatalog'
import ProductCard from '../components/ProductCard'
import ProductImage from '../components/ProductImage'
import ShippingEstimate from '../components/ShippingEstimate'
import SizeGuideModal from '../components/SizeGuideModal'
import { Alert, Breadcrumb, Container, EmptyState, Loading } from '../components/ui'
import { colorHex, colorsOf, effectivePrice, findVariation, guideFor, priceRange, sizesOf, slugify } from '../lib/catalog'
import { Countdown, DiscountBadge, PriceTag } from '../components/PromoParts'

function ProductDetail({ product, related }: { product: Product; related: Product[] }) {
  const navigate = useNavigate()
  const { addItem, busy } = useCart()

  const colors = colorsOf(product)
  const sizes = sizesOf(product)
  const guide = guideFor(product)
  const category = product.category?.trim() || 'Outros'

  const [color, setColor] = useState<string | null>(colors[0] ?? null)
  const [size, setSize] = useState<string | null>(sizes.length === 1 ? sizes[0] : null)
  const [quantity, setQuantity] = useState(1)
  const [sizeError, setSizeError] = useState(false)
  const [message, setMessage] = useState<string | null>(null)
  const [guideOpen, setGuideOpen] = useState(false)
  const [openAccordion, setOpenAccordion] = useState<number | null>(0)
  const [photoIndex, setPhotoIndex] = useState(0)
  const photos = product.images
  const photo = photos[photoIndex] ?? photos[0]

  const variation = findVariation(product, color, size)
  const stock = variation?.stockQuantity ?? 0
  const qty = Math.max(1, Math.min(quantity, stock || 1))
  const range = priceRange(product)
  const unitPrice = variation ? effectivePrice(variation) : range.min
  const listPrice = variation ? variation.price : range.listMin
  const promotion = product.promotion
  const { reload: reloadCatalog } = useCatalog()

  function chooseColor(next: string) {
    setColor(next)
    const keep = size && findVariation(product, next, size)
    if (!keep || keep.stockQuantity <= 0) setSize(sizes.length === 1 ? sizes[0] : null)
    setQuantity(1)
  }

  async function add(buyNow: boolean) {
    setMessage(null)
    if (sizes.length > 0 && !size) {
      setSizeError(true)
      return
    }
    if (!variation || stock <= 0) {
      setMessage('Esta combinação está indisponível no momento.')
      return
    }

    const result = await addItem(variation.id, qty, { openDrawer: !buyNow })
    if (!result.ok) {
      setMessage(result.error ?? 'Não foi possível adicionar à sacola.')
      return
    }
    if (buyNow) navigate('/checkout')
  }

  const accordions = [
    ['Descrição', product.description || 'Sem descrição disponível para este produto.'],
    [
      'Entrega e trocas',
      'Frete grátis na entrega econômica acima de R$ 300,00 (valor depois dos descontos). Primeira troca grátis em até 30 dias após o recebimento.',
    ],
  ]

  return (
    <Container className="flex flex-col gap-16 pt-7">
      <div>
        <Breadcrumb
          items={[
            { label: 'Início', to: '/' },
            { label: category, to: `/c/${slugify(category)}` },
            { label: product.name },
          ]}
        />
        <div className="flex flex-wrap items-start gap-[clamp(24px,4vw,56px)]">
          <div className="flex flex-[1_1_480px] gap-3.5">
            {photos.length > 1 && (
              <div className="relative w-[68px] flex-none">
                <div className="absolute inset-0 flex flex-col gap-2.5 overflow-y-auto p-1 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden">
                  {photos.map((p, i) => (
                    <button
                      key={p.id}
                      type="button"
                      onClick={() => setPhotoIndex(i)}
                      aria-label={`Ver foto ${i + 1} de ${photos.length}`}
                      aria-current={i === photoIndex}
                      className={`aspect-[4/5] w-full flex-none overflow-hidden rounded-[10px] bg-sand-2 ring-2 ring-offset-2 ring-offset-cream transition ${
                        i === photoIndex ? 'ring-ink' : 'opacity-70 ring-transparent hover:opacity-100'
                      }`}
                    >
                      <ProductImage seed={product.id} label={product.name} src={p.url} alt={p.alt} />
                    </button>
                  ))}
                </div>
              </div>
            )}
            <div className="relative aspect-[4/5] flex-1 overflow-hidden rounded-[18px] bg-sand-2">
              <ProductImage seed={product.id} label={product.name} src={photo?.url} alt={photo?.alt} />
            </div>
          </div>

          <div className="flex max-w-[520px] flex-[1_1_380px] flex-col gap-[22px]">
            <div className="flex flex-col gap-2.5">
              <div className="text-[13px] text-faint">{category}</div>
              <h1 className="font-serif text-[clamp(38px,4vw,52px)] leading-none font-normal">{product.name}</h1>
            </div>

            <div className="flex flex-wrap items-baseline gap-2.5">
              {!variation && range.max > range.min && <span className="text-sm text-faint">a partir de</span>}
              <PriceTag sale={unitPrice} list={promotion ? listPrice : undefined} saleClassName="text-[28px]" />
              {promotion && <DiscountBadge percent={promotion.discountPercent} />}
            </div>
            {promotion && (
              <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1 rounded-xl bg-terra-soft px-4 py-3 text-[13px] text-[#a4512d]">
                <span className="font-medium">{promotion.name}</span>
                {promotion.endsAt && (
                  <span>
                    Termina em <Countdown endsAt={promotion.endsAt} onEnd={reloadCatalog} />
                  </span>
                )}
              </div>
            )}

            {colors.length > 0 && (
              <div className="flex flex-col gap-3">
                <div className="text-sm">
                  <span className="text-faint">Cor:</span> <strong className="font-semibold">{color}</strong>
                </div>
                <div className="flex flex-wrap gap-3">
                  {colors.map((c) => (
                    <button
                      key={c}
                      onClick={() => chooseColor(c)}
                      title={c}
                      aria-label={c}
                      aria-pressed={color === c}
                      className="h-[34px] w-[34px] cursor-pointer rounded-full transition-transform hover:scale-110"
                      style={{
                        background: colorHex(c),
                        boxShadow: `inset 0 0 0 1px rgba(0,0,0,.15), 0 0 0 3px #f6f2ec, 0 0 0 4.5px ${color === c ? '#22302a' : 'transparent'}`,
                      }}
                    />
                  ))}
                </div>
              </div>
            )}

            {sizes.length > 0 && (
              <div className="flex flex-col gap-3">
                <div className="flex justify-between text-sm">
                  <span>
                    <span className="text-faint">Tamanho:</span>{' '}
                    <strong className="font-semibold">{size ?? 'selecione'}</strong>
                  </span>
                  {guide && (
                    <button
                      onClick={() => setGuideOpen(true)}
                      className="cursor-pointer text-forest underline transition-colors hover:text-terra"
                    >
                      Guia de medidas
                    </button>
                  )}
                </div>
                <div className="grid grid-cols-[repeat(auto-fill,minmax(64px,1fr))] gap-2">
                  {sizes.map((s) => {
                    const candidate = findVariation(product, color, s)
                    const out = !candidate || candidate.stockQuantity <= 0
                    const on = size === s
                    return (
                      <button
                        key={s}
                        disabled={out}
                        onClick={() => {
                          setSize(s)
                          setSizeError(false)
                          setQuantity(1)
                        }}
                        className={`lift h-[46px] rounded-[10px] border text-sm font-medium ${
                          on ? 'border-ink bg-ink text-cream' : sizeError ? 'border-[#d9a39d] bg-paper' : 'border-edge bg-paper'
                        } ${out ? 'cursor-not-allowed text-[#b3b9b5] line-through' : 'cursor-pointer'}`}
                      >
                        {s}
                      </button>
                    )
                  })}
                </div>
                {sizeError && <div className="text-[13px] text-danger">Selecione um tamanho para continuar.</div>}
              </div>
            )}

            {variation && stock > 0 && stock <= 5 && (
              <div className="text-[13px] text-terra">Restam apenas {stock} unidades.</div>
            )}

            <div className="flex flex-wrap gap-2.5">
              <div className="flex items-center rounded-[10px] border border-edge bg-paper">
                <button
                  aria-label="Diminuir quantidade"
                  onClick={() => setQuantity(Math.max(1, qty - 1))}
                  className="h-[50px] w-11 cursor-pointer text-lg transition-colors hover:bg-sand-2"
                >
                  −
                </button>
                <span className="min-w-6 text-center font-medium">{qty}</span>
                <button
                  aria-label="Aumentar quantidade"
                  onClick={() => setQuantity(qty + 1)}
                  disabled={!!variation && qty >= stock}
                  className="h-[50px] w-11 cursor-pointer text-lg transition-colors hover:bg-sand-2 disabled:opacity-40"
                >
                  +
                </button>
              </div>
              <button
                onClick={() => add(false)}
                disabled={busy}
                className="lift h-[52px] min-w-[200px] flex-1 cursor-pointer rounded-[10px] bg-ink px-6 text-[15px] font-medium text-cream disabled:opacity-50"
              >
                Adicionar à sacola
              </button>
            </div>
            <button
              onClick={() => add(true)}
              disabled={busy}
              className="lift -mt-2.5 h-[52px] cursor-pointer rounded-[10px] bg-terra text-[15px] font-semibold text-white disabled:opacity-50"
            >
              Comprar agora
            </button>
            {message && <Alert type="error">{message}</Alert>}

            <ShippingEstimate orderValue={Math.round(unitPrice * qty * 100) / 100} />

            <div className="flex flex-col border-t border-line">
              {accordions.map(([title, body], index) => (
                <div key={title} className="border-b border-line">
                  <button
                    onClick={() => setOpenAccordion(openAccordion === index ? null : index)}
                    aria-expanded={openAccordion === index}
                    className="flex w-full cursor-pointer justify-between py-4 text-left text-[15px] font-medium"
                  >
                    <span>{title}</span>
                    <span className="text-faint">{openAccordion === index ? '−' : '+'}</span>
                  </button>
                  {openAccordion === index && (
                    <p className="animate-fade-up mb-4 text-sm leading-relaxed text-muted">{body}</p>
                  )}
                </div>
              ))}
            </div>
          </div>
        </div>
      </div>

      {related.length > 0 && (
        <section className="flex flex-col gap-5">
          <h2 className="border-b border-line pb-3.5 font-serif text-[38px] font-normal">Você também pode gostar</h2>
          <div className="grid grid-cols-[repeat(auto-fill,minmax(220px,1fr))] gap-6">
            {related.map((item, index) => (
              <ProductCard key={item.id} product={item} index={index} />
            ))}
          </div>
        </section>
      )}

      {guideOpen && guide && (
        <SizeGuideModal guideKey={guide} selectedSize={size} onClose={() => setGuideOpen(false)} />
      )}
    </Container>
  )
}

export default function ProductPage() {
  const { id } = useParams()
  const { products, loading } = useCatalog()

  if (loading) return <Loading />

  const product = products.find((p) => String(p.id) === id)

  if (!product) {
    return (
      <Container>
        <EmptyState>
          Produto não encontrado ou indisponível.
          <Link to="/" className="text-terra">
            Voltar para o início
          </Link>
        </EmptyState>
      </Container>
    )
  }

  const sameCategory = products.filter((p) => p.id !== product.id && p.category === product.category)
  const others = products.filter((p) => p.id !== product.id && p.category !== product.category)
  const related = [...sameCategory, ...others].slice(0, 4)

  return <ProductDetail key={product.id} product={product} related={related} />
}
