import { Link } from 'react-router-dom'
import type { Product } from '../api/types'
import { colorHex, colorsOf, isSoldOut, priceRange } from '../lib/catalog'
import { DiscountBadge, PriceTag } from './PromoParts'
import ProductImage from './ProductImage'

export default function ProductCard({ product, index = 0 }: { product: Product; index?: number }) {
  const { min, max, listMin } = priceRange(product)
  const soldOut = isSoldOut(product)
  const colors = colorsOf(product)

  return (
    <Link
      to={`/p/${product.id}`}
      className="group animate-fade-up flex flex-col gap-2.5"
      style={{ animationDelay: `${(index % 8) * 70}ms` }}
    >
      <div className="relative aspect-[4/5] overflow-hidden rounded-[14px] bg-sand-2">
        <ProductImage seed={product.id} label={product.name} src={product.images[0]?.url} alt={product.images[0]?.alt} />
        {soldOut && (
          <span className="absolute top-3 left-3 rounded-full bg-cream px-2.5 py-1 text-xs font-semibold text-ink">
            Esgotado
          </span>
        )}
        {product.promotion && !soldOut && (
          <DiscountBadge percent={product.promotion.discountPercent} className="absolute top-3 left-3" />
        )}
      </div>
      <div className="flex h-3 gap-1.5">
        {colors.map((color) => (
          <span
            key={color}
            title={color}
            className="h-3 w-3 rounded-full shadow-[inset_0_0_0_1px_rgba(0,0,0,.15)]"
            style={{ background: colorHex(color) }}
          />
        ))}
      </div>
      <div className="text-[15px] font-medium">{product.name}</div>
      <div className="flex items-baseline gap-1.5">
        {max > min && <span className="text-[13px] text-faint">a partir de</span>}
        <PriceTag sale={min} list={product.promotion ? listMin : undefined} />
      </div>
    </Link>
  )
}
