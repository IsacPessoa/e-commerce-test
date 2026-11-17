import { Link, useSearchParams } from 'react-router-dom'
import { useCatalog } from '../catalog/useCatalog'
import ProductCard from '../components/ProductCard'
import { Breadcrumb, Container, EmptyState, Loading } from '../components/ui'
import { matchesQuery } from '../lib/catalog'

export default function SearchPage() {
  const [params] = useSearchParams()
  const query = params.get('q') ?? ''
  const { products, loading } = useCatalog()

  const results = products.filter((product) => matchesQuery(product, query))

  return (
    <Container className="pt-7">
      <Breadcrumb items={[{ label: 'Início', to: '/' }, { label: 'Busca' }]} />
      <h1 className="mb-1 font-serif text-[clamp(38px,5vw,52px)] leading-none font-normal">
        Resultados para “{query}”
      </h1>
      <p className="mb-7 text-sm text-muted">
        {results.length} {results.length === 1 ? 'produto encontrado' : 'produtos encontrados'}
      </p>

      {loading ? (
        <Loading />
      ) : results.length === 0 ? (
        <EmptyState>
          Não encontramos nada para essa busca.
          <Link to="/" className="text-terra">
            Ver todos os produtos
          </Link>
        </EmptyState>
      ) : (
        <div className="grid grid-cols-[repeat(auto-fill,minmax(220px,1fr))] gap-x-6 gap-y-7">
          {results.map((product, index) => (
            <ProductCard key={product.id} product={product} index={index} />
          ))}
        </div>
      )}
    </Container>
  )
}
