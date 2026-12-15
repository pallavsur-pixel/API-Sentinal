import axios from 'axios'
import { api } from './api'
import type { Monitor, MonitorRequest, MonitorWithLatest, MonitoringHistoryPage, MonitoringResult } from '../types/api'

export const monitorApi = {
  async list(): Promise<MonitorWithLatest[]> {
    const { data: monitors } = await api.get<Monitor[]>('/monitors')
    return Promise.all(monitors.map(async (monitor) => {
      try {
        const { data: latest } = await api.get<MonitoringResult>(`/monitors/${monitor.id}/results/latest`)
        return { ...monitor, latest }
      } catch (error) {
        if (axios.isAxiosError(error) && error.response?.status === 404) return { ...monitor, latest: null }
        throw error
      }
    }))
  },
  async get(id: string) {
    const { data } = await api.get<Monitor>(`/monitors/${id}`)
    return data
  },
  async create(payload: MonitorRequest) {
    const { data } = await api.post<Monitor>('/monitors', payload)
    return data
  },
  async update(id: string, payload: MonitorRequest) {
    const { data } = await api.put<Monitor>(`/monitors/${id}`, payload)
    return data
  },
  async setEnabled(id: string, enabled: boolean) {
    const { data } = await api.patch<Monitor>(`/monitors/${id}/enabled`, { enabled })
    return data
  },
  remove: (id: string) => api.delete(`/monitors/${id}`),
  latest: async (id: string) => (await api.get<MonitoringResult>(`/monitors/${id}/results/latest`)).data,
  recentResults: async (id: string, limit = 100) =>
    (await api.get<MonitoringResult[]>(`/monitors/${id}/results/recent`, { params: { limit } })).data,
  history: async (id: string, page = 0, size = 10) =>
    (await api.get<MonitoringHistoryPage>(`/monitors/${id}/results`, { params: { page, size } })).data,
}
