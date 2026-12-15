import { api } from './api'
import type { DashboardStats } from '../types/api'

export const dashboardApi = {
  async stats() { return (await api.get<DashboardStats>('/dashboard/stats')).data },
}
