import axios from 'axios'

const TOKEN_KEY = 'sentinel.access-token'
const USER_KEY = 'sentinel.user'

export const session = {
  getToken: () => sessionStorage.getItem(TOKEN_KEY),
  getUser: () => {
    const raw = sessionStorage.getItem(USER_KEY)
    if (!raw) return null
    try { return JSON.parse(raw) as import('../types/api').User } catch { return null }
  },
  set(token: string, user: import('../types/api').User) {
    sessionStorage.setItem(TOKEN_KEY, token)
    sessionStorage.setItem(USER_KEY, JSON.stringify(user))
  },
  clear() {
    sessionStorage.removeItem(TOKEN_KEY)
    sessionStorage.removeItem(USER_KEY)
  },
}

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api/v1',
  headers: { 'Content-Type': 'application/json' },
  timeout: 15000,
})

api.interceptors.request.use((config) => {
  const token = session.getToken()
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const path = String(error.config?.url || '')
    if (error.response?.status === 401 && !path.includes('/auth/')) {
      session.clear()
      window.dispatchEvent(new Event('sentinel:unauthorized'))
    }
    return Promise.reject(error)
  },
)

export function getApiError(error: unknown, fallback = 'Something went wrong. Please try again.') {
  if (axios.isAxiosError(error)) {
    const responseData = error.response?.data
    if (typeof responseData === 'string' && responseData.trim() && !/[<>]/.test(responseData)) {
      return responseData.trim()
    }
    const data = responseData as { message?: string; error?: string } | undefined
    if (data?.message) return data.message
    if (!error.response) return 'Could not reach API Sentinel. Check that the backend is running and try again.'
    if (error.response.status === 403) return 'You do not have permission to do that.'
    if (error.response.status === 404) return 'The requested record could not be found.'
    return data?.error || fallback
  }
  return error instanceof Error ? error.message : fallback
}
