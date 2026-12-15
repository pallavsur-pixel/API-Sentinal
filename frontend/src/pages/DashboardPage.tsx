import { useCallback, useEffect, useState, type CSSProperties } from 'react'
import { Link } from 'react-router-dom'
import { Icon } from '../components/Icon'
import { EmptyState, ErrorState, LoadingState, PageTitle, StatCard, StatusBadge, Button } from '../components/ui'
import { dashboardApi } from '../services/dashboard'
import { incidentApi } from '../services/incidents'
import { getApiError } from '../services/api'
import { formatDate, formatDuration } from '../utils/format'
import type { DashboardStats, Incident } from '../types/api'

export function DashboardPage() {
  const [stats, setStats] = useState<DashboardStats | null>(null)
  const [recent, setRecent] = useState<Incident[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const load = useCallback(async () => {
    setError('')
    try {
      const [dashboard, incidents] = await Promise.all([dashboardApi.stats(), incidentApi.recent(5)])
      setStats(dashboard); setRecent(incidents)
    } catch (err) { setError(getApiError(err)) }
    finally { setLoading(false) }
  }, [])

  useEffect(() => { void load() }, [load])

  if (loading) return <LoadingState label="Loading your workspace…" />
  if (error || !stats) return <ErrorState message={error || 'Dashboard data is unavailable.'} onRetry={() => { setLoading(true); void load() }} />

  const knownStatusCount = stats.currentlyUpMonitors + stats.currentlyDownMonitors
  const availability = knownStatusCount ? Math.round((stats.currentlyUpMonitors / knownStatusCount) * 100) : null

  return <div className="page-container">
    <PageTitle eyebrow="WORKSPACE OVERVIEW" title="Good to see you" description="Here’s the current health of your monitored services." action={
      <Button variant="secondary" onClick={() => { setLoading(true); void load() }}><Icon name="refresh" size={16} /> Refresh</Button>
    } />

    <div className="stats-grid">
      <StatCard label="Total monitors" value={stats.totalMonitors} meta="Across your workspace" tone="blue" icon={<Icon name="globe" />} />
      <StatCard label="Active monitors" value={stats.activeMonitors} meta="Enabled and checking" tone="violet" icon={<Icon name="pulse" />} />
      <StatCard label="Currently up" value={stats.currentlyUpMonitors} meta="Latest check is healthy" tone="green" icon={<Icon name="check" />} />
      <StatCard label="Currently down" value={stats.currentlyDownMonitors} meta="Needs a closer look" tone="red" icon={<Icon name="alert" />} />
      <StatCard label="Total incidents" value={stats.totalIncidents} meta="All recorded incidents" tone="slate" icon={<Icon name="server" />} />
      <StatCard label="Open incidents" value={stats.openIncidents} meta="Awaiting recovery" tone="amber" icon={<Icon name="bell" />} />
      <StatCard label="Resolved" value={stats.resolvedIncidents} meta="Recovered incidents" tone="teal" icon={<Icon name="shield" />} />
    </div>

    <div className="dashboard-grid">
      <section className="panel availability-panel">
        <div className="panel-heading"><div><span className="eyebrow">LIVE HEALTH</span><h2>Monitoring snapshot</h2></div><span className="live-indicator"><i /> Updated just now</span></div>
        <div className="availability-body">
          <div className="availability-ring" style={{ '--availability': `${availability ?? 0}%` } as CSSProperties}>
            <div><strong>{availability == null ? '—' : `${availability}%`}</strong><span>healthy checks</span></div>
          </div>
          <div className="health-summary">
            <div><span className="health-dot dot-green" /><span>Up</span><b>{stats.currentlyUpMonitors}</b></div>
            <div><span className="health-dot dot-red" /><span>Down</span><b>{stats.currentlyDownMonitors}</b></div>
            <div><span className="health-dot dot-gray" /><span>No check yet / paused</span><b>{Math.max(0, stats.totalMonitors - knownStatusCount)}</b></div>
          </div>
        </div>
        <div className="panel-note"><Icon name="shield" size={16} /><span>Health is based on each monitor’s latest result and expected status codes.</span></div>
      </section>

      <section className="panel incidents-panel">
        <div className="panel-heading"><div><span className="eyebrow">SIGNALS</span><h2>Recent incidents</h2></div><Link className="text-link" to="/incidents">View all <Icon name="arrow" size={15} /></Link></div>
        {recent.length ? <div className="recent-list">{recent.map((incident) => <Link key={incident.id} to={`/incidents/${incident.id}`} className="recent-incident">
          <span className={`incident-mark incident-mark-${incident.status.toLowerCase()}`}><Icon name={incident.status === 'OPEN' ? 'alert' : 'check'} size={16} /></span>
          <span className="recent-main"><b>{incident.monitorName}</b><small>{incident.failureReason}</small></span>
          <span className="recent-meta"><StatusBadge status={incident.status} /><small>{incident.status === 'OPEN' ? `Started ${formatDate(incident.startedAt)}` : formatDuration(incident.durationMs)}</small></span>
        </Link>)}</div> : <EmptyState title="All clear" description="There are no incidents to show. New incidents appear here automatically when a monitor goes down." />}
      </section>
    </div>

    {stats.totalMonitors === 0 && <div className="welcome-banner"><div className="welcome-icon"><Icon name="pulse" size={22} /></div><div><b>Your monitoring workspace is ready</b><p>Add your first endpoint to start collecting health and performance data.</p></div><Link to="/monitors/new" className="button button-primary">Add a monitor <Icon name="plus" size={16} /></Link></div>}
    <div className="overview-footer"><span>Monitoring runs automatically in the background.</span><Link to="/monitors">Manage monitors <Icon name="arrow" size={14} /></Link></div>
  </div>
}
