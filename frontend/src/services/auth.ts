import { api } from './api'
import type { AuthResponse } from '../types/api'

export const authApi = {
  async register(payload: { name: string; email: string; password: string }) {
    const { data } = await api.post<AuthResponse>('/auth/register', payload)
    return data
  },
  async login(payload: { email: string; password: string }) {
    const { data } = await api.post<AuthResponse>('/auth/login', payload)
    return data
  },
}
