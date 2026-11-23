import { Link, Route, Routes } from 'react-router-dom'
import RequireAdmin from './components/RequireAdmin'
import RequireAuth from './components/RequireAuth'
import StoreLayout from './components/StoreLayout'
import { Container, EmptyState } from './components/ui'
import AdminCouponPage from './pages/admin/AdminCouponPage'
import AdminDashboardPage from './pages/admin/AdminDashboardPage'
import AdminCouponsPage from './pages/admin/AdminCouponsPage'
import AdminLayout from './pages/admin/AdminLayout'
import AdminOrderPage from './pages/admin/AdminOrderPage'
import AdminOrdersPage from './pages/admin/AdminOrdersPage'
import AdminPromotionPage from './pages/admin/AdminPromotionPage'
import AdminPromotionsPage from './pages/admin/AdminPromotionsPage'
import AdminProductPage from './pages/admin/AdminProductPage'
import AdminProductsPage from './pages/admin/AdminProductsPage'
import AuthPage from './pages/AuthPage'
import CartPage from './pages/CartPage'
import CategoryPage from './pages/CategoryPage'
import CheckoutPage from './pages/CheckoutPage'
import ForgotPasswordPage from './pages/ForgotPasswordPage'
import HomePage from './pages/HomePage'
import OffersPage from './pages/OffersPage'
import OrderConfirmedPage from './pages/OrderConfirmedPage'
import OrderDetailPage from './pages/OrderDetailPage'
import OrdersPage from './pages/OrdersPage'
import ProductPage from './pages/ProductPage'
import ResetPasswordPage from './pages/ResetPasswordPage'
import SearchPage from './pages/SearchPage'

function NotFound() {
  return (
    <Container>
      <EmptyState>
        Página não encontrada.
        <Link to="/" className="text-terra">
          Voltar para o início
        </Link>
      </EmptyState>
    </Container>
  )
}

export default function App() {
  return (
    <Routes>
      <Route element={<StoreLayout />}>
        <Route index element={<HomePage />} />
        <Route path="/c/:slug" element={<CategoryPage />} />
        <Route path="/busca" element={<SearchPage />} />
        <Route path="/ofertas" element={<OffersPage />} />
        <Route path="/p/:id" element={<ProductPage />} />
        <Route path="/cart" element={<CartPage />} />

        <Route path="/login" element={<AuthPage initialTab="login" />} />
        <Route path="/register" element={<AuthPage initialTab="signup" />} />
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        <Route path="/reset-password" element={<ResetPasswordPage />} />

        {/* Anyone can buy: a visitor checks out with a guest cart and follows the order by its signed link. */}
        <Route path="/checkout" element={<CheckoutPage />} />
        <Route path="/pedido/:token" element={<OrderDetailPage guest />} />
        <Route path="/pedido/:token/confirmado" element={<OrderConfirmedPage guest />} />

        <Route element={<RequireAuth />}>
          <Route path="/orders" element={<OrdersPage />} />
          <Route path="/orders/:id" element={<OrderDetailPage />} />
          <Route path="/orders/:id/confirmed" element={<OrderConfirmedPage />} />
        </Route>

        <Route path="/admin" element={<RequireAdmin />}>
          <Route element={<AdminLayout />}>
            <Route index element={<AdminDashboardPage />} />
            <Route path="products" element={<AdminProductsPage />} />
            <Route path="products/new" element={<AdminProductPage />} />
            <Route path="products/:id" element={<AdminProductPage />} />
            <Route path="orders" element={<AdminOrdersPage />} />
            <Route path="orders/:id" element={<AdminOrderPage />} />
            <Route path="promotions" element={<AdminPromotionsPage />} />
            <Route path="promotions/new" element={<AdminPromotionPage />} />
            <Route path="promotions/:id" element={<AdminPromotionPage />} />
            <Route path="coupons" element={<AdminCouponsPage />} />
            <Route path="coupons/new" element={<AdminCouponPage />} />
            <Route path="coupons/:id" element={<AdminCouponPage />} />
          </Route>
        </Route>

        <Route path="*" element={<NotFound />} />
      </Route>
    </Routes>
  )
}
