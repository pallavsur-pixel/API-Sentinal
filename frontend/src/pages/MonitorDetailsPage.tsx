import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { Bar, BarChart, CartesianGrid, Cell, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { Icon } from '../components/Icon'
import { EmptyState, ErrorState, LoadingState, PageTitle, Pagination, StatusBadge } from '../components/ui'
import { getApiError } from '../services/api'
import { incidentApi } from '../services/incidents'
import { monitorApi } from '../services/monitors'
import type { Incident, Monitor, MonitoringHistoryPage, MonitoringResult } from '../types/api'
import { formatDate, formatResponseTime } from '../utils/format'

export function MonitorDetailsPage() {
  const { id = '' } = useParams()
  const [monitor, setMonitor] = useState<Monitor | null>(null)
  const [latest, setLatest] = useState<MonitoringResult | null>(null)
  const [results, setResults] = useState<MonitoringResult[]>([])
  const [history, setHistory] = useState<MonitoringHistoryPage | null>(null)
  const [incidents, setIncidents] = useState<Incident[]>([])
  const [page, setPage] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const load = useCallback(async () => {
    setError('')
    try {
      const [m, recent, h, i] = await Promise.all([monitorApi.get(id), monitorApi.recentResults(id, 100), monitorApi.history(id, page, 10), incidentApi.forMonitor(id, 0, 5)])
      setMonitor(m); setResults(recent); setHistory(h); setIncidents(i.content)
      setLatest(recent[0] ?? null)
    } catch (err) { setError(getApiError(err)) }
    finally { setLoading(false) }
  }, [id, page])
  useEffect(() => { void load() }, [load])

  if (loading) return <LoadingState label="Loading monitor history…" />
  if (error || !monitor) return <ErrorState message={error || 'Monitor not found.'} onRetry={() => { setLoading(true); void load() }} />

  const chart = [...results].reverse().map((result) => ({ ...result, time: new Date(result.checkedAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) }))
  return <div className="page-container">
    <PageTitle eyebrow="MONITOR DETAILS" title={monitor.name} description={monitor.url} action={<><Link className="button button-secondary" to={`/monitors/${id}/edit`}><Icon name="edit" size={16} /> Edit monitor</Link><Link className="button button-secondary" to="/monitors">All monitors</Link></>} />
    <div className="detail-summary panel"><div><StatusBadge status={monitor.enabled ? latest?.status ?? 'UNKNOWN' : false} /><span className="detail-method">GET</span><span>Every {monitor.checkIntervalSeconds}s</span></div><div><span>Latest response</span><b>{latest ? formatResponseTime(latest.responseTimeMs) : 'No checks yet'}</b></div><div><span>Last checked</span><b>{formatDate(latest?.checkedAt)}</b></div><div><span>Expected</span><b>{monitor.expectedStatusCodes.join(', ')}</b></div></div>
    <div className="charts-grid">
      <section className="panel chart-panel"><div className="panel-heading"><div><span className="eyebrow">PERFORMANCE</span><h2>Response time</h2></div><span className="chart-unit">Milliseconds</span></div>
        {chart.length ? <div className="chart-box"><ResponsiveContainer width="100%" height="100%"><LineChart data={chart}><CartesianGrid strokeDasharray="3 3" vertical={false} /><XAxis dataKey="time" tickLine={false} axisLine={false} /><YAxis tickLine={false} axisLine={false} width={44} /><Tooltip formatter={(value) => [`${value} ms`, 'Response time']} /><Line type="monotone" dataKey="responseTimeMs" stroke="#635bdb" strokeWidth={2.5} dot={false} activeDot={{ r: 5 }} /></LineChart></ResponsiveContainer></div> : <EmptyState title="Waiting for checks" description="Response time history will appear after the monitor runs." />}
      </section>
      <section className="panel chart-panel"><div className="panel-heading"><div><span className="eyebrow">AVAILABILITY</span><h2>Check results</h2></div><span className="chart-unit">Last {results.length} checks</span></div>
        {chart.length ? <div className="chart-box"><ResponsiveContainer width="100%" height="100%"><BarChart data={chart}><CartesianGrid strokeDasharray="3 3" vertical={false} /><XAxis dataKey="time" tickLine={false} axisLine={false} /><YAxis hide domain={[0, 1]} /><Tooltip formatter={(_, __, item) => [item.payload.status, 'Result']} /><Bar dataKey={() => 1} radius={[4, 4, 0, 0]}>{chart.map((result) => <Cell key={result.id} fill={result.status === 'UP' ? '#20a779' : '#e05b62'} />)}</Bar></BarChart></ResponsiveContainer></div> : <EmptyState title="No results yet" description="The status chart will appear after the first check." />}
      </section>
    </div>
    <section className="panel history-panel"><div className="panel-heading"><div><span className="eyebrow">CHECK HISTORY</span><h2>Recent results</h2></div></div>
      {history?.content.length ? <><div className="table-scroll"><table className="data-table"><thead><tr><th>RESULT</th><th>TIME</th><th>HTTP STATUS</th><th>RESPONSE TIME</th><th>DETAIL</th></tr></thead><tbody>{history.content.map((r) => <tr key={r.id}><td><StatusBadge status={r.status} /></td><td>{formatDate(r.checkedAt)}</td><td>{r.httpStatusCode ?? '—'}</td><td>{formatResponseTime(r.responseTimeMs)}</td><td>{r.errorMessage || '—'}</td></tr>)}</tbody></table></div><Pagination page={page} totalPages={history.totalPages} onChange={setPage} /></> : <EmptyState title="No check history" description="Results will show here after the monitoring engine completes a check." />}
    </section>
    <section className="panel history-panel"><div className="panel-heading"><div><span className="eyebrow">INCIDENTS</span><h2>Recent incidents</h2></div><Link className="text-link" to="/incidents">View all <Icon name="arrow" size={15} /></Link></div>
      {incidents.length ? <div className="incident-table-list">{incidents.map((incident) => <Link key={incident.id} to={`/incidents/${incident.id}`} className="recent-incident"><span className={`incident-mark incident-mark-${incident.status.toLowerCase()}`}><Icon name={incident.status === 'OPEN' ? 'alert' : 'check'} size={16} /></span><span className="recent-main"><b>{incident.failureReason}</b><small>{formatDate(incident.startedAt)}</small></span><StatusBadge status={incident.status} /></Link>)}</div> : <EmptyState title="No incidents" description="This monitor has no recorded incidents." />}
    </section>
  </div>
}
