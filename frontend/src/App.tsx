import { Navigate, Outlet, Route, Routes } from 'react-router-dom'
import { AppShell } from './layouts/AppShell'
import { DashboardPage } from './pages/DashboardPage'
import { IncidentDetailsPage, IncidentsPage } from './pages/IncidentsPage'
import { LoginPage, RegisterPage } from './pages/AuthPages'
import { MonitorDetailsPage } from './pages/MonitorDetailsPage'
import { MonitorFormPage, MonitorsPage } from './pages/MonitorsPage'
import { useAuth } from './context/AuthContext'

function RequireAuth() {
  const { isAuthenticated } = useAuth()
  return isAuthenticated ? <Outlet /> : <Navigate to="/login" replace />
}

export default function App() {
  return <Routes>
    <Route path="/login" element={<LoginPage />} />
    <Route path="/register" element={<RegisterPage />} />
    <Route element={<RequireAuth />}><Route element={<AppShell />}>
      <Route index element={<Navigate to="/dashboard" replace />} />
      <Route path="/dashboard" element={<DashboardPage />} />
      <Route path="/monitors" element={<MonitorsPage />} />
      <Route path="/monitors/new" element={<MonitorFormPage mode="create" />} />
      <Route path="/monitors/:id" element={<MonitorDetailsPage />} />
      <Route path="/monitors/:id/edit" element={<MonitorFormPage mode="edit" />} />
      <Route path="/incidents" element={<IncidentsPage />} />
      <Route path="/incidents/:id" element={<IncidentDetailsPage />} />
    </Route></Route>
    <Route path="*" element={<Navigate to="/" replace />} />
  </Routes>
}
