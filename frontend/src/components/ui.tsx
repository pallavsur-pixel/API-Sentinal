import type { ButtonHTMLAttributes, ReactNode } from 'react'
import type { CheckStatus, IncidentStatus } from '../types/api'

export function Button({ children, variant = 'primary', className = '', ...props }: ButtonHTMLAttributes<HTMLButtonElement> & { variant?: 'primary' | 'secondary' | 'ghost' | 'danger' }) {
  return <button type={props.type ?? 'button'} className={`button button-${variant} ${className}`} {...props}>{children}</button>
}

export function StatusBadge({ status }: { status: CheckStatus | IncidentStatus | 'UNKNOWN' | boolean }) {
  const key = typeof status === 'boolean' ? (status ? 'enabled' : 'disabled') : status.toLowerCase()
  const label = typeof status === 'boolean' ? (status ? 'Enabled' : 'Paused') : status === 'UNKNOWN' ? 'Not checked' : status
  return <span className={`status-badge status-${key}`}><i />{label}</span>
}

export function PageTitle({ eyebrow, title, description, action }: { eyebrow?: string; title: string; description?: string; action?: ReactNode }) {
  return <div className="page-title-row">
    <div><div className="eyebrow">{eyebrow}</div><h1>{title}</h1>{description && <p className="page-description">{description}</p>}</div>
    {action && <div className="page-title-action">{action}</div>}
  </div>
}

export function LoadingState({ label = 'Loading your data…' }: { label?: string }) {
  return <div className="loading-state"><span className="spinner" /><span>{label}</span></div>
}

export function ErrorState({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return <div className="error-state"><div className="error-icon">!</div><div><strong>We couldn’t load this view</strong><p>{message}</p>{onRetry && <button className="text-button" onClick={onRetry}>Try again</button>}</div></div>
}

export function EmptyState({ icon, title, description, action }: { icon?: ReactNode; title: string; description: string; action?: ReactNode }) {
  return <div className="empty-state"><div className="empty-icon">{icon || '—'}</div><h3>{title}</h3><p>{description}</p>{action}</div>
}

export function StatCard({ label, value, meta, tone = 'blue', icon }: { label: string; value: string | number; meta?: string; tone?: string; icon: ReactNode }) {
  return <article className="stat-card"><div className={`stat-icon stat-${tone}`}>{icon}</div><div className="stat-copy"><span>{label}</span><strong>{value}</strong>{meta && <small>{meta}</small>}</div></article>
}

export function Pagination({ page, totalPages, onChange }: { page: number; totalPages: number; onChange: (page: number) => void }) {
  return <div className="pagination"><span>Page {totalPages ? page + 1 : 0} of {totalPages}</span><div>
    <Button variant="secondary" disabled={page <= 0} onClick={() => onChange(page - 1)}>Previous</Button>
    <Button variant="secondary" disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)}>Next</Button>
  </div></div>
}
