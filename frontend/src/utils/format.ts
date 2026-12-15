export function formatDate(value: string | null | undefined, style: 'short' | 'long' = 'short') {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '—'
  return new Intl.DateTimeFormat(undefined, style === 'long'
    ? { dateStyle: 'medium', timeStyle: 'short' }
    : { month: 'short', day: 'numeric', hour: 'numeric', minute: '2-digit' }).format(date)
}

export function formatDuration(milliseconds: number | null | undefined) {
  if (milliseconds == null) return 'Ongoing'
  const totalMinutes = Math.floor(Math.max(0, milliseconds) / 60000)
  const days = Math.floor(totalMinutes / 1440)
  const hours = Math.floor((totalMinutes % 1440) / 60)
  const minutes = totalMinutes % 60
  if (days) return `${days}d ${hours}h`
  if (hours) return `${hours}h ${minutes}m`
  return `${minutes}m`
}

export function formatInterval(seconds: number) {
  if (seconds % 3600 === 0) return `${seconds / 3600} hr`
  if (seconds % 60 === 0) return `${seconds / 60} min`
  return `${seconds} sec`
}

export function formatResponseTime(milliseconds: number | null | undefined) {
  return milliseconds == null ? '—' : `${Math.round(milliseconds)} ms`
}

export function statusLabel(status: 'UP' | 'DOWN' | null | undefined) {
  return status ?? 'UNKNOWN'
}
