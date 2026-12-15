// @vitest-environment jsdom
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { cleanup, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { BrowserRouter } from 'react-router-dom'
import App from './App'
import { AuthProvider } from './context/AuthContext'
import { ToastProvider } from './context/ToastContext'
import { session } from './services/api'

const { loginMock, registerMock, statsMock, recentMock, incidentsListMock, incidentGetMock, forMonitorMock, monitorsListMock, monitorGetMock, recentResultsMock, historyMock, setEnabledMock, createMock, updateMock, removeMock } = vi.hoisted(() => ({
  loginMock: vi.fn(), registerMock: vi.fn(), statsMock: vi.fn(), recentMock: vi.fn(), incidentsListMock: vi.fn(), incidentGetMock: vi.fn(), forMonitorMock: vi.fn(),
  monitorsListMock: vi.fn(), monitorGetMock: vi.fn(), recentResultsMock: vi.fn(), historyMock: vi.fn(), setEnabledMock: vi.fn(), createMock: vi.fn(), updateMock: vi.fn(), removeMock: vi.fn(),
}))

vi.mock('./services/auth', () => ({ authApi: { login: loginMock, register: registerMock } }))
vi.mock('./services/dashboard', () => ({ dashboardApi: { stats: statsMock } }))
vi.mock('./services/incidents', () => ({ incidentApi: { recent: recentMock, list: incidentsListMock, get: incidentGetMock, forMonitor: forMonitorMock } }))
vi.mock('./services/monitors', () => ({ monitorApi: { list: monitorsListMock, get: monitorGetMock, recentResults: recentResultsMock, history: historyMock, setEnabled: setEnabledMock, create: createMock, update: updateMock, remove: removeMock } }))

function renderAt(path: string) {
  window.history.replaceState({}, '', path)
  return render(<BrowserRouter><AuthProvider><ToastProvider><App /></ToastProvider></AuthProvider></BrowserRouter>)
}

const user = { id: 'user-1', name: 'Ada Lovelace', email: 'ada@example.com', createdAt: '2026-01-01T00:00:00Z' }
const monitor = { id: 'monitor-1', name: 'Payments API', url: 'https://api.example.com/health', httpMethod: 'GET' as const,
  checkIntervalSeconds: 60, timeoutMs: 3000, expectedStatusCodes: [200], responseTimeThresholdMs: 2000, enabled: true,
  createdAt: '2026-01-01T00:00:00Z', latest: { id: 'result-1', monitorId: 'monitor-1', checkedAt: '2026-01-01T00:01:00Z',
    httpStatusCode: 200, responseTimeMs: 48, status: 'UP' as const, errorType: null, errorMessage: null, createdAt: '2026-01-01T00:01:00Z' } }
const incident = { id: 'incident-1', monitorId: 'monitor-1', monitorName: 'Payments API', startedAt: '2026-01-01T00:00:00Z',
  resolvedAt: null, status: 'OPEN' as const, failureReason: 'HTTP 503 was unexpected', durationMs: null, createdAt: '2026-01-01T00:00:00Z' }

beforeEach(() => {
  session.clear()
  loginMock.mockReset()
  registerMock.mockReset()
  statsMock.mockReset()
  recentMock.mockReset()
  incidentsListMock.mockReset()
  incidentGetMock.mockReset()
  forMonitorMock.mockReset()
  monitorsListMock.mockReset()
  monitorGetMock.mockReset()
  recentResultsMock.mockReset()
  historyMock.mockReset()
  setEnabledMock.mockReset()
  createMock.mockReset()
  updateMock.mockReset()
  removeMock.mockReset()
  recentMock.mockResolvedValue([])
})
afterEach(() => { cleanup(); vi.restoreAllMocks() })

describe('application routes and auth forms', () => {
  it('redirects a protected route to sign in when no token is stored', () => {
    renderAt('/')
    expect(screen.getByRole('heading', { name: 'Sign in to your workspace' })).toBeTruthy()
  })

  it('registers an account and redirects to login', async () => {
    registerMock.mockResolvedValue({ accessToken: 'test-token', user })
    const userActions = userEvent.setup()
    renderAt('/register')
    await userActions.type(screen.getByLabelText('Full name'), user.name)
    await userActions.type(screen.getByLabelText('Email address'), user.email)
    await userActions.type(screen.getByLabelText(/Password/), 'strong-password')
    await userActions.click(screen.getByRole('button', { name: 'Create account' }))
    await waitFor(() => expect(registerMock).toHaveBeenCalledWith({ name: user.name, email: user.email, password: 'strong-password' }))
    expect(await screen.findByRole('heading', { name: 'Sign in to your workspace' })).toBeTruthy()
  })

  it('logs in and renders dashboard fields returned by the dashboard service', async () => {
    loginMock.mockResolvedValue({ accessToken: 'test-token', user })
    statsMock.mockResolvedValue({ totalMonitors: 3, activeMonitors: 2, currentlyUpMonitors: 1, currentlyDownMonitors: 1, totalIncidents: 2, openIncidents: 1, resolvedIncidents: 1 })
    const userActions = userEvent.setup()
    renderAt('/login')
    await userActions.type(screen.getByLabelText('Email address'), user.email)
    await userActions.type(screen.getByLabelText('Password'), 'strong-password')
    await userActions.click(screen.getByRole('button', { name: 'Sign in' }))
    expect(await screen.findByRole('heading', { name: 'Good to see you' })).toBeTruthy()
    expect(screen.getByText('3')).toBeTruthy()
    expect(statsMock).toHaveBeenCalledOnce()
    expect(session.getToken()).toBe('test-token')
  })

  it('restores a saved session after remount and logs out to the public route', async () => {
    loginMock.mockResolvedValue({ accessToken: 'test-token', user })
    statsMock.mockResolvedValue({ totalMonitors: 0, activeMonitors: 0, currentlyUpMonitors: 0, currentlyDownMonitors: 0, totalIncidents: 0, openIncidents: 0, resolvedIncidents: 0 })
    const userActions = userEvent.setup()
    const loginView = renderAt('/login')
    await userActions.type(screen.getByLabelText('Email address'), user.email)
    await userActions.type(screen.getByLabelText('Password'), 'strong-password')
    await userActions.click(screen.getByRole('button', { name: 'Sign in' }))
    expect(await screen.findByRole('heading', { name: 'Good to see you' })).toBeTruthy()
    loginView.unmount()

    renderAt('/dashboard')
    expect(await screen.findByRole('heading', { name: 'Good to see you' })).toBeTruthy()
    await userActions.click(screen.getAllByRole('button', { name: 'Sign out' })[0])
    expect(await screen.findByRole('heading', { name: 'Sign in to your workspace' })).toBeTruthy()
    expect(session.getToken()).toBeNull()
  })

  it('marks a monitor interval outside the supported range as invalid', async () => {
    session.set('test-token', user)
    const userActions = userEvent.setup()
    renderAt('/monitors/new')
    await userActions.type(screen.getByLabelText('Monitor name'), 'Payments API')
    await userActions.type(screen.getByLabelText(/Target URL/), 'https://api.example.com/health')
    const intervalInput = screen.getByLabelText(/Check interval/)
    await userActions.clear(intervalInput)
    await userActions.type(intervalInput, '10')
    expect((intervalInput as HTMLInputElement).validity.rangeUnderflow).toBe(true)
  })

  it('loads the authenticated monitor list and can pause a monitor', async () => {
    session.set('test-token', user)
    monitorsListMock.mockResolvedValue([monitor])
    setEnabledMock.mockResolvedValue({ ...monitor, enabled: false })
    const userActions = userEvent.setup()
    renderAt('/monitors')
    expect(await screen.findByText('Payments API')).toBeTruthy()
    expect(screen.getAllByText('48 ms').length).toBeGreaterThan(0)
    await userActions.click(screen.getByRole('button', { name: 'Pause Payments API' }))
    await waitFor(() => expect(setEnabledMock).toHaveBeenCalledWith('monitor-1', false))
  })

  it('asks before deleting a monitor and removes it after confirmation', async () => {
    session.set('test-token', user)
    monitorsListMock.mockResolvedValue([monitor])
    removeMock.mockResolvedValue({})
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    const userActions = userEvent.setup()
    renderAt('/monitors')
    expect(await screen.findByText('Payments API')).toBeTruthy()
    await userActions.click(document.querySelector('button[title="Delete monitor"]')!)
    await waitFor(() => expect(removeMock).toHaveBeenCalledWith('monitor-1'))
    expect(await screen.findByText('No monitors yet')).toBeTruthy()
  })

  it('shows incident rows and incident details from their API services', async () => {
    session.set('test-token', user)
    incidentsListMock.mockResolvedValue({ content: [incident], page: 0, size: 20, totalElements: 1, totalPages: 1, first: true, last: true })
    incidentGetMock.mockResolvedValue(incident)
    const listing = renderAt('/incidents')
    expect(await screen.findByText('HTTP 503 was unexpected')).toBeTruthy()
    listing.unmount()
    renderAt('/incidents/incident-1')
    expect(await screen.findByRole('heading', { name: 'Payments API' })).toBeTruthy()
    expect(screen.getByText('HTTP 503 was unexpected')).toBeTruthy()
  })

  it('filters incidents by status and requests the next page', async () => {
    session.set('test-token', user)
    const resolvedIncident = { ...incident, status: 'RESOLVED' as const, resolvedAt: '2026-01-01T00:05:00Z', durationMs: 300000 }
    incidentsListMock.mockImplementation(async (page: number, _size: number, status?: string) => ({
      content: status === 'RESOLVED' ? [resolvedIncident] : [incident], page, size: 20, totalElements: 21, totalPages: 2, first: page === 0, last: page === 1,
    }))
    const userActions = userEvent.setup()
    renderAt('/incidents')
    expect(await screen.findByText('HTTP 503 was unexpected')).toBeTruthy()
    await userActions.click(screen.getByRole('tab', { name: 'Resolved' }))
    expect(await screen.findByText('Payments API')).toBeTruthy()
    await waitFor(() => expect(incidentsListMock).toHaveBeenCalledWith(0, 20, 'RESOLVED'))
    await userActions.click(screen.getByRole('button', { name: 'Next' }))
    await waitFor(() => expect(incidentsListMock).toHaveBeenCalledWith(1, 20, 'RESOLVED'))
  })

  it('renders monitor details and history from the API services', async () => {
    session.set('test-token', user)
    monitorGetMock.mockResolvedValue(monitor)
    recentResultsMock.mockResolvedValue([monitor.latest])
    historyMock.mockResolvedValue({ content: [monitor.latest], page: 0, size: 10, totalElements: 1, totalPages: 1, first: true, last: true })
    forMonitorMock.mockResolvedValue({ content: [], page: 0, size: 5, totalElements: 0, totalPages: 0, first: true, last: true })
    renderAt('/monitors/monitor-1')
    expect(await screen.findByRole('heading', { name: 'Payments API' })).toBeTruthy()
    expect(screen.getAllByText('48 ms').length).toBeGreaterThan(0)
    expect(screen.getByText('HTTP STATUS')).toBeTruthy()
  })

  it('shows an error when loading recent monitor results fails', async () => {
    session.set('test-token', user)
    monitorGetMock.mockResolvedValue(monitor)
    recentResultsMock.mockRejectedValue(new Error('Recent results could not be loaded.'))
    historyMock.mockResolvedValue({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0, first: true, last: true })
    forMonitorMock.mockResolvedValue({ content: [], page: 0, size: 5, totalElements: 0, totalPages: 0, first: true, last: true })
    renderAt('/monitors/monitor-1')
    expect(await screen.findByText('Recent results could not be loaded.')).toBeTruthy()
  })

  it('creates a monitor with the supported GET configuration', async () => {
    session.set('test-token', user)
    createMock.mockResolvedValue(monitor)
    monitorGetMock.mockResolvedValue(monitor)
    recentResultsMock.mockResolvedValue([monitor.latest])
    historyMock.mockResolvedValue({ content: [monitor.latest], page: 0, size: 10, totalElements: 1, totalPages: 1, first: true, last: true })
    forMonitorMock.mockResolvedValue({ content: [], page: 0, size: 5, totalElements: 0, totalPages: 0, first: true, last: true })
    const userActions = userEvent.setup()
    renderAt('/monitors/new')
    await userActions.type(screen.getByLabelText('Monitor name'), monitor.name)
    await userActions.type(screen.getByLabelText(/Target URL/), monitor.url)
    await userActions.click(screen.getByRole('button', { name: 'Create monitor' }))
    await waitFor(() => expect(createMock).toHaveBeenCalledWith({ name: monitor.name, url: monitor.url, httpMethod: 'GET', checkIntervalSeconds: 60, timeoutMs: 5000, expectedStatusCodes: [200], responseTimeThresholdMs: 2000 }))
    expect(await screen.findByRole('heading', { name: 'Payments API' })).toBeTruthy()
  })

  it('updates an existing monitor using the form values', async () => {
    session.set('test-token', user)
    monitorGetMock.mockResolvedValue(monitor)
    updateMock.mockResolvedValue({ ...monitor, name: 'Updated payments API' })
    recentResultsMock.mockResolvedValue([monitor.latest])
    historyMock.mockResolvedValue({ content: [monitor.latest], page: 0, size: 10, totalElements: 1, totalPages: 1, first: true, last: true })
    forMonitorMock.mockResolvedValue({ content: [], page: 0, size: 5, totalElements: 0, totalPages: 0, first: true, last: true })
    const userActions = userEvent.setup()
    renderAt('/monitors/monitor-1/edit')
    const nameInput = await screen.findByDisplayValue('Payments API')
    await userActions.clear(nameInput)
    await userActions.type(nameInput, 'Updated payments API')
    await userActions.click(screen.getByRole('button', { name: 'Save changes' }))
    await waitFor(() => expect(updateMock).toHaveBeenCalledWith('monitor-1', { name: 'Updated payments API', url: monitor.url, httpMethod: 'GET', checkIntervalSeconds: 60, timeoutMs: 3000, expectedStatusCodes: [200], responseTimeThresholdMs: 2000 }))
  })
})
