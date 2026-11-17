const KEY = 'atelie.cart-token'

/** 32 random bytes as base64url (43 characters): the secret that identifies this browser's guest cart. */
function randomToken(): string {
  const bytes = new Uint8Array(32)
  crypto.getRandomValues(bytes)
  return btoa(String.fromCharCode(...bytes))
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/, '')
}

/** The visitor's cart token. Created on the first "add to bag" and dropped once merged into an account. */
export const guestCart = {
  get: () => localStorage.getItem(KEY),
  ensure: () => {
    const existing = localStorage.getItem(KEY)
    if (existing) return existing
    const created = randomToken()
    localStorage.setItem(KEY, created)
    return created
  },
  clear: () => localStorage.removeItem(KEY),
}
