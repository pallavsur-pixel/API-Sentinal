import { api } from './api'
import type { Incident, IncidentPage, IncidentStatus } from '../types/api'

export const incidentApi = {
  async list(page = 0, size = 20, status?: IncidentStatus) {
    return (await api.get<IncidentPage>('/incidents', { params: { page, size, status } })).data
  },
  async open(page = 0, size = 20) {
    return (await api.get<IncidentPage>('/incidents/open', { params: { page, size } })).data
  },
  async recent(limit = 5, status?: IncidentStatus) {
    return (await api.get<Incident[]>('/incidents/recent', { params: { limit, status } })).data
  },
  async get(id: string) {
    return (await api.get<Incident>(`/incidents/${id}`)).data
  },
  async forMonitor(id: string, page = 0, size = 20) {
    return (await api.get<IncidentPage>(`/monitors/${id}/incidents`, { params: { page, size } })).data
  },
}
