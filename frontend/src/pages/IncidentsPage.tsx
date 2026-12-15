import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { Icon } from '../components/Icon'
import { EmptyState, ErrorState, LoadingState, PageTitle, Pagination, StatusBadge } from '../components/ui'
import { getApiError } from '../services/api'
import { incidentApi } from '../services/incidents'
import type { Incident, IncidentPage, IncidentStatus } from '../types/api'
import { formatDate, formatDuration } from '../utils/format'

export function IncidentsPage() {
  const [status, setStatus] = useState<'ALL' | IncidentStatus>('ALL')
  const [page, setPage] = useState(0)
  const [data, setData] = useState<IncidentPage | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const load = useCallback(async () => {
    setError('')
    try { setData(await incidentApi.list(page, 20, status === 'ALL' ? undefined : status)) }
    catch (err) { setError(getApiError(err)) }
    finally { setLoading(false) }
  }, [page, status])
  useEffect(() => { void load() }, [load])
  function filter(next: 'ALL' | IncidentStatus) { setStatus(next); setPage(0); setLoading(true) }
  return <div className="page-container">
    <PageTitle eyebrow="SIGNALS" title="Incidents" description="Review service interruptions and recovery history." />
    <section className="panel table-panel"><div className="table-toolbar"><div className="segmented-tabs" role="tablist" aria-label="Filter incidents">{(['ALL', 'OPEN', 'RESOLVED'] as const).map((item) => <button key={item} role="tab" aria-selected={status === item} className={status === item ? 'tab-active' : ''} onClick={() => filter(item)}>{item === 'ALL' ? 'All incidents' : item === 'OPEN' ? 'Open' : 'Resolved'}</button>)}</div><button className="icon-button" title="Refresh incidents" onClick={() => { setLoading(true); void load() }}><Icon name="refresh" size={17} /></button></div>
      {error ? <ErrorState message={error} onRetry={() => { setLoading(true); void load() }} /> : loading ? <LoadingState label="Loading incidents…" /> : !data?.content.length ? <EmptyState icon={<Icon name="check" size={22} />} title="No incidents here" description={status === 'OPEN' ? 'There are no open incidents. Services are looking good.' : 'Incidents will appear here when a monitored service has a failed check.'} /> : <><div className="table-scroll"><table className="data-table"><thead><tr><th>INCIDENT</th><th>STATUS</th><th>STARTED</th><th>RESOLVED</th><th>DURATION</th><th /></tr></thead><tbody>{data.content.map((incident) => <tr key={incident.id}><td><Link className="incident-name-cell" to={`/incidents/${incident.id}`}><b>{incident.monitorName}</b><small>{incident.failureReason}</small></Link></td><td><StatusBadge status={incident.status} /></td><td>{formatDate(incident.startedAt)}</td><td>{formatDate(incident.resolvedAt)}</td><td>{formatDuration(incident.durationMs)}</td><td><Link to={`/incidents/${incident.id}`} className="icon-button" title="View incident"><Icon name="arrow" size={16} /></Link></td></tr>)}</tbody></table></div><Pagination page={page} totalPages={data.totalPages} onChange={(next) => { setLoading(true); setPage(next) }} /><div className="table-footer"><span>{data.totalElements} incidents</span></div></>}
    </section>
  </div>
}

export function IncidentDetailsPage() {
  const { id = '' } = useParams()
  const [incident, setIncident] = useState<Incident | null>(null)
  const [error, setError] = useState('')
  useEffect(() => { incidentApi.get(id).then(setIncident).catch((err) => setError(getApiError(err))) }, [id])
  if (error) return <div className="page-container"><ErrorState message={error} /></div>
  if (!incident) return <LoadingState label="Loading incident…" />
  return <div className="page-container"><PageTitle eyebrow="INCIDENT DETAILS" title={incident.monitorName} description="Timeline and information for this service interruption." action={<Link className="button button-secondary" to={`/monitors/${incident.monitorId}`}>View monitor</Link>} />
    <section className="panel incident-detail-card"><StatusBadge status={incident.status} /><div className="incident-reason"><span className="eyebrow">FAILURE REASON</span><h2>{incident.failureReason}</h2></div><div className="incident-facts"><div><span>Started</span><b>{formatDate(incident.startedAt)}</b></div><div><span>Resolved</span><b>{formatDate(incident.resolvedAt)}</b></div><div><span>Duration</span><b>{formatDuration(incident.durationMs)}</b></div><div><span>Incident ID</span><b className="id-value">{incident.id}</b></div></div><Link className="text-link" to="/incidents"><Icon name="chevron" size={14} /> Back to incidents</Link></section>
  </div>
}
