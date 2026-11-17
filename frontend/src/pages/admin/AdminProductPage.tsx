import { Link, useLocation, useParams } from 'react-router-dom'
import type { Product } from '../../api/types'
import { useCatalog } from '../../catalog/useCatalog'
import { Alert, Breadcrumb, EmptyState, Loading } from '../../components/ui'
import { useFetch } from '../../hooks/useFetch'
import NewProductForm from './NewProductForm'
import PhotosCard from './PhotosCard'
import ProductDetailsCard from './ProductDetailsCard'
import VariationsCard from './VariationsCard'

function EditProduct({ id }: { id: string }) {
  const { data: product, error, loading, reload } = useFetch<Product>(`/api/admin/products/${id}`)
  const catalog = useCatalog()
  const location = useLocation()
  const justCreated = (location.state as { justCreated?: boolean } | null)?.justCreated

  // The storefront keeps its own copy of the catalog: refresh it too, so changes show up there.
  const onChanged = () => {
    reload()
    catalog.reload()
  }
  const categories = catalog.categories.map((c) => c.name)

  if (loading && !product) return <Loading />
  if (error && !product) {
    return (
      <EmptyState>
        {error}
        <Link to="/admin/products" className="text-terra">
          Voltar para a lista
        </Link>
      </EmptyState>
    )
  }
  if (!product) return null

  return (
    <div className="flex max-w-[960px] flex-col gap-6">
      <Breadcrumb
        items={[{ label: 'Produtos', to: '/admin/products' }, { label: product.name }]}
      />
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-serif text-4xl leading-none font-normal">{product.name}</h1>
        {product.active && (
          <Link to={`/p/${product.id}`} className="text-sm text-forest hover:text-terra">
            Ver na loja →
          </Link>
        )}
      </div>
      {justCreated && <Alert type="success">Produto criado. Agora é só enviar as fotos.</Alert>}
      {error && <Alert type="error">{error}</Alert>}

      <PhotosCard product={product} onChanged={onChanged} />
      <VariationsCard product={product} onChanged={onChanged} />
      <ProductDetailsCard
        product={product}
        categories={categories}
        onChanged={onChanged}
      />
    </div>
  )
}

export default function AdminProductPage() {
  const { id } = useParams()
  const catalog = useCatalog()

  if (id === undefined) {
    return (
      <div className="flex flex-col gap-6">
        <Breadcrumb items={[{ label: 'Produtos', to: '/admin/products' }, { label: 'Novo produto' }]} />
        <h1 className="font-serif text-4xl leading-none font-normal">Novo produto</h1>
        <NewProductForm categories={catalog.categories.map((c) => c.name)} onCreated={catalog.reload} />
      </div>
    )
  }

  return <EditProduct key={id} id={id} />
}
