import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { Button } from '../components/ui'
import { Icon } from '../components/Icon'
import { EmptyState, ErrorState, LoadingState, PageTitle, StatusBadge } from '../components/ui'
import { monitorApi } from '../services/monitors'
import { getApiError } from '../services/api'
import { useToast } from '../context/ToastContext'
import { formatDate, formatInterval, formatResponseTime } from '../utils/format'
import type { MonitorWithLatest } from '../types/api'

type Filter = 'all' | 'enabled' | 'paused'
export function MonitorsPage() {
  const [monitors, setMonitors] = useState<MonitorWithLatest[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [filter, setFilter] = useState<Filter>('all')
  const [query, setQuery] = useState('')
  const [busyId, setBusyId] = useState('')
  const { show } = useToast()

  const load = useCallback(async () => {
    setError('')
    try { setMonitors(await monitorApi.list()) }
    catch (err) { setError(getApiError(err)) }
    finally { setLoading(false) }
  }, [])
  useEffect(() => { void load() }, [load])

  const visible = useMemo(() => monitors.filter((monitor) => {
    const matchesFilter = filter === 'all' || (filter === 'enabled' ? monitor.enabled : !monitor.enabled)
    const needle = query.trim().toLowerCase()
    return matchesFilter && (!needle || monitor.name.toLowerCase().includes(needle) || monitor.url.toLowerCase().includes(needle))
  }), [monitors, filter, query])

  async function toggle(monitor: MonitorWithLatest) {
    setBusyId(monitor.id)
    try {
      const updated = await monitorApi.setEnabled(monitor.id, !monitor.enabled)
      setMonitors((current) => current.map((item) => item.id === monitor.id ? { ...item, ...updated } : item))
      show(updated.enabled ? 'Monitor enabled.' : 'Monitor paused.')
    } catch (err) { show(getApiError(err), 'error') }
    finally { setBusyId('') }
  }
  async function remove(monitor: MonitorWithLatest) {
    if (!window.confirm(`Delete “${monitor.name}”? Its monitoring history and incidents will also be removed.`)) return
    setBusyId(monitor.id)
    try { await monitorApi.remove(monitor.id); setMonitors((current) => current.filter((item) => item.id !== monitor.id)); show('Monitor deleted.') }
    catch (err) { show(getApiError(err), 'error') }
    finally { setBusyId('') }
  }

  const counts = { all: monitors.length, enabled: monitors.filter((m) => m.enabled).length, paused: monitors.filter((m) => !m.enabled).length }
  return <div className="page-container">
    <PageTitle eyebrow="ENDPOINTS" title="Monitors" description="Manage the services API Sentinel checks for you." action={<Link to="/monitors/new" className="button button-primary"><Icon name="plus" size={17} /> Add monitor</Link>} />
    {error ? <ErrorState message={error} onRetry={() => { setLoading(true); void load() }} /> : <section className="panel table-panel">
      <div className="table-toolbar">
        <div className="segmented-tabs" role="tablist" aria-label="Filter monitors">
          {(['all', 'enabled', 'paused'] as Filter[]).map((item) => <button key={item} role="tab" aria-selected={filter === item} onClick={() => setFilter(item)} className={filter === item ? 'tab-active' : ''}>
            {item === 'all' ? 'All monitors' : item === 'enabled' ? 'Enabled' : 'Paused'} <span>{counts[item]}</span>
          </button>)}
        </div>
        <div className="table-tools"><label className="search-field"><Icon name="search" size={16} /><input aria-label="Search monitors" value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Search monitors" /></label>
          <button className="icon-button" title="Refresh monitors" onClick={() => { setLoading(true); void load() }}><Icon name="refresh" size={17} /></button>
        </div>
      </div>
      {loading ? <LoadingState label="Loading monitors…" /> : visible.length === 0 ? <EmptyState icon={<Icon name="pulse" size={23} />} title={monitors.length ? 'No monitors match this view' : 'No monitors yet'} description={monitors.length ? 'Try another filter or search term.' : 'Add an endpoint and API Sentinel will start checking it automatically.'} action={!monitors.length ? <Link to="/monitors/new" className="button button-primary"><Icon name="plus" size={16} /> Add your first monitor</Link> : undefined} /> :
        <div className="table-scroll"><table className="data-table"><thead><tr><th>MONITOR</th><th>STATUS</th><th>INTERVAL</th><th>RESPONSE</th><th>LAST CHECK</th><th>ENABLED</th><th><span className="sr-only">Actions</span></th></tr></thead><tbody>
          {visible.map((monitor) => <tr key={monitor.id}>
            <td><Link to={`/monitors/${monitor.id}`} className="monitor-name-cell"><span className="monitor-table-icon"><Icon name="globe" size={17} /></span><span><b>{monitor.name}</b><small>{monitor.url}</small></span></Link></td>
            <td><StatusBadge status={monitor.enabled ? monitor.latest?.status ?? 'UNKNOWN' : false} /></td>
            <td className="muted-cell">Every {formatInterval(monitor.checkIntervalSeconds)}</td>
            <td className="response-cell">{monitor.latest ? <><b>{formatResponseTime(monitor.latest.responseTimeMs)}</b><small>{monitor.latest.httpStatusCode ? `HTTP ${monitor.latest.httpStatusCode}` : monitor.latest.errorType?.replaceAll('_', ' ') || 'No response'}</small></> : '—'}</td>
            <td className="muted-cell">{formatDate(monitor.latest?.checkedAt)}</td>
            <td><button disabled={busyId === monitor.id} onClick={() => void toggle(monitor)} className={`switch ${monitor.enabled ? 'switch-on' : ''}`} aria-label={`${monitor.enabled ? 'Pause' : 'Enable'} ${monitor.name}`} aria-pressed={monitor.enabled}><span /></button></td>
            <td><div className="row-actions"><Link to={`/monitors/${monitor.id}`} className="icon-button" title="View details"><Icon name="arrow" size={16} /></Link><button className="icon-button danger-hover" disabled={busyId === monitor.id} title="Delete monitor" onClick={() => void remove(monitor)}><Icon name="trash" size={16} /></button></div></td>
          </tr>)}
        </tbody></table></div>}
      {!loading && visible.length > 0 && <div className="table-footer"><span>Showing {visible.length} of {monitors.length} monitors</span><span>Automatic checks run in the background</span></div>}
    </section>}
    <div className="monitor-help"><Icon name="shield" size={17} /><span>Only public HTTP and HTTPS destinations are accepted. Checks use GET and your configured expected status codes.</span><Link to="/swagger-ui.html" target="_blank">API docs <Icon name="external" size={13} /></Link></div>
  </div>
}

export function MonitorFormPage({ mode }: { mode: 'create' | 'edit' }) {
  const { id } = useParams()
  const { show } = useToast()
  const [loading, setLoading] = useState(mode === 'edit')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [name, setName] = useState('')
  const [url, setUrl] = useState('')
  const [interval, setInterval] = useState('60')
  const [timeout, setTimeoutValue] = useState('5000')
  const [codes, setCodes] = useState('200')
  const [threshold, setThreshold] = useState('2000')
  const navigate = useNavigate()

  useEffect(() => {
    if (mode !== 'edit' || !id) return
    monitorApi.get(id).then((monitor) => {
      setName(monitor.name); setUrl(monitor.url); setInterval(String(monitor.checkIntervalSeconds))
      setTimeoutValue(String(monitor.timeoutMs)); setCodes(monitor.expectedStatusCodes.join(', ')); setThreshold(String(monitor.responseTimeThresholdMs))
    }).catch((err) => setError(getApiError(err))).finally(() => setLoading(false))
  }, [id, mode])

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setError('')
    const expectedStatusCodes = [...new Set(codes.split(/[\s,]+/).filter(Boolean).map(Number))]
    const seconds = Number(interval); const timeoutMs = Number(timeout); const responseTimeThresholdMs = Number(threshold)
    try {
      const parsed = new URL(url)
      if (!['http:', 'https:'].includes(parsed.protocol)) throw new Error('Use an HTTP or HTTPS URL.')
    } catch (err) { setError(err instanceof Error && err.message !== 'Invalid URL' ? err.message : 'Enter a valid HTTP or HTTPS URL.'); return }
    if (!name.trim() || name.trim().length > 120) { setError('Monitor name is required and must be 120 characters or fewer.'); return }
    if (seconds < 30 || seconds > 86400 || !Number.isInteger(seconds)) { setError('Interval must be between 30 and 86,400 seconds.'); return }
    if (timeoutMs < 100 || timeoutMs > 120000 || !Number.isInteger(timeoutMs)) { setError('Timeout must be between 100 and 120,000 ms.'); return }
    if (!expectedStatusCodes.length || expectedStatusCodes.some((code) => !Number.isInteger(code) || code < 100 || code > 599)) { setError('Expected status codes must be between 100 and 599, separated by commas.'); return }
    if (responseTimeThresholdMs < 1 || responseTimeThresholdMs > 120000 || !Number.isInteger(responseTimeThresholdMs)) { setError('Response threshold must be between 1 and 120,000 ms.'); return }

    setBusy(true)
    try {
      const payload = { name: name.trim(), url: url.trim(), httpMethod: 'GET' as const, checkIntervalSeconds: seconds, timeoutMs, expectedStatusCodes, responseTimeThresholdMs }
      const saved = mode === 'create' ? await monitorApi.create(payload) : await monitorApi.update(id!, payload)
      show(mode === 'create' ? 'Monitor created. Its first check will run automatically.' : 'Monitor settings updated.')
      navigate(mode === 'create' ? `/monitors/${saved.id}` : `/monitors/${saved.id}`)
    } catch (err) { setError(getApiError(err, 'Could not save this monitor.')) }
    finally { setBusy(false) }
  }

  if (loading) return <LoadingState label="Loading monitor settings…" />
  return <div className="page-container form-page">
    <PageTitle eyebrow="MONITOR CONFIGURATION" title={mode === 'create' ? 'Add monitor' : 'Edit monitor'} description="Choose how API Sentinel should check this endpoint." />
    {error && !name && mode === 'edit' ? <ErrorState message={error} onRetry={() => window.location.reload()} /> : <form className="panel monitor-form" onSubmit={submit}>
      <div className="form-section-title"><div className="section-number">01</div><div><h2>Endpoint details</h2><p>Give your service a name and its public URL.</p></div></div>
      <div className="form-grid">
        <label className="field-label">Monitor name<input value={name} onChange={(e) => setName(e.target.value)} maxLength={120} placeholder="Payments API" /></label>
        <label className="field-label">HTTP method<div className="method-display"><span className="method-get">GET</span><span>Currently supported by the monitoring engine</span></div></label>
        <label className="field-label field-full">Target URL<input value={url} onChange={(e) => setUrl(e.target.value)} maxLength={2048} placeholder="https://api.example.com/health" type="url" /><small>Use a public HTTP or HTTPS URL. Private and local addresses are blocked.</small></label>
      </div>

      <div className="form-section-title form-section-next"><div className="section-number">02</div><div><h2>Check settings</h2><p>Set the schedule and decide what counts as healthy.</p></div></div>
      <div className="form-grid">
        <label className="field-label">Check interval <span className="input-suffix"><input type="number" min={30} max={86400} step={1} value={interval} onChange={(e) => setInterval(e.target.value)} /><span>seconds</span></span><small>30 seconds to 24 hours</small></label>
        <label className="field-label">Request timeout <span className="input-suffix"><input type="number" min={100} max={120000} step={100} value={timeout} onChange={(e) => setTimeoutValue(e.target.value)} /><span>ms</span></span><small>100 to 120,000 milliseconds</small></label>
        <label className="field-label">Expected HTTP status codes<input value={codes} onChange={(e) => setCodes(e.target.value)} placeholder="200, 204" /><small>Separate multiple codes with commas. For example: 200, 204</small></label>
        <label className="field-label">Response-time threshold <span className="input-suffix"><input type="number" min={1} max={120000} step={1} value={threshold} onChange={(e) => setThreshold(e.target.value)} /><span>ms</span></span><small>Responses slower than this are marked down.</small></label>
      </div>
      {error && <div className="form-error" role="alert"><span>!</span>{error}</div>}
      <div className="form-actions"><Link className="button button-secondary" to={mode === 'edit' ? `/monitors/${id}` : '/monitors'}>Cancel</Link><Button type="submit" disabled={busy}>{busy ? <><span className="button-spinner" /> Saving…</> : <>{mode === 'create' ? 'Create monitor' : 'Save changes'} <Icon name="arrow" size={16} /></>}</Button></div>
    </form>}
    <p className="form-footnote"><Icon name="shield" size={15} /> API Sentinel validates every address before making an outbound request.</p>
  </div>
}
