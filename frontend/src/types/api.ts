export interface User {
  id: string
  name: string
  email: string
  createdAt: string
}

export interface AuthResponse {
  tokenType: 'Bearer'
  accessToken: string
  expiresInSeconds: number
  user: User
}

export interface MonitorRequest {
  name: string
  url: string
  httpMethod: 'GET'
  checkIntervalSeconds: number
  timeoutMs: number
  expectedStatusCodes: number[]
  responseTimeThresholdMs: number
}

export interface Monitor {
  id: string
  name: string
  url: string
  httpMethod: 'GET'
  checkIntervalSeconds: number
  timeoutMs: number
  expectedStatusCodes: number[]
  responseTimeThresholdMs: number
  enabled: boolean
  createdAt: string
}

export type CheckStatus = 'UP' | 'DOWN'
export type IncidentStatus = 'OPEN' | 'RESOLVED'

export interface MonitoringResult {
  id: string
  monitorId: string
  checkedAt: string
  httpStatusCode: number | null
  responseTimeMs: number
  status: CheckStatus
  errorType: string | null
  errorMessage: string | null
  createdAt: string
}

export interface MonitoringHistoryPage {
  content: MonitoringResult[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  first: boolean
  last: boolean
}

export interface Incident {
  id: string
  monitorId: string
  monitorName: string
  startedAt: string
  resolvedAt: string | null
  status: IncidentStatus
  failureReason: string
  durationMs: number | null
  createdAt: string
}

export interface IncidentPage {
  content: Incident[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  first: boolean
  last: boolean
}

export interface DashboardStats {
  totalMonitors: number
  activeMonitors: number
  currentlyUpMonitors: number
  currentlyDownMonitors: number
  totalIncidents: number
  openIncidents: number
  resolvedIncidents: number
}

export interface MonitorWithLatest extends Monitor {
  latest: MonitoringResult | null
}
