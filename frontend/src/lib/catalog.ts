import type { Product, Variation } from '../api/types'

const plain = (text: string) =>
  text
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .toLowerCase()
    .trim()

export const slugify = (text: string) => plain(text).replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '')

export const matchesQuery = (product: Product, query: string) => {
  const q = plain(query)
  if (!q) return true
  return [product.name, product.category ?? '', product.description ?? ''].some((field) => plain(field).includes(q))
}

export interface Category {
  slug: string
  name: string
  products: Product[]
}

export function categoriesOf(products: Product[]): Category[] {
  const bySlug = new Map<string, Category>()
  for (const product of products) {
    const name = product.category?.trim() || 'Outros'
    const slug = slugify(name)
    const category = bySlug.get(slug) ?? { slug, name, products: [] }
    category.products.push(product)
    bySlug.set(slug, category)
  }
  return [...bySlug.values()]
}

const COLOR_HEX: Record<string, string> = {
  preto: '#23262b',
  branco: '#f4f4f2',
  'off-white': '#efe9df',
  offwhite: '#efe9df',
  azul: '#2f5b94',
  'azul marinho': '#2c3a55',
  marinho: '#2c3a55',
  vermelho: '#b8382f',
  verde: '#4f7a5a',
  oliva: '#6b7350',
  amarelo: '#d9b44a',
  laranja: '#d9822b',
  rosa: '#d9a1a8',
  rose: '#d9a89a',
  roxo: '#6f4c8c',
  cinza: '#8d9194',
  marrom: '#6b4a35',
  caramelo: '#a0683a',
  areia: '#cdb998',
  bege: '#d8c7a8',
  dourado: '#c8a24a',
  prata: '#c3c6c8',
  terracota: '#b8613c',
}

export const colorHex = (name: string) => COLOR_HEX[plain(name)] ?? '#cfc7ba'

const LETTER_SIZES = ['PP', 'P', 'M', 'G', 'GG', 'XG', 'XGG']

export function compareSizes(a: string, b: string) {
  const ia = LETTER_SIZES.indexOf(a.toUpperCase())
  const ib = LETTER_SIZES.indexOf(b.toUpperCase())
  if (ia >= 0 && ib >= 0) return ia - ib
  if (ia >= 0) return -1
  if (ib >= 0) return 1
  const na = Number.parseFloat(a)
  const nb = Number.parseFloat(b)
  if (!Number.isNaN(na) && !Number.isNaN(nb)) return na - nb
  return a.localeCompare(b, 'pt-BR')
}

export const activeVariations = (product: Product) => product.variations.filter((v) => v.active)

export const colorsOf = (product: Product) => [
  ...new Set(activeVariations(product).map((v) => v.color).filter((c): c is string => !!c)),
]

export const sizesOf = (product: Product) =>
  [...new Set(activeVariations(product).map((v) => v.size).filter((s): s is string => !!s))].sort(compareSizes)

export const findVariation = (product: Product, color: string | null, size: string | null): Variation | undefined =>
  activeVariations(product).find((v) => (v.color ?? null) === color && (v.size ?? null) === size)

/** What the customer pays for this variation: the promotional price when there is one. */
export const effectivePrice = (v: Variation) => v.salePrice ?? v.price

/**
 * min/max are the prices the customer pays (so filters and sorting work on them). `listMin` is the normal price
 * of the cheapest variation, to show struck through when the product is on sale.
 */
export function priceRange(product: Product) {
  const variations = activeVariations(product)
  if (variations.length === 0) {
    return { min: product.basePrice, max: product.basePrice, listMin: product.basePrice }
  }
  const prices = variations.map(effectivePrice)
  const min = Math.min(...prices)
  const cheapest = variations.find((v) => effectivePrice(v) === min)!
  return { min, max: Math.max(...prices), listMin: cheapest.price }
}

/** How much the customer saves on the items thanks to promotions (list price minus what is charged). */
export const promoSavings = (items: { listPrice: number; unitPrice: number; quantity: number }[]) =>
  Math.round(items.reduce((sum, i) => sum + (i.listPrice - i.unitPrice) * i.quantity, 0) * 100) / 100

export const discountOf = (product: Product) => product.promotion?.discountPercent ?? 0

export const offersOf = (products: Product[]) => products.filter((p) => p.promotion)

/** When the next running promotion ends (ISO), or null when none has an end date. */
export function soonestEnd(products: Product[]): string | null {
  const ends = products.map((p) => p.promotion?.endsAt).filter((e): e is string => !!e)
  return ends.length === 0 ? null : ends.reduce((a, b) => (new Date(a) <= new Date(b) ? a : b))
}

/** Main photo of the first product that has one; used as the cover of a category. */
export const coverOf = (products: Product[]): string | null =>
  products.find((p) => p.images.length > 0)?.images[0].url ?? null

/** Units available across the variations that are on sale. */
export const totalStock = (product: Product) =>
  product.variations.filter((v) => v.active).reduce((sum, v) => sum + v.stockQuantity, 0)

export const isSoldOut = (product: Product) => activeVariations(product).every((v) => v.stockQuantity <= 0)

export type GuideKey = 'top' | 'bottom' | 'shoes' | 'hat'

export function guideFor(product: Product): GuideKey | null {
  const category = slugify(product.category ?? '')
  const sizes = sizesOf(product)
  if (sizes.length === 0) return null

  if (category.includes('calcad')) return 'shoes'
  if (category.includes('roupa') || category.includes('vestu')) {
    return sizes.every((s) => /^\d+$/.test(s)) ? 'bottom' : 'top'
  }
  if (category.includes('acessor') && sizes.every((s) => ['P', 'M', 'G'].includes(s.toUpperCase()))) return 'hat'
  return null
}

const CATEGORY_COPY: Record<string, { kicker: string; desc: string }> = {
  roupas: {
    kicker: 'Vista-se bem',
    desc: 'Básicos de algodão, malhas macias e peças de alfaiataria leve para todas as estações.',
  },
  vestuario: {
    kicker: 'Vista-se bem',
    desc: 'Básicos de algodão, malhas macias e peças de alfaiataria leve para todas as estações.',
  },
  calcados: {
    kicker: 'Passo a passo',
    desc: 'Tênis, botas e sapatos com conforto para o dia inteiro e acabamento artesanal.',
  },
  acessorios: {
    kicker: 'Detalhes que fazem a diferença',
    desc: 'Bolsas, relógios, óculos e couro legítimo para completar o visual.',
  },
  tecnologia: { kicker: 'Design e função', desc: 'Áudio, wearables e câmeras escolhidos pelo design e pela durabilidade.' },
  beleza: { kicker: 'Cuidado diário', desc: 'Fragrâncias, skincare e maquiagem com fórmulas limpas e veganas.' },
}

export const categoryCopy = (slug: string) =>
  CATEGORY_COPY[slug] ?? { kicker: 'Coleção', desc: 'Peças selecionadas, escolhidas para durar.' }
