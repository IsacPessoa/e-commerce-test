import { guestCart } from '../lib/guestCart'

const TOKEN_KEY = 'ecommerce.token'

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (token: string) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => localStorage.removeItem(TOKEN_KEY),
}

export class ApiError extends Error {
  status: number

  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

interface Options {
  method?: string
  body?: unknown
  headers?: Record<string, string>
  keepSessionOn401?: boolean
}

function parse(text: string): unknown {
  try {
    return JSON.parse(text)
  } catch {
    return null
  }
}

export async function api<T>(path: string, options: Options = {}): Promise<T> {
  const token = tokenStore.get()
  const hasBody = options.body !== undefined
  const isForm = options.body instanceof FormData // file upload: the browser sets the multipart boundary itself
  const method = options.method ?? (hasBody ? 'POST' : 'GET')

  // A visitor's cart is identified by a secret kept in this browser. Only the cart/checkout/order calls need it.
  const cartToken = guestCart.get()
  const usesCart =
    path.startsWith('/api/cart') || path.startsWith('/api/checkout') || (path === '/api/orders' && method === 'POST')

  const response = await fetch(path, {
    method,
    headers: {
      ...(hasBody && !isForm ? { 'Content-Type': 'application/json' } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(cartToken && usesCart ? { 'X-Cart-Token': cartToken } : {}),
      ...options.headers,
    },
    body: !hasBody ? undefined : isForm ? (options.body as FormData) : JSON.stringify(options.body),
  })

  const text = response.status === 204 ? '' : await response.text()
  const data = text ? parse(text) : null

  if (!response.ok) {
    if (response.status === 401 && token && !options.keepSessionOn401) {
      tokenStore.clear()
      window.dispatchEvent(new Event('auth:logout'))
    }
    const message =
      response.status === 429
        ? tooManyAttempts(response.headers.get('Retry-After'))
        : (data as { message?: string } | null)?.message
    throw new ApiError(response.status, message ?? `Request failed (${response.status})`)
  }

  if (method !== 'GET' && (path.startsWith('/api/cart') || path.startsWith('/api/orders'))) {
    window.dispatchEvent(new Event('cart:changed'))
  }

  return data as T
}

/** The server limits how often some actions can be tried (login, sign-up...); say for how long, in plain words. */
function tooManyAttempts(retryAfter: string | null): string {
  const seconds = Number(retryAfter)
  if (!Number.isFinite(seconds) || seconds <= 0) return 'Muitas tentativas. Tente novamente em alguns minutos.'
  if (seconds < 90) return `Muitas tentativas. Tente novamente em ${Math.ceil(seconds)} segundos.`
  return `Muitas tentativas. Tente novamente em cerca de ${Math.ceil(seconds / 60)} minutos.`
}

export function errorMessage(error: unknown): string {
  return error instanceof Error ? error.message : 'Something went wrong'
}
